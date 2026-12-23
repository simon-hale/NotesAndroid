@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)

package com.notes.notes.ui.components

import android.graphics.RuntimeShader
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppLanguage
import com.notes.notes.ui.theme.LocalNotesExtraColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.*
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.awaitCancellation

internal val LocalGlassSource = compositionLocalOf<HazeState?> { null }
internal val LocalNotesLanguage = compositionLocalOf { AppLanguage.ZH_CN }
internal val LocalInToolbar = compositionLocalOf { false }

@Composable
internal fun notesLabel(zh: String, en: String): String =
    if (LocalNotesLanguage.current == AppLanguage.ZH_CN) zh else en

// The refraction band is wider than the polished lip. The face stays neutral under text.
internal enum class GlassRole(
    val band: Dp,
    val displacement: Dp,
    val strength: Float,
    val blur: Dp,
    val lip: Dp,
    val tint: Float,
) {
    Toolbar(15.dp, 14.dp, .82f, 8.dp, 4.dp, .25f),
    Address(17.dp, 13.dp, .76f, 10.dp, 4.8.dp, .29f),
    Navigation(18.dp, 17.dp, .89f, 7.dp, 4.6.dp, .18f),
    Lens(12.dp, 10.dp, .86f, 1.4.dp, 3.6.dp, .035f),
    Notice(13.dp, 10.dp, .64f, 13.dp, 3.5.dp, .32f),
    Sheet(17.dp, 12.dp, .67f, 16.dp, 5.dp, .30f),
}

private fun glassStyle(
    role: GlassRole,
    outline: RoundedCornerShape,
    panel: Color,
    dark: Boolean,
    motion: Boolean,
): GlassStyle {
    val lens = role == GlassRole.Lens
    val controls = role == GlassRole.Navigation || role == GlassRole.Toolbar || role == GlassRole.Address
    return GlassStyle.regular then GlassStyle {
        shape(outline)
        optics(
            refractionStrength = role.strength,
            refractionHeightFraction = if (controls) .23f else .15f,
            refractionDisplacement = role.displacement,
            refractionProfile = RefractionProfile.Edge(role.band),
            depth = if (lens) .42f else .90f,
            blurRadius = role.blur,
            refractionFoldStrength = if (controls || lens) .095f else .065f,
            refractionDetailIntensity = if (controls || lens) .64f else .45f,
        )
        backgroundColor(if (lens) Color.Transparent else panel)
        tint(panel.copy(alpha = role.tint))
        lightPosition(Alignment.TopStart)
        specularIntensity(if (dark) .46f else .65f)
        edgeShadow(Color.Black.copy(alpha = if (dark) .14f else .09f))
        ambientResponse(if (dark) .15f else .26f)
        edgeSoftness(1.05.dp)
        surfaceProfile(SurfaceProfile.Circle)
        chromaticAberrationMode(ChromaticAberrationMode.Simple)
        chromaticAberrationStrength(if (controls || lens) .025f else 0f)
        contrast(if (dark) .055f else .04f)
        whitePoint(if (dark) -.095f else .045f)
        chromaMultiplier(1f)
        contentNormalBlend(.08f)
        specularExponent(17f)
        fresnelExponent(2.65f)
        if (motion && controls) {
            interactionLightRadiusFraction(.42f)
            hovered { lightingIntensity(.16f) }
            pressed {
                animate(
                    toSpec = tween(NotesMotion.Press, easing = NotesMotion.Out),
                    fromSpec = tween(NotesMotion.Release, easing = NotesMotion.Out),
                ) {
                    lightingIntensity(if (dark) .31f else .44f)
                    refractionMultiplier(1.09f)
                }
            }
        }
    }
}

