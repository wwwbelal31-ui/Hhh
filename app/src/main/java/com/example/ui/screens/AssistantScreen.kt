package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.calls.LiveCallStatus
import com.example.data.FirestoreCommandLog
import com.example.ui.ZakiMainUiState
import com.example.ui.components.AcousticOrb
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ZakiAmber
import com.example.ui.theme.ZakiCyan
import com.example.voice.ListeningMode

@Composable
fun AssistantScreen(
    state: ZakiMainUiState,
    onToggleOrb: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onSendCommand: (String) -> Unit,
    onAnswerCall: () -> Unit,
    onRejectCall: () -> Unit,
    onDismissError: () -> Unit,
    onRequestMissingPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Atmospheric Hero Card with Banner Artwork & Hands-Free Master Switch
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_zaki_banner_1796666464289),
                            contentDescription = stringResource(R.string.cd_hero_banner),
                            contentScale = ContentScale.Crop,
                            alpha = 0.42f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            ObsidianBg.copy(alpha = 0.35f),
                                            MidnightSurface.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "مساعد «ذكي»",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "تحكم محلي بالهاتف بدون نت • كلمة النداء: «${state.settings.wakeWord}»",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (state.isOnline && !state.settings.offlineOnlyMode) {
                                        ZakiCyan.copy(alpha = 0.16f)
                                    } else {
                                        ZakiAmber.copy(alpha = 0.16f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (state.isOnline && !state.settings.offlineOnlyMode) {
                                            ZakiCyan.copy(alpha = 0.5f)
                                        } else {
                                            ZakiAmber.copy(alpha = 0.5f)
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isOnline && !state.settings.offlineOnlyMode) {
                                                Icons.Default.AutoAwesome
                                            } else {
                                                Icons.Default.OfflineBolt
                                            },
                                            contentDescription = null,
                                            tint = if (state.isOnline && !state.settings.offlineOnlyMode) {
                                                ZakiCyan
                                            } else {
                                                ZakiAmber
                                            },
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (state.isOnline && !state.settings.offlineOnlyMode) {
                                                "محلي + ذكاء"
                                            } else {
                                                "محلي بدون نت"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MidnightSurfaceVariant.copy(alpha = 0.9f),
                                border = BorderStroke(
                                    1.dp,
                                    if (state.voice.isServiceRunning) ZakiCyan.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Hearing,
                                            contentDescription = null,
                                            tint = if (state.voice.isServiceRunning) ZakiCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Column {
                                            Text(
                                                text = if (state.voice.isServiceRunning) {
                                                    "الاستماع التلقائي بدون لمس مفعّل"
                                                } else {
                                                    "تفعيل الاستماع المستمر «${state.settings.wakeWord}»"
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "يستجيب لندائك في الخلفية وعند ورود المكالمات",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = state.voice.isServiceRunning,
                                        onCheckedChange = onToggleHandsFree,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = ObsidianBg,
                                            checkedTrackColor = ZakiCyan
                                        ),
                                        modifier = Modifier.testTag("hands_free_switch")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Live Incoming Call Banner (visible when ringing)
            item {
                AnimatedVisibility(
                    visible = state.callSnapshot.status == LiveCallStatus.RINGING,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.dp, ZakiAmber)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhoneInTalk,
                                    contentDescription = null,
                                    tint = ZakiAmber
                                )
                                Column {
                                    Text(
                                        text = "مكالمة واردة الآن",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ZakiAmber
                                    )
                                    val callerLabel = state.callSnapshot.callerDisplayName
                                        ?: state.callSnapshot.incomingNumber
                                        ?: "رقم غير معروف"
                                    Text(
                                        text = callerLabel,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onAnswerCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = ZakiCyan),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("answer_call_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("رد على المكالمة", color = ObsidianBg)
                                }
                                OutlinedButton(
                                    onClick = onRejectCall,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reject_call_button")
                                ) {
                                    Icon(
                                        Icons.Default.CallEnd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("رفض", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Central Interactive Acoustic Orb + Live Transcript / Status
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AcousticOrb(
                        listeningMode = state.voice.listeningMode,
                        rmsLevel = state.voice.rmsLevel,
                        onClick = onToggleOrb
                    )

                    val modeCaption = when (state.voice.listeningMode) {
                        ListeningMode.IDLE -> "اضغط للتحدث أو فعّل الاستماع المستمر «${state.settings.wakeWord}»"
                        ListeningMode.WAKE_STANDBY -> "في انتظار ندائك: قل «${state.settings.wakeWord}» ثم أمرك"
                        ListeningMode.ACTIVE_LISTENING -> "أستمع إليك الآن… تفضل بأمرك"
                        ListeningMode.PROCESSING -> "جاري تنفيذ طلبك…"
                        ListeningMode.SPEAKING -> "ذكي يتحدث الآن…"
                    }

                    Text(
                        text = modeCaption,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.voice.listeningMode == ListeningMode.ACTIVE_LISTENING) {
                            ZakiCyan
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textAlign = TextAlign.Center
                    )

                    if (state.voice.partialTranscript.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MidnightElevated
                        ) {
                            Text(
                                text = "«${state.voice.partialTranscript}»",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ZakiCyan,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            // 4. Error / Missing Permission Prompt if needed
            val displayError = state.voice.lastErrorMessage?.takeIf { it.isNotBlank() }
                ?: state.cloudErrorMessage?.takeIf { it.isNotBlank() }
            if (!displayError.isNullOrBlank()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = displayError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            if (!state.voice.lastErrorMessage.isNullOrBlank() && state.permissionItems.any { !it.isGranted }) {
                                FilledTonalButton(
                                    onClick = onRequestMissingPermissions,
                                    modifier = Modifier.testTag("grant_missing_perms_inline")
                                ) {
                                    Text("منح الأذونات")
                                }
                            } else {
                                FilledTonalButton(onClick = onDismissError) {
                                    Text("حسناً")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Latest Assistant Reply Card
            val activeReply = state.voice.streamingAiReply.ifBlank { state.voice.lastStatusReply }
            if (activeReply.isNotBlank()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MidnightSurfaceVariant),
                        border = BorderStroke(1.dp, ZakiCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("latest_reply_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (state.voice.lastHeardText.isNotBlank()) {
                                Text(
                                    text = "أمرك: ${state.voice.lastHeardText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = activeReply,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 6. One-Tap Quick Voice Command Chips (100% Offline Demos)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "أوامر محلية سريعة (تعمل بدون إنترنت):",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickCommands = listOf(
                            "يا ذكي افتح الواتس",
                            "يا ذكي من المتصل",
                            "يا ذكي رد على المكالمة",
                            "يا ذكي شغل الكشاف",
                            "يا ذكي كم الساعة",
                            "يا ذكي كم البطارية"
                        )
                        quickCommands.forEachIndexed { idx, cmd ->
                            AssistChip(
                                onClick = { onSendCommand(cmd) },
                                label = { Text(cmd, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (cmd.contains("كشاف")) Icons.Default.FlashlightOn else Icons.Default.OfflineBolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = ZakiCyan
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MidnightSurface,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("quick_cmd_chip_$idx")
                            )
                        }
                    }
                }
            }

            // 7. Recent Command History
            if (state.logs.isNotEmpty()) {
                item {
                    Text(
                        text = "السجل الأخير",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(state.logs.take(6), key = { it.id }) { log ->
                    CommandLogRow(log = log)
                }
            } else {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MidnightSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = ZakiCyan,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "جرب قول «يا ذكي افتح الواتس» أو «يا ذكي من المتصل»",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Bottom Command Input Bar (works alongside hands-free voice)
        Surface(
            color = MidnightSurface,
            tonalElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.hint_command_input),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZakiCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSendCommand(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendCommand(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ZakiCyan)
                        .testTag("send_command_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send_command),
                        tint = ObsidianBg
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandLogRow(log: FirestoreCommandLog) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MidnightSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.userQuery,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (log.offlineLocal) {
                        ZakiCyan.copy(alpha = 0.14f)
                    } else {
                        ZakiAmber.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = if (log.offlineLocal) "محلي • ${log.actionCategory}" else "AI • ${log.actionCategory}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (log.offlineLocal) ZakiCyan else ZakiAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = log.assistantReply,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
