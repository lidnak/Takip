package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pure Canvas renderer powering the Okudum 1x4 & 2x4 Home Screen Widgets:
 * 1. Full-card pill/rounded background with green completion shockwave from the left ring.
 * 2. Crimson missed-day card + crimson shockwave radiating from the clock/forward button.
 * 3. Volumetric red-smoke-dissolve-to-green transition when marking a missed day completed.
 * 4. Proportional progress ring (shown on both today AND missed days!), thumbs-up hand,
 *    clock icon, and crisp circular forward-arrow ("→") icon.
 */
object OkudumWidgetRenderer {

    private const val OUTLINE_BLACK = 0xFF141615.toInt()

    const val MISSED_RED_BG = 0xFFD62839.toInt()
    const val MISSED_RED_CREST = 0xFFFF7582.toInt()
    const val MISSED_RED_SMOKE_MID = 0xFFEA4C58.toInt()
    const val MISSED_RED_SMOKE_WISP = 0xFFF28B92.toInt()
    const val MISSED_RED_TEXT = 0xFFFFFFFF.toInt()
    const val MISSED_RED_SUBTEXT = 0xEBFFFFFF.toInt()
    const val MISSED_RED_RING_TRACK = 0x52FFFFFF.toInt()
    const val MISSED_RED_RING_ARC = 0xFF69F0AE.toInt()
    const val MISSED_RED_CHIP_BG = 0x33FFFFFF.toInt()

    private data class SmokePuffSpec(
        val ox: Float,
        val oy: Float,
        val baseRadius: Float,
        val driftX: Float,
        val driftY: Float,
        val delay: Float,
        val span: Float,
        val phase: Float,
        val isWisp: Boolean
    )

