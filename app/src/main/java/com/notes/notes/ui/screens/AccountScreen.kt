package com.notes.notes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.AppLanguage
import com.notes.notes.core.NotesUiState
import com.notes.notes.core.SettingsSubPage
import com.notes.notes.core.ThemeMode
import com.notes.notes.core.ThemePalette
import com.notes.notes.core.label
import com.notes.notes.core.stringsFor
import com.notes.notes.ui.NotesAppViewModel
import com.notes.notes.ui.components.ActionChip
import com.notes.notes.ui.components.BusyLabel
import com.notes.notes.ui.components.GlassPanel
import com.notes.notes.ui.components.InfoPill
import com.notes.notes.ui.components.NotesAlertDialog
import com.notes.notes.ui.components.NotesPage
import com.notes.notes.ui.components.ScreenHeader
import com.notes.notes.ui.components.SectionDivider
import com.notes.notes.ui.components.SectionListCard
import com.notes.notes.ui.components.SectionRow
import com.notes.notes.ui.components.SelectionCheck
import com.notes.notes.ui.components.SettingsCard
import com.notes.notes.ui.components.UserInitialAvatar
import com.notes.notes.ui.components.notesLabel
import com.notes.notes.ui.theme.LocalNotesExtraColors
import com.notes.notes.ui.theme.buildNotesThemeBundle

