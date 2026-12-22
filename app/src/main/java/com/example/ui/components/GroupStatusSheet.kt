package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GroupDayStatus
import com.example.data.GroupTracker
import com.example.data.SimpleDate
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

/**
 * Minimalist sheet showing live shared daily completions for a Group Tracker ("Toplu Takip"),
 * invite code copy/share actions, and member roster.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupStatusSheet(
    group: GroupTracker,
    dayStatus: GroupDayStatus?,
    completedUids: Set<String>,
    today: SimpleDate,
    currentUserId: String,
    onLeaveOrDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var copiedFeedback by remember { mutableStateOf(false) }

    val completedCount = completedUids.size
    val totalMembers = group.memberUids.size.coerceAtLeast(1)
    val isOwner = group.ownerId == currentUserId

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extendedColors.sheetContainer,
        scrimColor = extendedColors.switcherBackdrop,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(extendedColors.primaryText.copy(alpha = 0.18f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .testTag("group_status_sheet")
        ) {
            Text(
                text = group.itemName,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = extendedColors.primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.group_today_progress, completedCount, totalMembers),
                style = MaterialTheme.typography.bodyMedium,
                color = extendedColors.mutedText
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Invite Code card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(extendedColors.segmentTrack)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.join_code_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = extendedColors.mutedText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (copiedFeedback) {
                            "${group.inviteCode} · ${stringResource(R.string.invite_code_copied)}"
                        } else {
                            group.inviteCode
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = extendedColors.primaryText,
                        modifier = Modifier.testTag("group_invite_code_text")
                    )
                }

                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Okudum Davet Kodu", group.inviteCode))
                        copiedFeedback = true
                    },
                    modifier = Modifier.testTag("copy_invite_code_button")
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_invite_code),
                        tint = extendedColors.primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        val shareMessage = context.getString(
                            R.string.share_invite_message,
                            group.itemName,
                            group.inviteCode
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                        }
                        context.startActivity(Intent.createChooser(intent, null))
                    },
                    modifier = Modifier.testTag("share_invite_code_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_invite_code),
                        tint = extendedColors.primaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.group_members_header),
                style = MaterialTheme.typography.labelMedium,
                color = extendedColors.mutedText,
                letterSpacing = 0.8.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Real-time member completion roster
            val sortedMembers = remember(group.memberUids, group.memberPositions) {
                group.memberUids.sortedBy { group.startPartForUser(it) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sortedMembers.forEach { memberUid ->
                    val name = group.memberNames[memberUid]
                        ?: dayStatus?.completedNames?.get(memberUid)
                        ?: stringResource(R.string.default_member_name)
                    val isMe = memberUid == currentUserId
                    val isDone = memberUid in completedUids
                    val memberRange = group.targetTextForDate(today, memberUid)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isDone) extendedColors.primaryText.copy(alpha = 0.06f)
                                else extendedColors.segmentTrack.copy(alpha = 0.5f)
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isDone) 2.5.dp else 1.2.dp,
                                        color = if (isDone) {
                                            extendedColors.primaryText
                                        } else {
                                            extendedColors.primaryText.copy(alpha = 0.25f)
                                        },
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = extendedColors.primaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                } else if (memberRange.length <= 3) {
                                    Text(
                                        text = memberRange,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OutfitFontFamily,
                                            fontSize = 10.sp
                                        ),
                                        color = extendedColors.mutedText,
                                        maxLines = 1
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(extendedColors.mutedText.copy(alpha = 0.45f))
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isMe) "$name (${stringResource(R.string.member_you_suffix)})" else name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isMe || isDone) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = extendedColors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        R.string.member_slot_assignment_line,
                                        group.positionForUser(memberUid),
                                        memberRange,
                                        group.itemName
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extendedColors.mutedText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = if (isDone) {
                                stringResource(R.string.status_read_done)
                            } else {
                                stringResource(R.string.status_waiting)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isDone) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isDone) extendedColors.primaryText else extendedColors.mutedText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = extendedColors.switcherDivider)
            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        OkudumHaptics.softTap(view)
                        onLeaveOrDelete()
                        onDismiss()
                    }
                    .testTag("leave_or_delete_group_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isOwner) {
                        stringResource(R.string.action_delete_group)
                    } else {
                        stringResource(R.string.action_leave_group)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