// Haze bends the actual scene. This thin, local highlight models a rounded cross-section
// even when the backdrop is a uniform page. Only a perimeter stroke uses this shader.
private const val BevelShader = """
    uniform float2 halfSize;
    uniform float radius;
    uniform float widthPx;
    uniform float dark;

    half4 main(float2 p) {
        float2 d = p - halfSize;
        float2 q = abs(d) - (halfSize - radius);
        float2 arc = max(q, float2(0.0));
        float len = length(arc);
        float2 normal = sign(d) * arc / max(len, 0.001);
        float inward = radius - len - min(max(q.x, q.y), 0.0);
        float t = clamp(inward / widthPx, 0.0, 1.0);
        float light = dot(normal, float2(-0.56, -0.8285));
        float front = max(0.0, light);
        float back = max(0.0, -light);

        // Light travels along the curved edge. The opposed, softer reflection sits
        // deeper in the glass, so long straight edges do not look like parallel rules.
        float2 uv = d / halfSize;
        float sweep = 0.5 - 0.5 * (0.64 * uv.x + 0.36 * uv.y);
        float key = front * front * (0.46 + 0.54 * sweep);
        float fill = back * back * (1.0 - 0.63 * sweep);
        float line = 1.0 - smoothstep(0.015, 0.16, t);
        float lip = (1.0 - smoothstep(0.10, 0.42, t)) * smoothstep(0.0, 0.10, t);
        float shoulder = smoothstep(0.14, 0.42, t) * (1.0 - smoothstep(0.42, 1.0, t));
        float bounce = smoothstep(0.22, 0.50, t) * (1.0 - smoothstep(0.50, 0.90, t));
        float glint = (0.18 + 0.73 * key + 0.27 * fill) * line
                    + (0.08 + 0.67 * key) * lip
                    + (0.038 + 0.43 * fill) * bounce;
        float shade = (0.18 + 0.17 * back - 0.065 * key) * line
                    + (0.025 + 0.127 * back) * lip
                    + (0.032 + 0.062 * key + 0.042 * fill) * shoulder;
        float reflection = glint * mix(0.91, 0.47, dark);
        float shadow = shade * mix(1.04, 1.30, dark) * (1.0 - reflection);
        float3 rgb = float3(0.975, 0.994, 1.0) * reflection + float3(0.035, 0.085, 0.16) * shadow;
        return half4(rgb, reflection + shadow);
    }
"""

@Composable
private fun Modifier.glassBevel(outline: RoundedCornerShape, width: Dp, dark: Boolean): Modifier {
    // The shader belongs to this surface. Updating sizes never changes a sibling's uniforms.
    val shader = remember {
        try { RuntimeShader(BevelShader) } catch (_: RuntimeException) { null }
    }
    return drawWithCache {
        val radius = outline.topStart.toPx(size, this).coerceAtMost(size.minDimension * .5f)
        val band = width.toPx().coerceAtMost(radius)
        val inset = band / 2f
        val corner = CornerRadius(radius - inset)
        val bounds = Size(size.width - band, size.height - band)
        val origin = Offset(inset, inset)
        val stroke = Stroke(band)
        val rim = shader?.let {
            it.setFloatUniform("halfSize", size.width / 2f, size.height / 2f)
            it.setFloatUniform("radius", radius)
            it.setFloatUniform("widthPx", band)
            it.setFloatUniform("dark", if (dark) 1f else 0f)
            ShaderBrush(it)
        }
        val fallback = Brush.linearGradient(listOf(
            Color.White.copy(alpha = if (dark) .26f else .84f),
            Color.Black.copy(alpha = .10f),
            Color.White.copy(alpha = if (dark) .12f else .55f),
        ))
        val fallbackWidth = 1.35.dp.toPx().coerceAtMost(band)
        val offset = fallbackWidth * .5f
        onDrawWithContent {
            drawContent()
            if (band > 0f) {
                if (rim != null && drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                    drawRoundRect(rim, origin, bounds, corner, style = stroke)
                } else {
                    drawRoundRect(fallback, Offset(offset, offset),
                        Size(size.width - fallbackWidth, size.height - fallbackWidth),
                        CornerRadius(radius - offset), style = Stroke(fallbackWidth))
                }
            }
        }
    }
}

