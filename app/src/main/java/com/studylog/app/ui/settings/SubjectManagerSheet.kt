package com.studylog.app.ui.settings

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.studylog.app.data.local.entity.SubjectEntity
import com.studylog.app.data.wallpaper.WallpaperStorage
import com.studylog.app.ui.common.SubjectBannerImage
import com.studylog.app.ui.common.SubjectBannerPicker
import com.studylog.app.ui.common.SubjectBanners
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectManagerSheet(
    subjects: List<SubjectEntity>,
    onAddSubject: (String, Long, String) -> Unit,
    onUpdateSubject: (SubjectEntity) -> Unit,
    onSetArchived: (SubjectEntity, Boolean) -> Unit,
    onCountSessionsForSubject: suspend (Long) -> Int,
    onDeleteSubject: (SubjectEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SubjectEntity?>(null) }
    var pendingDeleteCount by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("科目与标签管理", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showCreateDialog = true }, shape = RoundedCornerShape(50)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("新建科目")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "自定义每个科目的横版卡片画作，支持归档或彻底删除",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (subjects.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "当前暂无科目标签，点击右上角「新建科目」添加吧",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(subjects, key = { it.id }) { subject ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (subject.isArchived) 0.6f else 1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SubjectBannerImage(
                                    bannerKey = subject.iconKey,
                                    subjectId = subject.id,
                                    modifier = Modifier
                                        .size(width = 62.dp, height = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                    if (subject.isArchived) {
                                        Text(
                                            "已归档",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { editingSubject = subject }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "编辑", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onSetArchived(subject, !subject.isArchived) }) {
                                    Icon(
                                        imageVector = if (subject.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                        contentDescription = if (subject.isArchived) "恢复" else "归档",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            pendingDeleteCount = onCountSessionsForSubject(subject.id)
                                            pendingDelete = subject
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除科目",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        SubjectBannerEditorDialog(
            initial = null,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, colorArgb, bannerKey ->
                onAddSubject(name, colorArgb, bannerKey)
                showCreateDialog = false
            }
        )
    }

    editingSubject?.let { target ->
        SubjectBannerEditorDialog(
            initial = target,
            onDismiss = { editingSubject = null },
            onConfirm = { name, colorArgb, bannerKey ->
                onUpdateSubject(target.copy(name = name, colorArgb = colorArgb, iconKey = bannerKey))
                editingSubject = null
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除科目「${target.name}」？") },
            text = {
                Text(
                    if (pendingDeleteCount > 0) {
                        "该科目下共有 $pendingDeleteCount 条历史学习记录。\n\n• 确认删除：彻底删除该科目及其名下全部记录（不可恢复）\n• 如需保留历史统计，可选择「归档」"
                    } else {
                        "确认永久删除科目「${target.name}」吗？"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSubject(target)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
fun SubjectBannerEditorDialog(
    initial: SubjectEntity?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorArgb: Long, bannerKey: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultPreset = remember(initial) {
        if (initial != null) SubjectBanners.resolvePreset(initial.iconKey, initial.id)
        else SubjectBanners.presets.random()
    }
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var bannerKey by remember(initial) {
        mutableStateOf(
            if (initial != null && SubjectBanners.isCustomPath(initial.iconKey)) initial.iconKey
            else defaultPreset.key
        )
    }
    var accentArgb by remember(initial) {
        mutableStateOf(initial?.colorArgb ?: defaultPreset.accentArgb)
    }
    var uploadError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新建科目标签" else "编辑科目标签") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("科目名称") },
                    placeholder = { Text("例如：高等数学、考研英语") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SubjectBannerPicker(
                    selectedKey = bannerKey,
                    onSelectPreset = { preset ->
                        bannerKey = preset.key
                        accentArgb = preset.accentArgb
                        uploadError = null
                    },
                    onPickCustomUri = { uri: Uri ->
                        scope.launch {
                            WallpaperStorage.saveSubjectBannerFromUri(context, uri)
                                .onSuccess { savedPath ->
                                    bannerKey = SubjectBanners.toCustomKey(savedPath)
                                    uploadError = null
                                }
                                .onFailure { err ->
                                    uploadError = "图片读取失败：${err.message}"
                                }
                        }
                    }
                )

                uploadError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), accentArgb, bannerKey) },
                enabled = name.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
