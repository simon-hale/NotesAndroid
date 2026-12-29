package com.notes.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notes.notes.ui.theme.LocalNotesExtraColors
import kotlinx.coroutines.launch

@Composable
fun NotesAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    val extraColors = LocalNotesExtraColors.current

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = text?.let { body ->
            @Composable { Column(Modifier.verticalScroll(rememberScrollState())) { body() } }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = extraColors.modalSurface,
        iconContentColor = MaterialTheme.colorScheme.primary,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = extraColors.textMuted,
        tonalElevation = 0.dp,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesModalBottomSheet(
    onDismissRequest: () -> Unit,
    scrollKey: Any? = Unit,
    scrollBody: Boolean = true,
    allowDismiss: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extraColors = LocalNotesExtraColors.current
    // The measured child sets the open height. A second half-height anchor would crop medium lists.
    val dismissible = rememberUpdatedState(allowDismiss)
    val state = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || dismissible.value },
    )
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(30.dp)
    val closeLabel = notesLabel("关闭", "Dismiss")
    val scroll = key(scrollKey) { rememberScrollState() }
    fun hide() {
        if (!dismissible.value) return
        scope.launch {
            state.hide()
            if (!state.isVisible) onDismissRequest()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = state,
        sheetMaxWidth = 640.dp,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = extraColors.modalScrim,
        shape = shape,
        tonalElevation = 0.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        // The material belongs inside the sheet's draggable layer. A modifier on its window
        // would remain stationary during drag and sample the wrong region of the underlying list.
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
        ) {
            // Material has already applied imePadding. Resolve the cap in the remaining safe area.
            val ratio = if (maxHeight < 450.dp) .82f else .72f
            val cap = minOf(620.dp, maxHeight * ratio)
            val pinActions = cap >= 320.dp
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = cap)
                    .notesGlass(GlassRole.Sheet, shape),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                        .clickable(onClickLabel = closeLabel, role = Role.Button) { hide() }
                        .semantics { dismiss(closeLabel) { hide(); true } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.width(38.dp).height(5.dp).clip(RoundedCornerShape(50))
                            .background(extraColors.textMuted.copy(alpha = .55f)),
                    )
                }
                // fill=false lets short content wrap. Only the body scrolls below the fixed handle.
                val body = Modifier.fillMaxWidth().weight(1f, fill = false)
                Column(if (scrollBody) body.verticalScroll(scroll) else body) {
                    content()
                    if (!pinActions) footer?.invoke()
                }
                if (pinActions) footer?.invoke()
            }
        }
    }
}

@Composable
internal fun NotesConfirmationSheet(
    icon: ImageVector,
    title: String,
    message: String,
    action: String,
    cancel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    target: String? = null,
    busy: Boolean = false,
    danger: Boolean = true,
) {
    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
        allowDismiss = !busy,
        footer = {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
                FormAction(action, onConfirm, Modifier.fillMaxWidth(), busy, danger)
                TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(cancel)
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(icon, if (danger) coralInk() else MaterialTheme.colorScheme.primary)
                Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            if (target != null) Text(target, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
