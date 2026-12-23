package com.notes.notes.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.notes.notes.ui.theme.LocalNotesExtraColors

internal val NotesGroupRadius = 24.dp
internal val NotesGroupShape = RoundedCornerShape(NotesGroupRadius)

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extraColors = LocalNotesExtraColors.current
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Surface(
            modifier = modifier.fillMaxWidth().notesFeedback(source, NotesGroupShape, shrink = 1f),
            interactionSource = source,
            onClick = onClick,
            shape = NotesGroupShape,
            color = extraColors.panelTop,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, extraColors.borderStrong),
            shadowElevation = 0.dp,
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = NotesGroupShape,
            color = extraColors.panelTop,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, extraColors.borderStrong),
            shadowElevation = 0.dp,
        ) {
            Column(content = content)
        }
    }
}

// Keep the suffix visible at rest. The full name remains the only scroll and accessibility target.
@Composable
private fun ScrollableName(name: String, style: TextStyle, color: Color) {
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
                    color = if (busy) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
fun InfoPill(
    label: String,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val extraColors = LocalNotesExtraColors.current
    val shape = RoundedCornerShape(999.dp)
    val containerColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val content = @Composable {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
    if (onClick != null) {
        val source = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier.semantics { isSelected = highlighted }.notesFeedback(source, shape),
            interactionSource = source,
            onClick = onClick,
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(1.dp, if (highlighted) containerColor else extraColors.borderStrong),
            shadowElevation = 0.dp,
            content = content,
        )
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(1.dp, if (highlighted) containerColor else extraColors.borderStrong),
            content = content,
        )
    }
}

@Composable
private fun SectionRowContent(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    resolvedIconBackground: Color?,
    tint: Color,
    scrollableTitle: Boolean,
    trailing: @Composable RowScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        val stack = scrollableTitle && subtitle != null &&
                (maxWidth < 316.dp || (LocalDensity.current.fontScale > 1.25f && maxWidth < 460.dp))
        val actions = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (icon == null) 36.dp else 48.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    IconBubble(icon = icon, background = resolvedIconBackground, tint = tint)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val style = MaterialTheme.typography.titleMedium
                    val color = MaterialTheme.colorScheme.onSurface
                    if (scrollableTitle) {
                        ScrollableName(title, style, color)
                    } else {
                        Text(title, style = style, color = color, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = LocalNotesExtraColors.current.textMuted,
                        )
                    }
                }
                if (!stack) actions()
            }
            if (stack) Box(Modifier.align(Alignment.End)) { actions() }
        }
    }
}

@Composable
private fun ClickableSectionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    resolvedIconBackground: Color?,
    tint: Color,
    scrollableTitle: Boolean,
    onClick: () -> Unit,
    selected: Boolean,
    trailing: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier.fillMaxWidth()
            .semantics { if (selected) isSelected = true }
            .notesFeedback(source, NotesGroupShape, shrink = 1f),
        interactionSource = source,
        onClick = onClick,
        // Settings and sort choices already have a trailing check. Reserve row tint for disk items.
        shape = NotesGroupShape,
        color = if (selected && icon != null) MaterialTheme.colorScheme.primary.copy(alpha = .065f)
        else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp,
    ) {
        SectionRowContent(
            title = title,
            subtitle = subtitle,
            icon = icon,
            resolvedIconBackground = resolvedIconBackground,
            tint = tint,
            scrollableTitle = scrollableTitle,
            trailing = trailing,
        )
    }
}

@Composable
private fun StaticSectionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    resolvedIconBackground: Color?,
    tint: Color,
    scrollableTitle: Boolean,
    trailing: @Composable RowScope.() -> Unit,
) {
    SectionRowContent(
        title = title,
        subtitle = subtitle,
        icon = icon,
        resolvedIconBackground = resolvedIconBackground,
        tint = tint,
        scrollableTitle = scrollableTitle,
        trailing = trailing,
    )
}

