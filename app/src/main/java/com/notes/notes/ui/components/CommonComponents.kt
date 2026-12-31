package com.notes.notes.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription as description
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected as isSelected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.MessageTone
import com.notes.notes.core.PathSegment
import com.notes.notes.core.ThemeMode
import com.notes.notes.ui.theme.LocalNotesExtraColors

internal val NotesGroupRadius = 24.dp
internal val NotesGroupShape = RoundedCornerShape(NotesGroupRadius)

internal fun themeModeIcon(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Outlined.LightMode
    ThemeMode.DARK -> Icons.Outlined.DarkMode
}

// Keep the suffix visible at rest. The full name remains the only scroll and accessibility target.
@Composable
internal fun ScrollableName(name: String, style: TextStyle, color: Color) {
    key(name) {
        val scroll = rememberScrollState()
        val abbreviate by remember(scroll) {
            derivedStateOf { scroll.value == 0 && scroll.canScrollForward && !scroll.isScrollInProgress }
        }
        Box {
            Text(
                name, style = style, color = color, maxLines = 1, softWrap = false,
                modifier = Modifier.drawWithContent { if (!abbreviate) drawContent() }
                    .horizontalScroll(scroll),
            )
            if (abbreviate) {
                Text(
                    name, style = style, color = color, maxLines = 1, softWrap = false,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    scrollableSubtitle: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val narrow = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.25f
        val wrapSubtitle = narrow && !subtitle.isNullOrBlank()
        val subtitleContent = @Composable {
            if (!subtitle.isNullOrBlank()) {
                val style = MaterialTheme.typography.bodyMedium
                val muted = LocalNotesExtraColors.current.textMuted
                if (scrollableSubtitle) {
                    ScrollableName(subtitle, style, muted)
                } else {
                    Text(subtitle, style = style, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        title,
                        modifier = Modifier.semantics { heading() }.horizontalScroll(rememberScrollState()),
                        style = if (narrow) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1, softWrap = false,
                    )
                    if (!wrapSubtitle) subtitleContent()
                }
                FloatingToolbar {
                    Row(Modifier.horizontalScroll(rememberScrollState()), content = trailing)
                }
            }
            if (wrapSubtitle) subtitleContent()
        }
    }
}

@Composable
internal fun BusyLabel(label: String, busy: Boolean) {
    val shown = rememberBusyIndicator(busy)
    val loading = notesLabel("处理中", "Working")
    Row(
        modifier = Modifier.semantics { if (busy) stateDescription = loading },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(Modifier.size(18.dp))
        Text(label, Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
        Box(Modifier.size(18.dp)) {
            if (shown) {
                CircularProgressIndicator(
                    Modifier.fillMaxSize(), strokeWidth = 2.dp,
                    color = androidx.compose.material3.LocalContentColor.current,
                )
            }
        }
    }
}

@Composable
internal fun InfoPill(
    label: String,
    highlighted: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val ink = if (highlighted) colors.primary else colors.onSurfaceVariant
    Box(
        Modifier.heightIn(min = 48.dp)
            .selectable(highlighted, source, null, enabled = enabled, role = Role.Tab, onClick = onClick)
            .notesFeedback(source, CircleShape, enabled),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, maxLines = 1, style = MaterialTheme.typography.labelLarge,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            color = if (enabled) ink else ink.copy(alpha = .48f),
            modifier = Modifier.background(ink.copy(alpha = if (highlighted) .135f else .048f), CircleShape)
                .padding(horizontal = 13.dp, vertical = 8.dp),
        )
    }
}

/**
 * Ring drawn against the inner edge of an [ActionChip], without changing its size or its click area.
 *
 * [progress] is a `0..1` fraction for a determinate arc; `null` asks for the indeterminate spinner that
 * is used while a byte progress cannot be computed honestly.
 */
@Immutable
data class ChipProgressRing(
    val progress: Float?,
    val color: Color,
)

@Composable
fun ActionChip(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String,
    stateDescription: String? = null,
    progressRing: ChipProgressRing? = null,
) {
    val source = remember { MutableInteractionSource() }
    val inToolbar = LocalInToolbar.current
    Box(
        modifier = Modifier.size(48.dp)
            .semantics { if (stateDescription != null) this.stateDescription = stateDescription }
            .clip(CircleShape)
            .clickable(
                role = Role.Button, interactionSource = source, indication = null,
                onClick = onClick,
            )
            .notesFeedback(source, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(42.dp), shape = CircleShape,
            color = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary,
            border = if (inToolbar) null else BorderStroke(1.dp, iconRingColor()),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (progressRing != null) ChipProgressRingArc(progressRing, Modifier.fillMaxSize())
                Icon(icon, contentDescription, Modifier.size(21.dp))
            }
        }
    }
}

/**
 * Draws one chip ring with the Compose drawing API.
 *
 * The arc geometry and the stroke are only rebuilt when the size changes, and the spinning angle is
 * read inside the draw lambda, so an indeterminate ring invalidates the draw without recomposing.
 */
@Composable
private fun ChipProgressRingArc(
    ring: ChipProgressRing,
    modifier: Modifier = Modifier,
) {
    val spinAngle = if (ring.progress == null && LocalMotionEnabled.current) {
        val transition = rememberInfiniteTransition(label = "chip-ring-spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = NotesMotion.RingPeriod, easing = LinearEasing),
            ),
            label = "chip-ring-angle",
        )
    } else {
        null
    }

    Box(
        modifier = modifier.drawWithCache {
            val strokeWidth = CHIP_RING_STROKE_WIDTH.toPx()
            // Hug the inside of the button's own border instead of overlapping it.
            val inset = CHIP_RING_INSET.toPx() + strokeWidth / 2f
            val diameter = (size.minDimension - inset * 2f).coerceAtLeast(0f)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            onDrawBehind {
                val progress = ring.progress
                if (progress == null) {
                    drawArc(
                        color = ring.color,
                        startAngle = (spinAngle?.value ?: 0f) - 90f,
                        sweepAngle = CHIP_RING_INDETERMINATE_SWEEP,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                    return@onDrawBehind
                }
                val sweep = CHIP_RING_FULL_SWEEP * progress.coerceIn(0f, 1f)
                if (sweep > 0f) {
                    drawArc(
                        color = ring.color,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                }
            }
        }
    )
}

/** Stroke thickness of a chip ring. */
private val CHIP_RING_STROKE_WIDTH = 2.5.dp

/** Gap between the chip outline and the ring, so the ring reads as part of the button. */
private val CHIP_RING_INSET = 1.5.dp

private const val CHIP_RING_FULL_SWEEP = 360f
private const val CHIP_RING_INDETERMINATE_SWEEP = 100f


@Composable
fun StatusCard(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    MattePanel {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalNotesExtraColors.current.textMuted,
                )
            }
            if (actionLabel != null && onAction != null) {
                FormAction(actionLabel, onAction)
            }
        }
    }
}

