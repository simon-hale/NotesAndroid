@file:OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)

package com.notes.notes.ui.components

import android.content.res.Configuration
import android.graphics.RenderEffect as AndroidEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppLanguage
import com.notes.notes.ui.theme.LocalNotesExtraColors
import dev.chrisbanes.haze.HazeEffectDrawScope
import dev.chrisbanes.haze.HazeEffectFactory
import dev.chrisbanes.haze.HazeEffectRenderer
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.TrimMemoryLevel
import dev.chrisbanes.haze.glass.*
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlin.math.ceil
import kotlinx.coroutines.awaitCancellation

internal val LocalGlassSource = compositionLocalOf<HazeState?> { null }
internal val LocalNotesLanguage = compositionLocalOf { AppLanguage.ZH_CN }
internal val LocalInToolbar = compositionLocalOf { false }

@Composable
internal fun notesLabel(zh: String, en: String): String =
    if (LocalNotesLanguage.current == AppLanguage.ZH_CN) zh else en

// Ordinary surfaces have one shared rim. Only the lifted lens uses a layered bevel.
// The resting lens samples the finished rail, so it has no second colour field.
internal enum class GlassRole(
    val band: Dp,
    val displacement: Dp,
    val blur: Dp,
    val body: Float,
) {
    Toolbar(14.dp, 16.dp, 25.dp, .44f),
    Address(17.dp, 21.dp, 31.dp, .43f),
    Navigation(15.dp, 17.dp, 25.dp, .39f),
    Lens(11.dp, 10.dp, 3.dp, 0f),
    Notice(18.dp, 21.dp, 32.dp, .50f),
    Sheet(20.dp, 24.dp, 37.dp, .33f),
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
            refractionStrength = if (lens) .91f else .84f,
            refractionHeightFraction = if (controls) .23f else .15f,
            refractionDisplacement = role.displacement,
            refractionProfile = RefractionProfile.Edge(role.band),
            depth = 1f,
            blurRadius = role.blur,
            refractionFoldStrength = 0f,
            refractionDetailIntensity = 0f,
        )
        backgroundColor(if (lens) Color.Transparent else panel)
        tint(panel.copy(alpha = if (lens) .018f else .12f))
        // The single border below owns the contour, including on the resting lens.
        specularIntensity(0f)
        edgeShadow(Color.Transparent)
        ambientResponse(0f)
        edgeSoftness(0.dp)
        surfaceProfile(SurfaceProfile.Circle)
        chromaticAberrationStrength(0f)
        contrast(.025f)
        whitePoint(if (dark) -.065f else .023f)
        chromaMultiplier(if (lens) 1f else 1.20f)
        contentNormalBlend(0f)
        // The rail is a passive sampling surface. The lens owns all gesture feedback.
        if (motion && controls && role != GlassRole.Navigation) {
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

// A colour moment, not a second image of the text. RGB stores the weighted hue,
// alpha also carries exposure which could conflict with the foreground theme.
// Keeping this premultiplied lets a Gaussian mix neighbouring colours correctly.
private const val LightSources = """
    uniform shader page;
    uniform float night;

    half4 main(float2 p) {
        float4 s = page.eval(p);
        float3 c = clamp(s.rgb / max(s.a, 0.001), 0.0, 1.0);
        float hi = max(c.r, max(c.g, c.b));
        float lo = min(c.r, min(c.g, c.b));
        float range = hi - lo;
        float weight = smoothstep(0.123, 0.28, range) * smoothstep(0.29, 0.49, hi);
        // Unit sum preserves coverage even when complementary hues overlap.
        float3 ink = c - lo;
        float3 hue = ink / max(ink.r + ink.g + ink.b, 0.001);
        float luma = dot(c, float3(0.213, 0.715, 0.072));
        float conflict = mix(1.0 - luma, luma, night);
        return half4(hue * weight, mix(conflict, 1.0, weight)) * s.a;
    }
"""

// Outward unit normal and signed distance into the rounded rectangle. The
// two passes work in different units but share exactly the same corner curve.
private const val Contour = """
    uniform float2 halfSize;
    uniform float radius;

    float3 contour(float2 d) {
        float2 q = abs(d) - halfSize + radius;
        float2 arc = max(q, float2(0.0));
        float len = length(arc);
        float depth = radius - len - min(max(q.x, q.y), 0.0);
        float2 n = sign(d) * arc / max(len, 0.001);
        return float3(n, depth);
    }
"""

// One unit here is one dp. Only the diffused field is sampled, never the controls.
// The same rounded-rectangle normal drives the caustic and the full-resolution lip.
private const val CurvedLight = """
    uniform shader field;
    uniform float2 centre;
    $Contour
    uniform float band;
    uniform float reach;
    uniform float body;
    uniform float night;
    uniform float3 paper;

    half4 main(float2 p) {
        float2 d = p - centre;
        float3 surface = contour(d);
        float depth = surface.z;
        if (depth < -1.0) return half4(0.0);
        float2 n = surface.xy;
        float2 tangent = float2(-n.y, n.x);
        float edge = 1.0 - smoothstep(0.0, band, depth);
        // One continuous falloff from the edge into the unchanged colour pool.
        float rim = 1.0 - smoothstep(0.0, 0.29 * band, depth);
        float2 delta = float2(reach * 0.48, 0.0);
        float4 pool = field.eval(p) * 0.36
                    + (field.eval(p - delta) + field.eval(p + delta)
                    + field.eval(p - delta.yx) + field.eval(p + delta.yx)) * 0.16;
        float4 light = pool;
        if (rim > 0.0) {
            float2 ray = p - n * reach * (0.82 * rim);
            float2 along = tangent * (0.56 * reach);
            float4 bent = field.eval(ray) * 0.50
                        + (field.eval(ray - along) + field.eval(ray + along)) * 0.25;
            light = mix(pool, bent, rim);
        }
        // Do not normalise by the channel range again. It collapses where
        // complementary colours meet, producing a dark contour between them.
        float coverage = light.r + light.g + light.b;
        float peak = max(light.r, max(light.g, light.b));
        float3 hue = light.rgb / max(0.65 * peak + 0.35 * length(light.rgb), 0.006);
        float energy = coverage / (coverage + mix(0.059, 0.032, rim));
        float hot = 0.82 * rim;
        float y = clamp(0.5 + d.y / (2.0 * halfSize.y), 0.0, 1.0);
        float reading = smoothstep(0.13, 0.65, y) * (1.0 - edge);
        float wash = body * (1.0 - 0.28 * reading) * (1.0 - 0.28 * smoothstep(0.18, 0.95, coverage));
        float strength = mix(wash, 0.94, hot) * energy;
        float3 pigment = mix(float3(0.095) + 0.90 * hue, float3(0.086) + 0.91 * hue, night);
        float3 colour = mix(pigment, float3(0.21) + 0.79 * hue, rim);

        // Adapt the centre to the page below it. Confine full intensity to the rim.
        float guard = (1.0 - hot) * smoothstep(0.19, 0.91, pool.a);
        float cover = guard * (0.36 + 0.22 * reading);
        float luma = dot(colour, float3(0.213, 0.715, 0.072));
        float conflict = mix(1.0 - luma, luma, night);
        float limit = smoothstep(0.32, 0.84, conflict) * (1.0 - hot) * (0.17 + 0.33 * reading);
        colour = mix(colour, paper, limit);
        float veil = cover * (1.0 - strength);
        return half4(colour * strength + paper * veil, strength + veil);
    }
"""

private data class LightStyle(
    val role: GlassRole,
    val outline: RoundedCornerShape,
    val paper: Color,
    val dark: Boolean,
)

private val LightFactory = HazeEffectFactory<LightStyle> { LightRenderer() }

// Haze owns the input transform and source invalidation. Each node owns its layer
// and immutable filter chain. Re-recording a scrolled scene does not compile shaders.
private class LightRenderer : HazeEffectRenderer<LightStyle> {
    // Reuse the programs when an IME or a resizable window changes the sheet's size.
    // Initialisation remains inside the fallback boundary in buildFilter.
    private val sourceShader by lazy(LazyThreadSafetyMode.NONE) { RuntimeShader(LightSources) }
    private val lensShader by lazy(LazyThreadSafetyMode.NONE) { RuntimeShader(CurvedLight) }
    private var owner: GraphicsContext? = null
    private var layer: GraphicsLayer? = null
    private var cachedStyle: LightStyle? = null
    private var cachedSize = Size.Zero
    private var filter: RenderEffect? = null

    private fun buildFilter(style: LightStyle, size: Size, radius: Float, pad: Float): RenderEffect? {
        val role = style.role
        val night = if (style.dark) 1f else 0f
        return try {
            sourceShader.setFloatUniform("night", night)
            val extract = AndroidEffect.createRuntimeShaderEffect(sourceShader, "page")
            val spread = role.blur.value
            val field = AndroidEffect.createBlurEffect(spread, spread, extract, Shader.TileMode.DECAL)
            lensShader.apply {
                setFloatUniform("centre", size.width / 2f + pad, size.height / 2f + pad)
                setFloatUniform("halfSize", size.width / 2f, size.height / 2f)
                setFloatUniform("radius", radius)
                setFloatUniform("band", minOf(role.band.value, radius * .92f))
                setFloatUniform("reach", minOf(role.displacement.value, size.minDimension * .36f))
                setFloatUniform("body", role.body)
                setFloatUniform("night", night)
                setFloatUniform("paper", style.paper.red, style.paper.green, style.paper.blue)
            }
            val bend = AndroidEffect.createRuntimeShaderEffect(lensShader, "field")
            AndroidEffect.createChainEffect(bend, field).asComposeRenderEffect()
        } catch (_: RuntimeException) {
            null // The underlying Haze material and readable backing remain available.
        }
    }

    override fun HazeEffectDrawScope.draw(style: LightStyle) {
        if (size.isEmpty() || !drawContext.canvas.nativeCanvas.isHardwareAccelerated) return
        val graphics = currentValueOf(LocalGraphicsContext)
        if (owner !== graphics) {
            dispose()
            owner = graphics
        }
        val step = density
        val extent = size / step
        val pad = style.role.blur.value * 2f
        if (cachedStyle != style || cachedSize != extent) {
            val radius = minOf(style.outline.topStart.toPx(size, this) / step, extent.minDimension * .5f)
            filter = if (radius > 0f) buildFilter(style, extent, radius, pad) else null
            cachedStyle = style
            cachedSize = extent
        }
        val effect = filter ?: return
        val buffer = layer?.takeUnless { it.isReleased } ?: graphics.createGraphicsLayer().also {
            layer = it
        }
        buffer.renderEffect = effect
        val area = IntSize(ceil(extent.width + 2f * pad).toInt(), ceil(extent.height + 2f * pad).toInt())
        buffer.record(size = area) {
            translate(pad, pad) {
                scale(1f / step, pivot = Offset.Zero) { this@draw.drawInput() }
            }
        }
        scale(step, pivot = Offset.Zero) {
            translate(-pad, -pad) { drawLayer(buffer) }
        }
    }

    override fun onTrimMemory(level: TrimMemoryLevel) = dispose()

    override fun dispose() {
        layer?.let { owner?.releaseGraphicsLayer(it) }
        layer = null
        owner = null
        cachedStyle = null
        filter = null
    }
}

// This bevel and its related highlights are reserved for the lifted lens.
private const val BevelShader = """
    $Contour
    uniform float widthPx;
    uniform float dark;
    uniform float pixel;

    half4 main(float2 p) {
        float2 d = p - halfSize;
        float3 surface = contour(d);
        float depth = surface.z;
        float2 n = surface.xy;
        float t = clamp(depth / widthPx, 0.0, 1.0);
        float corner = 2.0 * abs(n.x * n.y);
        float key = max(-n.y * 0.91 - n.x * 0.415, 0.0);
        float bounce = max(n.y * 0.82 + n.x * 0.57, 0.0);
        float upper = 0.5 - 0.5 * n.y;
        float sweep = 0.5 - 0.5 * d.x / halfSize.x;
        float glint = 0.13 + 0.22 * upper + 0.32 * corner
                    + 0.27 * key * (0.52 + 0.48 * sweep);
        float line = 1.0 - smoothstep(0.12, 1.12, depth / pixel);
        float lip = 1.0 - smoothstep(0.02, 0.48, t);
        float inner = smoothstep(0.24, 0.58, t) * (1.0 - smoothstep(0.58, 1.0, t));
        float rim = glint * (0.94 * line + 0.24 * lip)
                  + (0.014 + 0.12 * bounce * bounce) * inner;
        float shine = min(rim * mix(1.05, 0.90, dark), 0.935);
        float shade = (1.0 - shine) * (
            (0.12 + 0.16 * bounce) * line
          + (0.038 + 0.046 * key + 0.024 * bounce) * inner
          + 0.039 * (1.0 - t)) * mix(1.15, 0.79, dark);
        float3 icy = mix(float3(0.95, 0.994, 1.0), float3(0.79, 0.966, 1.0), dark);
        return half4(icy * shine + float3(0.026, 0.066, 0.125) * shade, shine + shade);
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
            it.setFloatUniform("pixel", density.coerceAtLeast(1f))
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
private fun rememberGlassInput(source: HazeState, continuous: Boolean = false) =
    remember(source, continuous) {
        HazeInput.Sources(
            source,
            retention = if (continuous) HazeSourceRetention.KeepLastFrame
            else HazeSourceRetention.ClearWhenUnavailable,
        )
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
    // A single continuous reflection, with a quieter lower edge in both themes.
    val rim = remember(dark) {
        val ice = Color(0xFFD9F5FF)
        val ink = Color(0xFF25415A)
        Brush.linearGradient(
            0f to (if (dark) ice.copy(alpha = .43f) else Color.White.copy(alpha = .94f)),
            .48f to (if (dark) ice.copy(alpha = .19f) else ink.copy(alpha = .11f)),
            1f to (if (dark) ice.copy(alpha = .13f) else ink.copy(alpha = .18f)),
        )
    }
    val surface = frame.border(.85.dp, rim, outline)
    val base = if (lens) {
        // Retain the V9 centre transmission without painting a second ring.
        surface.background(if (dark) Color.White.copy(alpha = .062f) else colors.primary.copy(alpha = .058f))
            .graphicsLayer { alpha = if (dark) .075f else .22f }
    } else surface.background(panel)
    val input = rememberGlassInput(source, continuous = rail || lens)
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
    if (lens) return glass
    // Keep the source readable as light, with a firmer base under dense sheet text.
    // An opaque backing below Haze also covers a temporarily missing window source.
    val veil = when (role) {
        GlassRole.Sheet -> .52f
        GlassRole.Notice -> .26f
        GlassRole.Navigation -> .24f
        else -> .18f
    }
    val light = remember(role, outline, panel, dark) { LightStyle(role, outline, panel, dark) }
    return glass.background(panel.copy(alpha = veil))
        .hazeEffect(factory = LightFactory, input = input, style = light, expandLayerBounds = false)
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
    val face = rememberGlassInput(page, continuous = true)
    val edge = rememberGlassInput(rail, continuous = true)
    val outline = remember { RoundedCornerShape(50) }
    val through = remember(dark) { liftedOptics(outline, dark, rim = false) }
    val folded = remember(dark) { liftedOptics(outline, dark, rim = true) }
    return shadow(5.dp, outline, clip = false,
        ambientColor = Color.Black.copy(alpha = .16f), spotColor = Color.Black.copy(alpha = .28f))
        .clip(outline)
        .glassBevel(outline, 5.2.dp, dark)
        .hazeGlass(
            input = face, style = through,
            performanceMode = HazePerformanceMode.Quality, expandLayerBounds = true,
        )
        // A low-contrast veil keeps the icon readable without softening detail.
        .background(panel.copy(alpha = if (dark) .23f else .28f))
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val clear = Color.Transparent
            val reflection = Color.White.copy(alpha = if (dark) .51f else .62f)
            val mask = Brush.radialGradient(
                .62f to clear, .79f to reflection, .90f to reflection.copy(alpha = .075f),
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
            refractionDisplacement = if (rim) 8.dp else 18.dp,
            refractionProfile = RefractionProfile.Edge(if (rim) 9.dp else 16.dp),
            depth = 0f,
            blurRadius = 0.dp,
            refractionFoldStrength = if (rim) .21f else .11f,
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
        chromaMultiplier(if (rim) 1.12f else 1.035f)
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

// Window orientation, not the remaining height after IME padding or a tablet width breakpoint.
@Composable
internal fun isLandscapeWindow(): Boolean =
    LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * Measure the pinned controls before laying out the list. Content padding is correct from frame
 * one, including at large font scales. The source never contains its own effects or an adjacent tab.
 */
@Composable
internal fun NotesPage(
    active: Boolean,
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 840.dp,
    headerAtStart: Boolean = false,
    header: @Composable () -> Unit,
    content: @Composable (topInset: Dp) -> Unit,
) {
    val source = if (active) LocalGlassSource.current else null
    val paper = LocalNotesExtraColors.current.backgroundTop
    CompositionLocalProvider(LocalGlassSource provides source) {
        Box(modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
            SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
                // A side header occupies only its own half, including its hit test area.
                // The backdrop still spans the window so the two panes share one light field.
                val width = constraints.maxWidth
                val half = width / 2
                val contentWidth = if (headerAtStart) half else minOf(width, maxContentWidth.roundToPx())
                val margin = if (headerAtStart) 0.dp else ((width - contentWidth) / 2).toDp()
                val gutter = margin + if (contentWidth < 360.dp.roundToPx()) 10.dp else 16.dp
                val inner = if (headerAtStart) 8.dp else gutter
                val headerWidth = if (headerAtStart) half else width
                val head = subcompose("header") {
                    Column(
                        modifier = Modifier.fillMaxWidth().notesArrival()
                            .blockPointerPassthrough()
                            .drawWithCache {
                                if (headerAtStart) return@drawWithCache onDrawBehind { }
                                val fade = Brush.verticalGradient(
                                    0f to paper, .72f to paper.copy(alpha = .94f),
                                    1f to paper.copy(alpha = 0f),
                                    endY = size.height + 8.dp.toPx(),
                                )
                                onDrawBehind {
                                    drawRect(fade, size = size.copy(height = size.height + 8.dp.toPx()))
                                }
                            }
                            .padding(start = gutter, end = inner, top = 8.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = { header() },
                    )
                }.single().measure(constraints.copy(minWidth = headerWidth, maxWidth = headerWidth, minHeight = 0))
                val inset = if (headerAtStart) 8.dp else head.height.toDp() + 4.dp
                val start = if (headerAtStart) half.toDp() + inner else gutter
                val body = subcompose("body") {
                    Box(
                        Modifier.fillMaxSize()
                            .then(if (source == null) Modifier else Modifier.hazeSource(source))
                            .notesBackdrop()
                            .padding(start = start, end = gutter),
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
