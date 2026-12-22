package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.InviteLinkHelper
import com.example.data.ReadingPresetCatalog
import com.example.data.local.SecondarySurfaceTone
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

private enum class UnifiedWizardStep {
    GROUP_TITLE,
    UNIT_NAME,
    TOTAL_PARTS,
    CHOOSE_MODE,
    FLEXIBLE_DAYS,
    FIXED_PARTICIPANTS,
    FIXED_DAILY_QUOTA,
    JOIN_INVITE_LINK
}

private val QUICK_UNIT_SUGGESTIONS = listOf("Bâb", "Cüz", "Sayfa", "Hizb", "Bölüm")

/**
 * Unified guided group creation wizard triggered from the '+' FAB:
 * 1) Grubun başlığı ne olsun? (with Cevşen & Kur'an quick chips + "Davet Bağlantısıyla Katıl")
 * 2) Okunacak parçanın ismi nedir? (e.g., Bâb, Cüz, Sayfa)
 * 3) Okunacak şey toplam kaç parça?
 * 4) Dağıtım nasıl olsun? -> Esnek Mod (kaç günde bitsin?) OR Sabit Mod (kaç kişi -> günlük kaç parça).
 *    If 1 person is entered in Fixed Mode, it automatically switches to Flexible Mode!
 *    A 1-person group seamlessly becomes a multi-person group as others join via invite link.
 */
