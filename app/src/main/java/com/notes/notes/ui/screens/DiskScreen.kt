@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.notes.notes.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notes.notes.core.AppLanguage
import com.notes.notes.core.AppStrings
import com.notes.notes.core.AppTab
import com.notes.notes.core.DirectoryEntry
import com.notes.notes.core.DownloadDrawerIndicator
import com.notes.notes.core.DownloadPhase
import com.notes.notes.core.DownloadRingMode
import com.notes.notes.core.DownloadRingState
import com.notes.notes.core.DownloadedFileEntry
import com.notes.notes.core.FileEntry
import com.notes.notes.core.NotesUiState
import com.notes.notes.core.SortDirection
import com.notes.notes.core.SortKey
import com.notes.notes.core.UploadCandidate
import com.notes.notes.core.UploadPhase
import com.notes.notes.core.UploadTransferEntry
import com.notes.notes.core.label
import com.notes.notes.core.stringsFor
import com.notes.notes.ui.NotesAppViewModel
import com.notes.notes.ui.components.ActionChip
import com.notes.notes.ui.components.BreadcrumbBar
import com.notes.notes.ui.components.ChipProgressRing
import com.notes.notes.ui.components.ChoiceRow
import com.notes.notes.ui.components.DirectoryPlaceholder
import com.notes.notes.ui.components.FloatingToolbar
import com.notes.notes.ui.components.IconTile
import com.notes.notes.ui.components.InfoPill
import com.notes.notes.ui.components.LoadingCard
import com.notes.notes.ui.components.LocalHighContrast
import com.notes.notes.ui.components.LoginReminderCard
import com.notes.notes.ui.components.MattePanel
import com.notes.notes.ui.components.NotesAlertDialog
import com.notes.notes.ui.components.NotesConfirmationSheet
import com.notes.notes.ui.components.NotesField
import com.notes.notes.ui.components.NotesGroupShape
import com.notes.notes.ui.components.NotesModalBottomSheet
import com.notes.notes.ui.components.NotesPage
import com.notes.notes.ui.components.RowActionButton
import com.notes.notes.ui.components.ScreenHeader
import com.notes.notes.ui.components.SectionDivider
import com.notes.notes.ui.components.SectionListCard
import com.notes.notes.ui.components.SectionRow
import com.notes.notes.ui.components.StatusCard
import com.notes.notes.ui.components.coralInk
import com.notes.notes.ui.components.isLandscapeWindow
import com.notes.notes.ui.components.matteGroup
import com.notes.notes.ui.components.notesFeedback
import com.notes.notes.ui.components.notesLabel
import com.notes.notes.ui.components.themeModeIcon
import com.notes.notes.ui.theme.LocalNotesExtraColors
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun DiskScreen(
    uiState: NotesUiState,
    viewModel: NotesAppViewModel,
    contentBottomPadding: Dp,
) {
    val strings = stringsFor(uiState.settings.language)
    val context = androidx.compose.ui.platform.LocalContext.current
    val listState = rememberLazyListState()
    val landscape = isLandscapeWindow()
    val location = uiState.disk.location
    LaunchedEffect(location) {
        if (location == null) return@LaunchedEffect
        val index = if (location.directory) uiState.disk.directories.indexOfFirst { it.id == location.id }
            else uiState.disk.files.indexOfFirst { it.id == location.id }
        if (index >= 0) {
            listState.scrollToItem(if (location.directory) index else uiState.disk.directories.size + index)
            kotlinx.coroutines.delay(3200)
        }
        viewModel.clearLocation(location)
    }
    var sortSheetVisible by rememberSaveable { mutableStateOf(false) }
    var uploadSheetVisible by rememberSaveable { mutableStateOf(false) }
    var downloadTransfersSheetVisible by rememberSaveable { mutableStateOf(false) }
    var downloadedFilesSheetVisible by rememberSaveable { mutableStateOf(false) }
    var createFolderDraft by rememberSaveable(uiState.session.username) { mutableStateOf("") }
    var renameDirectoryTarget by remember(uiState.session) { mutableStateOf<DirectoryEntry?>(null) }
    var renameFileTarget by remember(uiState.session) { mutableStateOf<FileEntry?>(null) }
    var deleteDirectoryTarget by remember(uiState.session) { mutableStateOf<DirectoryEntry?>(null) }
    val files = uiState.disk.files
    val parent = uiState.disk.paths.lastOrNull()?.id
    var deleteFiles by remember(uiState.session, parent, files) { mutableStateOf<List<FileEntry>?>(null) }
    var selection by remember(uiState.session, parent, files) { mutableStateOf<Set<Long>?>(null) }
    val selecting = selection != null
    val chosen = selection.orEmpty()
    fun selectedFiles() = files.filter { it.id in chosen }
    BackHandler(enabled = selecting && uiState.currentTab == AppTab.DISK) { selection = null }
    var deleteDownloadedFileTarget by remember { mutableStateOf<DownloadedFileEntry?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var cancelTransferTarget by remember { mutableStateOf<CancelTransferTarget?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val candidates = uris.mapNotNull { uri -> resolveUploadCandidate(context, uri) }
        viewModel.chooseUploadCandidates(candidates)
    }

    LaunchedEffect(uiState.disk.downloadTransfers.isEmpty()) {
        if (uiState.disk.downloadTransfers.isEmpty()) {
            downloadTransfersSheetVisible = false
        }
    }

    val viewportPaddingKey = remember(
        uiState.session.isLoggedIn,
        uiState.disk.isLoading,
        uiState.disk.errorMessage,
        uiState.disk.statusMessage,
        uiState.disk.paths.size,
        uiState.disk.directories.size,
        uiState.disk.files.size,
    ) {
        DiskViewportPaddingKey(
            isLoggedIn = uiState.session.isLoggedIn,
            isLoading = uiState.disk.isLoading,
            errorMessage = uiState.disk.errorMessage,
            statusMessage = uiState.disk.statusMessage,
            pathCount = uiState.disk.paths.size,
            directoryCount = uiState.disk.directories.size,
            fileCount = uiState.disk.files.size,
        )
    }

    NotesPage(
        active = uiState.currentTab == AppTab.DISK,
        headerAtStart = landscape,
        header = {
            val titleBar = @Composable {
                ScreenHeader(title = strings.nav.disk) {
                    if (uiState.disk.downloadTransfers.isNotEmpty()) {
                        DownloadTransfersActionChip(
                            ring = uiState.disk.downloadRing,
                            indicator = uiState.disk.downloadDrawerIndicator,
                            language = uiState.settings.language,
                            strings = strings,
                            onClick = {
                                viewModel.clearDownloadDrawerIndicator()
                                downloadTransfersSheetVisible = true
                            },
                        )
                    }
                    ActionChip(
                        icon = Icons.Outlined.Inventory2,
                        contentDescription = notesLabel("已下载文件", "Downloaded files"),
                        onClick = {
                            downloadedFilesSheetVisible = true
                            viewModel.loadDownloadedFiles()
                        },
                    )
                    ActionChip(
                        icon = themeModeIcon(uiState.settings.theme.mode),
                        contentDescription = strings.theme.mode,
                        stateDescription = uiState.settings.theme.mode.label(strings),
                        onClick = viewModel::toggleThemeMode,
                    )
                }
            }
            val controls = @Composable {
                FloatingToolbar(Modifier.fillMaxWidth(), outline = NotesGroupShape) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (uiState.disk.movingToTrash) {
                            Text(notesLabel("正在移入回收站…", "Moving to Trash…"),
                                modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                        } else if (selecting) {
                            Text(notesLabel("已选 ${chosen.size} 个文件", "Selected files · ${chosen.size}"),
                                modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                        } else BreadcrumbBar(
                            paths = uiState.disk.paths,
                            rootLabel = strings.fileDisk.root,
                            onOpenRoot = viewModel::openRootDirectory,
                            onPathClick = viewModel::jumpToPath,
                        )
                        if (uiState.disk.movingToTrash) {
                            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selecting) {
                                    val all = chosen.size == files.size
                                    TextButton(onClick = { selection = if (all) emptySet() else files.mapTo(hashSetOf()) { it.id } }) {
                                        Text(if (all) notesLabel("取消全选", "Deselect all") else notesLabel("全选", "Select all"))
                                    }
                                    RowActionButton(Icons.Outlined.Download, {
                                        viewModel.downloadFiles(selectedFiles())
                                        selection = null
                                    }, notesLabel("批量下载", "Download selected"),
                                        enabled = chosen.isNotEmpty() && !uiState.disk.transferActionBusy)
                                    RowActionButton(Icons.Outlined.DeleteOutline, { deleteFiles = selectedFiles() },
                                        notesLabel("移至回收站", "Move to Trash"), enabled = chosen.isNotEmpty(), danger = true)
                                    ActionChip(Icons.Outlined.Close, { selection = null }, strings.common.cancel)
                                } else {
                                    ActionChip(Icons.Outlined.UploadFile, { uploadSheetVisible = true }, strings.fileDisk.openUploadDialog)
                                    ActionChip(Icons.Outlined.Search, {
                                        if (uiState.session.isLoggedIn) viewModel.library.open(true)
                                        else viewModel.setCurrentTab(AppTab.ACCOUNT)
                                    }, notesLabel("搜索文件和目录", "Search files and folders"))
                                    if (files.isNotEmpty()) {
                                        ActionChip(Icons.Outlined.CheckBox, { selection = emptySet() },
                                            notesLabel("多选文件", "Select files"))
                                    }
                                    ActionChip(Icons.Outlined.SwapVert, { sortSheetVisible = true }, strings.fileDisk.sortOptionsTitle)
                                    ActionChip(Icons.Outlined.DeleteOutline, {
                                        if (uiState.session.isLoggedIn) viewModel.library.open(false)
                                        else viewModel.setCurrentTab(AppTab.ACCOUNT)
                                    }, notesLabel("回收站", "Trash"))
                                    ActionChip(Icons.Outlined.Refresh, viewModel::refreshCurrentDirectory, strings.fileDisk.refreshDirectory)
                                }
                            }
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (!landscape && (maxWidth >= 600.dp || (maxHeight < 440.dp && maxWidth >= 520.dp))) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(.44f)) { titleBar() }
                        Box(Modifier.weight(.56f)) { controls() }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        titleBar()
                        controls()
                    }
                }
            }
        },
    ) { topInset ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val viewportExtension = if (landscape) 0.dp else rememberLazyViewportExtensionPadding(
                listState = listState,
                viewportHeight = (maxHeight - topInset).coerceAtLeast(0.dp),
                contentKey = viewportPaddingKey,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topInset,
                    bottom = contentBottomPadding + viewportExtension,
                ),
                verticalArrangement = Arrangement.Top,
            ) {
                if (!uiState.session.isLoggedIn) {

                    item(
                        key = "disk-login-reminder",
                    ) {
                        LoginReminderCard(
                            message =
                                strings.auth.loginFirst,
                            actionLabel =
                                strings.common.login,
                            onAction = {
                                viewModel.setCurrentTab(
                                    AppTab.ACCOUNT
                                )
                            },
                        )
                    }
                } else if (!uiState.disk.movingToTrash) {
                    when {
                        uiState.disk.errorMessage
                            .isNotBlank() -> {

                            item(
                                key = "disk-error",
                            ) {
                                StatusCard(
                                    title =
                                        strings.fileDisk
                                            .directoryLoadFailed,
                                    body =
                                        uiState.disk.errorMessage,
                                    actionLabel =
                                        strings.common.retry,
                                    onAction =
                                        viewModel::
                                        refreshCurrentDirectory,
                                )
                            }
                        }

                        uiState.disk.isLoading -> {

                            item(
                                key = "disk-loading",
                            ) {
                                DirectoryPlaceholder(
                                    strings.fileDisk
                                        .directoryLoading
                                )
                            }
                        }

                        uiState.disk.statusMessage
                            .isNotBlank() &&
                                uiState.disk.directories
                                    .isEmpty() &&
                                uiState.disk.files
                                    .isEmpty() -> {

                            item(
                                key = "disk-empty",
                            ) {
                                StatusCard(
                                    title =
                                        strings.fileDisk
                                            .directoryEmpty,
                                    body =
                                        strings.reading
                                            .refreshHint,
                                )
                            }
                        }
                    }

                    val hasEntries =
                        !uiState.disk.isLoading &&
                                (
                                        uiState.disk.directories
                                            .isNotEmpty() ||
                                                uiState.disk.files
                                                    .isNotEmpty()
                                        )

                    if (hasEntries) {

                        val directoryCount =
                            uiState.disk.directories.size

                        val totalEntryCount =
                            directoryCount +
                                    uiState.disk.files.size

                        itemsIndexed(
                            items =
                                uiState.disk.directories,
                            key = {
                                    _,
                                    directory,
                                ->
                                "directory-${directory.id}"
                            },
                            contentType = {
                                    _,
                                    _,
                                ->
                                "disk-directory"
                            },
                        ) {
                                index,
                                directory,
                            ->

                            DiskLazyEntryContainer(
                                globalIndex = index,
                                totalCount =
                                    totalEntryCount,
                            ) {
                                DirectoryCard(
                                    directory = directory,
                                    located = location?.directory == true && location.id == directory.id,
                                    selecting = selecting,
                                    onOpen = { viewModel.openDirectory(directory) },
                                    onRename = { renameDirectoryTarget = directory; renameDraft = directory.name },
                                    onDelete = { deleteDirectoryTarget = directory },
                                )
                            }
                        }

                        /*
                         * Files continue directly after directories in the same
                         * visual card, but are independently lazy.
                         */
                        itemsIndexed(
                            items =
                                uiState.disk.files,
                            key = {
                                    _,
                                    file,
                                ->
                                "file-${file.id}"
                            },
                            contentType = {
                                    _,
                                    _,
                                ->
                                "disk-file"
                            },
                        ) {
                                index,
                                file,
                            ->

                            val globalIndex =
                                directoryCount +
                                        index

                            DiskLazyEntryContainer(
                                globalIndex =
                                    globalIndex,
                                totalCount =
                                    totalEntryCount,
                            ) {
                                FileCard(
                                    file = file, selecting = selecting,
                                    selected = when {
                                        selecting -> file.id in chosen
                                        location != null -> !location.directory && location.id == file.id
                                        else -> uiState.reading.selectedFile?.id == file.id
                                    },
                                    onSelect = {
                                        if (!selecting) viewModel.selectReadingFile(file)
                                        else selection = if (file.id in chosen) chosen - file.id else chosen + file.id
                                    },
                                    onLongClick = if (selecting) null else ({ selection = setOf(file.id) }),
                                    onRename = { renameFileTarget = file; renameDraft = file.name },
                                    onDelete = { deleteFiles = listOf(file) },
                                    onDownload = { viewModel.downloadFiles(listOf(file)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.session.isLoggedIn && uiState.currentTab == AppTab.DISK) {
        FileLibraryPanel(viewModel.library)
    }

    if (sortSheetVisible) {
        SortBottomSheet(
            uiState = uiState,
            onDismiss = { sortSheetVisible = false },
            onApply = { key, direction ->
                viewModel.applySort(key, direction)
                sortSheetVisible = false
            },
        )
    }

    if (downloadTransfersSheetVisible) {
        DownloadTransfersBottomSheet(
            uiState = uiState,
            onDismiss = {
                viewModel.clearDownloadDrawerIndicator()
                downloadTransfersSheetVisible = false
            },
            onPauseDownload = viewModel::pauseDownload,
            onResumeDownload = viewModel::resumeDownload,
            onDeleteDownload = viewModel::cancelDownload,
            onPauseAll = viewModel::pauseAllDownloads,
            onResumeAll = viewModel::resumeAllDownloads,
            onDeleteAll = {
                cancelTransferTarget =
                    CancelTransferTarget.DownloadAll
            },
        )
    }

    if (downloadedFilesSheetVisible) {
        DownloadedFilesBottomSheet(
            uiState = uiState,
            onDismiss = {
                downloadedFilesSheetVisible = false
            },
            onRetry = viewModel::loadDownloadedFiles,
            onDeleteAll = viewModel::deleteDownloadedFiles,
            onOpenFile = { file ->
                openDownloadedFile(
                    context,
                    file,
                    strings.common.unknownError,
                )
            },
            onDeleteFile = { file ->
                deleteDownloadedFileTarget = file
            },
        )
    }

    if (uploadSheetVisible) {
        UploadBottomSheet(
            folderName = createFolderDraft,
            creatingDirectory = uiState.disk.creatingDirectory,
            onFolderNameChange = { createFolderDraft = it },
            uploadCandidates = uiState.disk.uploadCandidates,
            uploadTransfers = uiState.disk.uploadTransfers,
            isUploading = uiState.disk.isUploading,
            transferActionBusy = uiState.disk.transferActionBusy,
            onDismiss = {
                uploadSheetVisible = false
            },
            onCreateFolder = {
                val draft = createFolderDraft
                viewModel.createDirectory(draft) {
                    if (createFolderDraft == draft) createFolderDraft = ""
                }
            },
            onPickFiles = {
                filePicker.launch(arrayOf("*/*"))
            },
            onRemoveCandidate = viewModel::removeUploadCandidate,
            onClearCandidates = viewModel::clearUploadCandidates,
            onUpload = viewModel::uploadSelectedFiles,
            onPauseUpload = viewModel::pauseUpload,
            onResumeUpload = viewModel::resumeUpload,
            onDeleteUploadTransfer = { transferId ->
                cancelTransferTarget =
                    CancelTransferTarget.Upload(transferId)
            },
            onPauseAllUploads = viewModel::pauseAllUploads,
            onResumeAllUploads = viewModel::resumeAllUploads,
            onDeleteAllUploads = {
                cancelTransferTarget =
                    CancelTransferTarget.UploadAll
            },
            language = uiState.settings.language,
            strings = strings,
        )
    }

    when (val target = cancelTransferTarget) {
        null -> Unit

        is CancelTransferTarget.Upload -> {
            ConfirmCancelTransferDialog(
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.cancelUpload(
                        target.transferId
                    )
                    cancelTransferTarget = null
                },
                strings = strings,
            )
        }

        CancelTransferTarget.UploadAll -> {
            ConfirmDeleteAllTransfersDialog(
                language = uiState.settings.language,
                isUpload = true,
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.deleteAllUploads()
                    cancelTransferTarget = null
                },
            )
        }

        CancelTransferTarget.DownloadAll -> {
            ConfirmDeleteAllTransfersDialog(
                language = uiState.settings.language,
                isUpload = false,
                onDismiss = {
                    cancelTransferTarget = null
                },
                onConfirm = {
                    viewModel.deleteAllDownloads()
                    cancelTransferTarget = null
                },
            )
        }
    }

    renameDirectoryTarget?.let { directory ->
        RenameSheet(
            title = strings.fileDisk.changeDirectoryTitle,
            directory = true,
            label = strings.fileDisk.renameNewName,
            hint = strings.fileDisk.renameDirectoryHint,
            value = renameDraft,
            onValueChange = { renameDraft = it },
            onDismiss = { renameDirectoryTarget = null },
            onConfirm = {
                viewModel.renameDirectory(directory, renameDraft)
                renameDirectoryTarget = null
            },
            strings = strings,
        )
    }

    renameFileTarget?.let { file ->
        RenameSheet(
            title = strings.fileDisk.changeFileTitle,
            directory = false,
            label = strings.fileDisk.renameNewName,
            hint = strings.fileDisk.renameFileHint,
            value = renameDraft,
            onValueChange = { renameDraft = it },
            onDismiss = { renameFileTarget = null },
            onConfirm = {
                viewModel.renameFile(file, renameDraft)
                renameFileTarget = null
            },
            strings = strings,
        )
    }

    deleteDirectoryTarget?.let { directory ->
        NotesConfirmationSheet(
            icon = Icons.Outlined.Delete,
            title = strings.fileDisk.deleteDirectory,
            message = strings.fileDisk.deleteDirectoryPrompt + "\n" + strings.fileDisk.deleteDialogWarning,
            target = directory.name,
            action = strings.fileDisk.deleteDirectory,
            cancel = strings.common.cancel,
            onDismiss = { deleteDirectoryTarget = null },
            onConfirm = {
                deleteDirectoryTarget = null
                viewModel.deleteDirectory(directory)
            },
        )
    }

    deleteFiles?.let { targets ->
        val move = notesLabel("移至回收站", "Move to Trash")
        NotesConfirmationSheet(
            icon = Icons.Outlined.DeleteOutline,
            title = move,
            message = strings.fileDisk.deleteFilePrompt,
            target = targets.singleOrNull()?.name ?: notesLabel("已选 ${targets.size} 个文件", "Selected files · ${targets.size}"),
            action = move,
            cancel = strings.common.cancel,
            danger = false,
            onDismiss = { deleteFiles = null },
            onConfirm = {
                deleteFiles = null
                selection = null
                viewModel.moveToTrash(targets)
            },
        )
    }

    deleteDownloadedFileTarget?.let { file ->
        NotesAlertDialog(
            onDismissRequest = { deleteDownloadedFileTarget = null },
            title = { Text(strings.fileDisk.deleteFile) },
            text = {
                Text(file.name, style = MaterialTheme.typography.titleMedium)
                Text(strings.fileDisk.deleteDownloadedFilePrompt)
                Text(strings.fileDisk.deleteDialogWarning, style = MaterialTheme.typography.bodySmall)
            },
            dismissButton = {
                TextButton(onClick = { deleteDownloadedFileTarget = null }) { Text(strings.common.cancel) }
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteDownloadedFileTarget = null
                    viewModel.deleteDownloadedFile(file)
                }) { Text(strings.fileDisk.deleteFile, color = coralInk()) }
            },
        )
    }
}

/**
 * Entry point to the running downloads.
 *
 * The ring inside the button mirrors the byte progress of the current download round. It is drawn
 * against the inner edge of the icon. The progress and notification state are also exposed to
 * accessibility services as the button's state description.
 */
@Composable
private fun DownloadTransfersActionChip(
    ring: DownloadRingState,
    indicator: DownloadDrawerIndicator,
    language: AppLanguage,
    strings: AppStrings,
    onClick: () -> Unit,
) {
    val extraColors =
        LocalNotesExtraColors.current

    val ringDescription =
        downloadRingDescription(
            ring = ring,
            language = language,
            strings = strings,
        )

    val indicatorDescription =
        when (indicator) {
            DownloadDrawerIndicator.NONE ->
                null

            DownloadDrawerIndicator.NEW_DOWNLOAD ->
                strings.transfers
                    .downloadDrawerNewIndicator

            DownloadDrawerIndicator.FAILED ->
                strings.transfers
                    .downloadDrawerFailedIndicator
        }

    val stateDescription =
        if (
            indicatorDescription == null
        ) {
            ringDescription
        } else {
            "$ringDescription; $indicatorDescription"
        }

    // The 42dp visual sits inside a 48dp hit area. Anchor the dot to the visual edge.
    Box(modifier = Modifier.size(48.dp)) {
        ActionChip(
            icon =
                Icons.Outlined.Download,
            onClick =
                onClick,
            contentDescription =
                strings.transfers.downloadRingButton,
            stateDescription =
                stateDescription,
            progressRing =
                if (ring.visible) {
                    ChipProgressRing(
                        progress =
                            if (
                                ring.mode ==
                                DownloadRingMode.INDETERMINATE
                            ) {
                                null
                            } else {
                                ring.progress
                            },
                        color =
                            when (ring.mode) {
                                DownloadRingMode.PAUSED ->
                                    extraColors.warning

                                else ->
                                    extraColors.success
                            },
                    )
                } else {
                    null
                },
        )

        val indicatorColor =
            when (indicator) {
                DownloadDrawerIndicator.NONE ->
                    null

                DownloadDrawerIndicator.NEW_DOWNLOAD ->
                    extraColors.success

                DownloadDrawerIndicator.FAILED ->
                    extraColors.danger
            }

        if (indicatorColor != null) {
            Surface(
                modifier =
                    Modifier
                        .size(8.dp)
                        .align(
                            Alignment.TopEnd
                        )
                        .offset(
                            x = (-5).dp,
                            y = 5.dp,
                        ),
                shape =
                    CircleShape,
                color =
                    indicatorColor,
                shadowElevation =
                    0.dp,
            ) {}
        }
    }
}

/** What the ring means, in words, for accessibility services. */
private fun downloadRingDescription(
    ring: DownloadRingState,
    language: AppLanguage,
    strings: AppStrings,
): String = when (ring.mode) {
    DownloadRingMode.DETERMINATE -> strings.format(
        strings.transfers.downloadRingProgressTemplate,
        language.asLocale(),
        (ring.progress.coerceIn(0f, 1f) * 100f).roundToInt(),
    )

    DownloadRingMode.INDETERMINATE -> strings.transfers.downloadRingIndeterminate

    // A full yellow ring means "paused", never "finished".
    DownloadRingMode.PAUSED -> strings.transfers.downloadRingPaused

    DownloadRingMode.HIDDEN -> strings.transfers.downloadRingIdle
}

// Independently lazy rows join into one content-height matte group.
@Composable
private fun DiskLazyEntryContainer(globalIndex: Int, totalCount: Int, content: @Composable () -> Unit) {
    val last = globalIndex == totalCount - 1
    Column(Modifier.fillMaxWidth().matteGroup(first = globalIndex == 0, last = last)) {
        content()
        if (!last) SectionDivider()
    }
}

@Composable
private fun DirectoryCard(
    directory: DirectoryEntry,
    located: Boolean,
    selecting: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    SectionRow(
        title = directory.name,
        selected = located && !selecting,
        icon = Icons.Outlined.Folder,
        iconTint = if (dark) Color(0xFF86BEFA) else Color(0xFF246AAE),
        scrollableTitle = true,
        onClick = if (selecting) null else onOpen,
    ) { if (!selecting) ItemActions(onRename, onDelete) }
}

@Composable
private fun FileCard(
    file: FileEntry,
    selecting: Boolean,
    onLongClick: (() -> Unit)?,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDownload: () -> Unit,
) {
    val type = file.type.ifBlank { file.name.substringAfterLast('.', "") }.removePrefix(".")
    val (icon, tint) = fileVisual(type)
    SectionRow(
        title = file.name,
        icon = icon,
        iconTint = tint,
        selected = selected,
        scrollableTitle = true,
        onClick = onSelect, onLongClick = onLongClick,
        format = if (type.equals("markdown", ignoreCase = true)) "MD" else type.uppercase(),
        details = {
            FileTime(file.lastModifiedTime, notesLabel("修改时间", "Modified"), primary = true)
            FileTime(file.creationTime, notesLabel("创建时间", "Created"), primary = file.lastModifiedTime.isBlank())
        },
    ) {
        if (selecting) {
            androidx.compose.material3.Checkbox(checked = selected, onCheckedChange = { onSelect() })
        } else {
            RowActionButton(Icons.Outlined.Download, onDownload, notesLabel("下载", "Download"))
            ItemActions(onRename, onDelete)
        }
    }
}

@Composable
private fun ItemActions(onRename: () -> Unit, onDelete: () -> Unit) {
    RowActionButton(Icons.Outlined.Edit, onRename, notesLabel("重命名", "Rename"))
    RowActionButton(Icons.Outlined.Delete, onDelete, notesLabel("删除", "Delete"), danger = true)
}

@Composable
private fun FileTime(time: String, description: String, primary: Boolean) {
    if (time.isBlank()) return
    val colors = MaterialTheme.colorScheme
    val ink = when {
        LocalHighContrast.current -> colors.onSurface
        primary -> lerp(colors.onSurfaceVariant, colors.onSurface, .20f)
        else -> colors.onSurfaceVariant
    }
    Text(
        text = time,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$description  $time" },
        style = MaterialTheme.typography.bodySmall.copy(
            fontSize = if (primary) 12.sp else 11.sp, lineHeight = if (primary) 16.sp else 14.sp,
            fontFeatureSettings = "tnum",
        ),
        color = ink,
    )
}

private enum class SheetActionStyle { Accent, Quiet, Primary, Destructive }

/** Compact visible capsule inside Material's full touch target. Let a FlowRow wrap at large font sizes. */
@Composable
private fun SheetAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    style: SheetActionStyle = SheetActionStyle.Accent,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val ink = when (style) {
        SheetActionStyle.Accent -> colors.primary
        SheetActionStyle.Quiet -> colors.onSurfaceVariant
        SheetActionStyle.Primary -> colors.onPrimary
        SheetActionStyle.Destructive -> colors.error
    }
    val fill = when {
        !enabled -> colors.onSurface.copy(alpha = .055f)
        style == SheetActionStyle.Primary -> colors.primary
        style == SheetActionStyle.Quiet -> colors.surfaceVariant
        else -> ink.copy(alpha = .085f)
    }
    val outline = when {
        !enabled -> colors.onSurface.copy(alpha = .075f)
        style == SheetActionStyle.Primary -> colors.primary
        else -> ink.copy(alpha = .20f)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = fill,
        contentColor = if (enabled) ink else colors.onSurface.copy(alpha = .38f),
        border = BorderStroke(1.dp, outline),
        interactionSource = source,
        modifier = modifier.notesFeedback(source, CircleShape, enabled),
    ) {
        Row(
            Modifier.heightIn(min = 34.dp).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TransferActions(
    pause: Boolean,
    showToggle: Boolean,
    showDelete: Boolean,
    busy: Boolean,
    language: AppLanguage,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    if (!showToggle && !showDelete) return
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        if (showToggle) {
            SheetAction(
                label = when (language) {
                    AppLanguage.ZH_CN -> if (pause) "全部暂停" else "全部继续"
                    AppLanguage.EN_US -> if (pause) "Pause all" else "Resume all"
                },
                enabled = !busy,
                icon = if (pause) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                onClick = { if (pause) onPauseAll() else onResumeAll() },
            )
        }
        if (showDelete) {
            SheetAction(
                label = when (language) {
                    AppLanguage.ZH_CN -> "全部删除"
                    AppLanguage.EN_US -> "Delete all"
                },
                enabled = !busy, style = SheetActionStyle.Destructive,
                icon = Icons.Outlined.Delete, onClick = onDeleteAll,
            )
        }
    }
}

@Composable
private fun SortBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onApply: (SortKey, SortDirection) -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)
    NotesModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(strings.fileDisk.sortOptionsTitle, style = MaterialTheme.typography.titleLarge)
            SectionListCard(Modifier.selectableGroup()) {
                SortOption(strings.fileDisk.sortNameAscending, uiState.disk.sortKey == SortKey.NAME && uiState.disk.directorySortDirection == SortDirection.ASC) {
                    onApply(SortKey.NAME, SortDirection.ASC)
                }
                SectionDivider(start = 20.dp)
                SortOption(strings.fileDisk.sortNameDescending, uiState.disk.sortKey == SortKey.NAME && uiState.disk.directorySortDirection == SortDirection.DESC) {
                    onApply(SortKey.NAME, SortDirection.DESC)
                }
                SectionDivider(start = 20.dp)
                SortOption(strings.fileDisk.sortCreationNewest, uiState.disk.sortKey == SortKey.CREATED && uiState.disk.sortDirection == SortDirection.DESC) {
                    onApply(SortKey.CREATED, SortDirection.DESC)
                }
                SectionDivider(start = 20.dp)
                SortOption(strings.fileDisk.sortCreationOldest, uiState.disk.sortKey == SortKey.CREATED && uiState.disk.sortDirection == SortDirection.ASC) {
                    onApply(SortKey.CREATED, SortDirection.ASC)
                }
                SectionDivider(start = 20.dp)
                SortOption(strings.fileDisk.sortModifiedNewest, uiState.disk.sortKey == SortKey.UPDATED && uiState.disk.sortDirection == SortDirection.DESC) {
                    onApply(SortKey.UPDATED, SortDirection.DESC)
                }
                SectionDivider(start = 20.dp)
                SortOption(strings.fileDisk.sortModifiedOldest, uiState.disk.sortKey == SortKey.UPDATED && uiState.disk.sortDirection == SortDirection.ASC) {
                    onApply(SortKey.UPDATED, SortDirection.ASC)
                }
            }
        }
    }
}