    // Deterministic volumetric smoke field (34 overlapping clouds + drifting wisps)
    private val smokePuffs: List<SmokePuffSpec> = buildList {
        val cols = 8
        val rows = 3
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                val seedA = sin(idx * 12.9898f + 1.3f) * 43758.5453f
                val randA = seedA - kotlin.math.floor(seedA)
                val seedB = sin(idx * 78.233f + 4.7f) * 29431.213f
                val randB = seedB - kotlin.math.floor(seedB)

                val ox = ((c + 0.5f) / cols) + (randA - 0.5f) * 0.08f
                val oy = ((r + 0.5f) / rows) + (randB - 0.5f) * 0.16f
                val distFromRing = hypot((ox - 0.12f).toDouble(), ((oy - 0.5f) * 0.65f).toDouble()).toFloat()
                val delay = (distFromRing * 0.42f + randA * 0.10f).coerceIn(0f, 0.44f)
                add(
                    SmokePuffSpec(
                        ox = ox.coerceIn(0.02f, 0.98f),
                        oy = oy.coerceIn(0.06f, 0.94f),
                        baseRadius = 0.46f + randB * 0.24f,
                        driftX = 0.045f + randA * 0.075f,
                        driftY = -(0.22f + randB * 0.28f),
                        delay = delay,
                        span = 0.50f + randA * 0.14f,
                        phase = randB * (2f * PI.toFloat()),
                        isWisp = false
                    )
                )
            }
        }
        for (w in 0 until 10) {
            val frac = (w + 0.5f) / 10f
            val seed = sin(w * 37.13f + 9.2f) * 19453.17f
            val rand = seed - kotlin.math.floor(seed)
            add(
                SmokePuffSpec(
                    ox = (frac + (rand - 0.5f) * 0.06f).coerceIn(0.05f, 0.95f),
                    oy = 0.40f + (rand - 0.5f) * 0.44f,
                    baseRadius = 0.28f + rand * 0.18f,
                    driftX = 0.06f + rand * 0.09f,
                    driftY = -(0.36f + rand * 0.34f),
                    delay = (0.12f + frac * 0.36f).coerceIn(0.10f, 0.54f),
                    span = 0.44f,
                    phase = rand * (2f * PI.toFloat()),
                    isWisp = true
                )
            )
        }
    }

    private fun lerp(start: Float, end: Float, t: Float): Float =
        start + (end - start) * t.coerceIn(0f, 1f)

    private fun easeInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun easeOutCubic(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x * x
    }

    private fun easeOutBack(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val c1 = 1.70158f
        val c3 = c1 + 1f
        return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
    }

    private fun easeOutQuad(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x
    }

    private fun deriveSmokeTints(targetColor: Int): Pair<Int, Int> {
        val isDark = ColorUtils.calculateLuminance(targetColor) < 0.35
        val mid = if (isDark) {
            ColorUtils.blendARGB(targetColor, 0xFF3E4A59.toInt(), 0.24f)
        } else {
            ColorUtils.blendARGB(targetColor, 0xFFFFFFFF.toInt(), 0.22f)
        }
        val wisp = if (isDark) {
            ColorUtils.blendARGB(targetColor, 0xFF7B8BA0.toInt(), 0.34f)
        } else {
            ColorUtils.blendARGB(targetColor, 0xFFFFFFFF.toInt(), 0.44f)
        }
        return mid to wisp
    }

    /**
     * Renders an organic, full-card atmospheric smoke dissolve (`progress` in 0f..1f)
     * where [fromColor] lifts upward and drifts away into 34 overlapping volumetric smoke clouds
     * and wispy curls, smoothly revealing [toColor] underneath — zero directional button ring!
     */
    fun renderSmokeDissolveCardBitmap(
        isLarge: Boolean,
        fromColor: Int,
        toColor: Int,
        progress: Float,
        fromMidOverride: Int? = null,
        fromWispOverride: Int? = null
    ): Bitmap {
        val widthPx = 686
        val heightPx = if (isLarge) 310 else 150
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val wF = widthPx.toFloat()
        val hF = heightPx.toFloat()
        val rect = RectF(0f, 0f, wF, hF)
        val cornerRadius = if (isLarge) 54f else hF / 2f
        val t = progress.coerceIn(0f, 1f)

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Base layer: target surface color revealed as smoke lifts away
        val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = toColor
        }
        canvas.drawRect(rect, targetPaint)

        // Fading source veil
        val baseFromAlpha = ((1f - easeInOut((t / 0.44f).coerceIn(0f, 1f))) * 245f)
            .toInt()
            .coerceIn(0, 245)
        if (baseFromAlpha > 2) {
            val fromVeilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ColorUtils.setAlphaComponent(fromColor, baseFromAlpha)
            }
            canvas.drawRect(rect, fromVeilPaint)
        }

        val (derivedMid, derivedWisp) = deriveSmokeTints(fromColor)
        val smokeMid = fromMidOverride ?: derivedMid
        val smokeWisp = fromWispOverride ?: derivedWisp

        // Volumetric lifting smoke clouds + curling wisps across the entire card
        val puffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (spec in smokePuffs) {
            val localP = ((t - spec.delay) / spec.span).coerceIn(0f, 1f)
            if (localP >= 0.995f) continue
            if (spec.isWisp && t < spec.delay) continue

            val easedP = easeOutCubic(localP)
            val curlX = sin(localP * PI.toFloat() * 2.2f + spec.phase) * hF * 0.11f * localP
            val cx = spec.ox * wF + spec.driftX * wF * easedP + curlX
            val cy = spec.oy * hF + spec.driftY * hF * easedP

            val radiusBase = spec.baseRadius * hF
            val radius = if (spec.isWisp) {
                lerp(radiusBase * 0.72f, radiusBase * 2.15f, easedP)
            } else {
                lerp(radiusBase, radiusBase * 2.25f, easedP)
            }
            if (radius <= 2f) continue

            val alphaFloat = if (spec.isWisp) {
                val fadeIn = (localP / 0.25f).coerceIn(0f, 1f)
                val fadeOut = (1f - localP).pow(1.45f)
                fadeIn * fadeOut * 0.52f
            } else {
                (1f - localP).pow(1.65f) * 0.94f
            }
            val centerAlpha = (alphaFloat * 255f).toInt().coerceIn(0, 255)
            if (centerAlpha <= 3) continue

            val smokeCoreColor = when {
                spec.isWisp -> ColorUtils.blendARGB(smokeMid, smokeWisp, localP)
                localP < 0.45f -> ColorUtils.blendARGB(fromColor, smokeMid, localP / 0.45f)
                else -> ColorUtils.blendARGB(smokeMid, smokeWisp, (localP - 0.45f) / 0.55f)
            }

            puffPaint.shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    ColorUtils.setAlphaComponent(smokeCoreColor, centerAlpha),
                    ColorUtils.setAlphaComponent(smokeCoreColor, (centerAlpha * 0.56f).toInt()),
                    ColorUtils.setAlphaComponent(smokeCoreColor, (centerAlpha * 0.14f).toInt()),
                    ColorUtils.setAlphaComponent(smokeCoreColor, 0)
                ),
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, puffPaint)
        }

        canvas.restore()

        val activeSurfaceColor = if (t > 0.55f) toColor else fromColor
        val isLightCard = ColorUtils.calculateLuminance(activeSurfaceColor) > 0.45
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = if (isLightCard) 0x12000000 else 0x24FFFFFF
        }
        canvas.drawRoundRect(
            RectF(0.9f, 0.9f, wF - 0.9f, hF - 0.9f),
            cornerRadius,
            cornerRadius,
            borderPaint
        )

        return bitmap
    }

    fun renderCardBackgroundBitmap(
        isLarge: Boolean,
        palette: WidgetPalette,
        isCompletedSteady: Boolean,
        shockwaveProgress: Float = -1f
    ): Bitmap {
        if (shockwaveProgress >= 0f) {
            return renderSmokeDissolveCardBitmap(
                isLarge = isLarge,
                fromColor = palette.cardUnreadBg,
                toColor = palette.cardCompletedBg,
                progress = shockwaveProgress
            )
        }

        val widthPx = 686
        val heightPx = if (isLarge) 310 else 150
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val wF = widthPx.toFloat()
        val hF = heightPx.toFloat()
        val rect = RectF(0f, 0f, wF, hF)
        val cornerRadius = if (isLarge) 54f else hF / 2f

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val activeSurfaceColor = if (isCompletedSteady) palette.cardCompletedBg else palette.cardUnreadBg
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = activeSurfaceColor
        }
        canvas.drawRect(rect, bgPaint)

        val isLightCard = ColorUtils.calculateLuminance(activeSurfaceColor) > 0.45
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = if (isLightCard) 0x12000000 else 0x20FFFFFF
        }
        canvas.restore()
        canvas.drawRoundRect(
            RectF(0.9f, 0.9f, wF - 0.9f, hF - 0.9f),
            cornerRadius,
            cornerRadius,
            borderPaint
        )

        return bitmap
    }

    /**
     * Renders the ambient full-card rising smoke dissolve into crimson missed-day mode.
     */
    fun renderRedSmokeCardBitmap(
        isLarge: Boolean,
        palette: WidgetPalette,
        fromCompleted: Boolean,
        smokeProgress: Float
    ): Bitmap {
        return renderSmokeDissolveCardBitmap(
            isLarge = isLarge,
            fromColor = if (fromCompleted) palette.cardCompletedBg else palette.cardUnreadBg,
            toColor = MISSED_RED_BG,
            progress = smokeProgress
        )
    }

    fun renderMissedRedCardBackgroundBitmap(isLarge: Boolean): Bitmap {
        val widthPx = 686
        val heightPx = if (isLarge) 310 else 150
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val wF = widthPx.toFloat()
        val hF = heightPx.toFloat()
        val rect = RectF(0f, 0f, wF, hF)
        val cornerRadius = if (isLarge) 54f else hF / 2f

        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = MISSED_RED_BG
        }
        canvas.drawRect(rect, bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                wF * 0.14f,
                hF * 0.20f,
                wF * 0.46f,
                intArrayOf(0x28FF8A80, 0x00FF8A80),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, glowPaint)

        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = 0x28FFFFFF
        }
        canvas.drawRoundRect(
            RectF(0.9f, 0.9f, wF - 0.9f, hF - 0.9f),
            cornerRadius,
            cornerRadius,
            borderPaint
        )
        return bitmap
    }

    /**
     * Volumetric red-to-green smoke dissolve transition (`progress` in 0f..1f).
     */
    fun renderSmokeDissolveCardBitmap(
        isLarge: Boolean,
        palette: WidgetPalette,
        progress: Float
    ): Bitmap = renderSmokeDissolveCardBitmap(
        isLarge = isLarge,
        fromColor = MISSED_RED_BG,
        toColor = palette.cardCompletedBg,
        progress = progress,
        fromMidOverride = MISSED_RED_SMOKE_MID,
        fromWispOverride = MISSED_RED_SMOKE_WISP
    )

    /**
     * Renders the circular clock icon shown when missed past readings exist.
     */
    fun renderClockIconBitmap(
        tintColor: Int,
        activeHighlight: Boolean = false
    ): Bitmap {
        val sizePx = 112
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx / 2f

        if (activeHighlight) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ColorUtils.setAlphaComponent(tintColor, 44)
            }
            canvas.drawCircle(cx, cy, sizePx * 0.46f, haloPaint)
        }

        val scale = sizePx / 24f
        canvas.save()
        canvas.scale(scale, scale)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = ColorUtils.setAlphaComponent(tintColor, 238)
            strokeWidth = 2.05f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawCircle(12f, 12f, 8.2f, strokePaint)

        val handPath = Path().apply {
            moveTo(12f, 7.6f)
            lineTo(12f, 12.2f)
            lineTo(15.3f, 14.1f)
        }
        canvas.drawPath(handPath, strokePaint)

        if (!activeHighlight) {
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = MISSED_RED_BG
            }
            canvas.drawCircle(18.6f, 5.4f, 2.75f, badgeBg)
        }

        canvas.restore()
        return bitmap
    }

    /**
     * Renders the crisp circular Forward Arrow ("→") button that replaces the clock icon
     * after liking a missed day, allowing the user to advance to the next missed day (or today).
     */
    fun renderForwardArrowIconBitmap(tintColor: Int): Bitmap {
        val sizePx = 112
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx / 2f

        val circleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ColorUtils.setAlphaComponent(tintColor, 38)
        }
        canvas.drawCircle(cx, cy, sizePx * 0.45f, circleFill)

        val circleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            color = ColorUtils.setAlphaComponent(tintColor, 95)
        }
        canvas.drawCircle(cx, cy, sizePx * 0.435f, circleStroke)

        val scale = sizePx / 24f
        canvas.save()
        canvas.scale(scale, scale)

        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = ColorUtils.setAlphaComponent(tintColor, 245)
            strokeWidth = 2.25f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val arrowPath = Path().apply {
            moveTo(7.4f, 12f)
            lineTo(16.6f, 12f)
            moveTo(12.6f, 7.8f)
            lineTo(16.8f, 12f)
            lineTo(12.6f, 16.2f)
        }
        canvas.drawPath(arrowPath, arrowPaint)

        canvas.restore()
        return bitmap
    }

    fun renderOpenBookBitmap(
        palette: WidgetPalette,
        isCompleted: Boolean
    ): Bitmap {
        val baseInk = if (isCompleted) palette.completedText else palette.primaryText
        return renderOpenBookBitmap(baseInk)
    }

    fun renderOpenBookBitmap(tintColor: Int): Bitmap {
        val sizePx = 112
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val coverColor = ColorUtils.setAlphaComponent(tintColor, 108)
        val pageColor = ColorUtils.setAlphaComponent(tintColor, 245)
        val ribbonColor = ColorUtils.setAlphaComponent(tintColor, 178)

        val scale = sizePx / 24f
        canvas.save()
        canvas.scale(scale, scale)

        val coverPath = Path().apply {
            moveTo(2.8f, 5.3f)
            lineTo(3.9f, 5.3f)
            lineTo(3.9f, 15.5f)
            cubicTo(3.9f, 16.5f, 4.5f, 17.0f, 5.5f, 17.0f)
            cubicTo(7.9f, 17.0f, 10.4f, 17.1f, 12.0f, 18.4f)
            cubicTo(13.6f, 17.1f, 16.1f, 17.0f, 18.5f, 17.0f)
            cubicTo(19.5f, 17.0f, 20.1f, 16.5f, 20.1f, 15.5f)
            lineTo(20.1f, 5.3f)
            lineTo(21.2f, 5.3f)
            cubicTo(21.8f, 5.3f, 22.2f, 5.7f, 22.2f, 6.3f)
            lineTo(22.2f, 17.4f)
            cubicTo(22.2f, 18.0f, 21.8f, 18.5f, 21.1f, 18.5f)
            lineTo(14.8f, 18.5f)
            cubicTo(13.8f, 19.9f, 10.2f, 19.9f, 9.2f, 18.5f)
            lineTo(2.9f, 18.5f)
            cubicTo(2.2f, 18.5f, 1.8f, 18.0f, 1.8f, 17.4f)
            lineTo(1.8f, 6.3f)
            cubicTo(1.8f, 5.7f, 2.2f, 5.3f, 2.8f, 5.3f)
            close()
        }

        val leftPagePath = Path().apply {
            moveTo(5.9f, 3.2f)
            cubicTo(8.7f, 3.3f, 11.45f, 4.7f, 11.45f, 7.1f)
            lineTo(11.45f, 16.9f)
            cubicTo(10.1f, 15.8f, 7.8f, 15.6f, 5.9f, 15.6f)
            cubicTo(5.2f, 15.6f, 4.9f, 15.2f, 4.9f, 14.5f)
            lineTo(4.9f, 4.2f)
            cubicTo(4.9f, 3.5f, 5.3f, 3.2f, 5.9f, 3.2f)
            close()
        }

        val rightPagePath = Path().apply {
            moveTo(18.1f, 3.2f)
            cubicTo(15.3f, 3.3f, 12.55f, 4.7f, 12.55f, 7.1f)
            lineTo(12.55f, 16.9f)
            cubicTo(13.9f, 15.8f, 16.2f, 15.6f, 18.1f, 15.6f)
            cubicTo(18.8f, 15.6f, 19.1f, 15.2f, 19.1f, 14.5f)
            lineTo(19.1f, 4.2f)
            cubicTo(19.1f, 3.5f, 18.7f, 3.2f, 18.1f, 3.2f)
            close()
        }

        val ribbonPath = Path().apply {
            moveTo(14.7f, 15.8f)
            lineTo(16.1f, 15.8f)
            lineTo(16.1f, 22.2f)
            lineTo(15.4f, 21.45f)
            lineTo(14.7f, 22.2f)
            close()
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        paint.color = coverColor
        canvas.drawPath(coverPath, paint)

        paint.color = pageColor
        canvas.drawPath(leftPagePath, paint)
        canvas.drawPath(rightPagePath, paint)

        paint.color = ribbonColor
        canvas.drawPath(ribbonPath, paint)

        canvas.restore()
        return bitmap
    }

    fun renderCtaPillBitmap(
        palette: WidgetPalette,
        isCompleted: Boolean
    ): Bitmap {
        return renderCtaPillBitmap(if (isCompleted) palette.chipBgCompleted else palette.chipBgUnread)
    }

    fun renderCtaPillBitmap(fillColor: Int): Bitmap {
        val widthPx = 340
        val heightPx = 52
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = heightPx / 2f
        val rect = RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        return bitmap
    }

    /**
     * Renders the circular progress ring + thumbs-up hand (when unread or in missed-day mode)
     * or count/check (when completed), ALWAYS displaying the proportional group progress arc
     * including on unread missed days!
     */
    fun renderRingBitmap(
        palette: WidgetPalette,
        prevFraction: Float,
        newFraction: Float,
        completedCount: Int,
        totalSlots: Int,
        isGroup: Boolean,
        isCompletedSteady: Boolean,
        animProgress: Float = -1f,
        isMissedRedMode: Boolean = false
    ): Bitmap {
        val sizePx = 192
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val stroke = sizePx * 0.118f
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val ringRadius = (sizePx - stroke * 1.24f) / 2f
        val arcRect = RectF(
            cx - ringRadius,
            cy - ringRadius,
            cx + ringRadius,
            cy + ringRadius
        )

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }

        val startTrackColor = when {
            isMissedRedMode -> MISSED_RED_RING_TRACK
            isCompletedSteady -> palette.ringTrackCompleted
            else -> palette.ringTrackUnread
        }
        val unreadArcColor = if (isMissedRedMode) MISSED_RED_RING_ARC else palette.ringUnreadFilled

        if (animProgress < 0f) {
            trackPaint.color = startTrackColor
            canvas.drawCircle(cx, cy, ringRadius, trackPaint)

            // Always show proportional group reading progress on the ring (even on crimson missed days!)
            val steadyFrac = newFraction.coerceIn(0f, 1f)
            if (steadyFrac > 0.005f) {
                arcPaint.color = if (isCompletedSteady && !isMissedRedMode) {
                    palette.ringCompletedFilled
                } else {
                    unreadArcColor
                }
                canvas.drawArc(arcRect, -90f, 360f * steadyFrac, false, arcPaint)
            }

            if (!isCompletedSteady || isMissedRedMode) {
                drawThumbsUpHand(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    handSize = sizePx * 0.50f,
                    fillColor = palette.cardCompletedBg,
                    strokeColor = OUTLINE_BLACK,
                    strokeAlpha = 255
                )
            } else {
                drawCompletedCenterLabel(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    sizePx = sizePx,
                    completedCount = completedCount,
                    totalSlots = totalSlots,
                    isGroup = isGroup,
                    color = palette.completedText,
                    alpha = 255
                )
            }
            return bitmap
        }

        // ================= 4-PHASE ANIMATED STATE (t = 0..1) =================
        val t = animProgress.coerceIn(0f, 1f)
        val colorFlipT = ((t - 0.32f) / 0.20f).coerceIn(0f, 1f)

        trackPaint.color = ColorUtils.blendARGB(
            if (isMissedRedMode) MISSED_RED_RING_TRACK else palette.ringTrackUnread,
            palette.ringTrackCompleted,
            colorFlipT
        )
        canvas.drawCircle(cx, cy, ringRadius, trackPaint)

        val existingArcColor = ColorUtils.blendARGB(
            unreadArcColor,
            palette.ringCompletedFilled,
            colorFlipT
        )
        val safePrev = prevFraction.coerceIn(0f, 1f)
        val safeNew = newFraction.coerceIn(safePrev, 1f)

        if (safePrev > 0.005f) {
            arcPaint.color = existingArcColor
            canvas.drawArc(arcRect, -90f, 360f * safePrev, false, arcPaint)
        }

        val baseHandSize = sizePx * 0.50f

        when {
            t < 0.16f -> {
                val p = easeInOut(t / 0.16f)
                val scale = lerp(1.0f, 0.66f, p)
                drawThumbsUpHand(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    handSize = baseHandSize * scale,
                    fillColor = palette.cardCompletedBg,
                    strokeColor = OUTLINE_BLACK,
                    strokeAlpha = 255
                )
            }

            t < 0.40f -> {
                val p = (t - 0.16f) / 0.24f
                val scale = lerp(0.66f, 1.30f, easeOutBack(p))
                drawThumbsUpHand(
                    canvas = canvas,
                    cx = cx,
                    cy = cy,
                    handSize = baseHandSize * scale,
                    fillColor = palette.cardCompletedBg,
                    strokeColor = OUTLINE_BLACK,
                    strokeAlpha = 255
                )
            }

            t < 0.64f -> {
                val p = easeInOut((t - 0.40f) / 0.24f)
                val handFill = ColorUtils.blendARGB(
                    palette.cardCompletedBg,
                    palette.ringCompletedFilled,
                    p
                )
                val outlineAlpha = ((1f - p) * 255f).toInt().coerceIn(0, 255)
                val handScale = lerp(1.30f, 0.24f, p)

                if (p < 0.85f) {
                    drawThumbsUpHand(
                        canvas = canvas,
                        cx = cx,
                        cy = cy,
                        handSize = baseHandSize * handScale,
                        fillColor = handFill,
                        strokeColor = OUTLINE_BLACK,
                        strokeAlpha = outlineAlpha
                    )
                }

                if (p > 0.45f) {
                    val beadT = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    val beadRadius = lerp(stroke * 1.15f, stroke * 0.72f, beadT)
                    val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = ColorUtils.setAlphaComponent(
                            palette.ringCompletedFilled,
                            (beadT * 255f).toInt().coerceIn(0, 255)
                        )
                    }
                    canvas.drawCircle(cx, cy, beadRadius, beadPaint)
                }
            }

            else -> {
                val p = ((t - 0.64f) / 0.36f).coerceIn(0f, 1f)
                val sliceStartDeg = -90f + 360f * safePrev
                val sliceSweepDeg = (360f * (safeNew - safePrev)).coerceAtLeast(12f)
                val sliceMidDeg = sliceStartDeg + sliceSweepDeg * 0.5f
                val midRad = Math.toRadians(sliceMidDeg.toDouble())
                val targetX = cx + ringRadius * cos(midRad).toFloat()
                val targetY = cy + ringRadius * sin(midRad).toFloat()

                val flyT = easeInOut((p / 0.48f).coerceIn(0f, 1f))
                if (p < 0.54f) {
                    val curX = lerp(cx, targetX, flyT)
                    val curY = lerp(cy, targetY, flyT)
                    val beadRadius = lerp(stroke * 0.72f, stroke * 0.52f, flyT)
                    val beadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = palette.ringCompletedFilled
                    }
                    canvas.drawCircle(curX, curY, beadRadius, beadPaint)
                }

                if (p > 0.40f) {
                    val expandT = easeOutCubic(((p - 0.40f) / 0.60f).coerceIn(0f, 1f))
                    val activeSweep = sliceSweepDeg * expandT
                    val activeStart = sliceMidDeg - activeSweep * 0.5f
                    arcPaint.color = palette.ringCompletedFilled
                    canvas.drawArc(arcRect, activeStart, activeSweep, false, arcPaint)

                    val labelAlpha = (expandT * 255f).toInt().coerceIn(0, 255)
                    drawCompletedCenterLabel(
                        canvas = canvas,
                        cx = cx,
                        cy = cy,
                        sizePx = sizePx,
                        completedCount = completedCount,
                        totalSlots = totalSlots,
                        isGroup = isGroup,
                        color = palette.completedText,
                        alpha = labelAlpha
                    )
                }
            }
        }

        return bitmap
    }

    private fun drawThumbsUpHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        handSize: Float,
        fillColor: Int,
        strokeColor: Int,
        strokeAlpha: Int
    ) {
        if (handSize <= 1f) return
        val scale = handSize / 24f
        val left = cx - handSize / 2f
        val top = cy - handSize / 2f

        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)

        val cuffRect = RectF(2.2f, 9.6f, 7.6f, 21.2f)
        val cuffPath = Path().apply {
            addRoundRect(cuffRect, 1.9f, 1.9f, Path.Direction.CW)
        }

        val handPath = Path().apply {
            moveTo(7.6f, 10.7f)
            cubicTo(10.0f, 9.3f, 11.7f, 6.7f, 12.6f, 3.6f)
            cubicTo(13.0f, 2.2f, 14.9f, 2.0f, 15.8f, 3.1f)
            cubicTo(16.5f, 4.0f, 16.2f, 5.7f, 15.4f, 8.2f)
            cubicTo(15.1f, 9.0f, 15.3f, 9.6f, 16.3f, 9.6f)
            lineTo(19.4f, 9.6f)
            cubicTo(21.4f, 9.6f, 22.1f, 11.7f, 20.6f, 12.7f)
            cubicTo(22.0f, 13.4f, 21.8f, 15.4f, 20.1f, 15.9f)
            cubicTo(21.2f, 16.7f, 20.7f, 18.5f, 19.1f, 18.7f)
            cubicTo(19.9f, 19.8f, 19.0f, 21.2f, 17.2f, 21.2f)
            lineTo(10.6f, 21.2f)
            cubicTo(9.1f, 21.2f, 8.2f, 20.6f, 7.6f, 19.8f)
            close()
        }

        if (strokeAlpha > 4) {
            val shadowAlpha = (strokeAlpha * 0.14f).toInt().coerceIn(0, 255)
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ColorUtils.setAlphaComponent(strokeColor, shadowAlpha)
            }
            canvas.save()
            canvas.translate(0f, 0.42f)
            canvas.drawPath(handPath, shadowPaint)
            canvas.drawPath(cuffPath, shadowPaint)
            canvas.restore()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        canvas.drawPath(handPath, fillPaint)
        canvas.drawPath(cuffPath, fillPaint)

        if (strokeAlpha > 4) {
            val hairlineAlpha = (strokeAlpha * 0.28f).toInt().coerceIn(0, 255)
            val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.52f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = ColorUtils.setAlphaComponent(strokeColor, hairlineAlpha)
            }
            canvas.drawPath(handPath, outlinePaint)
            canvas.drawPath(cuffPath, outlinePaint)
        }

        canvas.restore()
    }

    private fun drawCompletedCenterLabel(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        sizePx: Int,
        completedCount: Int,
        totalSlots: Int,
        isGroup: Boolean,
        color: Int,
        alpha: Int
    ) {
        if (alpha <= 4) return
        val effectiveColor = ColorUtils.setAlphaComponent(color, alpha)
        if (isGroup) {
            val label = "$completedCount/$totalSlots"
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = effectiveColor
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = if (label.length >= 5) sizePx * 0.205f else sizePx * 0.24f
            }
            val fm = textPaint.fontMetrics
            val baselineY = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(label, cx, baselineY, textPaint)
        } else {
            val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.color = effectiveColor
                strokeWidth = sizePx * 0.085f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path().apply {
                moveTo(cx - sizePx * 0.16f, cy + sizePx * 0.01f)
                lineTo(cx - sizePx * 0.04f, cy + sizePx * 0.13f)
                lineTo(cx + sizePx * 0.18f, cy - sizePx * 0.12f)
            }
            canvas.drawPath(path, checkPaint)
        }
    }
}