@Composable
fun GuidedTrackerWizard(
    isSaving: Boolean,
    errorMessage: String?,
    isSignedIn: Boolean,
    onCreateGroup: (
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) -> Unit,
    onJoinGroup: (inviteLinkOrCode: String) -> Unit,
    onRequestSignIn: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    var currentStep by remember { mutableStateOf(UnifiedWizardStep.GROUP_TITLE) }
    var transitionDirection by remember { mutableIntStateOf(1) }

    var titleText by remember { mutableStateOf("") }
    var unitNameText by remember { mutableStateOf("") }
    var totalPartsText by remember { mutableStateOf("100") }
    var targetDaysText by remember { mutableStateOf("1") }
    var participantsText by remember { mutableStateOf("10") }
    var dailyQuotaText by remember { mutableStateOf("10") }
    var inviteLinkText by remember { mutableStateOf("") }

    fun navigateTo(step: UnifiedWizardStep, forward: Boolean) {
        transitionDirection = if (forward) 1 else -1
        currentStep = step
    }

    fun handleBack() {
        OkudumHaptics.softTap(view)
        when (currentStep) {
            UnifiedWizardStep.GROUP_TITLE -> onCancel()
            UnifiedWizardStep.UNIT_NAME -> navigateTo(UnifiedWizardStep.GROUP_TITLE, forward = false)
            UnifiedWizardStep.TOTAL_PARTS -> navigateTo(UnifiedWizardStep.UNIT_NAME, forward = false)
            UnifiedWizardStep.CHOOSE_MODE -> navigateTo(UnifiedWizardStep.TOTAL_PARTS, forward = false)
            UnifiedWizardStep.FLEXIBLE_DAYS -> navigateTo(UnifiedWizardStep.CHOOSE_MODE, forward = false)
            UnifiedWizardStep.FIXED_PARTICIPANTS -> navigateTo(UnifiedWizardStep.CHOOSE_MODE, forward = false)
            UnifiedWizardStep.FIXED_DAILY_QUOTA -> navigateTo(UnifiedWizardStep.FIXED_PARTICIPANTS, forward = false)
            UnifiedWizardStep.JOIN_INVITE_LINK -> navigateTo(UnifiedWizardStep.GROUP_TITLE, forward = false)
        }
    }

    BackHandler { handleBack() }

    val (stepNumber, totalSteps) = when (currentStep) {
        UnifiedWizardStep.GROUP_TITLE -> 1 to 5
        UnifiedWizardStep.UNIT_NAME -> 2 to 5
        UnifiedWizardStep.TOTAL_PARTS -> 3 to 5
        UnifiedWizardStep.CHOOSE_MODE -> 4 to 5
        UnifiedWizardStep.FLEXIBLE_DAYS -> 5 to 5
        UnifiedWizardStep.FIXED_PARTICIPANTS -> 5 to 6
        UnifiedWizardStep.FIXED_DAILY_QUOTA -> 6 to 6
        UnifiedWizardStep.JOIN_INVITE_LINK -> 2 to 2
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("guided_tracker_wizard"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top navigation bar with Back arrow and step indicator
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { handleBack() },
                modifier = Modifier.testTag("wizard_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = extendedColors.primaryText
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalSteps) { index ->
                    val active = index < stepNumber
                    Box(
                        modifier = Modifier
                            .width(if (index == stepNumber - 1) 24.dp else 8.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                if (active) extendedColors.primaryText
                                else extendedColors.primaryText.copy(alpha = 0.20f)
                            )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .clickable(role = Role.Button) {
                        OkudumHaptics.softTap(view)
                        onCancel()
                    }
                    .padding(horizontal = 12.dp)
                    .testTag("wizard_cancel_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.mutedText
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.wizard_step_counter, stepNumber, totalSteps),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = extendedColors.mutedText
        )

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                val dir = transitionDirection
                (slideInHorizontally(tween(240)) { it / 3 * dir } + fadeIn(tween(220)))
                    .togetherWith(
                        slideOutHorizontally(tween(180)) { -it / 3 * dir } + fadeOut(tween(150))
                    )
            },
            label = "wizard_step_transition",
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) { step ->
            when (step) {
                UnifiedWizardStep.GROUP_TITLE -> {
                    val focusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    val canProceed = titleText.trim().isNotEmpty()

                    fun nextFromTitle() {
                        if (!canProceed) return
                        OkudumHaptics.softTap(view)
                        navigateTo(UnifiedWizardStep.UNIT_NAME, forward = true)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WizardQuestionTitle(text = stringResource(R.string.wizard_title_question))

                        // Ready-made presets: ONLY Cevşen & Kur'an
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("wizard_group_presets")
                        ) {
                            items(ReadingPresetCatalog.groupPresets, key = { it.id }) { preset ->
                                val selected = titleText.trim().equals(preset.title, ignoreCase = true)
                                WizardPresetChip(
                                    label = preset.title,
                                    selected = selected,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        titleText = preset.title
                                        unitNameText = preset.unitName
                                        totalPartsText = preset.totalParts.toString()
                                        participantsText = preset.participantCount.toString()
                                        dailyQuotaText = preset.dailyQuota.toString()
                                        targetDaysText = preset.targetDays.toString()
                                    }
                                )
                            }
                        }

                        WizardTextStepBox(
                            value = titleText,
                            placeholder = stringResource(R.string.wizard_title_placeholder),
                            onValueChange = { if (it.length <= 40) titleText = it },
                            onNext = { nextFromTitle() },
                            focusRequester = focusRequester,
                            testTag = "wizard_title_input"
                        )

                        LiquidGlassActionPill(
                            label = stringResource(R.string.action_next),
                            enabled = canProceed,
                            onClick = { nextFromTitle() },
                            isOnDarkBackground = extendedColors.isDark,
                            modifier = Modifier.testTag("wizard_next_title_button")
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(extendedColors.cardSurface)
                                .clickable(role = Role.Button) {
                                    OkudumHaptics.softTap(view)
                                    navigateTo(UnifiedWizardStep.JOIN_INVITE_LINK, forward = true)
                                }
                                .padding(horizontal = 20.dp)
                                .testTag("wizard_choice_join"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = extendedColors.onCardPrimaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.wizard_join_link_title),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extendedColors.onCardPrimaryText
                            )
                        }
                    }
                }

                UnifiedWizardStep.UNIT_NAME -> {
                    val focusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focusRequester.requestFocus() }
                    val canProceed = unitNameText.trim().isNotEmpty()

                    fun nextFromUnit() {
                        if (!canProceed) return
                        OkudumHaptics.softTap(view)
                        navigateTo(UnifiedWizardStep.TOTAL_PARTS, forward = true)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WizardQuestionTitle(text = stringResource(R.string.wizard_unit_question))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("wizard_unit_suggestions")
                        ) {
                            items(QUICK_UNIT_SUGGESTIONS, key = { it }) { suggestion ->
                                val selected = unitNameText.trim().equals(suggestion, ignoreCase = true)
                                WizardPresetChip(
                                    label = suggestion,
                                    selected = selected,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        unitNameText = suggestion
                                    }
                                )
                            }
                        }

                        WizardTextStepBox(
                            value = unitNameText,
                            placeholder = stringResource(R.string.wizard_unit_placeholder),
                            onValueChange = { if (it.length <= 32) unitNameText = it },
                            onNext = { nextFromUnit() },
                            focusRequester = focusRequester,
                            testTag = "wizard_unit_input"
                        )

                        LiquidGlassActionPill(
                            label = stringResource(R.string.action_next),
                            enabled = canProceed,
                            onClick = { nextFromUnit() },
                            isOnDarkBackground = extendedColors.isDark,
                            modifier = Modifier.testTag("wizard_next_unit_button")
                        )
                    }
                }

                UnifiedWizardStep.TOTAL_PARTS -> {
                    val total = totalPartsText.toIntOrNull()
                    val canProceed = total != null && total in 1..100_000
                    WizardNumberStepContent(
                        question = stringResource(R.string.wizard_total_parts_question),
                        value = totalPartsText,
                        placeholder = "100",
                        unitHint = unitNameText.trim(),
                        maxDigits = 5,
                        actionLabel = stringResource(R.string.action_next),
                        actionEnabled = canProceed,
                        onValueChange = { totalPartsText = it },
                        onSubmit = {
                            if (canProceed) {
                                OkudumHaptics.softTap(view)
                                navigateTo(UnifiedWizardStep.CHOOSE_MODE, forward = true)
                            }
                        },
                        inputTestTag = "wizard_total_parts_input",
                        actionTestTag = "wizard_next_total_parts_button"
                    )
                }

                UnifiedWizardStep.CHOOSE_MODE -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WizardQuestionTitle(text = stringResource(R.string.wizard_mode_question))

                        Spacer(modifier = Modifier.height(6.dp))

                        WizardModeChoiceCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.wizard_mode_flexible_title),
                            description = stringResource(R.string.wizard_mode_flexible_desc),
                            highlighted = true,
                            onClick = {
                                OkudumHaptics.softTap(view)
                                navigateTo(UnifiedWizardStep.FLEXIBLE_DAYS, forward = true)
                            },
                            testTag = "wizard_choice_flexible"
                        )

                        WizardModeChoiceCard(
                            icon = Icons.Rounded.Tune,
                            title = stringResource(R.string.wizard_mode_fixed_title),
                            description = stringResource(R.string.wizard_mode_fixed_desc),
                            highlighted = false,
                            onClick = {
                                OkudumHaptics.softTap(view)
                                navigateTo(UnifiedWizardStep.FIXED_PARTICIPANTS, forward = true)
                            },
                            testTag = "wizard_choice_fixed"
                        )
                    }
                }

                UnifiedWizardStep.FLEXIBLE_DAYS -> {
                    val total = totalPartsText.toIntOrNull()
                    val days = targetDaysText.toIntOrNull()
                    val canSubmit = !isSaving &&
                        total != null && total in 1..100_000 &&
                        days != null && days in 1..3650 &&
                        titleText.trim().isNotEmpty()

                    val previewText = if (total != null && days != null && total > 0 && days > 0) {
                        val unit = unitNameText.trim().let { if (it.isNotEmpty()) " $it" else "" }
                        val sample10 = GroupRangeCalculator.formatFlexibleRange(0, total, days, 10, 1)
                        val sample12First = GroupRangeCalculator.formatFlexibleRange(0, total, days, 12, 1)
                        stringResource(
                            R.string.wizard_flexible_preview,
                            "$sample10$unit",
                            "$sample12First$unit"
                        )
                    } else {
                        null
                    }

                    WizardNumberStepContent(
                        question = stringResource(R.string.wizard_target_days_question),
                        value = targetDaysText,
                        placeholder = "1",
                        unitHint = stringResource(R.string.wizard_target_days_unit),
                        maxDigits = 4,
                        actionLabel = stringResource(R.string.action_create_group),
                        actionEnabled = canSubmit,
                        previewBadge = previewText,
                        helperNote = stringResource(R.string.wizard_flexible_single_note),
                        onValueChange = { targetDaysText = it },
                        onSubmit = {
                            if (canSubmit) {
                                OkudumHaptics.calendarArrivalLock(view)
                                val computedDailyQuota = ((total!! + days!! - 1) / days).coerceAtLeast(1)
                                onCreateGroup(
                                    titleText.trim(),
                                    unitNameText.trim().ifEmpty { "Parça" },
                                    total,
                                    1,
                                    computedDailyQuota,
                                    true,
                                    days
                                )
                            }
                        },
                        inputTestTag = "wizard_target_days_input",
                        actionTestTag = "wizard_submit_flexible_group_button"
                    )
                }

                UnifiedWizardStep.FIXED_PARTICIPANTS -> {
                    val count = participantsText.toIntOrNull()
                    val canProceed = count != null && count in 1..500
                    WizardNumberStepContent(
                        question = stringResource(R.string.wizard_participants_question),
                        value = participantsText,
                        placeholder = "10",
                        unitHint = null,
                        maxDigits = 3,
                        actionLabel = stringResource(R.string.action_next),
                        actionEnabled = canProceed,
                        helperNote = stringResource(R.string.wizard_flexible_single_note),
                        onValueChange = { participantsText = it },
                        onSubmit = {
                            if (canProceed) {
                                OkudumHaptics.softTap(view)
                                if (count == 1) {
                                    // 1-person group automatically switches to Flexible Mode
                                    navigateTo(UnifiedWizardStep.FLEXIBLE_DAYS, forward = true)
                                } else {
                                    val total = totalPartsText.toIntOrNull()?.coerceAtLeast(1) ?: 100
                                    val currentQ = dailyQuotaText.toIntOrNull()
                                    if (currentQ == null || currentQ !in 1..total) {
                                        dailyQuotaText = (total / count!!).coerceAtLeast(1).toString()
                                    }
                                    navigateTo(UnifiedWizardStep.FIXED_DAILY_QUOTA, forward = true)
                                }
                            }
                        },
                        inputTestTag = "wizard_participants_input",
                        actionTestTag = "wizard_next_participants_button"
                    )
                }

                UnifiedWizardStep.FIXED_DAILY_QUOTA -> {
                    val total = totalPartsText.toIntOrNull()
                    val participants = participantsText.toIntOrNull()
                    val quota = dailyQuotaText.toIntOrNull()
                    val canSubmit = !isSaving &&
                        total != null && total in 1..100_000 &&
                        participants != null && participants in 1..500 &&
                        quota != null && quota in 1..100_000 &&
                        titleText.trim().isNotEmpty()

                    val previewText = if (total != null && participants != null && quota != null &&
                        total > 0 && participants > 0 && quota > 0
                    ) {
                        val d1 = GroupRangeCalculator.formatRange(0, total, participants, quota, 1)
                        val d2 = GroupRangeCalculator.formatRange(1, total, participants, quota, 1)
                        val suffix = unitNameText.trim().let { if (it.isNotEmpty()) " $it" else "" }
                        stringResource(R.string.setup_group_preview, "$d1$suffix", "$d2$suffix")
                    } else {
                        null
                    }

                    WizardNumberStepContent(
                        question = stringResource(R.string.wizard_daily_quota_question),
                        value = dailyQuotaText,
                        placeholder = "10",
                        unitHint = unitNameText.trim(),
                        maxDigits = 4,
                        actionLabel = stringResource(R.string.action_create_group),
                        actionEnabled = canSubmit,
                        previewBadge = previewText,
                        helperNote = stringResource(R.string.wizard_rank_drag_note),
                        onValueChange = { dailyQuotaText = it },
                        onSubmit = {
                            if (canSubmit) {
                                OkudumHaptics.calendarArrivalLock(view)
                                val autoFlexible = participants!! <= 1
                                onCreateGroup(
                                    titleText.trim(),
                                    unitNameText.trim().ifEmpty { "Parça" },
                                    total!!,
                                    participants,
                                    quota!!,
                                    autoFlexible,
                                    1
                                )
                            }
                        },
                        inputTestTag = "wizard_daily_quota_input",
                        actionTestTag = "wizard_submit_group_button"
                    )
                }

                UnifiedWizardStep.JOIN_INVITE_LINK -> {
                    if (!isSignedIn) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(36.dp))
                                .background(extendedColors.cardSurface)
                                .padding(horizontal = 24.dp, vertical = 28.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.group_join_requires_sign_in),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 23.sp
                                ),
                                color = extendedColors.onCardPrimaryText,
                                textAlign = TextAlign.Center
                            )
                            LiquidGlassActionPill(
                                label = stringResource(R.string.action_sign_in_google),
                                onClick = {
                                    OkudumHaptics.softTap(view)
                                    onRequestSignIn()
                                },
                                isOnDarkBackground = extendedColors.isDark != (extendedColors.secondaryTone == SecondarySurfaceTone.NONE),
                                pillWidth = 248.dp,
                                modifier = Modifier.testTag("wizard_join_sign_in_button")
                            )
                        }
                    } else {
                        val focusRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focusRequester.requestFocus() }
                        val extractedCode = InviteLinkHelper.extractInviteCode(inviteLinkText)
                        val canJoin = !isSaving && extractedCode != null

                        fun submitJoin() {
                            if (canJoin && extractedCode != null) {
                                OkudumHaptics.calendarArrivalLock(view)
                                onJoinGroup(extractedCode)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            WizardQuestionTitle(text = stringResource(R.string.wizard_join_link_question))

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(extendedColors.cardSurface)
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                            ) {
                                BasicTextField(
                                    value = inviteLinkText,
                                    onValueChange = { raw -> inviteLinkText = raw.take(120) },
                                    singleLine = true,
                                    cursorBrush = SolidColor(extendedColors.onCardPrimaryText),
                                    textStyle = TextStyle(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        lineHeight = 24.sp,
                                        textAlign = TextAlign.Center,
                                        color = extendedColors.onCardPrimaryText
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { submitJoin() }),
                                    decorationBox = { inner ->
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (inviteLinkText.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.wizard_join_link_placeholder),
                                                    style = TextStyle(
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 16.sp,
                                                        lineHeight = 22.sp,
                                                        textAlign = TextAlign.Center,
                                                        color = extendedColors.onCardPrimaryText.copy(alpha = 0.28f)
                                                    )
                                                )
                                            }
                                            inner()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .testTag("wizard_join_code_input")
                                )
                            }

                            Text(
                                text = stringResource(R.string.wizard_join_link_hint),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extendedColors.mutedText,
                                textAlign = TextAlign.Center
                            )

                            LiquidGlassActionPill(
                                label = stringResource(R.string.action_join_group),
                                enabled = canJoin,
                                onClick = { submitJoin() },
                                isOnDarkBackground = extendedColors.isDark,
                                modifier = Modifier.testTag("wizard_submit_join_button")
                            )
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("wizard_error_text")
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun WizardTextStepBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onNext: () -> Unit,
    focusRequester: FocusRequester,
    testTag: String
) {
    val extendedColors = LocalOkudumColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(extendedColors.onCardPrimaryText),
            textStyle = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                textAlign = TextAlign.Center,
                color = extendedColors.onCardPrimaryText
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            decorationBox = { inner ->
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
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                                textAlign = TextAlign.Center,
                                color = extendedColors.onCardPrimaryText.copy(alpha = 0.30f)
                            )
                        )
                    }
                    inner()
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
private fun WizardQuestionTitle(text: String) {
    val extendedColors = LocalOkudumColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall.copy(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 32.sp
        ),
        color = extendedColors.primaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WizardModeChoiceCard(
    icon: ImageVector,
    title: String,
    description: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val extendedColors = LocalOkudumColors.current
    val bgColor = if (highlighted) extendedColors.completedGreenContainer else extendedColors.cardSurface
    val titleInk = if (highlighted) extendedColors.completedGreenText else extendedColors.onCardPrimaryText
    val descInk = if (highlighted) extendedColors.completedGreenText.copy(alpha = 0.85f) else extendedColors.onCardMutedText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(36.dp))
            .background(bgColor)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    if (highlighted) titleInk.copy(alpha = 0.16f) else extendedColors.onCardChipSurface
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = titleInk,
                modifier = Modifier.size(26.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = titleInk
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = descInk
            )
        }
    }
}

