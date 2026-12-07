package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.FirestoreCustomShortcut
import com.example.local.InstalledAppInfo
import com.example.ui.ZakiMainUiState
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ZakiAmber
import com.example.ui.theme.ZakiCyan

private data class CommandTemplate(
    val title: String,
    val examplePhrase: String,
    val description: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineCommandsScreen(
    state: ZakiMainUiState,
    onExecuteCommand: (String) -> Unit,
    onAddShortcut: (String, InstalledAppInfo) -> Unit,
    onDeleteShortcut: (FirestoreCustomShortcut) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    val templates = remember {
        listOf(
            CommandTemplate(
                title = "فتح التطبيقات بدون نت",
                examplePhrase = "يا ذكي افتح الواتس",
                description = "يفتح أي تطبيق مثبت مثل: الواتس، اليوتيوب، تليجرام، الكاميرا، الإعدادات",
                icon = Icons.Default.Apps
            ),
            CommandTemplate(
                title = "معرفة هوية المتصل",
                examplePhrase = "يا ذكي من المتصل",
                description = "يقرأ اسم المتصل أو رقمه بصوت عالٍ أثناء الرنين أو لآخر مكالمة",
                icon = Icons.Default.Call
            ),
            CommandTemplate(
                title = "الرد أو الرفض بدون لمس",
                examplePhrase = "يا ذكي رد على المكالمة",
                description = "يرد على المكالمة الواردة أو يرفضها («ارفض المكالمة») أو يشغل السبيكر",
                icon = Icons.Default.Call
            ),
            CommandTemplate(
                title = "التحكم في الكشاف والصوت",
                examplePhrase = "يا ذكي شغل الكشاف",
                description = "شغّل أو أطفئ الكشاف، ارفع أو اخفض الصوت، أو حوّل الهاتف للصامت",
                icon = Icons.Default.FlashlightOn
            )
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الأوامر المحلية (بدون إنترنت)",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "جميع هذه الأوامر تنفّذ فوراً على جهازك دون اتصال",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ZakiCyan),
                    modifier = Modifier.testTag("add_shortcut_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = ObsidianBg)
                    Spacer(Modifier.width(4.dp))
                    Text("اختصار جديد", color = ObsidianBg)
                }
            }
        }

        items(templates) { tpl ->
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MidnightSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExecuteCommand(tpl.examplePhrase) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ZakiCyan.copy(alpha = 0.14f),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(
                            imageVector = tpl.icon,
                            contentDescription = null,
                            tint = ZakiCyan,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tpl.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "قل: «${tpl.examplePhrase}»",
                            style = MaterialTheme.typography.labelLarge,
                            color = ZakiCyan
                        )
                        Text(
                            text = tpl.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onExecuteCommand(tpl.examplePhrase) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "تجربة الأمر",
                            tint = ZakiAmber
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "اختصاراتي الصوتية المخصصة",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (state.shortcuts.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MidnightSurfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.OfflineBolt, contentDescription = null, tint = ZakiAmber)
                        Text(
                            text = "لم تضف اختصارات مخصصة بعد. يمكنك ربط أي عبارة مثل «افتح شغلي» بأي تطبيق مثبت.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(state.shortcuts, key = { it.id }) { shortcut ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MidnightSurfaceVariant),
                    border = BorderStroke(1.dp, ZakiCyan.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "«${shortcut.triggerPhrase}»",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZakiCyan
                            )
                            Text(
                                text = "يفتح: ${shortcut.targetAppName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { onExecuteCommand(shortcut.triggerPhrase) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "تشغيل", tint = ZakiCyan)
                            }
                            IconButton(
                                onClick = { onDeleteShortcut(shortcut) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "حذف الاختصار",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.logs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "سجل الأوامر (${state.logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Text("مسح السجل")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddShortcutDialog(
            installedApps = state.installedApps,
            onDismiss = { showAddDialog = false },
            onSave = { phrase, app ->
                onAddShortcut(phrase, app)
                showAddDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddShortcutDialog(
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (String, InstalledAppInfo) -> Unit
) {
    var phrase by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf(installedApps.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة اختصار صوتي محلي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    label = { Text("العبارة الصوتية (مثلاً: افتح شغلي)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_phrase_input")
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedApp?.label ?: "لا توجد تطبيقات متاحة",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("التطبيق المستهدف") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        installedApps.forEach { app ->
                            DropdownMenuItem(
                                text = { Text(app.label) },
                                onClick = {
                                    selectedApp = app
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedApp
                    if (phrase.isNotBlank() && target != null) {
                        onSave(phrase, target)
                    }
                },
                enabled = phrase.isNotBlank() && selectedApp != null,
                modifier = Modifier.testTag("save_shortcut_confirm")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