@Composable
private fun SortOption(label: String, selected: Boolean, onClick: () -> Unit) {
    ChoiceRow(label, selected, onClick, modifier = Modifier.padding(horizontal = 6.dp))
}

@Composable
private fun DownloadedFilesBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onOpenFile: (DownloadedFileEntry) -> Unit,
    onDeleteFile: (DownloadedFileEntry) -> Unit,
    onDeleteAll: (List<DownloadedFileEntry>) -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)
    val disk = uiState.disk
    val deleteLabel = notesLabel("全部删除", "Delete all")
    var confirmation by remember { mutableStateOf<List<DownloadedFileEntry>?>(null) }
    val canDelete = !disk.isLoadingDownloadedFiles && disk.downloadedFilesError.isBlank() &&
            disk.downloadedFiles.isNotEmpty()

    NotesModalBottomSheet(
        onDismissRequest = onDismiss, scrollBody = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Download/Notes", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                if (canDelete) {
                    SheetAction(
                        label = deleteLabel, style = SheetActionStyle.Destructive,
                        icon = Icons.Outlined.Delete,
                        modifier = Modifier.widthIn(max = 144.dp),
                        onClick = { confirmation = disk.downloadedFiles.toList() },
                    )
                }
            }

            when {
                uiState.disk.isLoadingDownloadedFiles -> {
                    LoadingCard(strings.fileDisk.directoryLoading)
                }

                uiState.disk.downloadedFilesError.isNotBlank() -> {
                    StatusCard(
                        title = "Download/Notes",
                        body = uiState.disk.downloadedFilesError,
                        actionLabel = strings.common.retry,
                        onAction = onRetry,
                    )
                }

                uiState.disk.downloadedFiles.isEmpty() -> {
                    Text(
                        text = strings.fileDisk.directoryEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalNotesExtraColors.current.textMuted,
                    )
                }

                else -> {
                    LazyColumn(
                        Modifier.fillMaxWidth().weight(1f, fill = false).matteGroup(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        itemsIndexed(disk.downloadedFiles, key = { _, file -> file.id }) { index, file ->
                            val (icon, iconTint) =
                                transferFileVisual(file.name)

                            SectionRow(
                                title = file.name,
                                subtitle = downloadedFileMetadata(
                                    file,
                                    uiState.settings.language,
                                ),
                                icon = icon,
                                iconTint = iconTint,
                                scrollableTitle = true,
                                onClick = {
                                    onOpenFile(file)
                                },
                                trailing = {
                                    RowActionButton(
                                        contentDescription = notesLabel("删除", "Delete"),
                                        icon = Icons.Outlined.Delete,
                                        onClick = {
                                            onDeleteFile(file)
                                        },
                                        danger = true,
                                    )
                                },
                            )

                            if (index < uiState.disk.downloadedFiles.lastIndex) {
                                SectionDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    confirmation?.let { snapshot ->
        val count = snapshot.size
        NotesAlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(notesLabel("删除全部本地下载？", "Delete all local downloads?")) },
            text = {
                Text(notesLabel(
                    "将从 Download/Notes 永久删除列表中的 ${count} 个文件。云端文件和正在下载的任务不受影响。",
                    "Permanently delete the $count listed ${if (count == 1) "file" else "files"} from Download/Notes? Cloud files and active downloads are unaffected.",
                ))
            },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text(strings.common.cancel) } },
            confirmButton = {
                TextButton(
                    enabled = canDelete && confirmation != null,
                    onClick = {
                        val confirmed = confirmation ?: return@TextButton
                        confirmation = null
                        onDeleteAll(confirmed)
                    },
                ) { Text(deleteLabel, color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

@Composable
private fun DownloadTransfersBottomSheet(
    uiState: NotesUiState,
    onDismiss: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val strings = stringsFor(uiState.settings.language)
    val busy = uiState.disk.transferActionBusy

    val hasTransferring =
        uiState.disk.downloadTransfers.any {
            it.phase.isTransferring
        }

    val hasResumable = uiState.disk.downloadTransfers.any { it.phase.isResumable }

    NotesModalBottomSheet(
        onDismissRequest = onDismiss, scrollBody = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.transfers.activeTransfers,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge,
            )
            TransferActions(
                pause = hasTransferring,
                showToggle = hasTransferring || hasResumable,
                showDelete = hasTransferring || hasResumable,
                busy = busy, language = uiState.settings.language,
                onPauseAll = onPauseAll, onResumeAll = onResumeAll, onDeleteAll = onDeleteAll,
            )

            LazyColumn(
                Modifier.fillMaxWidth().weight(1f, fill = false).matteGroup(),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                itemsIndexed(uiState.disk.downloadTransfers, key = { _, transfer -> transfer.transferId }) { index, transfer ->
                    TransferProgressRow(
                        fileName = transfer.fileName,
                        progress = if (transfer.totalBytes > 0L) {
                            transfer.fraction
                        } else {
                            null
                        },
                    ) {
                        when (transfer.phase) {
                            DownloadPhase.TRANSFERRING -> {
                                RowActionButton(
                                    contentDescription = notesLabel("暂停", "Pause"),
                                    icon = Icons.Outlined.Pause,
                                    enabled = !busy,
                                    onClick = {
                                        onPauseDownload(transfer.transferId)
                                    },
                                )
                            }

                            // A paused and a failed download offer the same two actions: an explicit
                            // retry, or a destructive cancel.
                            DownloadPhase.PAUSED, DownloadPhase.FAILED -> {
                                RowActionButton(
                                    contentDescription = notesLabel("继续", "Resume"),
                                    icon = Icons.Outlined.PlayArrow,
                                    enabled = !busy,
                                    onClick = {
                                        onResumeDownload(transfer.transferId)
                                    },
                                )

                                RowActionButton(
                                    contentDescription = notesLabel("删除", "Delete"),
                                    icon = Icons.Outlined.Delete,
                                    enabled = !busy,
                                    onClick = {
                                        onDeleteDownload(transfer.transferId)
                                    },
                                    danger = true,
                                )
                            }

                            // A cancel in flight is transitional: its row has no action left to offer.
                            DownloadPhase.CANCELING -> Unit
                        }
                    }

                    if (index < uiState.disk.downloadTransfers.lastIndex) {
                        SectionDivider()
                    }
                }
            }
        }
    }
}

private enum class UploadSubPage {
    CREATE_FOLDER,
    UPLOAD_FILES,
}

@Composable
private fun UploadBottomSheet(
    folderName: String,
    creatingDirectory: Boolean,
    onFolderNameChange: (String) -> Unit,
    uploadCandidates: List<UploadCandidate>,
    uploadTransfers: List<UploadTransferEntry>,
    isUploading: Boolean,
    transferActionBusy: Boolean,
    onDismiss: () -> Unit,
    onCreateFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onRemoveCandidate: (UploadCandidate) -> Unit,
    onClearCandidates: () -> Unit,
    onUpload: () -> Unit,
    onPauseUpload: (String) -> Unit,
    onResumeUpload: (String) -> Unit,
    onDeleteUploadTransfer: (String) -> Unit,
    onPauseAllUploads: () -> Unit,
    onResumeAllUploads: () -> Unit,
    onDeleteAllUploads: () -> Unit,
    language: AppLanguage,
    strings: com.notes.notes.core.AppStrings,
) {
    var currentPage by rememberSaveable {
        mutableStateOf(UploadSubPage.CREATE_FOLDER)
    }

    val transfersInFlight = uploadTransfers.isNotEmpty()

    val creating = currentPage == UploadSubPage.CREATE_FOLDER
    val nameError = entryNameError(folderName, directory = true)
    val canModifyUploadCandidates = !transferActionBusy && !isUploading
    val hasUploadCandidates = uploadCandidates.isNotEmpty()
    val actions: (@Composable () -> Unit)? = if (!creating && transfersInFlight) null else {
        {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (creating) {
                    SheetAction(
                        label = strings.common.create, style = SheetActionStyle.Primary,
                        enabled = !creatingDirectory && folderName.isNotBlank() && nameError == null, onClick = onCreateFolder,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val uploadWeight = if (LocalDensity.current.fontScale > 1.15f) 1.45f else 2f
                    SheetAction(
                        label = strings.fileDisk.pickFiles,
                        enabled = canModifyUploadCandidates, onClick = onPickFiles,
                        modifier = Modifier.weight(1f),
                    )
                    SheetAction(
                        label = strings.fileDisk.clearSelectedFiles, style = SheetActionStyle.Quiet,
                        enabled = canModifyUploadCandidates && hasUploadCandidates, onClick = onClearCandidates,
                        modifier = Modifier.weight(1f),
                    )
                    SheetAction(
                        label = strings.common.upload, style = SheetActionStyle.Primary,
                        enabled = canModifyUploadCandidates && hasUploadCandidates, onClick = onUpload,
                        modifier = Modifier.weight(uploadWeight),
                    )
                }
            }
        }
    }

    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
        scrollKey = currentPage to transfersInFlight,
        footer = actions,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = if (actions == null) 18.dp else 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val room = maxWidth / LocalDensity.current.fontScale
                val title = if (creating) strings.fileDisk.createFolderTitle else strings.fileDisk.uploadFilesTitle
                val switches = @Composable {
                    Row(
                        modifier = Modifier.selectableGroup().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InfoPill(
                            label = strings.fileDisk.uploadTypeDirectory,
                            highlighted = creating,
                            onClick = { currentPage = UploadSubPage.CREATE_FOLDER },
                        )
                        InfoPill(
                            label = strings.fileDisk.uploadTypeFile,
                            highlighted = !creating,
                            onClick = { currentPage = UploadSubPage.UPLOAD_FILES },
                        )
                    }
                }
                if (room >= 238.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f),
                            style = if (room >= 292.dp) MaterialTheme.typography.titleLarge
                            else MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        switches()
                    }
                } else {
                    // Keep the switch reachable at accessibility font sizes.
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
                        switches()
                    }
                }
            }

            if (creating) {
                NotesField(value = folderName, onValueChange = onFolderNameChange, label = strings.fileDisk.dirName,
                    danger = nameError != null, enabled = !creatingDirectory)
                if (nameError != null) Text(nameError, style = MaterialTheme.typography.bodySmall, color = coralInk())
                if (creatingDirectory) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                /*
                 * Once the batch exists, the selection UI disappears entirely. This makes it
                 * impossible for the screen to suggest that another file can be appended to a
                 * paused/in-progress batch.
                 */
                if (transfersInFlight) {
                    UploadTransferPanel(
                        transfers = uploadTransfers,
                        busy = transferActionBusy,
                        language = language,
                        onPause = onPauseUpload,
                        onResume = onResumeUpload,
                        onDelete = onDeleteUploadTransfer,
                        onPauseAll = onPauseAllUploads,
                        onResumeAll = onResumeAllUploads,
                        onDeleteAll = onDeleteAllUploads,
                    )
                } else {
                    if (uploadCandidates.isEmpty()) {
                        MattePanel {
                            Text(
                                text = strings.fileDisk.emptySelectionHint,
                                modifier = Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 16.dp,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color =
                                    LocalNotesExtraColors.current.textMuted,
                            )
                        }
                    } else {
                        SectionListCard {
                            uploadCandidates.forEachIndexed { index, candidate ->
                                val (icon, iconTint) =
                                    transferFileVisual(candidate.displayName)

                                SectionRow(
                                    title = candidate.displayName,
                                    subtitle = if (candidate.sizeBytes > 0L) {
                                        formatFileSize(
                                            candidate.sizeBytes,
                                            language,
                                        )
                                    } else {
                                        null
                                    },
                                    icon = icon,
                                    iconTint = iconTint,
                                    trailing = {
                                        RowActionButton(
                                            contentDescription = notesLabel("删除", "Delete"),
                                            icon = Icons.Outlined.Delete,
                                            enabled =
                                                !transferActionBusy &&
                                                        !isUploading,
                                            onClick = {
                                                onRemoveCandidate(candidate)
                                            },
                                            danger = true,
                                        )
                                    },
                                )

                                if (index < uploadCandidates.lastIndex) {
                                    SectionDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadTransferPanel(
    transfers: List<UploadTransferEntry>,
    busy: Boolean,
    language: AppLanguage,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val hasTransferring =
        transfers.any {
            it.phase == UploadPhase.TRANSFERRING
        }

    val hasPaused =
        transfers.any {
            it.phase == UploadPhase.PAUSED
        }

    val hasDeletable =
        transfers.any {
            it.phase != UploadPhase.METADATA_PENDING
        }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TransferActions(
            pause = hasTransferring,
            showToggle = hasTransferring || hasPaused, showDelete = hasDeletable,
            busy = busy, language = language,
            onPauseAll = onPauseAll, onResumeAll = onResumeAll, onDeleteAll = onDeleteAll,
        )

        SectionListCard {
            transfers.forEachIndexed { index, transfer ->
                val progress = when {
                    transfer.phase == UploadPhase.METADATA_PENDING -> {
                        1f
                    }

                    transfer.fileBytes > 0L -> {
                        (
                                transfer.transferredBytes.toFloat() /
                                        transfer.fileBytes.toFloat()
                                ).coerceIn(0f, 1f)
                    }

                    else -> {
                        null
                    }
                }

                TransferProgressRow(
                    fileName = transfer.displayName,
                    progress = progress,
                    statusLabel = if (transfer.phase == UploadPhase.METADATA_PENDING) {
                        stringsFor(language).transfers.finalizingMetadata
                    } else null,
                ) {
                    when (transfer.phase) {
                        UploadPhase.TRANSFERRING -> {
                            RowActionButton(
                                contentDescription = notesLabel("暂停", "Pause"),
                                icon = Icons.Outlined.Pause,
                                enabled = !busy,
                                onClick = {
                                    onPause(transfer.transferId)
                                },
                            )
                        }

                        UploadPhase.PAUSED -> {
                            RowActionButton(
                                contentDescription = notesLabel("继续", "Resume"),
                                icon = Icons.Outlined.PlayArrow,
                                enabled = !busy,
                                onClick = {
                                    onResume(transfer.transferId)
                                },
                            )

                            RowActionButton(
                                contentDescription = notesLabel("删除", "Delete"),
                                icon = Icons.Outlined.Delete,
                                enabled = !busy,
                                onClick = {
                                    onDelete(transfer.transferId)
                                },
                                danger = true,
                            )
                        }

                        UploadPhase.METADATA_PENDING -> {
                            // OSS upload already completed. Metadata retry is automatic.
                        }
                    }
                }

                if (index < transfers.lastIndex) {
                    SectionDivider()
                }
            }
        }
    }
}

@Composable
private fun TransferProgressRow(
    fileName: String,
    progress: Float?,
    statusLabel: String? = null,
    actions: @Composable () -> Unit,
) {
    val (icon, iconTint) =
        transferFileVisual(fileName)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 12.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(
            icon = icon,
            tint = iconTint,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val label = statusLabel ?: progress?.let { "${(it.coerceIn(0f, 1f) * 100f).toInt()}%" }
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = LocalNotesExtraColors.current.textMuted,
                )
            }
            if (progress == null) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = {
                        progress.coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            actions()
        }
    }
}

/** Explicit, destructive confirmation before a transfer's resumable state is thrown away. */
@Composable
private fun ConfirmCancelTransferDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    strings: com.notes.notes.core.AppStrings,
) {
    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onClick = onConfirm) { Text(strings.transfers.cancelTransfer) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.common.close) } },
        title = { Text(strings.transfers.cancelTransferTitle) },
        text = { Text(strings.transfers.cancelTransferBody) },
    )
}

