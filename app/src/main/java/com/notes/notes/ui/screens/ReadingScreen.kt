package com.notes.notes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.*
import com.notes.notes.ui.NotesAppViewModel
import com.notes.notes.ui.components.*

@Composable
fun ReadingScreen(uiState: NotesUiState, viewModel: NotesAppViewModel, contentBottomPadding: Dp) {
    val strings = stringsFor(uiState.settings.language)
    val reading = uiState.reading
    val selected = reading.selectedFile
    val displayed = reading.displayedFile
    val content = reading.content
    val loaded = content is PreviewContent.Document
    val pending = loaded && selected != null && selected.id != displayed?.id
    val loggedIn = uiState.session.isLoggedIn
    val dark = uiState.settings.theme.mode.resolveIsDark(isSystemInDarkTheme())
    val active = uiState.currentTab == AppTab.READING
    val browse = { viewModel.setCurrentTab(AppTab.DISK) }
    val refresh = viewModel::refreshReadingPreview
    // The download action always targets the displayed file first. Keep that name in the header.
    NotesPage(
        active = active,
        maxContentWidth = 1280.dp,
        header = {
            ScreenHeader(
                title = strings.nav.read,
                subtitle = if (loggedIn && loaded) displayed?.name else null,
                scrollableSubtitle = true,
            ) {
                if (loggedIn && reading.downloadTarget != null) {
                    ActionChip(Icons.Outlined.Download, viewModel::downloadSelectedReadingFile, strings.common.download)
                }
                if (loggedIn && loaded && !pending && selected != null && !reading.isRefreshing) {
                    ActionChip(Icons.Outlined.Refresh, refresh, strings.common.refresh)
                }
                if (loaded || !reading.isBottomBarVisible) {
                    val visible = reading.isBottomBarVisible
                    ActionChip(
                        if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        viewModel::toggleReadingBottomBar,
                        if (visible) notesLabel("隐藏底栏", "Hide navigation") else notesLabel("显示底栏", "Show navigation"),
                    )
                }
                ActionChip(Icons.Outlined.Home, browse, strings.nav.disk)
                ActionChip(
                    icon = themeModeIcon(uiState.settings.theme.mode),
                    contentDescription = strings.theme.mode,
                    stateDescription = uiState.settings.theme.mode.label(strings),
                    onClick = viewModel::toggleThemeMode,
                )
            }
        },
    ) { topInset ->
        Column(
            Modifier.fillMaxSize().padding(top = topInset, bottom = contentBottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                !loggedIn -> PreviewStatus(
                    Icons.Outlined.Lock, strings.auth.loginFirst,
                    action = strings.common.login, onAction = { viewModel.setCurrentTab(AppTab.ACCOUNT) },
                )
                reading.isRefreshing -> PreviewStatus(
                    Icons.Outlined.Description, strings.reading.loadingPreview, selected?.name.orEmpty(), loading = true,
                )
                loaded -> {
                    if (pending) {
                        PendingFile(selected.name, refresh)
                        Spacer(Modifier.height(8.dp))
                    }
                    // Keep the native zoom/scroll owners and their page colours. No outer scroller.
                    val paper = if (content is PreviewContent.Html && content.style == HtmlPreviewStyle.MARKDOWN && dark)
                        Color(0xFF0B1118) else Color.White
                    Box(Modifier.fillMaxWidth().weight(1f).clip(NotesGroupShape).background(paper)) {
                        when (content) {
                            is PreviewContent.Html -> HtmlPreviewView(
                                document = content, dark = dark, palette = uiState.settings.theme.palette,
                                active = active, modifier = Modifier.fillMaxSize(),
                            )
                            is PreviewContent.Pdf -> PdfPreviewView(
                                filePath = content.filePath, pageCount = content.pageCount, modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                selected == null -> PreviewStatus(
                    Icons.Outlined.FolderOpen, strings.reading.emptyState,
                    notesLabel("支持 PDF、Markdown、Word、Excel 和 PPT", "PDF, Markdown, Word, Excel and PPT"),
                    action = notesLabel("去云盘选文件", "Choose from Disk"), onAction = browse,
                )
                content is PreviewContent.Error -> PreviewStatus(
                    Icons.Outlined.ErrorOutline, selected.name, content.message,
                    action = strings.common.retry, onAction = refresh,
                )
                else -> PreviewStatus(
                    Icons.Outlined.Description, selected.name,
                    notesLabel("已从云盘选中", "Selected from Disk"),
                    action = notesLabel("打开预览", "Open preview"), onAction = refresh,
                )
            }
        }
    }
}

@Composable
private fun PendingFile(name: String, open: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(source, null, role = Role.Button, onClick = open)
            .notesFeedback(source, NotesGroupShape, shrink = 1f)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(notesLabel("新选文件", "New selection"), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            ScrollableName(name, MaterialTheme.typography.bodyMedium, MaterialTheme.colorScheme.onSurface)
        }
        Text(notesLabel("打开", "Open"), Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun PreviewStatus(
    icon: ImageVector,
    title: String,
    body: String = "",
    loading: Boolean = false,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val spinner = rememberBusyIndicator(loading)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 440.dp).fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(52.dp).background(matteFill(), RoundedCornerShape(32)),
                contentAlignment = Alignment.Center,
            ) {
                if (loading && spinner) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                } else {
                    Icon(icon, null, Modifier.size(28.dp), tint = colors.primary)
                }
            }
            Text(title, Modifier.padding(top = 14.dp), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (body.isNotBlank()) {
                Text(body, Modifier.padding(top = 6.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        if (action != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            val source = remember { MutableInteractionSource() }
            Button(
                onClick = onAction, interactionSource = source,
                modifier = Modifier.notesFeedback(source, CircleShape),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(action, textAlign = TextAlign.Center)
            }
        }
    }
}
