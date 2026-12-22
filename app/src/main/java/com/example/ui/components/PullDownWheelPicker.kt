package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.RollerTrackerItem
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Minimalist top-center header paired with a classic iPhone-style 3D cylindrical drum roller.
 *
 * Item ordering in the roller:
 * - Index 0 (TOP): Semi-transparent circular '+' button (black in light mode, white in dark mode).
 *   Scales up with spring physics and emits a distinct stronger haptic pulse when focused.
 * - Indices 1..(N-1): Other saved trackers.
 * - Index N (BOTTOM): Currently active tracker, so pulling downward from the top header naturally
 *   rolls upward through saved trackers and finally onto '+' at the very top.
 */
@Composable
fun PullDownRollerHeader(
    items: List<RollerTrackerItem>,
    activeItemId: String?,
    emptyHeaderLabel: String,
    isRollerOpen: Boolean,
    onRollerOpenChanged: (Boolean) -> Unit,
    onSelectItem: (String) -> Unit,
    onAddNew: () -> Unit,
    onToggleEnabled: (String) -> Unit,
    onEditItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val duplicateNames = remember(items) {
        items.groupingBy { it.itemName.trim().lowercase() }.eachCount()
    }
    val displayLabel: (RollerTrackerItem) -> String = remember(duplicateNames) {
        { item ->
            val count = duplicateNames[item.itemName.trim().lowercase()] ?: 1
            if (count > 1) item.disambiguatedLabel else item.itemName
        }
    }

    // Active tracker placed at the BOTTOM of the roller (highest index); '+' sits at index 0 (TOP).
    val orderedTrackers = remember(items, activeItemId) {
        val active = items.firstOrNull { it.id == activeItemId } ?: items.firstOrNull()
        if (active == null) {
            emptyList()
        } else {
            items.filter { it.id != active.id } + active
        }
    }
    val activeTracker = orderedTrackers.lastOrNull()
    val totalSlots = orderedTrackers.size + 1 // slot 0 = '+', slots 1..N = trackers
    val lastSlotIndex = (totalSlots - 1).coerceAtLeast(0)

    // Continuous scroll position in [0f, lastSlotIndex.toFloat()]
    val scrollIndex = remember { Animatable(lastSlotIndex.toFloat()) }
    var lastHapticIndex by remember { mutableIntStateOf(lastSlotIndex) }

    LaunchedEffect(isRollerOpen, lastSlotIndex) {
        if (!isRollerOpen) {
            scrollIndex.snapTo(lastSlotIndex.toFloat())
            lastHapticIndex = lastSlotIndex
        } else {
            val clamped = scrollIndex.value.coerceIn(0f, lastSlotIndex.toFloat())
            scrollIndex.snapTo(clamped)
            lastHapticIndex = clamped.roundToInt()
        }
    }

    val latestIsOpen by rememberUpdatedState(isRollerOpen)
    val latestLastSlot by rememberUpdatedState(lastSlotIndex)
    val latestOrdered by rememberUpdatedState(orderedTrackers)
    val latestOnOpenChanged by rememberUpdatedState(onRollerOpenChanged)
    val latestOnSelect by rememberUpdatedState(onSelectItem)
    val latestOnAddNew by rememberUpdatedState(onAddNew)

    val pixelsPerSlot = with(density) { 64.dp.toPx() }

    fun handleIndexFeedback(currentFloat: Float) {
        val nearest = currentFloat.roundToInt().coerceIn(0, latestLastSlot)
        if (nearest != lastHapticIndex) {
            lastHapticIndex = nearest
            if (nearest == 0) {
                OkudumHaptics.plusSlotPulse(view)
            } else {
                OkudumHaptics.wheelTick(view)
            }
        }
    }

    fun commitSlotSelection(slot: Int) {
        latestOnOpenChanged(false)
        if (slot == 0) {
            OkudumHaptics.plusSlotPulse(view)
            latestOnAddNew()
        } else {
            val picked = latestOrdered.getOrNull(slot - 1)
            if (picked != null && picked.id != activeTracker?.id) {
                OkudumHaptics.wheelTick(view)
                latestOnSelect(picked.id)
            }
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isRollerOpen) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "roller_chevron_rotation"
    )
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isRollerOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "roller_backdrop_alpha"
    )

    if (isRollerOpen) {
        BackHandler {
            onRollerOpenChanged(false)
        }
    }

    val headerDescription = stringResource(R.string.cd_pull_tracker_selector)
    val headerTitle = activeTracker?.let(displayLabel) ?: emptyHeaderLabel

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Dimmed backdrop when 3D roller is open
        if (backdropAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        extendedColors.switcherBackdrop.copy(
                            alpha = extendedColors.switcherBackdrop.alpha * backdropAlpha
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onRollerOpenChanged(false)
                    }
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist top-center pull-down handle (supports single continuous pull-and-roll OR tap)
            Box(
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 280.dp)
                    .height(68.dp)
                    .semantics { contentDescription = headerDescription }
                    .pointerInput(pixelsPerSlot) {
                        var dragStartedOpen = false
                        var dragAccumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragStartedOpen = latestIsOpen
                                dragAccumulated = 0f
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragAccumulated += dragAmount
                                if (!latestIsOpen) {
                                    if (dragAccumulated > 22f) {
                                        OkudumHaptics.wheelTick(view)
                                        latestOnOpenChanged(true)
                                        scope.launch {
                                            scrollIndex.snapTo(latestLastSlot.toFloat())
                                            lastHapticIndex = latestLastSlot
                                        }
                                    }
                                } else {
                                    // Pulling DOWN (dragAmount > 0) rolls from bottom active item UP toward '+' (index 0)
                                    val next = (scrollIndex.value - dragAmount / pixelsPerSlot)
                                        .coerceIn(-0.22f, latestLastSlot.toFloat() + 0.22f)
                                    scope.launch {
                                        scrollIndex.snapTo(next)
                                    }
                                    handleIndexFeedback(next)
                                }
                            },
                            onDragEnd = {
                                if (latestIsOpen) {
                                    val snapped = scrollIndex.value.roundToInt().coerceIn(0, latestLastSlot)
                                    scope.launch {
                                        scrollIndex.animateTo(
                                            targetValue = snapped.toFloat(),
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                        if (!dragStartedOpen) {
                                            // Single continuous pull-and-release gesture commits immediately!
                                            commitSlotSelection(snapped)
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                if (latestIsOpen) {
                                    val snapped = scrollIndex.value.roundToInt().coerceIn(0, latestLastSlot)
                                    scope.launch {
                                        scrollIndex.animateTo(snapped.toFloat())
                                    }
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) {
                        OkudumHaptics.softTap(view)
                        onRollerOpenChanged(!isRollerOpen)
                    }
                    .testTag("tracker_header_selector"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.4.sp
                            ),
                            color = extendedColors.primaryText.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = extendedColors.primaryText.copy(alpha = 0.45f),
                            modifier = Modifier
                                .size(17.dp)
                                .graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(extendedColors.primaryText.copy(alpha = 0.18f))
                    )
                }
            }

            // Classic iPhone-style 3D Drum Wheel Roller Panel + Minimal Management Bar
            AnimatedVisibility(
                visible = isRollerOpen,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140))
            ) {
                val focusedSlot = scrollIndex.value.roundToInt().coerceIn(0, lastSlotIndex)
                val focusedTracker = if (focusedSlot > 0) orderedTrackers.getOrNull(focusedSlot - 1) else null

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                ) {
                    ThreeDDrumWheel(
                        orderedTrackers = orderedTrackers,
                        displayLabel = displayLabel,
                        scrollIndex = scrollIndex.value,
                        lastSlotIndex = lastSlotIndex,
                        pixelsPerSlot = pixelsPerSlot,
                        onDragDelta = { dragAmount ->
                            val next = (scrollIndex.value - dragAmount / pixelsPerSlot)
                                .coerceIn(-0.22f, lastSlotIndex.toFloat() + 0.22f)
                            scope.launch { scrollIndex.snapTo(next) }
                            handleIndexFeedback(next)
                        },
                        onDragSettled = {
                            val snapped = scrollIndex.value.roundToInt().coerceIn(0, lastSlotIndex)
                            scope.launch {
                                scrollIndex.animateTo(
                                    targetValue = snapped.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        },
                        onSlotTapped = { tappedSlot ->
                            scope.launch {
                                scrollIndex.animateTo(
                                    targetValue = tappedSlot.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                                commitSlotSelection(tappedSlot)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tracker_roller_wheel")
                    )

                    // Minimal management strip directly beneath the roller for the focused saved tracker
                    AnimatedVisibility(
                        visible = focusedTracker != null,
                        enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.94f, animationSpec = tween(160)),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.94f, animationSpec = tween(120))
                    ) {
                        val tracker = focusedTracker ?: return@AnimatedVisibility
                        Row(
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(extendedColors.switcherSurface)
                                .border(
                                    width = 1.dp,
                                    color = extendedColors.switcherDivider,
                                    shape = RoundedCornerShape(percent = 50)
                                )
                                .padding(horizontal = 6.dp)
                                .testTag("roller_tracker_actions_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    OkudumHaptics.wheelTick(view)
                                    onToggleEnabled(tracker.id)
                                },
                                modifier = Modifier.testTag("roller_toggle_enabled_button")
                            ) {
                                Icon(
                                    imageVector = if (tracker.enabled) {
                                        Icons.Rounded.PauseCircleOutline
                                    } else {
                                        Icons.Rounded.PlayCircleOutline
                                    },
                                    contentDescription = stringResource(
                                        if (tracker.enabled) R.string.cd_deactivate_tracker
                                        else R.string.cd_activate_tracker
                                    ),
                                    tint = if (tracker.enabled) {
                                        extendedColors.primaryText.copy(alpha = 0.82f)
                                    } else {
                                        extendedColors.primaryText.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            if (tracker.canEdit) {
                                IconButton(
                                    onClick = {
                                        OkudumHaptics.softTap(view)
                                        onRollerOpenChanged(false)
                                        onEditItem(tracker.id)
                                    },
                                    modifier = Modifier.testTag("roller_edit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_tracker),
                                        tint = extendedColors.primaryText.copy(alpha = 0.78f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    OkudumHaptics.softTap(view)
                                    onDeleteItem(tracker.id)
                                },
                                modifier = Modifier.testTag("roller_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_tracker),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreeDDrumWheel(
    orderedTrackers: List<RollerTrackerItem>,
    displayLabel: (RollerTrackerItem) -> String,
    scrollIndex: Float,
    lastSlotIndex: Int,
    pixelsPerSlot: Float,
    onDragDelta: (Float) -> Unit,
    onDragSettled: () -> Unit,
    onSlotTapped: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val density = LocalDensity.current
    val focusedSlot = scrollIndex.roundToInt().coerceIn(0, lastSlotIndex)
    val wheelHeight = 256.dp
    val cylinderRadiusPx = with(density) { 104.dp.toPx() }
    val stepAngleRad = (28.0 * PI / 180.0).toFloat()

    val surfaceColor = extendedColors.switcherSurface
    val borderColor = extendedColors.switcherDivider
    val focusBandColor = extendedColors.primaryText.copy(alpha = if (extendedColors.isDark) 0.08f else 0.055f)

    Box(
        modifier = modifier
            .height(wheelHeight)
            .clip(RoundedCornerShape(28.dp))
            .background(surfaceColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(28.dp)
            )
            .pointerInput(pixelsPerSlot) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount)
                    },
                    onDragEnd = { onDragSettled() },
                    onDragCancel = { onDragSettled() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Subtle iPhone-style centered selection highlight band
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(focusBandColor)
        )

        // Render cylindrical 3D drum slots
        val totalSlots = orderedTrackers.size + 1
        for (slot in 0 until totalSlots) {
            val distance = slot - scrollIndex
            if (abs(distance) > 2.65f) continue

            val angleRad = (distance * stepAngleRad).coerceIn(-1.42f, 1.42f)
            val translateY = sin(angleRad) * cylinderRadiusPx
            val rotateXDeg = -(angleRad * 180f / PI.toFloat())
            val depthScale = (0.76f + 0.24f * cos(angleRad)).coerceIn(0.68f, 1f)
            val depthAlpha = (cos(angleRad * 0.85f)).coerceIn(0f, 1f)
            val isCentered = slot == focusedSlot

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .graphicsLayer {
                        translationY = translateY
                        rotationX = rotateXDeg
                        scaleX = depthScale
                        scaleY = depthScale
                        alpha = depthAlpha
                        cameraDistance = 14f * density.density
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button
                    ) {
                        onSlotTapped(slot)
                    }
                    .testTag(if (slot == 0) "roller_add_slot" else "roller_item_${orderedTrackers[slot - 1].id}"),
                contentAlignment = Alignment.Center
            ) {
                if (slot == 0) {
                    // TOP SLOT: Circular semi-transparent black/white '+' button that springs larger on focus
                    val plusScale by animateFloatAsState(
                        targetValue = if (isCentered) 1.28f else 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = 380f
                        ),
                        label = "roller_plus_scale"
                    )
                    val circleBg = if (extendedColors.isDark) {
                        Color.White.copy(alpha = if (isCentered) 0.90f else 0.56f)
                    } else {
                        Color.Black.copy(alpha = if (isCentered) 0.84f else 0.48f)
                    }
                    val iconTint = if (extendedColors.isDark) Color.Black else Color.White
                    val addCd = stringResource(R.string.cd_add_new_tracker)

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .graphicsLayer {
                                scaleX = plusScale
                                scaleY = plusScale
                            }
                            .semantics { contentDescription = addCd },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(circleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else {
                    val tracker = orderedTrackers[slot - 1]
                    val enabledAlpha = if (tracker.enabled) 1f else 0.44f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayLabel(tracker),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = if (isCentered) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = if (isCentered) 18.sp else 16.sp,
                                letterSpacing = 0.1.sp
                            ),
                            color = (if (isCentered) {
                                extendedColors.switcherActiveText
                            } else {
                                extendedColors.primaryText.copy(alpha = 0.55f)
                            }).copy(alpha = (if (isCentered) 1f else 0.55f) * enabledAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (tracker.enabled) {
                                tracker.targetBadge
                            } else {
                                stringResource(R.string.tracker_status_passive)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = if (tracker.enabled) OutfitFontFamily else PlusJakartaFontFamily,
                                fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (tracker.enabled) 14.sp else 11.sp
                            ),
                            color = if (isCentered) {
                                extendedColors.switcherActiveText.copy(alpha = 0.78f * enabledAlpha)
                            } else {
                                extendedColors.primaryText.copy(alpha = 0.36f * enabledAlpha)
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Top & bottom cylindrical fade masks for realistic iPhone drum curvature
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(surfaceColor, surfaceColor.copy(alpha = 0f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(surfaceColor.copy(alpha = 0f), surfaceColor)
                    )
                )
        )
    }
}
