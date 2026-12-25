package com.notes.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected as isSelected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notes.notes.core.*
import com.notes.notes.ui.NotesAppViewModel
import com.notes.notes.ui.components.*
import com.notes.notes.ui.theme.buildNotesThemeBundle

private enum class AccountForm { Password, Delete }

@Composable
fun AccountScreen(uiState: NotesUiState, viewModel: NotesAppViewModel, contentBottomPadding: Dp) {
    val strings = stringsFor(uiState.settings.language)
    val active = uiState.currentTab == AppTab.ACCOUNT
    val landscape = isLandscapeWindow()
    val details = uiState.session.isLoggedIn && uiState.settingsSubPage == SettingsSubPage.ACCOUNT
    var form by rememberSaveable(details, uiState.session.username) { mutableStateOf<AccountForm?>(null) }
    val focus = LocalFocusManager.current
    val back = {
        focus.clearFocus()
        if (form != null) form = null else viewModel.closeSettingsSubPage()
    }
    // NotesApp still owns the account -> settings and tab history transitions.
    BackHandler(enabled = active && details && form != null) { back() }
    val accountTitle = notesLabel("账户与安全", "Account & security")
    val title = when {
        !details -> strings.nav.account
        landscape -> accountTitle
        form == AccountForm.Password -> strings.account.changePassword
        form == AccountForm.Delete -> strings.account.deleteAccount
        else -> accountTitle
    }
    NotesPage(
        active = active,
        modifier = Modifier.imePadding(),
        maxContentWidth = 840.dp,
        header = {
            ScreenHeader(title = title) {
                if (details) {
                    ActionChip(
                        Icons.AutoMirrored.Outlined.ArrowBack, back,
                        if (form != null) accountTitle else notesLabel("返回设置", "Back to settings"),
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
        if (landscape) {
            LandscapeSettings(
                uiState, viewModel, strings, accountTitle, details, form,
                topInset, contentBottomPadding,
                switchPage = {
                    focus.clearFocus()
                    form = null
                    if (details) viewModel.closeSettingsSubPage() else viewModel.openSettingsAccountPage()
                },
                selectForm = { next ->
                    focus.clearFocus()
                    form = if (form == next) null else next
                },
            )
            return@NotesPage
        }
        val overviewScroll = rememberScrollState()
        val accountScroll = rememberScrollState()
        val scroll = when {
            !details -> overviewScroll
            form == null -> accountScroll
            else -> rememberScrollState()
        }
        Column(
            Modifier.fillMaxSize().semantics { paneTitle = title }.verticalScroll(scroll)
                .padding(top = topInset, bottom = contentBottomPadding + 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                !details -> SettingsOverview(uiState, viewModel, strings, accountTitle)
                form == null -> SecurityOverview(uiState, viewModel, strings) { form = it }
                else -> key(uiState.session.username, form) {
                    SecurityForm(form == AccountForm.Delete, uiState.accountBusy, viewModel, strings)
                }
            }
        }
    }
}

@Composable
private fun SettingsOverview(
    state: NotesUiState,
    model: NotesAppViewModel,
    strings: AppStrings,
    accountTitle: String,
) {
    val profile = @Composable { SettingsProfile(state, model, strings, accountTitle, model::openSettingsAccountPage) }
    val language = @Composable { LanguagePanel(state, strings, model) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (maxWidth >= 660.dp && LocalDensity.current.fontScale <= 1.25f) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    profile()
                    language()
                }
                Box(Modifier.weight(1.08f)) { Appearance(state.settings.theme, strings, model) }
            }
        } else {
            Column(Modifier.widthIn(max = 570.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                profile()
                Appearance(state.settings.theme, strings, model)
                language()
            }
        }
    }
}

@Composable
private fun SettingsProfile(
    state: NotesUiState, model: NotesAppViewModel, strings: AppStrings, accountTitle: String,
    switchPage: () -> Unit,
) {
    if (state.session.isLoggedIn) {
        MattePanel(onClick = switchPage) {
            ProfileRow(state.session.username, accountTitle) { Chevron() }
        }
    } else AuthEntryCard(state.accountBusy, model, strings)
}

@Composable
private fun LanguagePanel(state: NotesUiState, strings: AppStrings, model: NotesAppViewModel) {
    PreferencePanel(Icons.Outlined.Language, strings.common.language) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val options = @Composable { lang: AppLanguage, modifier: Modifier ->
                ChoiceRow(
                    lang.label(strings), state.settings.language == lang,
                    { model.setLanguage(lang) }, modifier,
                )
            }
            if (maxWidth / LocalDensity.current.fontScale >= 280.dp) {
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AppLanguage.entries.forEach { options(it, Modifier.weight(1f)) }
                }
            } else {
                Column(Modifier.selectableGroup()) { AppLanguage.entries.forEach { options(it, Modifier) } }
            }
        }
    }
}