@Composable
internal fun Modifier.notesGlass(
    role: GlassRole,
    outline: RoundedCornerShape = RoundedCornerShape(50),
): Modifier {
    val source = LocalGlassSource.current
    val highContrast = LocalHighContrast.current
    val motion = LocalMotionEnabled.current
    val colors = MaterialTheme.colorScheme
    val panel = if (role == GlassRole.Sheet) LocalNotesExtraColors.current.modalSurface else colors.surface
    val dark = panel.luminance() < .5f
    val lens = role == GlassRole.Lens
    val rail = role == GlassRole.Navigation
    val elevation = when (role) {
        GlassRole.Lens -> 0.dp
        GlassRole.Navigation -> 6.dp
        GlassRole.Toolbar, GlassRole.Address -> 5.dp
        GlassRole.Notice, GlassRole.Sheet -> 8.dp
    }
    val frame = shadow(
        elevation, outline, clip = false,
        ambientColor = Color.Black.copy(alpha = .18f),
        spotColor = Color.Black.copy(alpha = if (dark) .36f else .26f),
    ).clip(outline)
    if (highContrast) {
        return frame.background(panel).border(1.5.dp, colors.onSurface.copy(alpha = .65f), outline)
    }
    if (source == null) return frame.background(panel)
    val surface = frame.glassBevel(outline, role.lip, dark)
    val base = if (lens) {
        // Only attenuate the second optical pass. The rail stays visible through the middle.
        surface.background(if (dark) Color.White.copy(alpha = .05f) else colors.primary.copy(alpha = .075f))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val centre = Color.White.copy(alpha = if (dark) .075f else .22f)
                val edge = Color.White.copy(alpha = if (dark) .29f else .74f)
                val mask = Brush.radialGradient(
                    .64f to centre, .97f to edge,
                    radius = (size.minDimension / 2f).coerceAtLeast(1f),
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            }
    } else surface
    val input = remember(source) {
        HazeInput.Sources(source, retention = HazeSourceRetention.ClearWhenUnavailable)
    }
    val style = remember(outline, role, panel, dark, motion) {
        glassStyle(role, outline, panel, dark, motion)
    }
    val glass = base.hazeGlass(
        input = input, style = style,
        performanceMode = if (rail || lens) HazePerformanceMode.Quality else HazePerformanceMode.Balanced,
        expandLayerBounds = role != GlassRole.Sheet && role != GlassRole.Notice,
        interactionReducedMotionPolicy = if (motion) GlassReducedMotionPolicy.System
        else GlassReducedMotionPolicy.Reduced,
    )
    // Keep text behind the icons quiet while leaving the top and bottom bevels clear.
    // Dialog windows can temporarily have no source, so their content also gets a local backing.
    return when (role) {
        GlassRole.Navigation -> glass.background(remember(panel) {
            val edge = panel.copy(alpha = .045f)
            val centre = panel.copy(alpha = .52f)
            Brush.verticalGradient(0f to edge, .30f to centre, .70f to centre, 1f to edge)
        })
        GlassRole.Sheet -> glass.background(panel.copy(alpha = .78f))
        GlassRole.Notice -> glass.background(panel.copy(alpha = .50f))
        GlassRole.Address, GlassRole.Toolbar -> {
            val raised = if (dark) Color.White.copy(alpha = .036f) else panel.copy(alpha = .065f)
            glass.background(raised)
        }
        GlassRole.Lens -> glass
    }
}

/**
 * The lifted lens looks through the rail to the original page. A second, shorter bend
 * samples only the rail along the rim. Neither pass samples the icon row or the lens itself.
 */
@Composable
internal fun Modifier.raisedRailGlass(rail: HazeState): Modifier {
    val page = LocalGlassSource.current ?: return this
    val panel = MaterialTheme.colorScheme.surface
    val dark = panel.luminance() < .5f
    val face = remember(page) {
        HazeInput.Sources(page, retention = HazeSourceRetention.ClearWhenUnavailable)
    }
    val edge = remember(rail) {
        HazeInput.Sources(rail, retention = HazeSourceRetention.ClearWhenUnavailable)
    }
    val outline = remember { RoundedCornerShape(50) }
    val through = remember(dark) { liftedOptics(outline, dark, rim = false) }
    val folded = remember(dark) { liftedOptics(outline, dark, rim = true) }
    return shadow(5.dp, outline, clip = false,
        ambientColor = Color.Black.copy(alpha = .16f), spotColor = Color.Black.copy(alpha = .28f))
        .clip(outline)
        .glassBevel(outline, 4.6.dp, dark)
        .hazeGlass(
            input = face, style = through,
            performanceMode = HazePerformanceMode.Quality, expandLayerBounds = true,
        )
        // A low-contrast veil keeps the icon readable without softening detail.
        .background(panel.copy(alpha = if (dark) .27f else .32f))
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val clear = Color.Transparent
            val reflection = Color.White.copy(alpha = if (dark) .42f else .57f)
            val mask = Brush.radialGradient(
                .66f to clear, .80f to reflection, .90f to reflection.copy(alpha = .09f),
                .98f to reflection, 1f to clear,
                radius = (size.minDimension * .5f).coerceAtLeast(1f),
            )
            onDrawWithContent {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
        }
        .hazeGlass(
            input = edge, style = folded,
            performanceMode = HazePerformanceMode.Quality, expandLayerBounds = true,
        )
}

