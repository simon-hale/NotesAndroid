package com.notes.notes.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.ui.theme.LocalNotesExtraColors
import kotlin.random.Random

// A single static dither tile. No per-frame noise or extra offscreen blur on scrolling rows.
private val Grain by lazy {
    val random = Random(613)
    val pixels = IntArray(128 * 128) {
        val n = random.nextInt(-2, 3)
        if (n > 0) (n shl 24) or 0x00ffffff else (-n shl 24)
    }
    Bitmap.createBitmap(pixels, 128, 128, Bitmap.Config.ARGB_8888).asImageBitmap()
}

@Composable
internal fun Modifier.notesBackdrop(): Modifier {
    val paper = LocalNotesExtraColors.current.backgroundTop
    if (LocalHighContrast.current) return background(paper)
    val dark = paper.luminance() < .5f
    val primary = MaterialTheme.colorScheme.primary
    val sea = lerp(Color(0xFF249ABE), primary, .58f)
    val dusk = lerp(Color(0xFF606DCC), primary, .20f)
    return background(paper).drawWithCache {
        val span = size.maxDimension.coerceAtLeast(1f)
        fun glow(color: Color, x: Float, y: Float, radius: Float, alpha: Float) =
            Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                .52f to color.copy(alpha = alpha * .38f),
                1f to color.copy(alpha = 0f),
                center = Offset(size.width * x, size.height * y), radius = span * radius,
            )
        val top = glow(sea, .04f, .24f, .58f, if (dark) .128f else .080f)
        val lower = glow(dusk, .92f, .73f, .53f, if (dark) .091f else .051f)
        val depth = Brush.verticalGradient(
            0f to Color.Transparent, .42f to Color.Transparent,
            1f to Color.Black.copy(alpha = if (dark) .23f else .012f),
        )
        val noise = ShaderBrush(ImageShader(Grain, TileMode.Repeated, TileMode.Repeated))
        onDrawBehind {
            drawRect(top)
            drawRect(lower)
            drawRect(depth)
            drawRect(noise)
        }
    }
}

@Composable
internal fun coralInk(): Color {
    val colors = MaterialTheme.colorScheme
    return if (LocalHighContrast.current) colors.error
    else if (colors.surface.luminance() < .5f) Color(0xFFF29290) else Color(0xFFAE4046)
}

/** Shared by list rows, settings panels and the small reading status tile. */
@Composable
internal fun matteFill(): Color {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .5f
    // Lift the night surface while retaining the backdrop's local colour.
    val base = if (dark) colors.surfaceVariant else colors.surface
    if (LocalHighContrast.current) return base
    val tint = lerp(Color(0xFF54BCE3), colors.primary, .60f)
    return if (dark) lerp(base, tint, .029f).copy(alpha = .63f)
    else lerp(base, tint, .007f).copy(alpha = .90f)
}

// A lazy group shares its material with regular panels. Only its first row draws the fading lip.
// No masking or overpainting at the seams, so a translucent group never develops horizontal bands.
@Composable
internal fun Modifier.matteGroup(
    first: Boolean = true,
    last: Boolean = true,
    danger: Boolean = false,
): Modifier {
    val shape = remember(first, last) {
        val top = if (first) NotesGroupRadius else 0.dp
        val bottom = if (last) NotesGroupRadius else 0.dp
        RoundedCornerShape(top, top, bottom, bottom)
    }
    val surface = clip(shape).background(matteFill())
    if (!first) return surface
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val contrast = LocalHighContrast.current
    val light = when {
        danger -> coralInk()
        dark -> Color(0xFFD1F0FF)
        else -> Color(0xFF5E7B92)
    }
    return surface.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val strength = when {
            contrast -> .56f
            danger -> .32f
            dark -> .20f
            else -> .24f
        }
        val lip = Brush.verticalGradient(
            0f to light.copy(alpha = strength),
            .46f to light.copy(alpha = strength * .34f),
            1f to light.copy(alpha = 0f),
            endY = minOf(size.height, 72.dp.toPx()).coerceAtLeast(1f),
        )
        // The clip retains the inner half of the stroke.
        val stroke = Stroke(if (contrast) 2.dp.toPx() else 1.3.dp.toPx())
        onDrawWithContent {
            drawContent()
            drawOutline(outline, brush = lip, style = stroke)
        }
    }
}