@Composable
fun SettingsCard(
    title: String,
    description: String? = null,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassPanel {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBubble(
                    icon = icon,
                    background = null,
                    size = 42.dp,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!description.isNullOrBlank()) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalNotesExtraColors.current.textMuted,
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun SectionHeading(title: String, action: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = LocalNotesExtraColors.current.textMuted,
        )
        if (!action.isNullOrBlank()) {
            Text(
                text = action,
                style = MaterialTheme.typography.labelMedium,
                color = LocalNotesExtraColors.current.textMuted,
            )
        }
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
    GlassPanel {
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
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** Four static rows in the same icon/title/metadata grid as a file group. */
@Composable
internal fun DirectoryPlaceholder(message: String) {
    if (!rememberBusyIndicator(true)) return
    val muted = LocalNotesExtraColors.current.textMuted
    GlassPanel(modifier = Modifier.semantics { description = message; liveRegion = LiveRegionMode.Polite }) {
        repeat(4) { index ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(40.dp).background(muted.copy(alpha = .10f), CircleShape))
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
    GlassPanel {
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
    GlassPanel {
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
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(999.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ThemeSummaryPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    InfoPill(
        label = label,
        icon = icon,
        highlighted = true,
        onClick = onClick,
    )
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
        Modifier.fillMaxSize().background(if (visible) extra.modalScrim else extra.backgroundTop)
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
    GlassPanel(modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            content = content,
        )
    }
}

@Composable
fun SectionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackground: Color? = null,
    emphasizeIconBackground: Boolean = false,
    selected: Boolean = false,
    scrollableTitle: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val resolvedIconBackground = when {
        selected -> weakEmphasisIconLayerColor()
        emphasizeIconBackground -> iconBackground ?: neutralIconLayerColor()
        else -> iconBackground
    }
    if (onClick != null) {
        ClickableSectionRow(
            title = title,
            subtitle = subtitle,
            icon = icon,
            resolvedIconBackground = resolvedIconBackground,
            tint = if (selected) MaterialTheme.colorScheme.primary else iconTint,
            scrollableTitle = scrollableTitle,
            onClick = onClick,
            selected = selected,
            trailing = trailing,
        )
    } else {
        StaticSectionRow(
            title = title,
            subtitle = subtitle,
            icon = icon,
            resolvedIconBackground = resolvedIconBackground,
            tint = if (selected) MaterialTheme.colorScheme.primary else iconTint,
            scrollableTitle = scrollableTitle,
            trailing = trailing,
        )
    }
}

@Composable
fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 70.dp, end = 16.dp),
        color = LocalNotesExtraColors.current.borderStrong,
        thickness = 1.dp,
    )
}

@Composable
fun RowActionButton(
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentDescription: String,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.size(48.dp).clip(CircleShape)
            .clickable(
                enabled = enabled, role = Role.Button,
                interactionSource = source, indication = null, onClick = onClick,
            )
            .notesFeedback(source, CircleShape, enabled),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            Modifier.size(34.dp), shape = CircleShape,
            color = if (enabled) containerColor else containerColor.copy(alpha = .45f),
            contentColor = if (enabled) tint else tint.copy(alpha = .38f),
            border = BorderStroke(1.dp, iconRingColor()),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription, Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun InlineBanner(
    message: String,
    highlighted: Boolean = false,
) {
    val extraColors = LocalNotesExtraColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            extraColors.textMuted
        },
        border = BorderStroke(1.dp, extraColors.borderStrong),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            style = MaterialTheme.typography.bodySmall,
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
fun PrimaryActionButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        modifier = modifier.heightIn(min = 48.dp).notesFeedback(source, CircleShape, enabled, shrink = .985f),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondaryActionButton(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        modifier = modifier.heightIn(min = 48.dp).notesFeedback(source, CircleShape, enabled, shrink = .985f),
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
    ) {
        Text(label, textAlign = TextAlign.Center)
    }
}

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
fun SelectionCheck(selected: Boolean) {
    // Keep the label and any swatch stationary when the selection changes.
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(4.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
internal fun IconBubble(
    icon: ImageVector,
    background: Color?,
    tint: Color,
    size: Dp = 40.dp,
) {
    if (background == null) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(size / 2.1f),
                tint = tint,
            )
        }
        return
    }
    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = background,
        contentColor = tint,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(size / 2.1f),
            )
        }
    }
}

@Composable
private fun neutralIconLayerColor(): Color {
    val surfaceIsDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (surfaceIsDark) {
        LocalNotesExtraColors.current.borderStrong.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
}

@Composable
private fun weakEmphasisIconLayerColor(): Color {
    val surfaceIsDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return MaterialTheme.colorScheme.primary.copy(alpha = if (surfaceIsDark) 0.24f else 0.12f)
}

@Composable
private fun iconRingColor(): Color {
    val surfaceIsDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return LocalNotesExtraColors.current.borderStrong.copy(alpha = if (surfaceIsDark) 0.96f else 0.88f)
}