/** Four static rows in the same icon/title/metadata grid as a file group. */
@Composable
internal fun DirectoryPlaceholder(message: String) {
    if (!rememberBusyIndicator(true)) return
    val muted = LocalNotesExtraColors.current.textMuted
    MattePanel(modifier = Modifier.semantics { description = message; liveRegion = LiveRegionMode.Polite }) {
        repeat(4) { index ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(40.dp).background(muted.copy(alpha = .10f), RoundedCornerShape(32)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(if (index % 2 == 0) .60f else .48f).height(13.dp)
                        .background(muted.copy(alpha = .16f), CircleShape))
                    Box(Modifier.fillMaxWidth(.34f).height(9.dp).background(muted.copy(alpha = .09f), CircleShape))
                }
            }
            if (index < 3) SectionDivider()
        }
    }
}

@Composable
fun LoadingCard(message: String) {
    if (!rememberBusyIndicator(true)) {
        Spacer(Modifier.height(56.dp))
        return
    }
    MattePanel {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.4.dp,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun LoginReminderCard(message: String, actionLabel: String, onAction: () -> Unit) {
    MattePanel {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = message,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            FormAction(actionLabel, onAction)
        }
    }
}

@Composable
fun BreadcrumbBar(
    paths: List<PathSegment>,
    rootLabel: String,
    onOpenRoot: () -> Unit,
    onPathClick: (PathSegment) -> Unit,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(paths) {
        // Run after the path was laid out. Manual horizontal scrolling is left alone afterwards.
        androidx.compose.runtime.withFrameNanos { }
        scrollState.scrollTo(scrollState.maxValue)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BreadcrumbItem(
            label = rootLabel,
            icon = Icons.Outlined.Home,
            highlighted = paths.size <= 1,
            onClick = onOpenRoot,
        )
        paths.drop(1).forEach { path ->
            Text(
                text = "›",
                style = MaterialTheme.typography.labelMedium,
                color = LocalNotesExtraColors.current.textMuted,
            )
            BreadcrumbItem(
                label = path.name,
                highlighted = path == paths.lastOrNull(),
                onClick = { onPathClick(path) },
            )
        }
    }
}

@Composable
private fun BreadcrumbItem(
    label: String,
    icon: ImageVector? = null,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val extraColors = LocalNotesExtraColors.current
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier.semantics { isSelected = highlighted }.notesFeedback(source, NotesGroupShape),
        interactionSource = source,
        onClick = onClick,
        shape = NotesGroupShape,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = .075f) else Color.Transparent,
        contentColor = if (highlighted) {
            MaterialTheme.colorScheme.onSurface
        } else {
            extraColors.textMuted
        },
        border = null,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 30.dp).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LoadingOverlay(title: String, subtitle: String) {
    val extra = LocalNotesExtraColors.current
    val visible = rememberBusyIndicator(true)
    Box(
        Modifier.fillMaxSize().blockPointerPassthrough()
            .background(if (visible) extra.modalScrim else extra.backgroundTop)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (visible) {
            Row(
                Modifier.widthIn(max = 360.dp).notesGlass(GlassRole.Notice, RoundedCornerShape(26.dp))
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.4.dp)
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = extra.textMuted)
                }
            }
        }
    }
}