@Composable
private fun ConfirmDeleteAllTransfersDialog(
    language: AppLanguage,
    isUpload: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val title =
        when (language) {
            AppLanguage.ZH_CN ->
                if (isUpload) {
                    "删除全部上传任务？"
                } else {
                    "删除全部下载任务？"
                }

            AppLanguage.EN_US ->
                if (isUpload) {
                    "Delete all uploads?"
                } else {
                    "Delete all downloads?"
                }
        }

    val body =
        when (language) {
            AppLanguage.ZH_CN ->
                if (isUpload) {
                    "所有仍可取消的上传都会停止，并清理本地断点和 OSS 未完成分片。已经完成 OSS 上传、仅等待文件登记的项目会保留，以避免产生孤立文件。"
                } else {
                    "所有未完成下载都会停止，下载进度和对应的本地临时文件将被删除。"
                }

            AppLanguage.EN_US ->
                if (isUpload) {
                    "All cancellable uploads will stop and their local checkpoints and unfinished OSS multipart data will be cleaned. Uploads already completed in OSS and waiting only for metadata registration will be preserved."
                } else {
                    "All unfinished downloads will stop and their progress and local temporary files will be deleted."
                }
        }

    NotesAlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onConfirm,
            ) {
                Text(
                    when (language) {
                        AppLanguage.ZH_CN ->
                            "全部删除"

                        AppLanguage.EN_US ->
                            "Delete all"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
            ) {
                Text(
                    when (language) {
                        AppLanguage.ZH_CN ->
                            "取消"

                        AppLanguage.EN_US ->
                            "Cancel"
                    }
                )
            }
        },
        title = {
            Text(title)
        },
        text = {
            Text(body)
        },
    )
}