@Composable
private fun LandscapeSettings(
    state: NotesUiState,
    model: NotesAppViewModel,
    strings: AppStrings,
    accountTitle: String,
    details: Boolean,
    form: AccountForm?,
    topInset: Dp,
    bottomInset: Dp,
    switchPage: () -> Unit,
    selectForm: (AccountForm) -> Unit,
) {
    // Keep the same column widths and profile position when entering or leaving security.
    val title = if (details) accountTitle else strings.nav.account
    val profile = @Composable { SettingsProfile(state, model, strings, accountTitle, switchPage) }
    val gap = Arrangement.spacedBy(14.dp)
    Row(
        Modifier.fillMaxSize().padding(top = topInset).semantics { paneTitle = title },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            // Leave a usable scrolling area when the IME or enlarged text reduces the height.
            val pin = state.session.isLoggedIn && maxHeight >= 108.dp + 72.dp * LocalDensity.current.fontScale
            Column(Modifier.fillMaxSize(), verticalArrangement = gap) {
                if (pin) profile()
                val leftScroll = key(details, state.session.username) { rememberScrollState() }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(leftScroll)
                        .padding(bottom = bottomInset + 12.dp),
                    verticalArrangement = gap,
                ) {
                    if (!pin) profile()
                    if (details) {
                        SecurityLinks(strings, state.accountBusy, form, selectForm)
                    } else {
                        LanguagePanel(state, strings, model)
                    }
                }
            }
        }
        // Changing the detail resets only its scroll and clears any previous password fields.
        key(state.session.username, details, form) {
            Column(
                Modifier.weight(1.08f).fillMaxHeight().verticalScroll(rememberScrollState())
                    .padding(bottom = bottomInset + 12.dp),
            ) {
                when {
                    !details -> Appearance(state.settings.theme, strings, model)
                    form == null -> SessionPanel(state, model, strings, showProfile = false)
                    else -> SecurityForm(form == AccountForm.Delete, state.accountBusy, model, strings)
                }
            }
        }
    }
}

