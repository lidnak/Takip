package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GroupRangeCalculator
import com.example.data.GroupReadingPreset
import com.example.data.GroupTracker
import com.example.data.PersonalReadingPreset
import com.example.data.PersonalTracker
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

/**
 * In-place animated inline setup for legacy Personal Trackers.
 */
@Composable
fun PersonalInlineSetup(
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (targetAmount: Int, itemName: String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    editingTracker: PersonalTracker? = null,
    initialPreset: PersonalReadingPreset? = null
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    BackHandler { onCancel() }

    var amountText by remember(editingTracker?.id, initialPreset?.id) {
        mutableStateOf(
            editingTracker?.targetAmount?.toString()
                ?: initialPreset?.defaultAmount?.toString()
                ?: ""
        )
    }
    var itemText by remember(editingTracker?.id, initialPreset?.id) {
        mutableStateOf(
            editingTracker?.itemName
                ?: initialPreset?.itemName
                ?: ""
        )
    }

    val numberFocus = remember { FocusRequester() }
    val itemFocus = remember { FocusRequester() }

    val parsedAmount = amountText.toIntOrNull()
    val canSave = !isSaving && parsedAmount != null && parsedAmount in 1..100_000 && itemText.trim().isNotEmpty()

    LaunchedEffect(Unit) {
        if (initialPreset == null) {
            numberFocus.requestFocus()
        }
    }

    fun submit() {
        val amount = amountText.toIntOrNull() ?: return
        val name = itemText.trim()
        if (amount in 1..100_000 && name.isNotEmpty() && !isSaving) {
            OkudumHaptics.calendarArrivalLock(view)
            onSave(amount, name)
        }
    }

    val isDark = extendedColors.isDark
    val mutedColor = extendedColors.mutedText

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("personal_inline_setup"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(
                if (editingTracker != null) R.string.edit_personal_header else R.string.setup_header
            ),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = mutedColor,
            letterSpacing = 1.4.sp
        )

        Spacer(modifier = Modifier.height(26.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(36.dp))
                    .background(extendedColors.cardSurface)
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Text(
                    text = stringResource(R.string.setup_amount_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = extendedColors.onCardMutedText,
                    letterSpacing = 0.6.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                BasicTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter(Char::isDigit).take(5) },
                    singleLine = true,
                    cursorBrush = SolidColor(extendedColors.onCardPrimaryText),
                    textStyle = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 76.sp,
                        lineHeight = 80.sp,
                        letterSpacing = (-2.0).sp,
                        textAlign = TextAlign.Center,
                        color = extendedColors.onCardPrimaryText,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { itemFocus.requestFocus() }
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (amountText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.setup_number_placeholder),
                                    style = TextStyle(
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 76.sp,
                                        lineHeight = 80.sp,
                                        letterSpacing = (-2.0).sp,
                                        textAlign = TextAlign.Center,
                                        color = extendedColors.onCardPrimaryText.copy(alpha = 0.28f),
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(numberFocus)
                        .testTag("setup_amount_input")
                )
            }

            Text(
                text = stringResource(R.string.setup_item_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = mutedColor,
                letterSpacing = 0.6.sp
            )

            InlineItemNameField(
                value = itemText,
                onValueChange = { itemText = it },
                placeholder = stringResource(R.string.setup_item_placeholder),
                focusRequester = itemFocus,
                inkColor = extendedColors.onCardPrimaryText,
                onDone = { submit() },
                testTag = "setup_item_input"
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(34.dp))

        LiquidGlassActionPill(
            label = stringResource(R.string.action_save),
            enabled = canSave,
            onClick = { submit() },
            isOnDarkBackground = isDark,
            modifier = Modifier.testTag("save_tracker_button")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(extendedColors.cardSurface)
                .clickable {
                    OkudumHaptics.softTap(view)
                    onCancel()
                }
                .padding(horizontal = 28.dp)
                .testTag("cancel_setup_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = extendedColors.onCardMutedText
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Group Settings & Edit screen ("Grup Ayarları"):
 * - Allows ANY group member to edit group title, unit name, total parts, and Flexible vs Fixed mode
 *   so edits synchronize immediately across all members in Firestore.
 * - Houses the ONLY Leave/Delete Group button (requiring a confirmation popup) so groups cannot be
 *   accidentally left or deleted from the main list or detail header menu.
 */
@Composable
fun GroupInlineSetup(
    isSaving: Boolean,
    errorMessage: String?,
    onCreateGroup: (
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    editingGroup: GroupTracker? = null,
    initialPreset: GroupReadingPreset? = null,
    currentUserId: String = "",
    isSignedIn: Boolean = true,
    onUpdateGroup: ((
        groupId: String,
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) -> Unit)? = null,
    onToggleMemberAdmin: ((targetUid: String, makeAdmin: Boolean) -> Unit)? = null,
    onRequestDeleteGroup: (() -> Unit)? = null
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    BackHandler { onCancel() }

    val isEditing = editingGroup != null
    val isAdmin = !isSignedIn || (editingGroup?.isAdmin(currentUserId) == true)

    var titleText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.displayTitle()
                ?: initialPreset?.title
                ?: ""
        )
    }
    var unitNameText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.displayUnitName()
                ?: initialPreset?.unitName
                ?: "Bâb"
        )
    }
    var totalPartsText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.totalParts?.toString()
                ?: initialPreset?.totalParts?.toString()
                ?: "100"
        )
    }
    var isFlexibleMode by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.isEffectivelyFlexible()
                ?: initialPreset?.isFlexibleMode
                ?: false
        )
    }
    var targetDaysText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.resolvedTargetDays()?.toString()
                ?: initialPreset?.targetDays?.toString()
                ?: "1"
        )
    }
    var participantsText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.participantCount?.toString()
                ?: initialPreset?.participantCount?.toString()
                ?: "10"
        )
    }
    var dailyQuotaText by remember(editingGroup?.id, initialPreset?.id) {
        mutableStateOf(
            editingGroup?.dailyQuota?.toString()
                ?: initialPreset?.dailyQuota?.toString()
                ?: "10"
        )
    }

    val titleFocus = remember { FocusRequester() }
    val unitFocus = remember { FocusRequester() }
    val totalPartsFocus = remember { FocusRequester() }
    val targetDaysFocus = remember { FocusRequester() }
    val participantsFocus = remember { FocusRequester() }
    val dailyQuotaFocus = remember { FocusRequester() }

    val totalParts = totalPartsText.toIntOrNull()
    val targetDays = targetDaysText.toIntOrNull()
    val participants = participantsText.toIntOrNull()
    val dailyQuota = dailyQuotaText.toIntOrNull()

    val effectiveFlexible = isFlexibleMode || (participants != null && participants <= 1)
    val effectiveParticipants = if (effectiveFlexible) {
        maxOf(editingGroup?.memberUids?.size ?: 1, 1)
    } else {
        (participants ?: 1).coerceAtLeast(editingGroup?.memberUids?.size ?: 1)
    }
    val preservedUserPosition = (editingGroup?.positionForUser(currentUserId) ?: 1)
        .coerceIn(1, effectiveParticipants.coerceAtLeast(1))

    val mathValid = if (effectiveFlexible) {
        totalParts != null && totalParts in 1..100_000 &&
            targetDays != null && targetDays in 1..3650
    } else {
        totalParts != null && totalParts in 1..100_000 &&
            participants != null && participants in 1..500 &&
            dailyQuota != null && dailyQuota in 1..100_000
    }
    val canSubmit = !isSaving && mathValid && titleText.trim().isNotEmpty() && unitNameText.trim().isNotEmpty()

    fun submit() {
        if (!canSubmit) return
        val t = totalParts ?: return
        val safeTitle = titleText.trim()
        val safeUnit = unitNameText.trim().ifEmpty { "Parça" }
        val safeDays = (targetDays ?: 1).coerceIn(1, 3650)
        val safeN = effectiveParticipants.coerceIn(1, 500)
        val safeQ = if (effectiveFlexible) {
            ((t + safeDays - 1) / safeDays).coerceAtLeast(1)
        } else {
            (dailyQuota ?: 1).coerceIn(1, 100_000)
        }

        OkudumHaptics.calendarArrivalLock(view)
        if (isEditing && editingGroup != null) {
            onUpdateGroup?.invoke(
                editingGroup.inviteCode.ifBlank { editingGroup.id },
                safeTitle,
                safeUnit,
                t,
                safeN,
                safeQ,
                preservedUserPosition,
                effectiveFlexible,
                safeDays
            )
        } else {
            onCreateGroup(
                safeTitle,
                safeUnit,
                t,
                safeN,
                safeQ,
                1,
                effectiveFlexible,
                safeDays
            )
        }
    }

    val isDark = extendedColors.isDark
    val mutedColor = extendedColors.mutedText

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("group_inline_setup"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = stringResource(
                if (isEditing) R.string.group_settings_header else R.string.group_setup_header
            ),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.ExtraBold
            ),
            color = extendedColors.primaryText
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.setup_group_title_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = mutedColor,
                letterSpacing = 0.6.sp
            )

            InlineItemNameField(
                value = titleText,
                onValueChange = { titleText = it },
                placeholder = stringResource(R.string.wizard_title_placeholder),
                focusRequester = titleFocus,
                inkColor = extendedColors.onCardPrimaryText,
                onDone = { unitFocus.requestFocus() },
                testTag = "setup_group_title_input"
            )

            Text(
                text = stringResource(R.string.setup_unit_name_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = mutedColor,
                letterSpacing = 0.6.sp
            )

            InlineItemNameField(
                value = unitNameText,
                onValueChange = { unitNameText = it },
                placeholder = stringResource(R.string.wizard_unit_placeholder),
                focusRequester = unitFocus,
                inkColor = extendedColors.onCardPrimaryText,
                onDone = { totalPartsFocus.requestFocus() },
                testTag = "setup_group_unit_input"
            )

            Text(
                text = stringResource(R.string.setup_distribution_mode_label),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = mutedColor,
                letterSpacing = 0.6.sp
            )

            DistributionModeToggle(
                isFlexible = effectiveFlexible,
                onModeSelected = { flex ->
                    OkudumHaptics.wheelTick(view)
                    isFlexibleMode = flex
                    if (!flex && (participants == null || participants <= 1)) {
                        participantsText = maxOf(editingGroup?.memberUids?.size ?: 2, 2).toString()
                    }
                }
            )

            if (effectiveFlexible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InlineGroupNumberField(
                        label = stringResource(R.string.setup_total_parts_label),
                        value = totalPartsText,
                        placeholder = "100",
                        onValueChange = { totalPartsText = it.filter(Char::isDigit).take(5) },
                        focusRequester = totalPartsFocus,
                        inkColor = extendedColors.onCardPrimaryText,
                        mutedColor = extendedColors.onCardMutedText,
                        onNext = { targetDaysFocus.requestFocus() },
                        testTag = "setup_total_parts_input",
                        modifier = Modifier.weight(1f)
                    )
                    InlineGroupNumberField(
                        label = stringResource(R.string.setup_target_days_label),
                        value = targetDaysText,
                        placeholder = "1",
                        onValueChange = { targetDaysText = it.filter(Char::isDigit).take(4) },
                        focusRequester = targetDaysFocus,
                        inkColor = extendedColors.onCardPrimaryText,
                        mutedColor = extendedColors.onCardMutedText,
                        onNext = { submit() },
                        testTag = "setup_target_days_input",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InlineGroupNumberField(
                        label = stringResource(R.string.setup_total_parts_label),
                        value = totalPartsText,
                        placeholder = "100",
                        onValueChange = { totalPartsText = it.filter(Char::isDigit).take(5) },
                        focusRequester = totalPartsFocus,
                        inkColor = extendedColors.onCardPrimaryText,
                        mutedColor = extendedColors.onCardMutedText,
                        onNext = { participantsFocus.requestFocus() },
                        testTag = "setup_total_parts_input",
                        modifier = Modifier.weight(1f)
                    )
                    InlineGroupNumberField(
                        label = stringResource(R.string.setup_participants_label),
                        value = participantsText,
                        placeholder = "10",
                        onValueChange = { participantsText = it.filter(Char::isDigit).take(3) },
                        focusRequester = participantsFocus,
                        inkColor = extendedColors.onCardPrimaryText,
                        mutedColor = extendedColors.onCardMutedText,
                        onNext = { dailyQuotaFocus.requestFocus() },
                        testTag = "setup_participants_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                InlineGroupNumberField(
                    label = stringResource(R.string.setup_daily_quota_label),
                    value = dailyQuotaText,
                    placeholder = "10",
                    onValueChange = { dailyQuotaText = it.filter(Char::isDigit).take(4) },
                    focusRequester = dailyQuotaFocus,
                    inkColor = extendedColors.onCardPrimaryText,
                    mutedColor = extendedColors.onCardMutedText,
                    onNext = { submit() },
                    testTag = "setup_daily_quota_input",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (mathValid) {
                val suffix = unitNameText.trim().let { if (it.isNotEmpty()) " $it" else "" }
                val preview = if (effectiveFlexible) {
                    val d1 = GroupRangeCalculator.formatFlexibleRange(
                        0, totalParts!!, targetDays!!, effectiveParticipants, preservedUserPosition
                    )
                    val d2 = GroupRangeCalculator.formatFlexibleRange(
                        1, totalParts, targetDays, effectiveParticipants, preservedUserPosition
                    )
                    stringResource(R.string.setup_group_preview, "$d1$suffix", "$d2$suffix")
                } else {
                    val d1 = GroupRangeCalculator.formatRange(
                        0, totalParts!!, participants!!, dailyQuota!!, preservedUserPosition
                    )
                    val d2 = GroupRangeCalculator.formatRange(
                        1, totalParts, participants, dailyQuota, preservedUserPosition
                    )
                    stringResource(R.string.setup_group_preview, "$d1$suffix", "$d2$suffix")
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(percent = 50))
                        .background(extendedColors.completedGreenContainer)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        color = extendedColors.completedGreenText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("setup_group_range_preview")
                    )
                }
            }
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("group_setup_error_text")
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        LiquidGlassActionPill(
            label = stringResource(if (isEditing) R.string.action_save else R.string.action_create_group),
            enabled = canSubmit,
            onClick = { submit() },
            isOnDarkBackground = isDark,
            modifier = Modifier.testTag("save_group_button")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(extendedColors.cardSurface)
                .clickable {
                    OkudumHaptics.softTap(view)
                    onCancel()
                }
                .padding(horizontal = 28.dp)
                .testTag("cancel_group_setup_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = extendedColors.onCardMutedText
            )
        }

        // Group Admins Management (Creator is Admin by default; admins can promote/demote other members)
        if (isEditing && isSignedIn && editingGroup != null && editingGroup.memberUids.size > 1) {
            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(
                color = extendedColors.switcherDivider,
                modifier = Modifier.widthIn(max = 380.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))

            val adminsSet = editingGroup.effectiveAdminUids()
            val defaultName = stringResource(R.string.default_member_name)
            val youSuffix = stringResource(R.string.member_you_suffix)

            Column(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .testTag("group_admins_section"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.group_admins_section_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = mutedColor,
                    letterSpacing = 0.6.sp
                )

                editingGroup.memberUids.forEach { memberUid ->
                    val memberIsAdmin = memberUid in adminsSet
                    val rawName = editingGroup.memberNames[memberUid]?.takeIf { it.isNotBlank() } ?: defaultName
                    val displayName = if (memberUid == currentUserId) "$rawName ($youSuffix)" else rawName
                    val canToggle = isAdmin &&
                        onToggleMemberAdmin != null &&
                        !(memberIsAdmin && adminsSet.size <= 1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(percent = 50))
                            .background(extendedColors.cardSurface)
                            .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = extendedColors.onCardPrimaryText,
                            modifier = Modifier.weight(1f)
                        )

                        if (canToggle) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(
                                        if (memberIsAdmin) extendedColors.completedGreenContainer
                                        else extendedColors.onCardChipSurface
                                    )
                                    .clickable(role = Role.Button) {
                                        OkudumHaptics.softTap(view)
                                        onToggleMemberAdmin?.invoke(memberUid, !memberIsAdmin)
                                    }
                                    .padding(horizontal = 14.dp)
                                    .testTag("group_toggle_admin_$memberUid"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(
                                        if (memberIsAdmin) R.string.group_admin_badge
                                        else R.string.group_make_admin_action
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (memberIsAdmin) {
                                        extendedColors.completedGreenText
                                    } else {
                                        extendedColors.onCardMutedText
                                    }
                                )
                            }
                        } else if (memberIsAdmin) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(extendedColors.completedGreenContainer)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.group_admin_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = extendedColors.completedGreenText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Admin-Only Delete Group Zone (deletes for ALL members, with confirmation popup)
        if (isEditing && isAdmin && onRequestDeleteGroup != null) {
            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(
                color = extendedColors.switcherDivider,
                modifier = Modifier.widthIn(max = 360.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.group_delete_admin_only_hint),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = extendedColors.mutedText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(extendedColors.missedRedContainer)
                    .clickable(role = Role.Button) {
                        OkudumHaptics.softTap(view)
                        onRequestDeleteGroup()
                    }
                    .padding(horizontal = 20.dp)
                    .testTag("group_settings_delete_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = extendedColors.missedRedText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_delete_group),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.missedRedText
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DistributionModeToggle(
    isFlexible: Boolean,
    onModeSelected: (Boolean) -> Unit
) {
    val extendedColors = LocalOkudumColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .padding(4.dp)
            .testTag("group_distribution_mode_toggle"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeSegmentChip(
            label = stringResource(R.string.wizard_mode_flexible_title),
            selected = isFlexible,
            onClick = { onModeSelected(true) },
            testTag = "mode_flexible_button",
            modifier = Modifier.weight(1f)
        )
        ModeSegmentChip(
            label = stringResource(R.string.wizard_mode_fixed_title),
            selected = !isFlexible,
            onClick = { onModeSelected(false) },
            testTag = "mode_fixed_button",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) extendedColors.segmentSelected else Color.Transparent,
        animationSpec = spring(stiffness = 420f),
        label = "segment_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) extendedColors.segmentSelectedText else extendedColors.onCardMutedText,
        animationSpec = spring(stiffness = 420f),
        label = "segment_text"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun InlineGroupNumberField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    inkColor: Color,
    mutedColor: Color,
    onNext: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    enabled: Boolean = true
) {
    val extendedColors = LocalOkudumColors.current
    val effectiveInk = if (enabled) inkColor else inkColor.copy(alpha = 0.45f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (isError) extendedColors.missedRedContainer else extendedColors.cardSurface
            )
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isError) extendedColors.missedRedText else mutedColor,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(inkColor),
            textStyle = TextStyle(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                textAlign = TextAlign.Center,
                color = if (isError) extendedColors.missedRedText else effectiveInk,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                textAlign = TextAlign.Center,
                                color = inkColor.copy(alpha = 0.22f),
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            )
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag(testTag)
        )
    }
}

@Composable
private fun InlineItemNameField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    inkColor: Color,
    onDone: () -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    val extendedColors = LocalOkudumColors.current
    val effectiveInk = if (enabled) inkColor else inkColor.copy(alpha = 0.45f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = { raw -> if (raw.length <= 40) onValueChange(raw) },
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(inkColor),
            textStyle = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                textAlign = TextAlign.Center,
                color = effectiveInk
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                lineHeight = 26.sp,
                                textAlign = TextAlign.Center,
                                color = inkColor.copy(alpha = 0.25f)
                            )
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .testTag(testTag)
        )
    }
}