private sealed interface CancelTransferTarget {

    data class Upload(
        val transferId: String,
    ) : CancelTransferTarget

    data object UploadAll :
        CancelTransferTarget

    data object DownloadAll :
        CancelTransferTarget
}

@Composable
private fun entryNameError(input: String, directory: Boolean): String? {
    val name = input.trim()
    return when {
        input.isEmpty() -> null
        name.isEmpty() -> notesLabel("名称不能为空", "Enter a name")
        name.length > 100 -> notesLabel("名称最多 100 个字符", "Use at most 100 characters")
        name == "." || name == ".." || name.any { it.isISOControl() || it in "/\\*?" } ->
            notesLabel("名称不能为点或双点，也不能包含 / \\ * ?", "Avoid . or .. as names and remove / \\ * ?")
        directory && (name.equals("root", true) || name == "root_parent") ->
            notesLabel("该目录名已保留", "This folder name is reserved")
        else -> null
    }
}

@Composable
private fun RenameSheet(
    title: String,
    directory: Boolean,
    label: String,
    hint: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    strings: com.notes.notes.core.AppStrings,
) {
    val nameError = entryNameError(value, directory)
    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
        footer = {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                SheetAction(strings.common.cancel, onDismiss, style = SheetActionStyle.Quiet)
                SheetAction(strings.common.confirm, onConfirm, enabled = value.isNotBlank() && nameError == null, style = SheetActionStyle.Primary)
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            NotesField(value = value, onValueChange = onValueChange, label = label, danger = nameError != null)
            Text(nameError ?: hint, style = MaterialTheme.typography.bodySmall,
                color = if (nameError != null) coralInk() else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun resolveUploadCandidate(context: android.content.Context, uri: Uri): UploadCandidate? {
    val cursor = context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
    ) ?: return null
    cursor.use {
        if (!it.moveToFirst()) return null
        val displayName = it.run {
            val index = getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) getString(index) else null
        } ?: uri.lastPathSegment ?: return null
        val sizeBytes = it.run {
            val index = getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0) getLong(index) else 0L
        }
        return UploadCandidate(uri.toString(), displayName, sizeBytes)
    }
}