@Composable
fun SectionListCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    MattePanel(modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            content = content,
        )
    }
}

@Composable
fun NotesSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        NotesSnackbar(data = data)
    }
}

@Composable
private fun NotesSnackbar(data: SnackbarData) {
    val extraColors = LocalNotesExtraColors.current
    val tone = (data.visuals as? NotesSnackbarVisuals)?.tone ?: MessageTone.INFO
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accentColor = when (tone) {
        MessageTone.SUCCESS -> extraColors.success
        MessageTone.ERROR -> extraColors.danger
        MessageTone.WARNING -> extraColors.warning
        MessageTone.INFO -> MaterialTheme.colorScheme.primary
    }
    val icon = when (tone) {
        MessageTone.SUCCESS -> Icons.Rounded.CheckCircle
        MessageTone.ERROR -> Icons.Rounded.ErrorOutline
        MessageTone.WARNING -> Icons.Rounded.WarningAmber
        MessageTone.INFO -> Icons.Rounded.Info
    }

    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 480.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .notesGlass(GlassRole.Notice, RoundedCornerShape(26.dp))
                .background(accentColor.copy(alpha = if (isDarkSurface) .11f else .065f))
                .padding(start = 16.dp, end = 3.dp, top = 3.dp, bottom = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(19.dp), tint = accentColor)
            Text(
                data.visuals.message,
                Modifier.weight(1f, fill = false).padding(vertical = 7.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface, maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = data::dismiss) {
                Icon(Icons.Outlined.Close, notesLabel("关闭", "Dismiss"), Modifier.size(18.dp), tint = extraColors.textMuted)
            }
        }
    }
}

data class NotesSnackbarVisuals(
    override val message: String,
    val tone: MessageTone,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
) : SnackbarVisuals

fun notesSnackbarVisuals(
    message: String,
    tone: MessageTone,
): SnackbarVisuals = NotesSnackbarVisuals(
    message = message,
    tone = tone,
)

