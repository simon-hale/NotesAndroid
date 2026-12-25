package com.notes.notes.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppStrings
import com.notes.notes.core.AppTab
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TabItem(val tab: AppTab, val icon: ImageVector, val label: String)

private const val HoldMillis = 140L
private val TabSlide = tween<Float>(durationMillis = 165, easing = CubicBezierEasing(.22f, .68f, .25f, 1f))
private enum class RailPhase { Pending, Tracking, Settling }

// A fresh contact owns the hold timer. Its position stays fractional until the pointer is lifted.
@Stable
private class RailContact(initial: Float) {
    var position by mutableFloatStateOf(initial)
    var phase by mutableStateOf(RailPhase.Pending)
}

@Composable
internal fun LiquidGlassBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    strings: AppStrings,
    metrics: BottomBarLayoutMetrics,
    modifier: Modifier = Modifier,
) {
    val items = remember(strings.nav) {
        listOf(
            TabItem(AppTab.DISK, Icons.Rounded.FolderOpen, strings.nav.disk),
            TabItem(AppTab.READING, Icons.AutoMirrored.Rounded.Article, strings.nav.read),
            TabItem(AppTab.ACCOUNT, Icons.Rounded.ManageAccounts, strings.nav.account),
        )
    }
    val selected = items.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    // The view model filters reselects against live state. Two taps can precede recomposition.
    val select by rememberUpdatedState(onSelectTab)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motion = LocalMotionEnabled.current
    val colors = MaterialTheme.colorScheme
    val railSource = rememberHazeState()
    val optics = !LocalHighContrast.current && LocalGlassSource.current != null
    var contact by remember { mutableStateOf<RailContact?>(null) }

    LaunchedEffect(contact) {
        val finger = contact ?: return@LaunchedEffect
        delay(HoldMillis)
        if (contact === finger && finger.phase == RailPhase.Pending) finger.phase = RailPhase.Tracking
    }
    // Only a hold owns a spring. A new down also interrupts a previous release.
    val hold = contact?.takeUnless { it.phase == RailPhase.Pending }
    val tracking = hold?.phase == RailPhase.Tracking
    val highlighted by remember(selected, hold, tracking) {
        derivedStateOf {
            if (tracking) hold.position.roundToInt().coerceIn(items.indices)
            else selected
        }
    }

    // Capture the bare rail once. The icon row is always above both optical layers.
    Box(modifier.width(metrics.railWidth(items.size)).height(metrics.railHeight)) {
        Box(
            Modifier.matchParentSize()
                .then(if (optics) Modifier.hazeSource(railSource) else Modifier)
                .notesGlass(GlassRole.Navigation),
        )
        Box(
            Modifier.fillMaxSize().padding(metrics.railPadding)
                .selectableGroup()
                .pointerInput(metrics, rtl, items.size) {
                    val sign = if (rtl) -1f else 1f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val pitch = size.width.toFloat() / items.size
                        if (pitch <= 0f) return@awaitEachGesture
                        fun slot(x: Float) = (if (rtl) size.width - x else x) / pitch - .5f
                        val last = items.lastIndex.toFloat()
                        val finger = RailContact(slot(down.position.x).coerceIn(0f, last))
                        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                        val slop = viewConfiguration.touchSlop
                        var lastMove = down.uptimeMillis
                        var moved = false
                        contact = finger
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val point = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (point.isConsumed || event.changes.size != 1) {
                                    event.changes.forEach { it.consume() }
                                    break
                                }
                                val delta = point.position - down.position
                                val raw = slot(point.position.x)
                                val bounded = raw.coerceIn(0f, last)
                                // Record even sub-slop motion, so a hold wakes at the actual fingertip.
                                finger.position = bounded + ((raw - bounded) * .12f).coerceIn(-.06f, .06f)
                                if (point.position.x != point.previousPosition.x) lastMove = point.uptimeMillis
                                tracker.addPosition(point.uptimeMillis, point.position)
                                if (abs(delta.x) >= slop) moved = true
                                if (finger.phase == RailPhase.Pending) {
                                    if (abs(delta.y) > slop && abs(delta.y) > abs(delta.x)) {
                                        point.consume()
                                        break
                                    }
                                    if (point.pressed && point.uptimeMillis - down.uptimeMillis >= HoldMillis) {
                                        finger.phase = RailPhase.Tracking
                                    } else if (!moved) {
                                        // The child selectable commits a tap on up without a timer.
                                        if (!point.pressed) break
                                        continue
                                    }
                                    // A quick horizontal swipe can still select on up, but cannot lift.
                                }
                                point.consume()
                                if (!point.pressed) {
                                    // A flick has limited lead. A paused finger always picks its nearest slot.
                                    val lead = if (moved && point.uptimeMillis - lastMove < 70L) {
                                        (tracker.calculateVelocity().x * sign / pitch * .035f).coerceIn(-.26f, .26f)
                                    } else 0f
                                    val target = (bounded + lead).roundToInt().coerceIn(items.indices)
                                    select(items[target].tab)
                                    break
                                }
                            }
                        } finally {
                            if (contact === finger) {
                                if (finger.phase == RailPhase.Tracking) {
                                    finger.phase = RailPhase.Settling
                                } else contact = null
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            RailLens(metrics, items.size, selected, hold, motion, if (optics) railSource else null) {
                if (contact === it) contact = null
            }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val source = remember { MutableInteractionSource() }
                    val focused by source.collectIsFocusedAsState()
                    val hovered by source.collectIsHoveredAsState()
                    val ink = when {
                        highlighted == index -> colors.primary
                        hovered -> colors.onSurface
                        else -> colors.onSurfaceVariant
                    }
                    val tint = if (motion && tracking) {
                        animateColorAsState(ink, tween(85), label = "tab-ink").value
                    } else ink
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .selectable(
                                selected = selected == index, interactionSource = source, indication = null,
                                role = Role.Tab,
                                onClick = {
                                    // Also covers keyboard and accessibility activation.
                                    contact = null
                                    select(item.tab)
                                },
                            )
                            .then(if (focused) Modifier.border(2.dp, colors.onSurface, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(item.icon, item.label, Modifier.size(23.dp), tint = tint)
                    }
                }
            }
        }
    }
}

