package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.example.MainActivity
import com.example.R
import com.example.data.OkudumRepository
import com.example.data.SimpleDate
import com.example.data.local.LocalOkudumDatabase
import com.example.data.local.LocalOkudumRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Group-card-styled Home Screen Widget for Okudum supporting 1x4 and 2x4 sizes:
 * - Instant consecutive tap handling: cancels any running animation cleanly & never blocks
 *   BroadcastReceiver.PendingResult on network I/O (runs Firestore/Room writes on a separate ioScope).
 * - Tapping the clock icon plays a crimson shockwave radiating from the clock icon into missed-day mode.
 * - Missed-day ring shows the exact group reading progress arc (e.g. 6/10) around the thumbs-up hand.
 * - Liking a missed day dissolves red into green like volumetric smoke and STAYS green while replacing
 *   the clock icon with a circular Forward Arrow ("→") button.
 * - Tapping Forward Arrow advances to the next unread missed day (with crimson shockwave) or returns
 *   to today when all missed days are caught up.
 */
open class OkudumWidgetProvider : AppWidgetProvider() {

    protected open val defaultLarge: Boolean = false

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId, defaultLarge)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId, defaultLarge)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_NEXT_ITEM -> {
                cancelActiveAnimation()
                OkudumWidgetStore.cycleNextItem(context)
                requestUpdate(context)
            }

            ACTION_TOGGLE_MISSED_MODE -> {
                handleClockOrForwardTap(context)
            }

            ACTION_RING_TAP,
            ACTION_MARK_OKUDUM,
            ACTION_UNDO_OKUDUM -> {
                handleRingTap(context)
            }
        }
    }

    private fun handleClockOrForwardTap(context: Context) {
        cancelActiveAnimation()
        val appContext = context.applicationContext
        val snapshotBefore = OkudumWidgetStore.readSnapshot(appContext)
        val active = snapshotBefore.activeItem ?: return

        when {
            // Case 1: Viewing Today while missed days exist -> user tapped green "Bugün" pill to jump to oldest missed day
            !snapshotBefore.missedModeActive -> {
                if (!active.hasMissedDays) {
                    requestUpdate(appContext)
                    return
                }
                val fromCompleted = active.isCompletedToday ||
                    (active.effectiveCompletedCount >= active.safeTotalSlots && active.safeTotalSlots > 0)
                OkudumWidgetStore.enterMissedMode(appContext)
                val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
                val targetMissed = snapshotAfter.activeUnreadMissedDay
                if (targetMissed == null || !fromCompleted) {
                    requestUpdate(appContext)
                    return
                }
                val pendingResult = goAsync()
                playReturnToUnreadMissedTransition(
                    appContext = appContext,
                    snapshotAfter = snapshotAfter,
                    active = snapshotAfter.activeItem ?: active,
                    targetMissed = targetMissed,
                    pendingResult = pendingResult
                )
            }

            // Case 2: Resolved green missed day -> user tapped Forward Arrow ("→")!
            snapshotBefore.missedResolvedDay != null -> {
                val hasMoreMissed = OkudumWidgetStore.advanceFromResolvedMissedDay(appContext)
                val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
                val activeAfter = snapshotAfter.activeItem ?: active
                if (!hasMoreMissed) {
                    val todayCompleted = activeAfter.isCompletedToday ||
                        (activeAfter.effectiveCompletedCount >= activeAfter.safeTotalSlots && activeAfter.safeTotalSlots > 0)
                    if (todayCompleted) {
                        requestUpdate(appContext)
                        return
                    }
                    val pendingResult = goAsync()
                    playReturnToTodaySmokeTransition(
                        appContext = appContext,
                        snapshotAfter = snapshotAfter,
                        active = activeAfter,
                        fromCompleted = true,
                        pendingResult = pendingResult
                    )
                    return
                }
                val nextMissed = snapshotAfter.activeUnreadMissedDay
                if (nextMissed == null) {
                    requestUpdate(appContext)
                    return
                }
                val pendingResult = goAsync()
                playReturnToUnreadMissedTransition(
                    appContext = appContext,
                    snapshotAfter = snapshotAfter,
                    active = activeAfter,
                    targetMissed = nextMissed,
                    pendingResult = pendingResult
                )
            }

            // Case 3: Unread missed day -> user tapped red "Okunmadı" pill to peek at Today (shows green "Bugün" pill)
            else -> {
                OkudumWidgetStore.clearMissedMode(appContext)
                val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
                val activeAfter = snapshotAfter.activeItem ?: active
                val todayCompleted = activeAfter.isCompletedToday ||
                    (activeAfter.effectiveCompletedCount >= activeAfter.safeTotalSlots && activeAfter.safeTotalSlots > 0)
                if (!todayCompleted) {
                    requestUpdate(appContext)
                    return
                }
                val pendingResult = goAsync()
                playReturnToTodaySmokeTransition(
                    appContext = appContext,
                    snapshotAfter = snapshotAfter,
                    active = activeAfter,
                    fromCompleted = false,
                    pendingResult = pendingResult
                )
            }
        }
    }

    private fun playReturnToUnreadMissedTransition(
        appContext: Context,
        snapshotAfter: WidgetSnapshot,
        active: WidgetReadingItem,
        targetMissed: WidgetMissedDay,
        rewindFromCount: Int? = null,
        pendingResult: PendingResult
    ) {
        val palette = snapshotAfter.resolvePalette(appContext)
        launchAnimation(pendingResult) {
            val manager = AppWidgetManager.getInstance(appContext)
            val targets = collectAllWidgetTargets(appContext, manager)
            if (targets.isNotEmpty()) {
                val totalFrames = SMOKE_FRAMES
                var flippedToUnreadInk = false
                val totalSlots = targetMissed.safeTotalSlots
                val afterFraction = targetMissed.progressFraction
                val beforeCount = rewindFromCount ?: targetMissed.safeCompletedCount
                val beforeFraction = (beforeCount.toFloat() / totalSlots.toFloat()).coerceIn(afterFraction, 1f)

                for (frame in 0..totalFrames) {
                    val t = frame.toFloat() / totalFrames.toFloat()
                    val compactBg = if (targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = false,
                            fromColor = palette.cardCompletedBg,
                            toColor = palette.cardUnreadBg,
                            progress = t
                        )
                    } else null
                    val largeBg = if (targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = true,
                            fromColor = palette.cardCompletedBg,
                            toColor = palette.cardUnreadBg,
                            progress = t
                        )
                    } else null

                    val rewindRing = if (rewindFromCount != null) {
                        OkudumWidgetRenderer.renderRingBitmap(
                            palette = palette,
                            prevFraction = afterFraction,
                            newFraction = beforeFraction,
                            completedCount = beforeCount,
                            totalSlots = totalSlots,
                            isGroup = active.isGroup,
                            isCompletedSteady = false,
                            animProgress = 1f - t,
                            isMissedRedMode = false
                        )
                    } else null

                    val shouldFlip = !flippedToUnreadInk && t >= 0.46f
                    val missedRing = if (rewindRing == null && shouldFlip) {
                        OkudumWidgetRenderer.renderRingBitmap(
                            palette = palette,
                            prevFraction = targetMissed.progressFraction,
                            newFraction = targetMissed.progressFraction,
                            completedCount = targetMissed.safeCompletedCount,
                            totalSlots = targetMissed.safeTotalSlots,
                            isGroup = active.isGroup,
                            isCompletedSteady = false,
                            animProgress = -1f,
                            isMissedRedMode = false
                        )
                    } else null
                    val bookBitmap = if (shouldFlip && targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderOpenBookBitmap(palette.primaryText)
                    } else null
                    val largeCtaBg = if (shouldFlip && targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = false)
                    } else null
                    if (shouldFlip) flippedToUnreadInk = true

                    for (target in targets) {
                        val layoutId = if (target.isLarge) {
                            R.layout.widget_okudum_large
                        } else {
                            R.layout.widget_okudum
                        }
                        val frameViews = RemoteViews(appContext.packageName, layoutId)
                        frameViews.setImageViewBitmap(
                            R.id.widget_bg_canvas,
                            if (target.isLarge) largeBg else compactBg
                        )
                        if (rewindRing != null) {
                            frameViews.setImageViewBitmap(R.id.widget_ring_button, rewindRing)
                        }
                        if (shouldFlip) {
                            if (missedRing != null) {
                                frameViews.setImageViewBitmap(R.id.widget_ring_button, missedRing)
                            }
                            frameViews.setTextColor(R.id.widget_title, palette.primaryText)
                            frameViews.setTextColor(R.id.widget_range, palette.mutedText)
                            frameViews.setTextViewText(R.id.widget_range, targetMissed.rangeHeadline)
                            frameViews.setTextColor(R.id.widget_cycle_button, palette.primaryText)
                            frameViews.setViewVisibility(R.id.widget_clock_button, View.GONE)
                            frameViews.setViewVisibility(R.id.widget_missed_pill_container, View.VISIBLE)
                            frameViews.setTextViewText(
                                R.id.widget_missed_pill,
                                appContext.getString(R.string.widget_missed_pill_label)
                            )
                            frameViews.setInt(
                                R.id.widget_missed_pill,
                                "setBackgroundResource",
                                R.drawable.widget_missed_pill_bg
                            )
                            if (target.isLarge) {
                                if (largeCtaBg != null) {
                                    frameViews.setImageViewBitmap(R.id.widget_cta_bg, largeCtaBg)
                                }
                                frameViews.setTextViewText(
                                    R.id.widget_read_cta_text,
                                    OkudumWidgetStore.formatReadingCtaLabel(appContext, active, targetMissed)
                                )
                                frameViews.setTextColor(R.id.widget_read_cta_text, palette.primaryText)
                                frameViews.setTextColor(R.id.widget_read_cta_arrow, palette.mutedText)
                                frameViews.setInt(
                                    R.id.widget_read_cta_icon,
                                    "setColorFilter",
                                    palette.primaryText
                                )
                            } else if (bookBitmap != null) {
                                frameViews.setImageViewBitmap(R.id.widget_open_book_button, bookBitmap)
                            }
                        }
                        manager.partiallyUpdateAppWidget(target.appWidgetId, frameViews)
                    }

                    if (frame < totalFrames) {
                        delay(SMOKE_FRAME_DELAY_MS)
                    }
                }
            }
            requestUpdate(appContext)
        }
    }

    private fun playReturnToTodaySmokeTransition(
        appContext: Context,
        snapshotAfter: WidgetSnapshot,
        active: WidgetReadingItem,
        fromCompleted: Boolean,
        pendingResult: PendingResult
    ) {
        val palette = snapshotAfter.resolvePalette(appContext)
        val todayCompleted = active.isCompletedToday ||
            (active.effectiveCompletedCount >= active.safeTotalSlots && active.safeTotalSlots > 0)
        val baseColor = if (fromCompleted) palette.cardCompletedBg else palette.cardUnreadBg
        val targetColor = if (todayCompleted) palette.cardCompletedBg else palette.cardUnreadBg
        val targetTitleColor = if (todayCompleted) palette.completedText else palette.primaryText
        val targetSubColor = if (todayCompleted) {
            ColorUtils.setAlphaComponent(palette.completedText, 204)
        } else {
            palette.mutedText
        }

        launchAnimation(pendingResult) {
            val manager = AppWidgetManager.getInstance(appContext)
            val targets = collectAllWidgetTargets(appContext, manager)
            if (targets.isNotEmpty()) {
                val totalFrames = SMOKE_FRAMES
                var flippedToTodayInk = false
                for (frame in 0..totalFrames) {
                    val t = frame.toFloat() / totalFrames.toFloat()
                    val compactBg = if (targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = false,
                            fromColor = baseColor,
                            toColor = targetColor,
                            progress = t
                        )
                    } else null
                    val largeBg = if (targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = true,
                            fromColor = baseColor,
                            toColor = targetColor,
                            progress = t
                        )
                    } else null

                    val shouldFlip = !flippedToTodayInk && t >= 0.46f
                    val todayRing = if (shouldFlip) {
                        OkudumWidgetRenderer.renderRingBitmap(
                            palette = palette,
                            prevFraction = active.progressFraction,
                            newFraction = active.progressFraction,
                            completedCount = active.effectiveCompletedCount,
                            totalSlots = active.safeTotalSlots,
                            isGroup = active.isGroup,
                            isCompletedSteady = todayCompleted,
                            animProgress = -1f
                        )
                    } else null
                    val bookBitmap = if (shouldFlip && targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderOpenBookBitmap(targetTitleColor)
                    } else null
                    val largeCtaBg = if (shouldFlip && targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = todayCompleted)
                    } else null
                    if (shouldFlip) flippedToTodayInk = true

                    for (target in targets) {
                        val layoutId = if (target.isLarge) {
                            R.layout.widget_okudum_large
                        } else {
                            R.layout.widget_okudum
                        }
                        val frameViews = RemoteViews(appContext.packageName, layoutId)
                        frameViews.setImageViewBitmap(
                            R.id.widget_bg_canvas,
                            if (target.isLarge) largeBg else compactBg
                        )
                        if (shouldFlip) {
                            if (todayRing != null) {
                                frameViews.setImageViewBitmap(R.id.widget_ring_button, todayRing)
                            }
                            frameViews.setTextColor(R.id.widget_title, targetTitleColor)
                            frameViews.setTextColor(R.id.widget_range, targetSubColor)
                            frameViews.setTextViewText(R.id.widget_range, active.rangeHeadline)
                            frameViews.setTextColor(R.id.widget_cycle_button, targetTitleColor)
                            frameViews.setViewVisibility(R.id.widget_clock_button, View.GONE)
                            if (active.hasMissedDays) {
                                frameViews.setViewVisibility(R.id.widget_missed_pill_container, View.VISIBLE)
                                frameViews.setTextViewText(
                                    R.id.widget_missed_pill,
                                    appContext.getString(R.string.widget_today_pill_label)
                                )
                                frameViews.setInt(
                                    R.id.widget_missed_pill,
                                    "setBackgroundResource",
                                    if (todayCompleted) {
                                        R.drawable.widget_today_pill_on_green_bg
                                    } else {
                                        R.drawable.widget_today_pill_bg
                                    }
                                )
                            } else {
                                frameViews.setViewVisibility(R.id.widget_missed_pill_container, View.GONE)
                            }
                            if (target.isLarge) {
                                if (largeCtaBg != null) {
                                    frameViews.setImageViewBitmap(R.id.widget_cta_bg, largeCtaBg)
                                }
                                frameViews.setTextViewText(
                                    R.id.widget_read_cta_text,
                                    OkudumWidgetStore.formatReadingCtaLabel(appContext, active, null)
                                )
                                frameViews.setTextColor(R.id.widget_read_cta_text, targetTitleColor)
                                frameViews.setTextColor(R.id.widget_read_cta_arrow, targetSubColor)
                                frameViews.setInt(
                                    R.id.widget_read_cta_icon,
                                    "setColorFilter",
                                    targetTitleColor
                                )
                            } else if (bookBitmap != null) {
                                frameViews.setImageViewBitmap(R.id.widget_open_book_button, bookBitmap)
                            }
                        }
                        manager.partiallyUpdateAppWidget(target.appWidgetId, frameViews)
                    }

                    if (frame < totalFrames) {
                        delay(SMOKE_FRAME_DELAY_MS)
                    }
                }
            }
            requestUpdate(appContext)
        }
    }

    private fun handleRingTap(context: Context) {
        cancelActiveAnimation()
        val appContext = context.applicationContext
        val snapshotBefore = OkudumWidgetStore.readSnapshot(appContext)
        val itemBefore = snapshotBefore.activeItem ?: return

        val pendingResult = goAsync()

        val unreadMissed = snapshotBefore.activeUnreadMissedDay
        val resolvedMissed = snapshotBefore.activeResolvedMissedDay
        when {
            unreadMissed != null -> handleMissedDayComplete(
                appContext = appContext,
                snapshotBefore = snapshotBefore,
                itemBefore = itemBefore,
                missedDay = unreadMissed,
                pendingResult = pendingResult
            )

            resolvedMissed != null -> handleMissedDayUndo(
                appContext = appContext,
                snapshotBefore = snapshotBefore,
                itemBefore = itemBefore,
                resolvedDay = resolvedMissed,
                pendingResult = pendingResult
            )

            !itemBefore.isCompletedToday -> handleTodayComplete(
                appContext = appContext,
                snapshotBefore = snapshotBefore,
                itemBefore = itemBefore,
                pendingResult = pendingResult
            )

            else -> handleTodayUndo(
                appContext = appContext,
                snapshotBefore = snapshotBefore,
                itemBefore = itemBefore,
                pendingResult = pendingResult
            )
        }
    }

    private fun handleMissedDayComplete(
        appContext: Context,
        snapshotBefore: WidgetSnapshot,
        itemBefore: WidgetReadingItem,
        missedDay: WidgetMissedDay,
        pendingResult: PendingResult
    ) {
        val totalSlots = missedDay.safeTotalSlots
        val prevFraction = missedDay.progressFraction
        val resolvedDay = OkudumWidgetStore.markMissedDayResolvedOptimistic(appContext, itemBefore.id, missedDay)
        val nextCount = resolvedDay.safeCompletedCount
        val newFraction = resolvedDay.progressFraction

        // Fire-and-forget IO persistence on dedicated ioScope — NEVER blocks widget taps!
        ioScope.launch {
            persistCompletion(
                appContext = appContext,
                snapshot = snapshotBefore,
                item = itemBefore,
                dateIso = missedDay.dateIso,
                rawRangeText = missedDay.rawRangeText.ifBlank { itemBefore.rawRangeText },
                markCompleted = true
            )
        }

        val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
        val palette = snapshotAfter.resolvePalette(appContext)

        launchAnimation(pendingResult) {
            val manager = AppWidgetManager.getInstance(appContext)
            val targets = collectAllWidgetTargets(appContext, manager)
            if (targets.isNotEmpty()) {
                val totalFrames = SMOKE_FRAMES
                var flippedTextToGreen = false
                for (frame in 0..totalFrames) {
                    val t = frame.toFloat() / totalFrames.toFloat()

                    val ringBitmap = OkudumWidgetRenderer.renderRingBitmap(
                        palette = palette,
                        prevFraction = prevFraction,
                        newFraction = newFraction,
                        completedCount = nextCount,
                        totalSlots = totalSlots,
                        isGroup = itemBefore.isGroup,
                        isCompletedSteady = false,
                        animProgress = t,
                        isMissedRedMode = false
                    )
                    val compactBgBitmap = if (targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = false,
                            fromColor = palette.cardUnreadBg,
                            toColor = palette.cardCompletedBg,
                            progress = t
                        )
                    } else null
                    val largeBgBitmap = if (targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = true,
                            fromColor = palette.cardUnreadBg,
                            toColor = palette.cardCompletedBg,
                            progress = t
                        )
                    } else null

                    val shouldFlipText = !flippedTextToGreen && t >= 0.45f
                    val largeCtaBitmap = if (targets.any { it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = true)
                    } else null
                    val compactBookBitmap = if (targets.any { !it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderOpenBookBitmap(palette.completedText)
                    } else null
                    val forwardArrowBitmap = if (shouldFlipText) {
                        OkudumWidgetRenderer.renderForwardArrowIconBitmap(palette.completedText)
                    } else null
                    if (shouldFlipText) flippedTextToGreen = true

                    for (target in targets) {
                        val layoutId = if (target.isLarge) {
                            R.layout.widget_okudum_large
                        } else {
                            R.layout.widget_okudum
                        }
                        val frameViews = RemoteViews(appContext.packageName, layoutId)
                        frameViews.setImageViewBitmap(
                            R.id.widget_bg_canvas,
                            if (target.isLarge) largeBgBitmap else compactBgBitmap
                        )
                        frameViews.setImageViewBitmap(R.id.widget_ring_button, ringBitmap)

                        if (shouldFlipText) {
                            frameViews.setTextColor(R.id.widget_title, palette.completedText)
                            frameViews.setTextColor(
                                R.id.widget_range,
                                ColorUtils.setAlphaComponent(palette.completedText, 210)
                            )
                            frameViews.setTextColor(R.id.widget_cycle_button, palette.completedText)
                            if (forwardArrowBitmap != null) {
                                frameViews.setViewVisibility(R.id.widget_missed_pill_container, View.GONE)
                                frameViews.setViewVisibility(R.id.widget_clock_button, View.VISIBLE)
                                frameViews.setImageViewBitmap(R.id.widget_clock_button, forwardArrowBitmap)
                            }
                            if (target.isLarge) {
                                if (largeCtaBitmap != null) {
                                    frameViews.setImageViewBitmap(R.id.widget_cta_bg, largeCtaBitmap)
                                }
                                frameViews.setTextColor(R.id.widget_read_cta_text, palette.completedText)
                                frameViews.setTextColor(R.id.widget_read_cta_arrow, palette.completedText)
                                frameViews.setInt(
                                    R.id.widget_read_cta_icon,
                                    "setColorFilter",
                                    palette.completedText
                                )
                            } else if (compactBookBitmap != null) {
                                frameViews.setImageViewBitmap(
                                    R.id.widget_open_book_button,
                                    compactBookBitmap
                                )
                            }
                        }
                        manager.partiallyUpdateAppWidget(target.appWidgetId, frameViews)
                    }

                    if (frame < totalFrames) {
                        delay(SMOKE_FRAME_DELAY_MS)
                    }
                }
            }
            // Stays green on the resolved missed day with the Forward Arrow ("→") ready!
            requestUpdate(appContext)
        }
    }

    private fun handleMissedDayUndo(
        appContext: Context,
        snapshotBefore: WidgetSnapshot,
        itemBefore: WidgetReadingItem,
        resolvedDay: WidgetMissedDay,
        pendingResult: PendingResult
    ) {
        val beforeCount = resolvedDay.safeCompletedCount
        val restored = OkudumWidgetStore.unmarkMissedDayResolvedOptimistic(appContext, itemBefore.id, resolvedDay)

        ioScope.launch {
            persistCompletion(
                appContext = appContext,
                snapshot = snapshotBefore,
                item = itemBefore,
                dateIso = resolvedDay.dateIso,
                rawRangeText = resolvedDay.rawRangeText.ifBlank { itemBefore.rawRangeText },
                markCompleted = false
            )
        }

        val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
        playReturnToUnreadMissedTransition(
            appContext = appContext,
            snapshotAfter = snapshotAfter,
            active = snapshotAfter.activeItem ?: itemBefore,
            targetMissed = restored,
            rewindFromCount = beforeCount,
            pendingResult = pendingResult
        )
    }

    private fun handleTodayComplete(
        appContext: Context,
        snapshotBefore: WidgetSnapshot,
        itemBefore: WidgetReadingItem,
        pendingResult: PendingResult
    ) {
        val prevCount = itemBefore.effectiveCompletedCount
        val totalSlots = itemBefore.safeTotalSlots
        val prevFraction = (prevCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)
        val nextCount = (prevCount + 1).coerceAtMost(totalSlots)
        val newFraction = (nextCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)

        OkudumWidgetStore.markItemCompletedOptimistic(appContext, itemBefore.id, itemBefore.dateIso)
        val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
        val itemAfter = snapshotAfter.activeItem ?: itemBefore.copy(
            isCompletedToday = true,
            completedCount = nextCount
        )
        val palette = snapshotAfter.resolvePalette(appContext)

        ioScope.launch {
            persistCompletion(
                appContext = appContext,
                snapshot = snapshotBefore,
                item = itemBefore,
                dateIso = itemBefore.dateIso,
                rawRangeText = itemBefore.rawRangeText,
                markCompleted = true
            )
        }

        launchAnimation(pendingResult) {
            val manager = AppWidgetManager.getInstance(appContext)
            val targets = collectAllWidgetTargets(appContext, manager)
            if (targets.isNotEmpty()) {
                val totalFrames = SMOKE_FRAMES
                var flippedTextToGreen = false
                for (frame in 0..totalFrames) {
                    val t = frame.toFloat() / totalFrames.toFloat()
                    val smokeT = if (t < 0.08f) 0f else ((t - 0.08f) / 0.92f).coerceIn(0f, 1f)

                    val ringBitmap = OkudumWidgetRenderer.renderRingBitmap(
                        palette = palette,
                        prevFraction = prevFraction,
                        newFraction = newFraction,
                        completedCount = nextCount,
                        totalSlots = totalSlots,
                        isGroup = itemBefore.isGroup,
                        isCompletedSteady = false,
                        animProgress = t
                    )
                    val compactBgBitmap = if (targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = false,
                            fromColor = palette.cardUnreadBg,
                            toColor = palette.cardCompletedBg,
                            progress = smokeT
                        )
                    } else null
                    val largeBgBitmap = if (targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = true,
                            fromColor = palette.cardUnreadBg,
                            toColor = palette.cardCompletedBg,
                            progress = smokeT
                        )
                    } else null

                    val shouldFlipText = !flippedTextToGreen && t >= 0.46f
                    val largeCtaBitmap = if (targets.any { it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = true)
                    } else null
                    val compactOpenBookBitmap = if (targets.any { !it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderOpenBookBitmap(palette, isCompleted = true)
                    } else null
                    if (shouldFlipText) flippedTextToGreen = true

                    for (target in targets) {
                        val layoutId = if (target.isLarge) {
                            R.layout.widget_okudum_large
                        } else {
                            R.layout.widget_okudum
                        }
                        val frameViews = RemoteViews(appContext.packageName, layoutId)
                        frameViews.setImageViewBitmap(
                            R.id.widget_bg_canvas,
                            if (target.isLarge) largeBgBitmap else compactBgBitmap
                        )
                        frameViews.setImageViewBitmap(R.id.widget_ring_button, ringBitmap)

                        if (shouldFlipText) {
                            frameViews.setTextColor(R.id.widget_title, palette.completedText)
                            frameViews.setTextColor(
                                R.id.widget_range,
                                ColorUtils.setAlphaComponent(palette.completedText, 204)
                            )
                            frameViews.setTextViewText(R.id.widget_range, itemAfter.rangeHeadline)
                            frameViews.setViewVisibility(R.id.widget_badge, View.GONE)
                            frameViews.setTextColor(R.id.widget_cycle_button, palette.completedText)
                            if (itemAfter.hasMissedDays) {
                                frameViews.setInt(
                                    R.id.widget_missed_pill,
                                    "setBackgroundResource",
                                    R.drawable.widget_today_pill_on_green_bg
                                )
                            }
                            if (target.isLarge) {
                                if (largeCtaBitmap != null) {
                                    frameViews.setImageViewBitmap(R.id.widget_cta_bg, largeCtaBitmap)
                                }
                                frameViews.setTextColor(R.id.widget_read_cta_text, palette.completedText)
                                frameViews.setTextColor(R.id.widget_read_cta_arrow, palette.completedText)
                                frameViews.setInt(
                                    R.id.widget_read_cta_icon,
                                    "setColorFilter",
                                    palette.completedText
                                )
                            } else if (compactOpenBookBitmap != null) {
                                frameViews.setImageViewBitmap(
                                    R.id.widget_open_book_button,
                                    compactOpenBookBitmap
                                )
                            }
                        }
                        manager.partiallyUpdateAppWidget(target.appWidgetId, frameViews)
                    }

                    if (frame < totalFrames) {
                        delay(SMOKE_FRAME_DELAY_MS)
                    }
                }
            }
            requestUpdate(appContext)
        }
    }

    private fun handleTodayUndo(
        appContext: Context,
        snapshotBefore: WidgetSnapshot,
        itemBefore: WidgetReadingItem,
        pendingResult: PendingResult
    ) {
        val prevCount = itemBefore.effectiveCompletedCount
        val totalSlots = itemBefore.safeTotalSlots
        val beforeFraction = (prevCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)
        val nextCount = (prevCount - 1).coerceAtLeast(0)
        val afterFraction = (nextCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)

        OkudumWidgetStore.unmarkItemCompletedOptimistic(appContext, itemBefore.id, itemBefore.dateIso)
        val snapshotAfter = OkudumWidgetStore.readSnapshot(appContext)
        val itemAfter = snapshotAfter.activeItem ?: itemBefore.copy(
            isCompletedToday = false,
            completedCount = nextCount
        )
        val palette = snapshotAfter.resolvePalette(appContext)

        ioScope.launch {
            persistCompletion(
                appContext = appContext,
                snapshot = snapshotBefore,
                item = itemBefore,
                dateIso = itemBefore.dateIso,
                rawRangeText = itemBefore.rawRangeText,
                markCompleted = false
            )
        }

        launchAnimation(pendingResult) {
            val manager = AppWidgetManager.getInstance(appContext)
            val targets = collectAllWidgetTargets(appContext, manager)
            if (targets.isNotEmpty()) {
                val totalFrames = SMOKE_FRAMES
                var flippedTextToUnread = false
                for (frame in 0..totalFrames) {
                    val forwardT = frame.toFloat() / totalFrames.toFloat()
                    val ringRewindT = 1f - forwardT

                    val ringBitmap = OkudumWidgetRenderer.renderRingBitmap(
                        palette = palette,
                        prevFraction = afterFraction,
                        newFraction = beforeFraction,
                        completedCount = prevCount,
                        totalSlots = totalSlots,
                        isGroup = itemBefore.isGroup,
                        isCompletedSteady = false,
                        animProgress = ringRewindT
                    )
                    // Ambient rising smoke dissolve from green back to unread
                    val compactBgBitmap = if (targets.any { !it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = false,
                            fromColor = palette.cardCompletedBg,
                            toColor = palette.cardUnreadBg,
                            progress = forwardT
                        )
                    } else null
                    val largeBgBitmap = if (targets.any { it.isLarge }) {
                        OkudumWidgetRenderer.renderSmokeDissolveCardBitmap(
                            isLarge = true,
                            fromColor = palette.cardCompletedBg,
                            toColor = palette.cardUnreadBg,
                            progress = forwardT
                        )
                    } else null

                    val shouldFlipText = !flippedTextToUnread && forwardT >= 0.46f
                    val largeCtaBitmap = if (targets.any { it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = false)
                    } else null
                    val compactOpenBookBitmap = if (targets.any { !it.isLarge } && shouldFlipText) {
                        OkudumWidgetRenderer.renderOpenBookBitmap(palette, isCompleted = false)
                    } else null
                    if (shouldFlipText) flippedTextToUnread = true

                    for (target in targets) {
                        val layoutId = if (target.isLarge) {
                            R.layout.widget_okudum_large
                        } else {
                            R.layout.widget_okudum
                        }
                        val frameViews = RemoteViews(appContext.packageName, layoutId)
                        frameViews.setImageViewBitmap(
                            R.id.widget_bg_canvas,
                            if (target.isLarge) largeBgBitmap else compactBgBitmap
                        )
                        frameViews.setImageViewBitmap(R.id.widget_ring_button, ringBitmap)

                        if (shouldFlipText) {
                            frameViews.setTextColor(R.id.widget_title, palette.primaryText)
                            frameViews.setTextColor(R.id.widget_range, palette.mutedText)
                            frameViews.setTextViewText(R.id.widget_range, itemAfter.rangeHeadline)
                            frameViews.setViewVisibility(R.id.widget_badge, View.GONE)
                            frameViews.setTextColor(R.id.widget_cycle_button, palette.primaryText)
                            if (itemAfter.hasMissedDays) {
                                frameViews.setInt(
                                    R.id.widget_missed_pill,
                                    "setBackgroundResource",
                                    R.drawable.widget_today_pill_bg
                                )
                            }
                            if (target.isLarge) {
                                if (largeCtaBitmap != null) {
                                    frameViews.setImageViewBitmap(R.id.widget_cta_bg, largeCtaBitmap)
                                }
                                frameViews.setTextColor(R.id.widget_read_cta_text, palette.primaryText)
                                frameViews.setTextColor(R.id.widget_read_cta_arrow, palette.mutedText)
                                frameViews.setInt(
                                    R.id.widget_read_cta_icon,
                                    "setColorFilter",
                                    palette.primaryText
                                )
                            } else if (compactOpenBookBitmap != null) {
                                frameViews.setImageViewBitmap(
                                    R.id.widget_open_book_button,
                                    compactOpenBookBitmap
                                )
                            }
                        }
                        manager.partiallyUpdateAppWidget(target.appWidgetId, frameViews)
                    }

                    if (frame < totalFrames) {
                        delay(SMOKE_FRAME_DELAY_MS)
                    }
                }
            }
            requestUpdate(appContext)
        }
    }

    private fun launchAnimation(
        pendingResult: PendingResult,
        block: suspend () -> Unit
    ) {
        val job = animScope.launch {
            try {
                block()
            } catch (_: CancellationException) {
                // Superseded by an immediate follow-up tap
            } catch (_: Exception) {
                // Swallow rendering errors gracefully
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
        synchronized(animLock) {
            activeAnimJob = job
        }
    }

    private fun cancelActiveAnimation() {
        synchronized(animLock) {
            activeAnimJob?.cancel()
            activeAnimJob = null
        }
    }

    private suspend fun persistCompletion(
        appContext: Context,
        snapshot: WidgetSnapshot,
        item: WidgetReadingItem,
        dateIso: String,
        rawRangeText: String,
        markCompleted: Boolean
    ) {
        try {
            val date = SimpleDate.fromIsoString(dateIso) ?: SimpleDate.today()
            val authUser = Firebase.auth.currentUser
            if (authUser != null && snapshot.isSignedIn) {
                val databaseId = appContext.getString(R.string.firestore_database_id)
                val cloudRepo = OkudumRepository(FirebaseFirestore.getInstance(databaseId))
                if (item.isGroup) {
                    if (markCompleted) {
                        cloudRepo.markGroupCompletedById(
                            userId = authUser.uid,
                            displayName = snapshot.userDisplayName.ifBlank {
                                authUser.displayName ?: "Okuyucu"
                            },
                            groupId = item.id,
                            date = date
                        )
                    } else {
                        cloudRepo.undoGroupCompletedById(
                            userId = authUser.uid,
                            groupId = item.id,
                            date = date
                        )
                    }
                } else {
                    if (markCompleted) {
                        cloudRepo.markPersonalCompleted(
                            userId = authUser.uid,
                            trackerId = item.id,
                            date = date
                        )
                    } else {
                        cloudRepo.undoPersonalCompleted(
                            userId = authUser.uid,
                            trackerId = item.id,
                            date = date
                        )
                    }
                }
            } else {
                val localRepo = LocalOkudumRepository(
                    LocalOkudumDatabase.getInstance(appContext).okudumDao()
                )
                if (item.isGroup) {
                    if (markCompleted) {
                        localRepo.markGroupCompletedById(
                            groupId = item.id,
                            date = date,
                            rangeText = rawRangeText
                        )
                    } else {
                        localRepo.undoGroupCompleted(
                            groupId = item.id,
                            date = date
                        )
                    }
                } else {
                    if (markCompleted) {
                        localRepo.markPersonalCompleted(
                            trackerId = item.id,
                            date = date
                        )
                    } else {
                        localRepo.undoPersonalCompleted(
                            trackerId = item.id,
                            date = date
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Keep optimistic state; full sync resumes seamlessly when app opens
        }
    }

    private data class WidgetTarget(
        val appWidgetId: Int,
        val isLarge: Boolean
    )

    companion object {
        const val ACTION_RING_TAP = "com.example.widget.ACTION_RING_TAP"
        const val ACTION_TOGGLE_MISSED_MODE = "com.example.widget.ACTION_TOGGLE_MISSED_MODE"
        const val ACTION_MARK_OKUDUM = "com.example.widget.ACTION_MARK_OKUDUM"
        const val ACTION_UNDO_OKUDUM = "com.example.widget.ACTION_UNDO_OKUDUM"
        const val ACTION_NEXT_ITEM = "com.example.widget.ACTION_NEXT_ITEM"

        // Balanced mid-speed volumetric smoke dissolve (~380ms total with RemoteViews IPC)
        private const val SMOKE_FRAMES = 11
        private const val SMOKE_FRAME_DELAY_MS = 26L

        private val animScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val animLock = Any()
        private var activeAnimJob: Job? = null

        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val compactIds = manager.getAppWidgetIds(
                ComponentName(context, OkudumWidgetProvider::class.java)
            )
            for (id in compactIds) {
                updateWidget(context, manager, id, defaultLarge = false)
            }
            val largeIds = manager.getAppWidgetIds(
                ComponentName(context, OkudumLargeWidgetProvider::class.java)
            )
            for (id in largeIds) {
                updateWidget(context, manager, id, defaultLarge = true)
            }
        }

        private fun collectAllWidgetTargets(
            context: Context,
            manager: AppWidgetManager
        ): List<WidgetTarget> = buildList {
            val compactIds = manager.getAppWidgetIds(
                ComponentName(context, OkudumWidgetProvider::class.java)
            )
            compactIds.forEach { id ->
                add(WidgetTarget(id, isLargeLayout(manager, id, defaultLarge = false)))
            }
            val largeIds = manager.getAppWidgetIds(
                ComponentName(context, OkudumLargeWidgetProvider::class.java)
            )
            largeIds.forEach { id ->
                add(WidgetTarget(id, isLargeLayout(manager, id, defaultLarge = true)))
            }
        }

        private fun isLargeLayout(
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            defaultLarge: Boolean
        ): Boolean {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            return when {
                minHeight <= 0 -> defaultLarge
                defaultLarge -> minHeight >= 84
                else -> minHeight >= 112
            }
        }

        internal fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            defaultLarge: Boolean
        ) {
            val isLarge = isLargeLayout(appWidgetManager, appWidgetId, defaultLarge)
            val layoutId = if (isLarge) R.layout.widget_okudum_large else R.layout.widget_okudum
            val views = RemoteViews(context.packageName, layoutId)

            val snapshot = OkudumWidgetStore.readSnapshot(context)
            val active = snapshot.activeItem
            val palette = snapshot.resolvePalette(context)
            val unreadMissed = snapshot.activeUnreadMissedDay
            val resolvedMissed = snapshot.activeResolvedMissedDay
            val isViewingUnreadMissed = unreadMissed != null
            val isMissedResolvedGreen = resolvedMissed != null
            val isCompleted = isMissedResolvedGreen || (
                !isViewingUnreadMissed && (
                    active?.isCompletedToday == true ||
                        (active != null && active.effectiveCompletedCount >= active.safeTotalSlots && active.safeTotalSlots > 0)
                    )
                )

            val bgBitmap = OkudumWidgetRenderer.renderCardBackgroundBitmap(
                isLarge = isLarge,
                palette = palette,
                isCompletedSteady = isCompleted,
                shockwaveProgress = -1f
            )
            views.setImageViewBitmap(R.id.widget_bg_canvas, bgBitmap)

            val titleColor = if (isCompleted) palette.completedText else palette.primaryText
            val subColor = if (isCompleted) {
                ColorUtils.setAlphaComponent(palette.completedText, 204)
            } else {
                palette.mutedText
            }

            if (active == null) {
                val emptyRing = OkudumWidgetRenderer.renderRingBitmap(
                    palette = palette,
                    prevFraction = 0f,
                    newFraction = 0f,
                    completedCount = 0,
                    totalSlots = 1,
                    isGroup = true,
                    isCompletedSteady = false,
                    animProgress = -1f
                )
                views.setImageViewBitmap(R.id.widget_ring_button, emptyRing)
                views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_empty_title))
                views.setTextColor(R.id.widget_title, titleColor)
                views.setTextViewText(R.id.widget_range, context.getString(R.string.widget_empty_subtitle))
                views.setTextColor(R.id.widget_range, subColor)
                views.setViewVisibility(R.id.widget_badge, View.GONE)
                views.setViewVisibility(R.id.widget_missed_pill_container, View.GONE)
                views.setViewVisibility(R.id.widget_clock_button, View.GONE)
                views.setViewVisibility(R.id.widget_cycle_container, View.GONE)

                val openAppPending = createOpenAppPendingIntent(
                    context = context,
                    requestCode = 1001,
                    trackerId = null,
                    isGroup = true,
                    openGuide = false,
                    targetDateIso = null
                )
                views.setOnClickPendingIntent(R.id.widget_root, openAppPending)
                views.setOnClickPendingIntent(R.id.widget_ring_button, openAppPending)
                views.setOnClickPendingIntent(R.id.widget_text_column, openAppPending)

                if (isLarge) {
                    val ctaBg = OkudumWidgetRenderer.renderCtaPillBitmap(palette, isCompleted = false)
                    views.setImageViewBitmap(R.id.widget_cta_bg, ctaBg)
                    views.setTextViewText(R.id.widget_read_cta_text, context.getString(R.string.widget_open_reading))
                    views.setTextColor(R.id.widget_read_cta_text, titleColor)
                    views.setTextColor(R.id.widget_read_cta_arrow, subColor)
                    views.setInt(R.id.widget_read_cta_icon, "setColorFilter", titleColor)
                    views.setOnClickPendingIntent(R.id.widget_read_cta_container, openAppPending)
                } else {
                    val openBookBitmap = OkudumWidgetRenderer.renderOpenBookBitmap(titleColor)
                    views.setImageViewBitmap(R.id.widget_open_book_button, openBookBitmap)
                    views.setOnClickPendingIntent(R.id.widget_open_book_button, openAppPending)
                }
            } else {
                val displayedMissed = unreadMissed ?: resolvedMissed
                val ringFraction = when {
                    unreadMissed != null -> unreadMissed.progressFraction
                    resolvedMissed != null -> resolvedMissed.progressFraction
                    else -> active.progressFraction
                }
                val ringCompletedCount = when {
                    unreadMissed != null -> unreadMissed.safeCompletedCount
                    resolvedMissed != null -> resolvedMissed.safeCompletedCount
                    else -> active.effectiveCompletedCount
                }
                val ringTotalSlots = when {
                    unreadMissed != null -> unreadMissed.safeTotalSlots
                    resolvedMissed != null -> resolvedMissed.safeTotalSlots
                    else -> active.safeTotalSlots
                }

                val ringBitmap = OkudumWidgetRenderer.renderRingBitmap(
                    palette = palette,
                    prevFraction = ringFraction,
                    newFraction = ringFraction,
                    completedCount = ringCompletedCount,
                    totalSlots = ringTotalSlots,
                    isGroup = active.isGroup,
                    isCompletedSteady = isCompleted,
                    animProgress = -1f,
                    isMissedRedMode = false
                )
                views.setImageViewBitmap(R.id.widget_ring_button, ringBitmap)
                views.setTextViewText(R.id.widget_title, active.title)
                views.setTextColor(R.id.widget_title, titleColor)
                views.setTextViewText(
                    R.id.widget_range,
                    displayedMissed?.rangeHeadline ?: active.rangeHeadline
                )
                views.setTextColor(R.id.widget_range, subColor)
                views.setViewVisibility(R.id.widget_badge, View.GONE)

                val openDetailPending = createOpenAppPendingIntent(
                    context = context,
                    requestCode = 2000 + appWidgetId,
                    trackerId = active.id,
                    isGroup = active.isGroup,
                    openGuide = false,
                    targetDateIso = displayedMissed?.dateIso
                )
                views.setOnClickPendingIntent(R.id.widget_text_column, openDetailPending)

                val ringTapIntent = Intent(context, OkudumWidgetProvider::class.java).apply {
                    action = ACTION_RING_TAP
                }
                val ringTapPending = PendingIntent.getBroadcast(
                    context,
                    3000 + appWidgetId,
                    ringTapIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_ring_button, ringTapPending)

                // Forward Arrow ("→") right after liking a missed day; otherwise when missed days exist,
                // toggle between semi-transparent red "Okunmadı" pill (missed day view) and
                // semi-transparent green "Bugün" pill (today view). Hidden completely when caught up.
                val pillOrForwardIntent = Intent(context, OkudumWidgetProvider::class.java).apply {
                    action = ACTION_TOGGLE_MISSED_MODE
                }
                val pillOrForwardPending = PendingIntent.getBroadcast(
                    context,
                    3800 + appWidgetId,
                    pillOrForwardIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                when {
                    isMissedResolvedGreen -> {
                        views.setViewVisibility(R.id.widget_missed_pill_container, View.GONE)
                        views.setViewVisibility(R.id.widget_clock_button, View.VISIBLE)
                        val forwardBitmap = OkudumWidgetRenderer.renderForwardArrowIconBitmap(titleColor)
                        views.setImageViewBitmap(R.id.widget_clock_button, forwardBitmap)
                        views.setOnClickPendingIntent(R.id.widget_clock_button, pillOrForwardPending)
                    }

                    active.hasMissedDays -> {
                        views.setViewVisibility(R.id.widget_clock_button, View.GONE)
                        views.setViewVisibility(R.id.widget_missed_pill_container, View.VISIBLE)
                        if (isViewingUnreadMissed) {
                            views.setTextViewText(
                                R.id.widget_missed_pill,
                                context.getString(R.string.widget_missed_pill_label)
                            )
                            views.setInt(
                                R.id.widget_missed_pill,
                                "setBackgroundResource",
                                R.drawable.widget_missed_pill_bg
                            )
                        } else {
                            views.setTextViewText(
                                R.id.widget_missed_pill,
                                context.getString(R.string.widget_today_pill_label)
                            )
                            views.setInt(
                                R.id.widget_missed_pill,
                                "setBackgroundResource",
                                if (isCompleted) {
                                    R.drawable.widget_today_pill_on_green_bg
                                } else {
                                    R.drawable.widget_today_pill_bg
                                }
                            )
                        }
                        views.setOnClickPendingIntent(R.id.widget_missed_pill_container, pillOrForwardPending)
                    }

                    else -> {
                        views.setViewVisibility(R.id.widget_missed_pill_container, View.GONE)
                        views.setViewVisibility(R.id.widget_clock_button, View.GONE)
                    }
                }

                if (snapshot.items.size > 1) {
                    views.setViewVisibility(R.id.widget_cycle_container, View.VISIBLE)
                    views.setTextViewText(R.id.widget_cycle_button, "›")
                    views.setTextColor(R.id.widget_cycle_button, titleColor)
                    val nextIntent = Intent(context, OkudumWidgetProvider::class.java).apply {
                        action = ACTION_NEXT_ITEM
                    }
                    val nextPending = PendingIntent.getBroadcast(
                        context,
                        4000 + appWidgetId,
                        nextIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_cycle_container, nextPending)
                } else {
                    views.setViewVisibility(R.id.widget_cycle_container, View.GONE)
                }

                val openGuidePending = createOpenAppPendingIntent(
                    context = context,
                    requestCode = 5000 + appWidgetId,
                    trackerId = active.id,
                    isGroup = active.isGroup,
                    openGuide = active.hasReadingGuide,
                    targetDateIso = displayedMissed?.dateIso
                )

                if (isLarge) {
                    val ctaFill = if (isCompleted) palette.chipBgCompleted else palette.chipBgUnread
                    val ctaBg = OkudumWidgetRenderer.renderCtaPillBitmap(ctaFill)
                    views.setImageViewBitmap(R.id.widget_cta_bg, ctaBg)
                    views.setTextViewText(
                        R.id.widget_read_cta_text,
                        OkudumWidgetStore.formatReadingCtaLabel(context, active, displayedMissed)
                    )
                    views.setTextColor(R.id.widget_read_cta_text, titleColor)
                    views.setTextColor(R.id.widget_read_cta_arrow, subColor)
                    views.setInt(R.id.widget_read_cta_icon, "setColorFilter", titleColor)
                    views.setOnClickPendingIntent(R.id.widget_read_cta_container, openGuidePending)
                } else {
                    val openBookBitmap = OkudumWidgetRenderer.renderOpenBookBitmap(titleColor)
                    views.setImageViewBitmap(R.id.widget_open_book_button, openBookBitmap)
                    views.setOnClickPendingIntent(R.id.widget_open_book_button, openGuidePending)
                }
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun createOpenAppPendingIntent(
            context: Context,
            requestCode: Int,
            trackerId: String?,
            isGroup: Boolean,
            openGuide: Boolean,
            targetDateIso: String?
        ): PendingIntent {
            val dateKey = targetDateIso ?: "today"
            val intent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.ACTION_WIDGET_OPEN_${trackerId ?: "home"}_${if (openGuide) "guide" else "detail"}_$dateKey"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!trackerId.isNullOrBlank()) {
                    putExtra(MainActivity.EXTRA_WIDGET_TRACKER_ID, trackerId)
                    putExtra(MainActivity.EXTRA_WIDGET_IS_GROUP, isGroup)
                    putExtra(MainActivity.EXTRA_WIDGET_OPEN_GUIDE, openGuide)
                    if (!targetDateIso.isNullOrBlank()) {
                        putExtra(MainActivity.EXTRA_WIDGET_DATE_ISO, targetDateIso)
                    }
                }
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
