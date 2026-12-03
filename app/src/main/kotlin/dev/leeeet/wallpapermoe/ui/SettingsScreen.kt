package dev.leeeet.wallpapermoe.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.PixivAccount

@Composable
fun SettingsScreen(model: MoeViewModel, data: AppData, open: (Route) -> Unit) {
    val storage by model.storage.collectAsStateWithLifecycle()
    var importing by rememberSaveable { mutableStateOf<String?>(null) }
    val fileName = stringResource(R.string.backup_file_name)
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { target ->
        if (target != null) model.export(target)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null) importing = source.toString()
    }
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        containerColor = pageColor,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TopAppBar(colors = pageBarColors(), title = { Text(stringResource(R.string.nav_settings)) }, scrollBehavior = scroll) },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(
                Modifier
                    .contentWidth()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Section(stringResource(R.string.settings_network)) {
                    SwitchItem(
                        title = stringResource(R.string.settings_unmetered),
                        detail = stringResource(R.string.settings_unmetered_detail),
                        checked = data.unmeteredOnly,
                        onChange = model::setUnmeteredOnly,
                        shapes = segment(0, 1),
                    )
                }
                Section(stringResource(R.string.settings_wallhaven)) {
                    WallhavenKeyItem(data.wallhavenKey, model::setWallhavenKey)
                }
                Section(stringResource(R.string.kind_pixiv)) {
                    PixivAccountItem(data.pixiv, onSignIn = { open(Route.PixivSignIn) }, onSignOut = model::signOutOfPixiv)
                }
                storage?.let { usage ->
                    Section(stringResource(R.string.settings_storage)) {
                        val rows = listOf(
                            R.string.storage_shown to usage.shown,
                            R.string.storage_favorites to usage.favorites,
                            R.string.storage_ready to usage.ready,
                            R.string.storage_total to usage.shown + usage.favorites + usage.ready,
                        )
                        rows.forEachIndexed { index, (label, size) ->
                            SegmentedListItem(
                                verticalAlignment = Alignment.CenterVertically,
                                colors = segmentColors(),
                                shapes = segment(index, rows.size),
                                supportingContent = { Text(bytes(size)) },
                            ) {
                                Text(stringResource(label))
                            }
                        }
                    }
                }
                Section(stringResource(R.string.settings_backup)) {
                    ActionItem(stringResource(R.string.backup_export), stringResource(R.string.backup_export_detail), 0) {
                        exporter.launch(fileName)
                    }
                    ActionItem(stringResource(R.string.backup_import), stringResource(R.string.backup_import_detail), 1) {
                        importer.launch(arrayOf("application/zip", "application/octet-stream"))
                    }
                }
            }
        }
    }

    importing?.let { source ->
        AlertDialog(
            onDismissRequest = { importing = null },
            title = { Text(stringResource(R.string.backup_import_title)) },
            text = { Text(stringResource(R.string.backup_import_body)) },
            confirmButton = {
                TextButton(onClick = {
                    model.import(source.toUri())
                    importing = null
                }) { Text(stringResource(R.string.backup_import)) }
            },
            dismissButton = { TextButton({ importing = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun ActionItem(title: String, detail: String, index: Int, onClick: () -> Unit) {
    SegmentedListItem(verticalAlignment = Alignment.CenterVertically, colors = segmentColors(), onClick = onClick, shapes = segment(index, 2), supportingContent = { Text(detail) }) { Text(title) }
}

@Composable
private fun PixivAccountItem(account: PixivAccount?, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        onClick = { if (account == null) onSignIn() else confirming = true },
        shapes = segment(0, 1),
        colors = segmentColors(),
        supportingContent = {
            Text(account?.let { stringResource(R.string.pixiv_signed_in, it.name) } ?: stringResource(R.string.pixiv_signed_out))
        },
    ) { Text(stringResource(R.string.pixiv_account)) }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.pixiv_sign_out_title)) },
            text = { Text(stringResource(R.string.pixiv_sign_out_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onSignOut()
                }) { Text(stringResource(R.string.action_sign_out)) }
            },
            dismissButton = { TextButton({ confirming = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun WallhavenKeyItem(saved: String, onSave: (String) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    SegmentedListItem(
        verticalAlignment = Alignment.CenterVertically,
        onClick = { editing = true },
        shapes = segment(0, 1),
        colors = segmentColors(),
        supportingContent = {
            Text(stringResource(if (saved.isBlank()) R.string.wallhaven_key_missing else R.string.wallhaven_key_added))
        },
    ) { Text(stringResource(R.string.wallhaven_key_title)) }
    if (editing) {
        WallhavenKeyDialog(
            saved = saved,
            onSave = {
                onSave(it)
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
}

@Composable
private fun WallhavenKeyDialog(saved: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var key by rememberSaveable { mutableStateOf(saved) }
    var visible by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallhaven_api_key)) },
        text = {
            StandardMotion {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text(stringResource(R.string.wallhaven_key_title)) },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(key.trim()) }),
                    trailingIcon = {
                        val label = stringResource(R.string.action_show_key)
                        Tooltip(label) {
                            IconToggleButton(checked = visible, onCheckedChange = { visible = it }) {
                                Icon(painterResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility), label)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(key.trim()) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
