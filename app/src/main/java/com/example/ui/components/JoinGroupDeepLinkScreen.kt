package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.InviteLinkHelper
import com.example.data.SimpleDate
import com.example.ui.InviteLookupState
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

/**
 * Dedicated "Gruba Katıl" destination opened whenever the user arrives via a deep link
 * (`/join/:code`, `#/join/:code`, `?code=...`, `okudum://join/:code`, or shared invite text).
 *
 * - Automatically extracts & displays the invite code (e.g., `HJJ3TD`).
 * - If unauthenticated, keeps the code persisted across sign-in and prompts Google Sign-In.
 * - If authenticated, fetches a live Firestore group preview and lets the user join in 1 tap.
 */
@Composable
fun JoinGroupDeepLinkScreen(
    initialCode: String,
    routeToken: Long,
    isSignedIn: Boolean,
    isSaving: Boolean,
    lookupState: InviteLookupState,
    actionError: String?,
    today: SimpleDate,
    onCodeChanged: (String) -> Unit,
    onLookupCode: (String) -> Unit,
    onSignInAndJoin: (String) -> Unit,
    onConfirmJoin: (String) -> Unit,
    onOpenExistingGroup: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(enabled = !isSaving) {
        onDismiss()
    }

    var inputText by remember(routeToken) { mutableStateOf(initialCode) }
    val extractedCode = remember(inputText) { InviteLinkHelper.extractInviteCode(inputText) }

    LaunchedEffect(extractedCode, isSignedIn) {
        if (isSignedIn && !extractedCode.isNullOrBlank()) {
            onLookupCode(extractedCode)
        }
    }

    val monoActionBg = if (extendedColors.isDark) Color.White else Color.Black
    val monoActionInk = if (extendedColors.isDark) Color.Black else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("join_group_deep_link_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onDismiss()
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("join_deep_link_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close_join_group),
                        tint = extendedColors.primaryText
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.join_screen_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp
                        ),
                        color = extendedColors.primaryText,
                        maxLines = 1
                    )
                    Text(
                        text = stringResource(R.string.join_screen_subtitle),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = extendedColors.mutedText,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Hero icon badge
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(extendedColors.cardSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = null,
                    tint = extendedColors.onCardPrimaryText,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Invite code input & clipboard paste card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(extendedColors.cardSurface)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.join_screen_code_label),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = extendedColors.onCardMutedText
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (extendedColors.isDark) Color.White.copy(alpha = 0.08f)
                            else Color.Black.copy(alpha = 0.05f)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = inputText,
                        onValueChange = { raw ->
                            val trimmed = raw.take(140)
                            inputText = trimmed
                            val nextCode = InviteLinkHelper.extractInviteCode(trimmed)
                            onCodeChanged(nextCode ?: "")
                        },
                        singleLine = true,
                        enabled = !isSaving,
                        cursorBrush = SolidColor(extendedColors.onCardPrimaryText),
                        textStyle = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            letterSpacing = 2.sp,
                            textAlign = TextAlign.Center,
                            color = extendedColors.onCardPrimaryText
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!extractedCode.isNullOrBlank()) {
                                    if (isSignedIn) onLookupCode(extractedCode)
                                    else onSignInAndJoin(extractedCode)
                                }
                            }
                        ),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.join_screen_code_placeholder),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                            textAlign = TextAlign.Center,
                                            color = extendedColors.onCardMutedText.copy(alpha = 0.55f)
                                        )
                                    )
                                }
                                inner()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_deep_link_code_input")
                    )
                }

                // Paste from clipboard pill
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !isSaving, role = Role.Button) {
                            OkudumHaptics.softTap(view)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = clipboard?.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                                ?.trim()
                                .orEmpty()
                            if (clipText.isNotBlank()) {
                                val parsed = InviteLinkHelper.extractInviteCode(clipText)
                                val nextDisplay = parsed ?: clipText.take(140)
                                inputText = nextDisplay
                                onCodeChanged(parsed ?: "")
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("join_deep_link_paste_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = extendedColors.onCardMutedText,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.join_screen_paste_clipboard),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = extendedColors.onCardMutedText
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // State-driven body: Unauthenticated / Invalid Code / Loading / Found / NotFound
            if (extractedCode.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.join_screen_invalid_code_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = extendedColors.mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            } else if (!isSignedIn) {
                // Auth gate card — code is already persisted in SharedPreferences
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(extendedColors.cardSurface)
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = extendedColors.onCardPrimaryText,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = stringResource(R.string.join_screen_sign_in_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = extendedColors.onCardPrimaryText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.join_screen_sign_in_body, extractedCode),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            lineHeight = 21.sp
                        ),
                        color = extendedColors.onCardMutedText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(monoActionBg)
                            .clickable(enabled = !isSaving, role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                onSignInAndJoin(extractedCode)
                            }
                            .testTag("join_deep_link_sign_in_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.join_screen_sign_in_cta),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = monoActionInk
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = lookupState,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "join_group_preview_state",
                    modifier = Modifier.fillMaxWidth()
                ) { state ->
                    when (state) {
                        is InviteLookupState.Idle,
                        is InviteLookupState.Loading -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(extendedColors.cardSurface)
                                    .padding(vertical = 28.dp, horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = extendedColors.onCardPrimaryText,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = stringResource(R.string.join_screen_loading_preview),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = extendedColors.onCardMutedText
                                )
                            }
                        }

                        is InviteLookupState.Found -> {
                            val group = state.group
                            val canonicalDate = group.currentGroupDate(today)
                            val sampleRange = group.targetTextForSlot(canonicalDate, 1)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(extendedColors.cardSurface)
                                    .border(
                                        width = 1.dp,
                                        color = if (extendedColors.isDark) Color.White.copy(alpha = 0.09f)
                                        else Color.Black.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                    .padding(horizontal = 22.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = group.displayTitle(),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp
                                    ),
                                    color = extendedColors.onCardPrimaryText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("join_deep_link_group_title")
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (extendedColors.isDark) Color.White.copy(alpha = 0.10f)
                                                else Color.Black.copy(alpha = 0.06f)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = extendedColors.onCardPrimaryText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.join_screen_members_count,
                                                group.memberUids.size
                                            ),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = extendedColors.onCardPrimaryText
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (extendedColors.isDark) Color.White.copy(alpha = 0.10f)
                                                else Color.Black.copy(alpha = 0.06f)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = sampleRange,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = extendedColors.onCardPrimaryText,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (state.isAlreadyMember) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = extendedColors.completedGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.join_screen_already_member_badge),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = extendedColors.completedGreen
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(28.dp))
                                        .background(monoActionBg)
                                        .clickable(enabled = !isSaving, role = Role.Button) {
                                            OkudumHaptics.calendarArrivalLock(view)
                                            if (state.isAlreadyMember) {
                                                onOpenExistingGroup(state.code)
                                            } else {
                                                onConfirmJoin(state.code)
                                            }
                                        }
                                        .testTag("join_deep_link_confirm_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(
                                            color = monoActionInk,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(
                                                if (state.isAlreadyMember) R.string.join_screen_open_existing_cta
                                                else R.string.join_screen_confirm_cta
                                            ),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp
                                            ),
                                            color = monoActionInk
                                        )
                                    }
                                }
                            }
                        }

                        is InviteLookupState.NotFound -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable(enabled = !isSaving, role = Role.Button) {
                                            OkudumHaptics.softTap(view)
                                            onLookupCode(extractedCode)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                        .testTag("join_deep_link_retry_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.join_screen_retry),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!actionError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = actionError,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TextButton(
                onClick = {
                    OkudumHaptics.softTap(view)
                    onDismiss()
                },
                enabled = !isSaving,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("join_deep_link_cancel_button")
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
    }
}