@Composable
private fun WizardPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) extendedColors.completedGreenContainer
                else extendedColors.cardSurface
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (selected) extendedColors.completedGreenText else extendedColors.onCardPrimaryText
        )
    }
}

@Composable
private fun WizardNumberStepContent(
    question: String,
    value: String,
    placeholder: String,
    unitHint: String?,
    maxDigits: Int,
    actionLabel: String,
    actionEnabled: Boolean,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    inputTestTag: String,
    actionTestTag: String,
    previewBadge: String? = null,
    helperNote: String? = null
) {
    val extendedColors = LocalOkudumColors.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        WizardQuestionTitle(text = question)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(extendedColors.cardSurface)
                .padding(horizontal = 24.dp, vertical = 26.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = { raw -> onValueChange(raw.filter(Char::isDigit).take(maxDigits)) },
                singleLine = true,
                cursorBrush = SolidColor(extendedColors.onCardPrimaryText),
                textStyle = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 72.sp,
                    lineHeight = 76.sp,
                    letterSpacing = (-2.0).sp,
                    textAlign = TextAlign.Center,
                    color = extendedColors.onCardPrimaryText,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 72.sp,
                                    lineHeight = 76.sp,
                                    letterSpacing = (-2.0).sp,
                                    textAlign = TextAlign.Center,
                                    color = extendedColors.onCardPrimaryText.copy(alpha = 0.28f),
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                )
                            )
                        }
                        inner()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag(inputTestTag)
            )

            if (!unitHint.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = unitHint,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.onCardMutedText,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (previewBadge != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(percent = 50))
                    .background(extendedColors.completedGreenContainer)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = previewBadge,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.completedGreenText,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (helperNote != null) {
            Text(
                text = helperNote,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.mutedText,
                textAlign = TextAlign.Center
            )
        }

        LiquidGlassActionPill(
            label = actionLabel,
            enabled = actionEnabled,
            onClick = onSubmit,
            isOnDarkBackground = extendedColors.isDark,
            modifier = Modifier.testTag(actionTestTag)
        )
    }
}
