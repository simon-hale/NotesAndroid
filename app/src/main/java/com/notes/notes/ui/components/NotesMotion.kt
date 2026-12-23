package com.notes.notes.ui.components

import android.animation.ValueAnimator
import android.app.UiModeManager
import android.os.SystemClock
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal object NotesMotion {
    const val Press = 105
    const val Release = 155
    const val Select = 185
    const val Enter = 260
    const val Offset = 65
    const val ShowAfter = 300L
    const val KeepFor = 400L
    const val RingPeriod = 1400
    val Out = CubicBezierEasing(.16f, 1f, .30f, 1f)
    val Move = CubicBezierEasing(.20f, 0f, 0f, 1f)
}

internal val LocalMotionEnabled = compositionLocalOf { true }
internal val LocalHighContrast = compositionLocalOf { false }

@Composable
internal fun NotesInteractionPreferences(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val ui = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var animations by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    var contrast by remember(ui) { mutableStateOf(ui?.contrast ?: 0f) }
    DisposableEffect(ui, context) {
        val scaleListener = ValueAnimator.DurationScaleChangeListener { animations = it > 0f }
        val contrastListener = UiModeManager.ContrastChangeListener { contrast = it }
        ValueAnimator.registerDurationScaleChangeListener(scaleListener)
        ui?.addContrastChangeListener(context.mainExecutor, contrastListener)
        onDispose {
            ValueAnimator.unregisterDurationScaleChangeListener(scaleListener)
            ui?.removeContrastChangeListener(contrastListener)
        }
    }
    val pointerMotion = animations && LocalInputModeManager.current.inputMode != InputMode.Keyboard
    CompositionLocalProvider(
        LocalMotionEnabled provides pointerMotion,
        LocalHighContrast provides (contrast > 0f),
        content = content,
    )
}

/** Use the same source as the button so that a scroll cancellation also cancels its feedback. */
@Composable
internal fun Modifier.notesFeedback(
    source: MutableInteractionSource,
    shape: Shape,
    enabled: Boolean = true,
    shrink: Float = .965f,
): Modifier {
    if (!enabled) return this
    val down by source.collectIsPressedAsState()
    val hover by source.collectIsHoveredAsState()
    val focus by source.collectIsFocusedAsState()
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    var result = this
    if (shrink < 1f && LocalMotionEnabled.current) {
        val factor = animateFloatAsState(
            if (down) shrink else 1f,
            tween(if (down) NotesMotion.Press else NotesMotion.Release, easing = NotesMotion.Out),
            label = "notes-press",
        )
        result = result.graphicsLayer { scaleX = factor.value; scaleY = factor.value }
    }
    if (down || hover) {
        result = result.drawWithCache {
            val edge = shape.createOutline(size, layoutDirection, this)
            onDrawWithContent {
                drawContent()
                drawOutline(edge, accent.copy(alpha = if (down) .13f else .075f))
            }
        }
    }
    return if (focus) result.border(2.dp, ink, shape) else result
}

/** For an inline status only. Callers never gate content, actions or requests on this flag. */
@Composable
internal fun rememberBusyIndicator(busy: Boolean): Boolean {
    var shownAt by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(busy) {
        val start = shownAt
        if (busy && start == null) {
            delay(NotesMotion.ShowAfter)
            shownAt = SystemClock.uptimeMillis()
        } else if (!busy && start != null) {
            delay((NotesMotion.KeepFor - (SystemClock.uptimeMillis() - start)).coerceAtLeast(0L))
            shownAt = null
        }
    }
    return shownAt != null
}

private val LocalArrival = compositionLocalOf<androidx.compose.runtime.State<Float>?> { null }

/** Shared by the header and rail. Rotations and tab changes don't replay the launch. */
@Composable
internal fun NotesEntrance(ready: Boolean, content: @Composable () -> Unit) {
    var played by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val enabled = LocalMotionEnabled.current
    val progress = remember { androidx.compose.animation.core.Animatable(if (played) 1f else 0f) }
    LaunchedEffect(ready, enabled) {
        if (ready && !played && enabled) {
            played = true
            progress.animateTo(1f, tween(NotesMotion.Enter + NotesMotion.Offset, easing = androidx.compose.animation.core.LinearEasing))
        } else if (ready) {
            played = true
            progress.snapTo(1f)
        }
    }
    val entering by remember { derivedStateOf { progress.value < 1f } }
    val active = ready && enabled && entering
    CompositionLocalProvider(LocalArrival provides if (active) progress.asState() else null, content = content)
}

@Composable
internal fun Modifier.notesArrival(bottom: Boolean = false): Modifier {
    val phase = LocalArrival.current ?: return this
    return graphicsLayer {
        val time = phase.value * (NotesMotion.Enter + NotesMotion.Offset)
        val part = (time - if (bottom) NotesMotion.Offset else 0) / NotesMotion.Enter
        val value = NotesMotion.Out.transform(part.coerceIn(0f, 1f))
        alpha = .70f + value * .30f
        translationY = (if (bottom) 6.dp else (-4).dp).toPx() * (1f - value)
    }
}