@Composable
fun UserInitialAvatar(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    val label = text.trim().take(1).ifBlank { "N" }.uppercase()
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

@Composable
private fun iconRingColor(): Color {
    val surfaceIsDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return LocalNotesExtraColors.current.borderStrong.copy(alpha = if (surfaceIsDark) 0.96f else 0.88f)
}

@Composable
internal fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    val wash = if (selected) colors.primary.copy(alpha = if (LocalHighContrast.current) .18f else .095f)
    else Color.Transparent
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
            .background(wash)
            .selectable(selected, source, null, role = Role.RadioButton, onClick = onClick)
            .notesFeedback(source, shape, shrink = 1f)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        leading?.invoke()
        Text(
            title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.primary else colors.onSurface,
        )
        Box(Modifier.size(22.dp)) {
            if (selected) Icon(Icons.Rounded.Check, null, Modifier.fillMaxSize(), tint = colors.primary)
        }
    }
}

@Composable
internal fun SectionDivider(start: Dp = 66.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start, end = 16.dp),
        thickness = Dp.Hairline,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (LocalHighContrast.current) .55f else .20f),
    )
}

/** The leading tile, text baseline and action targets line up across disk and transfer lists. */
@Composable
internal fun SectionRow(
    title: String,
    icon: ImageVector,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    selected: Boolean = false,
    located: Boolean = false,
    scrollableTitle: Boolean = false,
    onClick: (() -> Unit)? = null,
    format: String? = null,
    onLongClick: (() -> Unit)? = null,
    details: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val interaction = when {
        onClick == null -> Modifier
        onLongClick != null -> Modifier.combinedClickable(source, null, role = Role.Button,
            onClick = onClick, onLongClick = onLongClick)
        else -> Modifier.clickable(source, null, role = Role.Button, onClick = onClick)
    }.notesFeedback(source, NotesGroupShape, shrink = 1f)
    val highlight = when {
        located -> {
            val contrast = LocalHighContrast.current
            val dark = colors.surface.luminance() < .5f
            Modifier.background(colors.primary.copy(alpha = if (dark) .10f else .065f))
                .border(
                    if (contrast) 2.dp else 1.5.dp,
                    colors.primary.copy(alpha = if (contrast) .85f else .48f),
                    NotesGroupShape,
                )
        }
        selected -> Modifier.background(colors.primary.copy(alpha = .10f))
        else -> Modifier
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().semantics { if (selected) isSelected = true }
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .clip(NotesGroupShape).then(highlight).then(interaction),
    ) {
        val scale = LocalDensity.current.fontScale
        // Leave enough room for a full timestamp at the user's font size.
        val stack = if (details != null) maxWidth < 206.dp + 136.dp * scale
        else maxWidth < 160.dp + 64.dp * scale
        val actions = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
        Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 10.dp, bottom = if (stack) 0.dp else 10.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconTile(if (selected) Icons.Rounded.Check else icon, if (selected) colors.primary else iconTint)
                    if (!format.isNullOrBlank()) {
                        Text(
                            format, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                            ),
                            color = lerp(colors.onSurface, iconTint, .64f),
                            modifier = Modifier.background(iconTint.copy(alpha = .12f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val style = MaterialTheme.typography.titleMedium
                    if (scrollableTitle) {
                        ScrollableName(title, style, colors.onSurface)
                    } else {
                        Text(title, style = style, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    details?.invoke()
                }
                if (!stack) actions()
            }
            if (stack) Box(Modifier.align(Alignment.End)) { actions() }
        }
    }
}

@Composable
internal fun RowActionButton(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val focus by source.collectIsFocusedAsState()
    val hover by source.collectIsHoveredAsState()
    val colors = MaterialTheme.colorScheme
    val ink = if (danger) coralInk() else lerp(colors.onSurfaceVariant, colors.onSurface, .18f)
    val alpha = when {
        !enabled -> 0f
        down || focus -> .21f
        hover -> .11f
        else -> 0f
    }
    val glow = if (LocalMotionEnabled.current) {
        animateFloatAsState(alpha, tween(if (down) NotesMotion.Press else NotesMotion.Release), label = "row-action")
    } else rememberUpdatedState(alpha)
    Box(
        Modifier.size(48.dp)
            .clickable(source, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .drawWithCache {
                val brush = Brush.radialGradient(listOf(ink, ink.copy(alpha = .68f), ink.copy(alpha = 0f)))
                onDrawBehind {
                    if (glow.value > 0f) drawCircle(brush, alpha = glow.value)
                    if (focus && enabled) drawCircle(ink, 19.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(20.dp), tint = if (enabled) ink else ink.copy(alpha = .38f))
    }
}