@Composable
internal fun MattePanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    danger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = if (onClick == null) Modifier else {
        val source = remember { MutableInteractionSource() }
        Modifier.clickable(source, null, role = Role.Button, onClick = onClick)
            .notesFeedback(source, NotesGroupShape, shrink = 1f)
    }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(modifier.fillMaxWidth().matteGroup(danger = danger).then(interaction), content = content)
    }
}

@Composable
internal fun IconTile(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 40.dp,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    Box(
        Modifier.size(size).background(tint.copy(alpha = if (dark) .125f else .089f), RoundedCornerShape(32)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * .54f), tint = tint)
    }
}

/** A filled field shared by account forms, folder creation and renaming. */
@Composable
internal fun NotesField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    secret: Boolean = false,
    danger: Boolean = false,
    next: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val dark = colors.surface.luminance() < .5f
    val accent = if (danger) coralInk() else colors.primary
    val contrast = LocalHighContrast.current
    val shape = RoundedCornerShape(15.dp)
    val fill = if (dark) Color.Black.copy(alpha = .24f) else colors.onSurface.copy(alpha = .049f)
    val edge = when {
        focused -> accent.copy(alpha = if (contrast) 1f else .70f)
        contrast -> colors.onSurfaceVariant
        else -> Color.Transparent
    }
    val rim = if (LocalMotionEnabled.current) {
        animateColorAsState(edge, tween(NotesMotion.Press), label = "field-focus").value
    } else edge
    var reveal by remember { mutableStateOf(false) }
    TextField(
        value, onValueChange,
        modifier = Modifier.fillMaxWidth().border(if (contrast) 2.dp else 1.dp, rim, shape),
        enabled = enabled, interactionSource = source, shape = shape, singleLine = true,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
            imeAction = if (next) ImeAction.Next else ImeAction.Done,
        ),
        visualTransformation = if (secret && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (!secret) null else {
            {
                IconButton(enabled = enabled, onClick = { reveal = !reveal }) {
                    Icon(
                        if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        if (reveal) notesLabel("隐藏密码", "Hide password") else notesLabel("显示密码", "Show password"),
                    )
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fill, unfocusedContainerColor = fill, disabledContainerColor = fill,
            focusedLabelColor = accent, cursorColor = accent,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent, errorIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
internal fun FormAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    danger: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (danger) coralInk() else colors.primary
    val dark = colors.surface.luminance() < .5f
    val base = if (danger) accent.copy(alpha = if (dark) .125f else .075f)
        else lerp(accent, if (dark) colors.surface else Color.Black, if (dark) .108f else .035f)
    val highlight = if (danger) accent.copy(alpha = .38f) else Color.White.copy(alpha = .22f)
    val fill = Brush.verticalGradient(listOf(
        if (danger) base else lerp(base, Color.White, if (dark) .075f else .022f), base,
    ))
    val rim = Brush.verticalGradient(listOf(highlight, highlight.copy(alpha = if (danger) .2f else 0f)))
    val source = remember { MutableInteractionSource() }
    Button(
        onClick = onClick, enabled = !busy, interactionSource = source,
        modifier = modifier.heightIn(min = 48.dp).notesFeedback(source, CircleShape, !busy)
            .background(fill, CircleShape).border(.75.dp, rim, CircleShape),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
            contentColor = if (danger) accent else colors.onPrimary,
            disabledContentColor = if (danger) accent else colors.onPrimary,
        ),
    ) { BusyLabel(label, busy) }
}
