package com.notes.notes.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notes.notes.data.FileHit
import com.notes.notes.ui.FileLibrary
import com.notes.notes.ui.LibraryPanel
import com.notes.notes.ui.components.*

@Composable
internal fun FileLibraryPanel(library: FileLibrary) {
    val state by library.panel.collectAsStateWithLifecycle()
    val panel = state ?: return
    var target by remember { mutableStateOf<FileHit?>(null) }
    if (panel.searching) {
        SearchWindow(panel, library)
    } else {
        NotesModalBottomSheet(
            onDismissRequest = library::dismiss,
            scrollBody = false,
            allowDismiss = !panel.busy,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                Text(notesLabel("回收站", "Trash"), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
                if (panel.trash.files.isNotEmpty()) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(enabled = !panel.busy, onClick = { library.askAll(false) }) {
                            Text(notesLabel("全部恢复", "Restore all"))
                        }
                        TextButton(enabled = !panel.busy, onClick = { library.askAll(true) }) {
                            Text(notesLabel("清空回收站", "Empty Trash"), color = coralInk())
                        }
                    }
                }
                Results(panel, library, trash = true, ask = { target = it })
            }
        }
    }

    panel.confirmation?.let { pending ->
        val count = pending.summary.count
        val title = if (pending.purge) notesLabel("清空回收站", "Empty Trash") else notesLabel("全部恢复", "Restore all")
        NotesAlertDialog(
            onDismissRequest = library::dismissConfirmation,
            title = { Text(title) },
            text = {
                Text(if (pending.purge) notesLabel(
                    "将永久删除回收站内全部 $count 个文件，包括未加载的文件。此操作无法撤销。",
                    "Permanently delete all $count files in Trash, including those not yet loaded? This cannot be undone.",
                ) else notesLabel(
                    "将恢复回收站内全部 $count 个文件。缺失的目录会自动重建，同名文件会自动重命名。",
                    "Restore all $count files in Trash? Missing folders will be recreated and conflicting files renamed.",
                ))
            },
            dismissButton = { TextButton(onClick = library::dismissConfirmation) { Text(notesLabel("取消", "Cancel")) } },
            confirmButton = {
                TextButton(onClick = library::confirmAll) {
                    Text(title, color = if (pending.purge) coralInk() else MaterialTheme.colorScheme.primary)
                }
            },
        )
    }

    target?.let { item ->
        NotesAlertDialog(
            onDismissRequest = { target = null },
            title = { Text(notesLabel("彻底删除", "Delete forever")) },
            text = {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(item.originalPath, style = MaterialTheme.typography.bodySmall)
                Text(item.deletedAt, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Text(notesLabel("文件将被永久删除，无法再从回收站恢复。", "This file cannot be recovered from Trash."))
            },
            dismissButton = { TextButton(onClick = { target = null }) { Text(notesLabel("取消", "Cancel")) } },
            confirmButton = {
                TextButton(onClick = { target = null; library.purge(item) }) {
                    Text(notesLabel("彻底删除", "Delete forever"), color = coralInk())
                }
            },
        )
    }
}

@Composable
private fun SearchWindow(panel: LibraryPanel, library: FileLibrary) {
    var trash by rememberSaveable { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    Dialog(
        onDismissRequest = library::dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val focus = LocalFocusManager.current
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                enabled = !panel.busy, onClickLabel = notesLabel("关闭", "Close"), onClick = library::dismiss,
            ))
            Column(
                Modifier.widthIn(max = 660.dp).fillMaxWidth().heightIn(max = 680.dp)
                    .notesGlass(GlassRole.Sheet, RoundedCornerShape(28.dp))
                    .blockPointerPassthrough().padding(10.dp),
            ) {
                TextField(
                    value = panel.query, onValueChange = { trash = false; library.search(it) },
                    modifier = Modifier.fillMaxWidth().focusRequester(requester),
                    singleLine = true, readOnly = panel.busy, shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    placeholder = { Text(notesLabel("搜索文件和目录", "Files and folders")) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = library::dismiss, enabled = !panel.busy) {
                            Icon(Icons.Outlined.Close, notesLabel("关闭", "Close"))
                        }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
                if (panel.query.isNotBlank()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                        listOf(false, true).forEach { tab ->
                            val group = if (tab) panel.trash else panel.active
                            val label = if (tab) notesLabel("回收站", "Trash") else notesLabel("网盘", "My drive")
                            val suffix = when {
                                group.loading -> " …"
                                group.error.isNotBlank() -> " !"
                                group.next.isNotEmpty() -> " ${group.files.size}+"
                                else -> " ${group.files.size}"
                            }
                            FilterChip(
                                selected = trash == tab, enabled = !panel.busy,
                                onClick = { trash = tab; focus.clearFocus() },
                                label = { Text(label + suffix) },
                            )
                        }
                    }
                    key(panel.query, trash) { Results(panel, library, trash) }
                }
            }
        }
        LaunchedEffect(Unit) { requester.requestFocus() }
    }
}

@Composable
private fun ColumnScope.Results(
    panel: LibraryPanel,
    library: FileLibrary,
    trash: Boolean,
    ask: ((FileHit) -> Unit)? = null,
) {
    val group = if (trash) panel.trash else panel.active
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val list = rememberLazyListState()
    if (panel.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
        state = list,
        contentPadding = PaddingValues(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (panel.notice.isNotEmpty()) item {
            Text(panel.notice, Modifier.padding(8.dp), color = MaterialTheme.colorScheme.error)
        }
        items(group.files, key = { it.key }) { item ->
            val open = { library.openItem(item) }
            MattePanel(onClick = if (trash || panel.busy) null else open) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (item.directory) Icon(Icons.Outlined.Folder, notesLabel("目录", "Folder"),
                            tint = MaterialTheme.colorScheme.primary)
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                    }
                    if (item.fuzzy) Text(notesLabel("模糊匹配", "Fuzzy match"),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    if (trash) {
                        Text(notesLabel("原路径  ", "Original  ") + item.originalPath, color = muted,
                            style = MaterialTheme.typography.bodySmall)
                        if (item.path != item.originalPath) {
                            Text(notesLabel("恢复至  ", "Restore to  ") + item.path, color = muted,
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Text(item.deletedAt, color = muted, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(item.path, color = muted, style = MaterialTheme.typography.bodySmall)
                    }
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = open, enabled = !panel.busy) {
                            Text(when {
                                trash -> notesLabel("恢复并定位", "Restore & locate")
                                item.directory -> notesLabel("打开", "Open")
                                else -> notesLabel("定位", "Locate")
                            })
                        }
                        if (ask != null) {
                            TextButton(onClick = { ask(item) }, enabled = !panel.busy) {
                                Text(notesLabel("彻底删除", "Delete forever"), color = coralInk())
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    group.loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    group.error.isNotEmpty() -> {
                        Text(group.error, color = muted)
                        TextButton(onClick = { library.load(trash) }) { Text(notesLabel("重试", "Retry")) }
                    }
                    group.next.isNotEmpty() -> TextButton(onClick = { library.load(trash) }, enabled = !panel.busy) {
                        Text(notesLabel("加载更多", "Load more"))
                    }
                    group.files.isEmpty() -> Text(if (panel.searching) notesLabel("没有匹配的项目", "No matches")
                        else notesLabel("回收站为空", "Trash is empty"), color = muted)
                }
            }
        }
    }
}