@Composable
private fun PreferencePanel(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    MattePanel {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.padding(start = 3.dp, top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconTile(icon)
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun Appearance(theme: ThemeSettings, strings: AppStrings, model: NotesAppViewModel) {
    val colors = MaterialTheme.colorScheme
    val systemDark = isSystemInDarkTheme()
    PreferencePanel(Icons.Outlined.Palette, notesLabel("外观", "Appearance")) {
        GroupLabel(strings.theme.mode)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth / LocalDensity.current.fontScale < 264.dp) {
                Column(Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        ChoiceRow(mode.label(strings), theme.mode == mode, { model.setThemeMode(mode) }) {
                            Icon(themeModeIcon(mode), null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                }
            } else {
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val label = if (mode == ThemeMode.SYSTEM) notesLabel("跟随系统", "System") else mode.label(strings)
                        ModeOption(mode, label, mode == theme.mode, Modifier.weight(1f)) { model.setThemeMode(mode) }
                    }
                }
            }
        }
        GroupLabel(strings.theme.palette)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ThemePalette.entries.forEach { palette ->
                val accent = remember(palette, theme.mode, systemDark) {
                    buildNotesThemeBundle(theme.copy(palette = palette), systemDark).material.primary
                }
                ChoiceRow(palette.label(strings), theme.palette == palette, { model.setThemePalette(palette) }) {
                    val sheen = Brush.linearGradient(listOf(lerp(accent, Color.White, .28f), accent))
                    Box(Modifier.size(24.dp).background(accent.copy(alpha = .13f), CircleShape)
                        .padding(3.dp).background(sheen, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(label: String) {
    Text(
        label, Modifier.padding(start = 10.dp, top = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ModeOption(mode: ThemeMode, label: String, selected: Boolean, modifier: Modifier, choose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val source = remember { MutableInteractionSource() }
    val ink = if (selected) colors.primary else colors.onSurfaceVariant
    Column(
        modifier.clip(shape)
            .background(if (selected) ink.copy(alpha = .125f) else ink.copy(alpha = .042f))
            .selectable(selected, source, null, role = Role.RadioButton, onClick = choose)
            .notesFeedback(source, shape).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Icon(themeModeIcon(mode), null, Modifier.size(22.dp), tint = ink)
            if (selected) Icon(
                Icons.Rounded.Check, null, Modifier.align(Alignment.TopEnd).padding(end = 7.dp).size(15.dp),
                tint = ink,
            )
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
    }
}

@Composable
private fun ProfileRow(
    name: String,
    caption: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserInitialAvatar(name)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ScrollableName(name, MaterialTheme.typography.titleLarge, MaterialTheme.colorScheme.onSurface)
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SecurityOverview(
    state: NotesUiState,
    model: NotesAppViewModel,
    strings: AppStrings,
    open: (AccountForm) -> Unit,
) {
    Column(Modifier.widthIn(max = 570.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SessionPanel(state, model, strings, showProfile = true)
        SecurityLinks(strings, state.accountBusy, null, open)
    }
}

@Composable
private fun SessionPanel(
    state: NotesUiState,
    model: NotesAppViewModel,
    strings: AppStrings,
    showProfile: Boolean,
) {
    val a = strings.account
    val colors = MaterialTheme.colorScheme
    var confirmAll by remember { mutableStateOf(false) }
    MattePanel {
        if (showProfile) {
            // Only the first row navigates. The nested logout action consumes its own clicks.
            val source = remember { MutableInteractionSource() }
            val back = notesLabel("返回设置", "Back to settings")
            ProfileRow(
                state.session.username, a.currentAccount,
                Modifier.clickable(source, null, role = Role.Button, onClickLabel = back,
                    onClick = model::closeSettingsSubPage)
                    .notesFeedback(source, NotesGroupShape, shrink = 1f),
            ) {
                TextButton(
                    onClick = model::logout, enabled = !state.accountBusy,
                    colors = ButtonDefaults.textButtonColors(containerColor = colors.primary.copy(alpha = .095f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) { Text(a.logoutButton, style = MaterialTheme.typography.labelLarge) }
            }
            SectionDivider(start = 16.dp)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Devices, null, Modifier.size(21.dp), tint = colors.onSurfaceVariant)
                TextButton(onClick = { confirmAll = true }, enabled = !state.accountBusy) {
                    Text(a.logoutAllAction, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            SessionButton(Icons.AutoMirrored.Outlined.Logout, a.logoutButton, !state.accountBusy, model::logout)
            SectionDivider(start = 16.dp)
            SessionButton(Icons.Outlined.Devices, a.logoutAllAction, !state.accountBusy) { confirmAll = true }
        }
    }
    if (confirmAll) {
        LogoutDevicesSheet(
            strings, state.accountBusy,
            onDismiss = { confirmAll = false },
            onConfirm = {
                confirmAll = false
                model.logoutAll()
            },
        )
    }
}

@Composable
private fun SessionButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(4.dp),
        shape = NotesGroupShape, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        IconTile(icon)
        Spacer(Modifier.width(12.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun LogoutDevicesSheet(strings: AppStrings, busy: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val account = strings.account
    NotesModalBottomSheet(
        onDismissRequest = onDismiss,
        footer = {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FormAction(account.logoutAllConfirmButton, onConfirm, Modifier.fillMaxWidth(), busy, danger = true)
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.common.cancel)
                }
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(Icons.Outlined.Devices, coralInk())
                Text(account.logoutAllConfirmTitle, Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge)
            }
            Text(account.logoutAllConfirmBody, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SecurityLinks(strings: AppStrings, busy: Boolean, selected: AccountForm?, open: (AccountForm) -> Unit) {
    AccountForm.entries.forEach { item ->
        val danger = item == AccountForm.Delete
        val label = when (item) {
            AccountForm.Password -> strings.account.changePassword
            AccountForm.Delete -> strings.account.deleteAccount
        }
        val icon = if (danger) Icons.Outlined.Delete else Icons.Outlined.Lock
        val tint = if (danger) coralInk() else MaterialTheme.colorScheme.primary
        val outline = if (selected == item) {
            Modifier.border(1.5.dp, tint, NotesGroupShape).semantics { isSelected = true }
        } else Modifier
        MattePanel(modifier = outline, danger = danger, onClick = if (busy) null else ({ open(item) })) {
            Row(
                Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(icon, tint)
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Chevron()
            }
        }
    }
}

@Composable
private fun SecurityForm(delete: Boolean, busy: Boolean, model: NotesAppViewModel, strings: AppStrings) {
    val password = strings.changePassword
    val deletion = strings.deleteAccount
    val focus = LocalFocusManager.current
    var current by remember { mutableStateOf("") }
    var fresh by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    MattePanel(modifier = Modifier.widthIn(max = 520.dp), danger = delete) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconTile(if (delete) Icons.Outlined.Delete else Icons.Outlined.Lock,
                    if (delete) coralInk() else MaterialTheme.colorScheme.primary)
                Text(
                    if (delete) deletion.warning else password.warning,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NotesField(current, { current = it }, if (delete) deletion.curPassword else password.curPassword,
                secret = true, danger = delete, next = !delete, enabled = !busy)
            if (!delete) {
                NotesField(fresh, { fresh = it }, password.newPassword, secret = true, next = true, enabled = !busy)
                NotesField(repeat, { repeat = it }, password.confirmPassword, secret = true, enabled = !busy)
            }
            FormAction(
                if (delete) deletion.confirmFirst else password.submit,
                onClick = {
                    focus.clearFocus()
                    if (delete) confirm = true else model.changePassword(current, fresh, repeat)
                },
                modifier = Modifier.fillMaxWidth(), busy = busy, danger = delete,
            )
        }
    }
    if (confirm) {
        ConfirmAccountAction(deletion.modalTitle, deletion.modalBody, deletion.confirmSecond, strings.common.cancel,
            busy, onDismiss = { confirm = false }) {
            confirm = false
            model.deleteAccount(current)
        }
    }
}

@Composable
private fun ConfirmAccountAction(
    title: String, message: String, action: String, cancel: String, busy: Boolean,
    onDismiss: () -> Unit, onConfirm: () -> Unit,
) {
    NotesAlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) { Text(action, color = coralInk()) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text(cancel) } },
        title = { Text(title) }, text = { Text(message) },
    )
}

@Composable
private fun AuthEntryCard(busy: Boolean, model: NotesAppViewModel, strings: AppStrings) {
    val focus = LocalFocusManager.current
    var login by rememberSaveable { mutableStateOf(true) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var auto by rememberSaveable { mutableStateOf(false) }
    MattePanel {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill(strings.common.login, highlighted = login, enabled = !busy, onClick = { login = true })
                InfoPill(strings.common.register, highlighted = !login, enabled = !busy, onClick = { login = false })
            }
            NotesField(username, { username = it }, strings.auth.username, next = true, enabled = !busy)
            NotesField(password, { password = it }, strings.auth.password, secret = true, next = !login, enabled = !busy)
            if (login) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(auto, enabled = !busy, role = Role.Checkbox, onValueChange = { auto = it }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Checkbox(checked = auto, enabled = !busy, onCheckedChange = null)
                    Text(strings.auth.autoLogin, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                NotesField(repeat, { repeat = it }, strings.auth.confirmPassword, secret = true, enabled = !busy)
            }
            FormAction(
                if (login) strings.auth.loginButton else strings.auth.registerButton,
                onClick = {
                    focus.clearFocus()
                    if (login) model.login(username, password, auto) else model.register(username, password, repeat)
                },
                modifier = Modifier.fillMaxWidth(), busy = busy,
            )
        }
    }
}