private fun liftedOptics(outline: RoundedCornerShape, dark: Boolean, rim: Boolean) =
    GlassStyle.clear then GlassStyle {
        shape(outline)
        optics(
            refractionStrength = if (rim) .94f else .86f,
            refractionHeightFraction = if (rim) .11f else .19f,
            refractionDisplacement = if (rim) 7.dp else 16.dp,
            refractionProfile = RefractionProfile.Edge(if (rim) 8.dp else 16.dp),
            depth = 0f,
            blurRadius = 0.dp,
            refractionFoldStrength = if (rim) .18f else .09f,
            refractionDetailIntensity = if (rim) .74f else .48f,
        )
        backgroundColor(Color.Transparent)
        tint(Color.Transparent)
        lightPosition(if (rim) Alignment.BottomEnd else Alignment.TopStart)
        specularIntensity(if (dark) .38f else .58f)
        edgeSoftness(if (rim) 1.6.dp else .9.dp)
        edgeShadow(Color.Black.copy(alpha = .11f))
        ambientResponse(.12f)
        surfaceProfile(SurfaceProfile.Circle)
        contrast(0f)
        whitePoint(0f)
        chromaMultiplier(1f)
        chromaticAberrationStrength(0f)
        contentNormalBlend(0f)
    }

@Composable
internal fun FloatingToolbar(
    modifier: Modifier = Modifier,
    outline: RoundedCornerShape = RoundedCornerShape(50),
    content: @Composable RowScope.() -> Unit,
) {
    val role = if (outline == NotesGroupShape) GlassRole.Address else GlassRole.Toolbar
    CompositionLocalProvider(LocalInToolbar provides true) {
        Row(
            modifier = modifier.notesGlass(role, outline).padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

// Include the whole foreground in Compose hit testing, even the gaps between controls.
// Its children still handle their own gestures. Siblings behind it do not receive the down.
internal fun Modifier.blockPointerPassthrough(): Modifier =
    pointerInput(Unit) { awaitCancellation() }

/**
 * Measure the pinned controls before laying out the list. Content padding is correct from frame
 * one, including at large font scales. The source never contains its own effects or an adjacent tab.
 */
@Composable
internal fun NotesPage(
    active: Boolean,
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 840.dp,
    header: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit,
) {
    val source = if (active) LocalGlassSource.current else null
    val paper = LocalNotesExtraColors.current.backgroundTop
    CompositionLocalProvider(LocalGlassSource provides source) {
        Box(modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            SubcomposeLayout(Modifier.widthIn(max = maxContentWidth).fillMaxSize()) { constraints ->
                val gutter = if (constraints.maxWidth < 360.dp.roundToPx()) 10.dp else 16.dp
                val head = subcompose("header") {
                    Column(
                        modifier = Modifier.fillMaxWidth().notesArrival()
                            .blockPointerPassthrough()
                            .drawWithCache {
                                val fade = Brush.verticalGradient(
                                    0f to paper, .72f to paper.copy(alpha = .94f),
                                    1f to paper.copy(alpha = 0f),
                                    endY = size.height + 8.dp.toPx(),
                                )
                                onDrawBehind {
                                    drawRect(fade, size = size.copy(height = size.height + 8.dp.toPx()))
                                }
                            }
                            .padding(horizontal = gutter, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = { header() },
                    )
                }.single().measure(constraints.copy(minHeight = 0))
                val inset = head.height.toDp() + 4.dp
                val body = subcompose("body") {
                    Box(
                        Modifier.fillMaxSize()
                            .then(if (source == null) Modifier else Modifier.hazeSource(source))
                            .background(paper)
                            .padding(horizontal = gutter),
                    ) { content(inset) }
                }.single().measure(constraints)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    body.placeRelative(0, 0)
                    head.placeRelative(0, 0)
                }
            }
        }
    }
}