private data class LazyViewportSnapshot(
    val isAtTop: Boolean,
    val totalItemsCount: Int,
    val lastVisibleIndex: Int?,
    val lastVisibleOffset: Int?,
    val lastVisibleSize: Int?,
)

@Composable
private fun rememberLazyViewportExtensionPadding(
    listState: LazyListState,
    viewportHeight: Dp,
    contentKey: Any,
): Dp {
    val density =
        LocalDensity.current

    val viewportHeightPx =
        remember(
            density,
            viewportHeight,
        ) {
            with(density) {
                viewportHeight.roundToPx()
            }
        }

    var extensionPx by
    remember(
        contentKey,
        viewportHeightPx,
    ) {
        mutableStateOf(0)
    }

    /*
     * LazyListState.layoutInfo and scroll position are observable and can
     * change on every scroll/layout pass.
     *
     * Reading them directly during composition would cause DiskScreen to
     * recompose continuously while scrolling. Observe them as a side effect
     * instead.
     */
    LaunchedEffect(
        listState,
        contentKey,
        viewportHeightPx,
    ) {
        snapshotFlow {
            val layoutInfo =
                listState.layoutInfo

            val lastVisibleItem =
                layoutInfo
                    .visibleItemsInfo
                    .lastOrNull()

            LazyViewportSnapshot(
                isAtTop =
                    listState.firstVisibleItemIndex == 0 &&
                            listState.firstVisibleItemScrollOffset == 0,
                totalItemsCount =
                    layoutInfo.totalItemsCount,
                lastVisibleIndex =
                    lastVisibleItem?.index,
                lastVisibleOffset =
                    lastVisibleItem?.offset,
                lastVisibleSize =
                    lastVisibleItem?.size,
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                if (
                    !snapshot.isAtTop ||
                    snapshot.totalItemsCount == 0
                ) {
                    return@collect
                }

                val lastIndex =
                    snapshot.lastVisibleIndex
                        ?: return@collect

                val lastOffset =
                    snapshot.lastVisibleOffset
                        ?: return@collect

                val lastSize =
                    snapshot.lastVisibleSize
                        ?: return@collect

                if (
                    lastIndex ==
                    snapshot.totalItemsCount - 1
                ) {
                    extensionPx =
                        (
                                viewportHeightPx -
                                        (
                                                lastOffset +
                                                        lastSize
                                                )
                                )
                            .coerceAtLeast(0)
                }
            }
    }

    return remember(
        density,
        extensionPx,
    ) {
        with(density) {
            extensionPx.toDp()
        }
    }
}

private data class DiskViewportPaddingKey(
    val isLoggedIn: Boolean,
    val isLoading: Boolean,
    val errorMessage: String,
    val statusMessage: String,
    val pathCount: Int,
    val directoryCount: Int,
    val fileCount: Int,
)

private fun formatFileSize(sizeBytes: Long, language: AppLanguage): String = when {
    sizeBytes >= 1024L * 1024L * 1024L -> String.format(language.asLocale(), "%.2f GB", sizeBytes / (1024f * 1024f * 1024f))
    sizeBytes >= 1024L * 1024L -> String.format(language.asLocale(), "%.2f MB", sizeBytes / (1024f * 1024f))
    sizeBytes >= 1024L -> String.format(language.asLocale(), "%.1f KB", sizeBytes / 1024f)
    else -> "$sizeBytes B"
}

private fun downloadedFileMetadata(file: DownloadedFileEntry, language: AppLanguage): String {
    val pieces = buildList {
        if (file.mimeType.isNotBlank()) add(file.mimeType)
        if (file.sizeBytes > 0) add(formatFileSize(file.sizeBytes, language))
    }
    return pieces.joinToString("\n")
}

@Composable
private fun fileVisual(type: String): Pair<ImageVector, Color> {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return when (type.lowercase()) {
        "pdf" -> Icons.Outlined.PictureAsPdf to if (dark) Color(0xFFEDBB87) else Color(0xFF92602B)
        "md", "markdown" -> Icons.AutoMirrored.Outlined.Article to if (dark) Color(0xFF8DCDDB) else Color(0xFF256B77)
        "xls", "xlsx", "csv" -> Icons.Outlined.GridOn to if (dark) Color(0xFF9ACCB4) else Color(0xFF336F56)
        "ppt", "pptx" -> Icons.Outlined.Slideshow to if (dark) Color(0xFFE5A79A) else Color(0xFF935141)
        "doc", "docx" -> Icons.Outlined.Description to if (dark) Color(0xFFBCB0EA) else Color(0xFF685391)
        else -> Icons.Outlined.Description to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun transferFileVisual(fileName: String) = fileVisual(fileName.substringAfterLast('.', ""))

private fun openDownloadedFile(
    context: android.content.Context,
    file: DownloadedFileEntry,
    fallbackMessage: String,
) {
    val uri = Uri.parse(file.contentUri)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, file.mimeType.ifBlank { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, file.name)
    runCatching {
        context.startActivity(chooser)
    }.onFailure {
        if (it is ActivityNotFoundException) {
            Toast.makeText(context, fallbackMessage, Toast.LENGTH_SHORT).show()
        } else {
            throw it
        }
    }
}