/** Only the artwork overflows. Keep the layout box and all three hit targets fixed. */
@Composable
private fun RailLens(
    metrics: BottomBarLayoutMetrics,
    count: Int,
    selected: Int,
    hold: RailContact?,
    motion: Boolean,
    rail: HazeState?,
    onSettled: (RailContact) -> Unit,
) {
    val tracking = hold?.phase == RailPhase.Tracking
    val target = if (tracking) hold.position else selected.toFloat()
    val magnifying = motion && hold != null
    val follow = animateFloatAsState(
        target,
        animationSpec = when {
            !motion -> snap()
            // Selection is already committed. Retarget a single in-flight slide, never queue taps.
            hold == null -> TabSlide
            tracking -> spring(dampingRatio = .98f, stiffness = 2450f, visibilityThreshold = .001f)
            else -> spring(dampingRatio = .86f, stiffness = 820f, visibilityThreshold = .001f)
        },
        label = "rail-position",
    )
    val lift = remember(hold) { Animatable(0f) }
    LaunchedEffect(hold, tracking, motion) {
        if (hold == null) return@LaunchedEffect
        if (motion) {
            lift.animateTo(
                if (tracking) 1f else 0f,
                spring(dampingRatio = .88f, stiffness = if (tracking) 880f else 640f),
            )
        }
        if (!tracking) onSettled(hold)
    }
    val accent = MaterialTheme.colorScheme.primary
    val rest = metrics.lensVisualSize
    val overhang = minOf(5.dp, metrics.screenBottomGap * .75f)
    val diameter = metrics.railHeight + overhang * 2
    val showGlass by remember(lift) { derivedStateOf { lift.value > .001f } }
    // offset places the source at its actual sampling position, including in RTL.
    Box(
        Modifier.size(rest).offset {
            val x = if (motion) follow.value else target
            IntOffset(((x + .5f) * metrics.itemTouchSize.toPx() - rest.toPx() * .5f).roundToInt(), 0)
        },
    ) {
        CompositionLocalProvider(LocalGlassSource provides rail) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        val pressure = if (magnifying) lift.value.coerceIn(0f, 1f) else 0f
                        val factor = 1f + (diameter / rest - 1f) * pressure
                        scaleX = factor
                        scaleY = factor
                        // No extra resting contour underneath the clear lens.
                        alpha = if (rail != null) 1f - pressure else 1f
                    }
                    .then(
                        if (rail != null) Modifier.notesGlass(GlassRole.Lens)
                        else Modifier.background(accent.copy(alpha = .14f), CircleShape)
                            .border(1.dp, accent, CircleShape)
                    ),
            )
        }
        if (showGlass && magnifying && rail != null) {
            // Measure at the final diameter. No upscaled bitmap or remeasurement on every frame.
            Box(
                Modifier.matchParentSize()
                    .wrapContentSize(Alignment.Center, unbounded = true)
                    .size(diameter)
                    .graphicsLayer {
                        val pressure = lift.value.coerceIn(0f, 1f)
                        val lag = abs(target - follow.value).coerceAtMost(.6f)
                        val scale = 1f - (1f - rest / diameter) * (1f - pressure)
                        scaleX = scale * (1f + pressure * (.035f + .14f * lag))
                        scaleY = scale * (1f - pressure * .045f * lag)
                        alpha = pressure
                    }
                    .raisedRailGlass(rail),
            )
            // Reduce contrast only where sharp page details would collide with a glyph.
            // This sits below the icon row and is absent on taps and at rest.
            val paper = MaterialTheme.colorScheme.surface
            Box(
                Modifier.matchParentSize().drawWithCache {
                    val pitch = metrics.itemTouchSize.toPx()
                    val radius = 18.dp.toPx()
                    val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                    val guard = Brush.radialGradient(
                        0f to paper.copy(alpha = .68f),
                        .52f to paper.copy(alpha = .57f),
                        1f to paper.copy(alpha = 0f),
                        center = Offset.Zero, radius = radius,
                    )
                    onDrawBehind {
                        val pressure = lift.value.coerceIn(0f, 1f)
                        val reach = (rest.toPx() + (diameter.toPx() - rest.toPx()) * pressure) * .5f
                        for (index in 0 until count) {
                            val dx = (index - follow.value) * pitch * direction
                            val coverage = ((reach - abs(dx)) / radius).coerceIn(0f, 1f)
                            if (coverage > 0f) {
                                translate(center.x + dx, center.y) {
                                    drawCircle(guard, radius, Offset.Zero, alpha = pressure * coverage)
                                }
                            }
                        }
                    }
                },
            )
        }
    }
}
