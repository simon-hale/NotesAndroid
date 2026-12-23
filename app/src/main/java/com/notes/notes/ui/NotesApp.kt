package com.notes.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.notes.notes.core.AppTab
import com.notes.notes.core.NotesUiState
import com.notes.notes.core.SettingsSubPage
import com.notes.notes.core.stringsFor
import com.notes.notes.ui.components.BottomBarLayout
import com.notes.notes.ui.components.LoadingOverlay
import com.notes.notes.ui.components.LocalNotesLanguage
import com.notes.notes.ui.components.NotesEntrance
import com.notes.notes.ui.components.NotesSnackbarHost
import com.notes.notes.ui.components.notesSnackbarVisuals
import com.notes.notes.ui.screens.AccountScreen
import com.notes.notes.ui.screens.DiskScreen
import com.notes.notes.ui.screens.ReadingScreen
import com.notes.notes.ui.theme.LocalNotesExtraColors
import com.notes.notes.ui.theme.NotesTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val MAIN_TABS =
    listOf(
        AppTab.DISK,
        AppTab.READING,
        AppTab.ACCOUNT,
    )

private fun AppTab.pageIndex(): Int =
    when (this) {
        AppTab.DISK -> 0
        AppTab.READING -> 1
        AppTab.ACCOUNT -> 2
    }

@Composable
fun NotesApp(viewModel: NotesAppViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NotesTheme(settings = uiState.settings.theme) {
        CompositionLocalProvider(LocalNotesLanguage provides uiState.settings.language) {
            NotesEntrance(ready = !uiState.bootstrapping) {
                NotesAppContent(viewModel = viewModel, uiState = uiState)
            }
        }
    }
}

@Composable
private fun NotesAppContent(
    viewModel: NotesAppViewModel,
    uiState: NotesUiState,
) {
    val strings = stringsFor(uiState.settings.language)
    val extraColors = LocalNotesExtraColors.current
    val snackbarHostState =
        remember {
            SnackbarHostState()
        }

    val tabStateHolder =
        rememberSaveableStateHolder()

    val pagerState =
        rememberPagerState(
            initialPage =
                uiState.currentTab.pageIndex(),
            pageCount = {
                MAIN_TABS.size
            },
        )

    LaunchedEffect(
        uiState.currentTab
    ) {
        val targetPage =
            uiState.currentTab.pageIndex()

        if (
            pagerState.currentPage !=
            targetPage
        ) {
            pagerState.scrollToPage(
                targetPage
            )
        }
    }
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isBottomBarVisible = uiState.currentTab != AppTab.READING || uiState.reading.isBottomBarVisible
    val canNavigateBack =
        (uiState.currentTab == AppTab.ACCOUNT && uiState.settingsSubPage != SettingsSubPage.ROOT) ||
                (uiState.currentTab == AppTab.DISK && uiState.disk.paths.size > 1) ||
                uiState.tabBackStack.isNotEmpty()

    LaunchedEffect(viewModel) {
        var snackbarJob: Job? = null
        viewModel.messages.collect { message ->
            snackbarJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarJob = launch {
                snackbarHostState.showSnackbar(
                    visuals = notesSnackbarVisuals(
                        message = message.message,
                        tone = message.tone,
                    )
                )
            }
        }
    }

    BackHandler(enabled = canNavigateBack) {
        viewModel.navigateBack()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = extraColors.backgroundTop,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            BottomBarLayout(
                visible = isBottomBarVisible && !uiState.bootstrapping,
                currentTab = uiState.currentTab,
                onSelectTab = viewModel::setCurrentTab,
                strings = strings,
            ) { contentBottomPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(extraColors.backgroundTop)
                ) {

                    HorizontalPager(
                        state = pagerState,
                        modifier =
                            Modifier.fillMaxSize(),

                        /*
                         * There are only three tabs.
                         *
                         * Keeping two pages beyond the viewport means all three screens remain
                         * composed and laid out instead of being cold-created on every switch.
                         */
                        beyondViewportPageCount =
                            MAIN_TABS.lastIndex,

                        /*
                         * Tab navigation continues to belong exclusively to LiquidGlassBottomBar.
                         *
                         * This also avoids introducing a second horizontal gesture recognizer.
                         */
                        userScrollEnabled = false,

                        key = { page ->
                            MAIN_TABS[page].name
                        },
                    ) { page ->
                        val tab =
                            MAIN_TABS[page]

                        tabStateHolder.SaveableStateProvider(
                            key =
                                "tab-${tab.name}",
                        ) {
                            when (tab) {
                                AppTab.DISK -> {
                                    DiskScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        contentBottomPadding =
                                            contentBottomPadding,
                                    )
                                }

                                AppTab.READING -> {
                                    ReadingScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        contentBottomPadding = contentBottomPadding,
                                    )
                                }

                                AppTab.ACCOUNT -> {
                                    AccountScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        contentBottomPadding =
                                            contentBottomPadding,
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.bootstrapping) {
                        LoadingOverlay(
                            title = strings.common.loading,
                            subtitle = strings.nav.title,
                        )
                    }
                    NotesSnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(
                                top =
                                    statusBarTopPadding +
                                            14.dp
                            ),
                    )
                }
            }


        }
    }
}
