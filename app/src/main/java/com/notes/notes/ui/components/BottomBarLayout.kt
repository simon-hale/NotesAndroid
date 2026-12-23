package com.notes.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppStrings
import com.notes.notes.core.AppTab
import com.notes.notes.ui.theme.LocalNotesExtraColors
import dev.chrisbanes.haze.rememberHazeState

@Immutable
data class BottomBarLayoutMetrics(
    val itemTouchSize: Dp = 60.dp,
    val lensVisualSize: Dp = 56.dp,
    val railPadding: Dp = 5.dp,
    val screenBottomGap: Dp = 8.dp,
    val contentSeparationGap: Dp = 10.dp,
) {
    val railHeight: Dp get() = itemTouchSize + railPadding * 2
    fun railWidth(itemCount: Int): Dp = itemTouchSize * itemCount + railPadding * 2
    fun reservedContentSpace(): Dp = railHeight + screenBottomGap + contentSeparationGap
}

internal val DefaultBottomBarMetrics = BottomBarLayoutMetrics()

@Composable
fun BottomBarLayout(
    visible: Boolean,
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    strings: AppStrings,
    modifier: Modifier = Modifier,
    metrics: BottomBarLayoutMetrics = DefaultBottomBarMetrics,
    content: @Composable (Dp) -> Unit,
) {
    val source = rememberHazeState()
    val density = LocalDensity.current
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
    val keyboard = WindowInsets.ime.getBottom(density) > 0
    val bottomInset = if (keyboard) 0.dp else bottom.asPaddingValues().calculateBottomPadding()
    val show = visible && !keyboard
    val paper = LocalNotesExtraColors.current.backgroundTop
    CompositionLocalProvider(LocalGlassSource provides source) {
        BoxWithConstraints(
            modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            val small = maxHeight < 460.dp || maxWidth < 330.dp
            val actual = if (small) metrics.copy(
                itemTouchSize = 50.dp, lensVisualSize = 48.dp, railPadding = 4.dp,
                screenBottomGap = 4.dp, contentSeparationGap = 6.dp,
            ) else metrics
            val reserve = if (show) actual.reservedContentSpace() else 0.dp
            content(reserve + bottomInset)
            if (show) {
                if (currentTab != AppTab.READING) {
                    Box(
                        Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth().height(reserve + bottomInset)
                            .background(Brush.verticalGradient(listOf(
                                paper.copy(alpha = 0f), paper.copy(alpha = .38f), paper.copy(alpha = .91f),
                            ))),
                    )
                }
                LiquidGlassBottomBar(
                    currentTab, onSelectTab, strings, actual,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + actual.screenBottomGap).notesArrival(bottom = true),
                )
            }
        }
    }
}