@Composable
fun AccountScreen(
    uiState: NotesUiState,
    viewModel: NotesAppViewModel,
    contentBottomPadding: Dp,
) {
    val strings =
        stringsFor(
            uiState.settings.language
        )

    var showDeleteConfirm by
    rememberSaveable {
        mutableStateOf(false)
    }

    var showLogoutAllConfirm by
    rememberSaveable {
        mutableStateOf(false)
    }

    var deleteCurPassword by
    rememberSaveable {
        mutableStateOf("")
    }

    /*
     * Lazy list state is saveable and therefore works naturally with the
     * SaveableStateProvider used by NotesApp for each tab.
     */
    val listState =
        rememberLazyListState()

    val showingAccountDetails =
        uiState.session.isLoggedIn &&
                uiState.settingsSubPage ==
                SettingsSubPage.ACCOUNT

    /*
     * Top-level Account content is now truly lazy.
     *
     * Only the cards close to the visible viewport are composed and measured.
     * Individual small option groups inside each SettingsCard stay eager,
     * which avoids nested lazy scrolling and keeps the original UI structure.
     */
    NotesPage(
        active = uiState.currentTab == com.notes.notes.core.AppTab.ACCOUNT,
        modifier = Modifier.imePadding(),
        maxContentWidth = 720.dp,
        header = {
            ScreenHeader(
                title = if (showingAccountDetails) strings.account.currentAccount else strings.nav.account,
            ) {
                if (showingAccountDetails) {
                    ActionChip(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = notesLabel("返回账户设置", "Back to account settings"),
                        onClick = viewModel::closeSettingsSubPage,
                    )
                } else {
                    ActionChip(
                        icon = themeModeIcon(uiState.settings.theme.mode),
                        contentDescription = strings.theme.mode,
                        stateDescription = uiState.settings.theme.mode.label(strings),
                        onClick = viewModel::toggleThemeMode,
                    )
                }
            }
        },
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topInset, bottom = contentBottomPadding + 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.session.isLoggedIn) {
                item(
                    key = "account-summary",
                    contentType = "account-summary",
                ) {
                    AccountSummaryCard(
                        uiState = uiState,
                        onClick =
                            if (showingAccountDetails) {
                                viewModel::
                                closeSettingsSubPage
                            } else {
                                viewModel::
                                openSettingsAccountPage
                            },
                        showLogoutButton =
                            showingAccountDetails,
                        onLogout =
                            if (showingAccountDetails) {
                                viewModel::logout
                            } else {
                                null
                            },
                        onLogoutAll =
                            if (showingAccountDetails) {
                                {
                                    showLogoutAllConfirm =
                                        true
                                }
                            } else {
                                null
                            },
                    )
                }
            } else {
                item(
                    key = "account-auth-entry",
                    contentType = "auth-entry",
                ) {
                    AuthEntryCard(
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }
            }

            if (!showingAccountDetails) {
                /*
                 * Language card.
                 *
                 * The card itself is lazy at page level; its small fixed number
                 * of rows remains eager.
                 */
                item(
                    key = "account-language-settings",
                    contentType = "settings-card",
                ) {
                    SettingsCard(
                        title =
                            strings.account
                                .languagePanelTitle,
                        icon =
                            Icons.Outlined.Language,
                    ) {
                        SectionListCard {
                            AppLanguage.entries
                                .forEachIndexed {
                                        index,
                                        language,
                                    ->

                                    val selected =
                                        uiState.settings
                                            .language ==
                                                language

                                    SectionRow(
                                        title =
                                            language.label(
                                                strings
                                            ),
                                        selected =
                                            selected,
                                        onClick = {
                                            viewModel
                                                .setLanguage(
                                                    language
                                                )
                                        },
                                        trailing = {
                                            SelectionCheck(
                                                selected
                                            )
                                        },
                                    )

                                    if (
                                        index <
                                        AppLanguage.entries
                                            .lastIndex
                                    ) {
                                        SectionDivider()
                                    }
                                }
                        }
                    }
                }

                /*
                 * Theme card.
                 */
                item(
                    key = "account-theme-settings",
                    contentType = "settings-card",
                ) {
                    SettingsCard(
                        title =
                            strings.theme.settingsTitle,
                        icon =
                            Icons.Outlined.Palette,
                    ) {
                        Text(
                            text =
                                strings.theme.mode,
                            style =
                                MaterialTheme
                                    .typography
                                    .labelLarge,
                            color =
                                LocalNotesExtraColors
                                    .current
                                    .textMuted,
                        )

                        SectionListCard {
                            ThemeMode.entries
                                .forEachIndexed {
                                        index,
                                        mode,
                                    ->

                                    val selected =
                                        uiState.settings
                                            .theme.mode ==
                                                mode

                                    SectionRow(
                                        title =
                                            mode.label(
                                                strings
                                            ),
                                        selected =
                                            selected,
                                        onClick = {
                                            viewModel
                                                .setThemeMode(
                                                    mode
                                                )
                                        },
                                        trailing = {
                                            SelectionCheck(
                                                selected
                                            )
                                        },
                                    )

                                    if (
                                        index <
                                        ThemeMode.entries
                                            .lastIndex
                                    ) {
                                        SectionDivider()
                                    }
                                }
                        }

                        Text(
                            text =
                                strings.theme.palette,
                            style =
                                MaterialTheme
                                    .typography
                                    .labelLarge,
                            color =
                                LocalNotesExtraColors
                                    .current
                                    .textMuted,
                        )

                        SectionListCard {
                            ThemePalette.entries
                                .forEachIndexed {
                                        index,
                                        palette,
                                    ->

                                    val selected =
                                        uiState.settings
                                            .theme.palette ==
                                                palette

                                    SectionRow(
                                        title =
                                            palette.label(
                                                strings
                                            ),
                                        selected =
                                            selected,
                                        onClick = {
                                            viewModel
                                                .setThemePalette(
                                                    palette
                                                )
                                        },
                                        trailing = {
                                            val swatch = buildNotesThemeBundle(
                                                uiState.settings.theme.copy(palette = palette),
                                                isSystemInDarkTheme(),
                                            ).material.primary
                                            Box(Modifier.padding(horizontal = 8.dp).size(16.dp).background(swatch, CircleShape))
                                            SelectionCheck(selected)
                                        },
                                    )

                                    if (
                                        index <
                                        ThemePalette.entries
                                            .lastIndex
                                    ) {
                                        SectionDivider()
                                    }
                                }
                        }
                    }
                }
            }

            if (showingAccountDetails) {
                item(
                    key = "account-change-password",
                    contentType = "form-card",
                ) {
                    ChangePasswordCard(
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }

                item(
                    key = "account-delete-account",
                    contentType = "form-card",
                ) {
                    SettingsCard(
                        title =
                            strings.account
                                .deleteAccount,
                        description =
                            strings.deleteAccount
                                .warning,
                        icon =
                            Icons.Outlined.Delete,
                    ) {
                        OutlinedTextField(
                            value =
                                deleteCurPassword,
                            onValueChange = {
                                deleteCurPassword =
                                    it
                            },
                            modifier =
                                Modifier.fillMaxWidth(),
                            label = {
                                Text(
                                    strings.deleteAccount
                                        .curPassword
                                )
                            },
                            visualTransformation =
                                PasswordVisualTransformation(),
                            singleLine = true,
                        )

                        Button(
                            onClick = {
                                showDeleteConfirm =
                                    true
                            },
                            enabled =
                                !uiState.accountBusy,
                            modifier =
                                Modifier.fillMaxWidth(),
                            shape =
                                androidx.compose
                                    .foundation
                                    .shape
                                    .RoundedCornerShape(
                                        999.dp
                                    ),
                            colors =
                                androidx.compose
                                    .material3
                                    .ButtonDefaults
                                    .buttonColors(
                                        containerColor =
                                            MaterialTheme
                                                .colorScheme
                                                .error
                                                .copy(
                                                    alpha =
                                                        0.14f
                                                ),
                                        contentColor =
                                            MaterialTheme
                                                .colorScheme
                                                .error,
                                    ),
                        ) {
                            Text(
                                strings.deleteAccount
                                    .confirmFirst
                            )
                        }
                    }
                }
            }
        }
    }

    /*
     * Dialogs deliberately remain outside the LazyColumn.
     * Their lifetime and business behavior are unchanged.
     */
    if (showDeleteConfirm) {
        NotesAlertDialog(
            onDismissRequest = {
                showDeleteConfirm =
                    false
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm =
                            false

                        viewModel.deleteAccount(
                            deleteCurPassword
                        )
                    },
                    shape =
                        androidx.compose
                            .foundation
                            .shape
                            .RoundedCornerShape(
                                999.dp
                            ),
                ) {
                    Text(
                        strings.deleteAccount
                            .confirmSecond
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm =
                            false
                    },
                ) {
                    Text(
                        strings.common.cancel
                    )
                }
            },
            title = {
                Text(
                    strings.deleteAccount
                        .modalTitle
                )
            },
            text = {
                Text(
                    strings.deleteAccount
                        .modalBody
                )
            },
        )
    }

    if (showLogoutAllConfirm) {
        NotesAlertDialog(
            onDismissRequest = {
                if (!uiState.accountBusy) {
                    showLogoutAllConfirm =
                        false
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutAllConfirm =
                            false

                        viewModel.logoutAll()
                    },
                    enabled =
                        !uiState.accountBusy,
                    shape =
                        androidx.compose
                            .foundation
                            .shape
                            .RoundedCornerShape(
                                999.dp
                            ),
                ) {
                    Text(
                        strings.account
                            .logoutAllConfirmButton
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLogoutAllConfirm =
                            false
                    },
                    enabled =
                        !uiState.accountBusy,
                ) {
                    Text(
                        strings.common.cancel
                    )
                }
            },
            title = {
                Text(
                    strings.account
                        .logoutAllConfirmTitle
                )
            },
            text = {
                Text(
                    strings.account
                        .logoutAllConfirmBody
                )
            },
        )
    }
}

