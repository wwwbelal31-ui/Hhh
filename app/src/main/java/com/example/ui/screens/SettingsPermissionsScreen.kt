package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.PermissionStatusItem
import com.example.ui.ZakiMainUiState
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ZakiAmber
import com.example.ui.theme.ZakiCyan

@Composable
fun SettingsPermissionsScreen(
    state: ZakiMainUiState,
    onUpdateWakeWord: (String) -> Unit,
    onToggleAutoAnnounceCaller: (Boolean) -> Unit,
    onToggleSpeakResponses: (Boolean) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onRequestPermissions: (List<String>) -> Unit,
    onRequestAllMissing: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var wakeWordDraft by rememberSaveable(state.settings.wakeWord) {
        mutableStateOf(state.settings.wakeWord)
    }

    val missingCount = state.permissionItems.count { !it.isGranted }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "إعدادات الصوت والصلاحيات",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Google Account & Cloud Sync status card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                border = BorderStroke(1.dp, ZakiCyan.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = ZakiCyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.userDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (state.userEmail.isNotBlank()) {
                            Text(
                                text = state.userEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "المزامنة السحابية مفعّلة",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZakiCyan
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("خروج")
                    }
                }
            }
        }

        // Wake word customization
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "كلمة التنبيه الصوتية",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = wakeWordDraft,
                            onValueChange = { wakeWordDraft = it },
                            label = { Text("النداء (الافتراضي: يا ذكي)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wake_word_input")
                        )
                        Button(
                            onClick = { onUpdateWakeWord(wakeWordDraft) },
                            colors = ButtonDefaults.buttonColors(containerColor = ZakiCyan),
                            modifier = Modifier.testTag("save_wake_word_button")
                        ) {
                            Text("حفظ", color = ObsidianBg)
                        }
                    }

                    SettingSwitchRow(
                        title = "نطق اسم المتصل تلقائياً عند الرنين",
                        subtitle = "يخبرك «ذكي» باسم المتصل فور رنين الهاتف بدون لمسه",
                        checked = state.settings.autoAnnounceCaller,
                        onCheckedChange = onToggleAutoAnnounceCaller,
                        testTag = "auto_announce_switch"
                    )

                    SettingSwitchRow(
                        title = "قراءة ردود «ذكي» صوتياً",
                        subtitle = "تشغيل الرد الصوتي العربي بعد تنفيذ أي أمر",
                        checked = state.settings.speakResponses,
                        onCheckedChange = onToggleSpeakResponses,
                        testTag = "speak_responses_switch"
                    )

                    SettingSwitchRow(
                        title = "وضع التحكم المحلي فقط (بدون نت دائماً)",
                        subtitle = "تعطيل استفسارات الذكاء الاصطناعي السحابي والاكتفاء بالأوامر المحلية",
                        checked = state.settings.offlineOnlyMode,
                        onCheckedChange = onToggleOfflineOnly,
                        testTag = "offline_only_switch"
                    )
                }
            }
        }

        // Permissions readiness header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = ZakiCyan)
                    Text(
                        text = "صلاحيات التحكم بالهاتف",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (missingCount > 0) {
                    Button(
                        onClick = onRequestAllMissing,
                        colors = ButtonDefaults.buttonColors(containerColor = ZakiAmber),
                        modifier = Modifier.testTag("grant_all_permissions_button")
                    ) {
                        Text("منح الكل ($missingCount)", color = ObsidianBg)
                    }
                }
            }
        }

        items(state.permissionItems, key = { it.id }) { item ->
            PermissionCard(
                item = item,
                onRequest = { onRequestPermissions(item.permissions) }
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ZakiCyan
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PermissionCard(
    item: PermissionStatusItem,
    onRequest: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (item.isGranted) MidnightSurface else MidnightSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (item.isGranted) ZakiCyan.copy(alpha = 0.35f) else ZakiAmber.copy(alpha = 0.6f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (item.isGranted) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                contentDescription = null,
                tint = if (item.isGranted) ZakiCyan else ZakiAmber,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.isGranted) {
                OutlinedButton(
                    onClick = onRequest,
                    border = BorderStroke(1.dp, ZakiAmber),
                    modifier = Modifier.testTag("grant_perm_${item.id}")
                ) {
                    Text("تفعيل", color = ZakiAmber)
                }
            }
        }
    }
}