@Composable
private fun AccountSummaryCard(
    uiState: NotesUiState,
    onClick: (() -> Unit)? = null,
    showLogoutButton: Boolean = false,
    onLogout: (() -> Unit)? = null,
    onLogoutAll: (() -> Unit)? = null,
) {
    val strings = stringsFor(uiState.settings.language)

    GlassPanel(onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserInitialAvatar(
                    text = uiState.session.username,
                    size = 56.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = uiState.session.username,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Text(
                        text = strings.account.currentAccount,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (showLogoutButton && onLogout != null) {
                    TextButton(
                        onClick = onLogout,
                        modifier = Modifier.widthIn(max = 120.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = .09f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Text(strings.account.logoutButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (showLogoutButton && onLogoutAll != null) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val room = maxWidth / LocalDensity.current.fontScale
                    val chinese = uiState.settings.language == AppLanguage.ZH_CN
                    val prompt = when {
                        room >= (if (chinese) 238.dp else 332.dp) -> strings.account.logoutAllPrompt
                        room >= (if (chinese) 165.dp else 230.dp) -> notesLabel("其他设备", "Other devices")
                        else -> null
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (prompt != null) {
                            Text(
                                text = prompt, modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = onLogoutAll,
                            enabled = !uiState.accountBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Text(strings.account.logoutAllAction, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun themeModeIcon(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Outlined.LightMode
    ThemeMode.DARK -> Icons.Outlined.DarkMode
}

@Composable
private fun AuthEntryCard(uiState: NotesUiState, viewModel: NotesAppViewModel) {
    val strings = stringsFor(uiState.settings.language)
    var loginMode by rememberSaveable { mutableStateOf(true) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var rememberMe by rememberSaveable { mutableStateOf(false) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    GlassPanel {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                InfoPill(
                    label = strings.common.login,
                    highlighted = loginMode,
                    onClick = { loginMode = true },
                )
                InfoPill(
                    label = strings.common.register,
                    highlighted = !loginMode,
                    onClick = { loginMode = false },
                )
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.auth.username) },
                leadingIcon = { Icon(Icons.Outlined.AccountCircle, null) },
                singleLine = true,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.auth.password) },
                leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if (passwordVisible) notesLabel("隐藏密码", "Hide password")
                            else notesLabel("显示密码", "Show password"),
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
            )

            if (loginMode) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(rememberMe, role = Role.Checkbox, onValueChange = { rememberMe = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Checkbox(checked = rememberMe, onCheckedChange = null)
                    Text(strings.auth.autoLogin, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    onClick = { viewModel.login(username, password, rememberMe) },
                    enabled = !uiState.accountBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                ) {
                    BusyLabel(strings.auth.loginButton, uiState.accountBusy)
                }
            } else {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(strings.auth.confirmPassword) },
                    leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                )
                Button(
                    onClick = { viewModel.register(username, password, confirmPassword) },
                    enabled = !uiState.accountBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                ) {
                    BusyLabel(strings.auth.registerButton, uiState.accountBusy)
                }
            }
        }
    }
}

@Composable
private fun ChangePasswordCard(uiState: NotesUiState, viewModel: NotesAppViewModel) {
    val strings = stringsFor(uiState.settings.language)
    var curPassword by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmedPassword by rememberSaveable { mutableStateOf("") }

    SettingsCard(
        title = strings.account.changePassword,
        description = strings.changePassword.warning,
        icon = Icons.Outlined.Lock,
    ) {
        OutlinedTextField(
            value = curPassword,
            onValueChange = { curPassword = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings.changePassword.curPassword) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings.changePassword.newPassword) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        OutlinedTextField(
            value = confirmedPassword,
            onValueChange = { confirmedPassword = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings.changePassword.confirmPassword) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        Button(
            onClick = { viewModel.changePassword(curPassword, password, confirmedPassword) },
            enabled = !uiState.accountBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
        ) {
            BusyLabel(strings.changePassword.submit, uiState.accountBusy)
        }
    }
}
