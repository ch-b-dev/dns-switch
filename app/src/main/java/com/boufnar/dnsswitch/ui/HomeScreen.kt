package com.boufnar.dnsswitch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boufnar.dnsswitch.BuildConfig
import com.boufnar.dnsswitch.HomeState
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.data.Provider
import com.boufnar.dnsswitch.dns.DnsMode
import com.boufnar.dnsswitch.tile.tileIcon
import com.boufnar.dnsswitch.update.UpdateState
import kotlinx.coroutines.flow.Flow

/** Marks the editor as open for a new provider. Real ids are never empty. */
private const val NEW_PROVIDER = ""
private const val AUTHOR = "ch-b_dev"

@Composable
fun HomeScreen(
    state: HomeState,
    messages: Flow<Int>,
    onSwitch: (Boolean) -> Unit,
    onSelect: (Provider) -> Unit,
    onSave: (id: String?, name: String, hostname: String) -> Unit,
    onDelete: (Provider) -> Unit,
    onCycleChange: (Boolean) -> Unit,
    canWatch: Boolean,
    onChooseApps: () -> Unit,
    update: UpdateState,
    onUpdate: () -> Unit,
    onAutoUpdateChange: (Boolean) -> Unit,
    onSourceCode: () -> Unit,
    onAddTile: (() -> Unit)?
) {
    val preferences = state.preferences
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(messages, resources) {
        messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(insets)
                .padding(bottom = 24.dp)
        ) {
            TopBar(stringResource(R.string.app_name))
            StatusCard(state, onSwitch)
            UpdateCard(update, onUpdate)
            if (state.noAnswer) NoAnswerCard(preferences.nameFor(state.dns?.hostname).orEmpty())

            Group(stringResource(R.string.providers)) {
                Column(Modifier.selectableGroup()) {
                    preferences.providers.forEach { provider ->
                        ProviderRow(
                            provider = provider,
                            selected = provider.id == preferences.selected.id,
                            onSelect = { onSelect(provider) },
                            onEdit = { editingId = provider.id },
                            onDelete = { deletingId = provider.id }
                        )
                    }
                }
                GroupItem(
                    R.drawable.ic_add, stringResource(R.string.add_custom), null,
                    Modifier.clickable(role = Role.Button) { editingId = NEW_PROVIDER }
                )
            }

            Group(stringResource(R.string.apps_section)) {
                val count = preferences.offInApps.size
                GroupItem(
                    R.drawable.ic_apps, stringResource(R.string.apps_title),
                    when {
                        count == 0 -> stringResource(R.string.apps_none)
                        !canWatch -> stringResource(R.string.apps_not_allowed)
                        else -> pluralStringResource(R.plurals.apps_count, count, count)
                    },
                    Modifier.clickable(role = Role.Button, onClick = onChooseApps)
                )
            }

            Group(stringResource(R.string.tile_section)) {
                GroupItem(
                    R.drawable.ic_tile_automatic, stringResource(R.string.cycle_title),
                    stringResource(if (preferences.cycleThroughAutomatic) R.string.cycle_on else R.string.cycle_off),
                    Modifier.toggleable(preferences.cycleThroughAutomatic, role = Role.Switch, onValueChange = onCycleChange)
                ) { Switch(checked = preferences.cycleThroughAutomatic, onCheckedChange = null) }
                if (onAddTile != null) {
                    GroupItem(
                        R.drawable.ic_add_tile, stringResource(R.string.add_tile), null,
                        Modifier.clickable(role = Role.Button, onClick = onAddTile)
                    )
                } else {
                    GroupItem(R.drawable.ic_add_tile, stringResource(R.string.add_tile), stringResource(R.string.add_tile_manually))
                }
            }

            Group(stringResource(R.string.updates)) {
                GroupItem(
                    R.drawable.ic_update, stringResource(R.string.update_auto), stringResource(R.string.update_auto_text),
                    Modifier.toggleable(preferences.autoUpdate, role = Role.Switch, onValueChange = onAutoUpdateChange)
                ) { Switch(checked = preferences.autoUpdate, onCheckedChange = null) }
                val busy = update is UpdateState.Checking || update is UpdateState.Downloading || update is UpdateState.Installing
                GroupItem(
                    R.drawable.ic_open,
                    if (update is UpdateState.Available) {
                        stringResource(R.string.update_to, update.release.version)
                    } else {
                        stringResource(R.string.update_check)
                    },
                    when (update) {
                        UpdateState.Idle, is UpdateState.Available -> null
                        UpdateState.Checking -> stringResource(R.string.update_checking)
                        UpdateState.UpToDate -> stringResource(R.string.update_none)
                        UpdateState.CheckFailed -> stringResource(R.string.update_check_failed)
                        is UpdateState.Downloading -> stringResource(R.string.update_downloading, update.percent)
                        is UpdateState.Installing -> stringResource(R.string.update_installing)
                    },
                    Modifier.clickable(enabled = !busy, role = Role.Button, onClick = onUpdate)
                )
            }

            Group(stringResource(R.string.about)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(72.dp)
                    Column {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold
                        )
                        Text(stringResource(R.string.made_by, AUTHOR), fontWeight = FontWeight.Medium)
                        Text(
                            stringResource(R.string.version, BuildConfig.VERSION_NAME),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                GroupItem(
                    R.drawable.ic_open, stringResource(R.string.source_code), "github.com/ch-b-dev/dns-switch",
                    Modifier.clickable(role = Role.Button, onClick = onSourceCode)
                )
            }
        }
    }

    editingId?.let { id ->
        ProviderDialog(
            provider = preferences.customProviders.firstOrNull { it.id == id },
            existing = preferences.providers,
            onSave = { name, hostname ->
                onSave(id.takeIf { it != NEW_PROVIDER }, name, hostname)
                editingId = null
            },
            onDismiss = { editingId = null }
        )
    }

    preferences.customProviders.firstOrNull { it.id == deletingId }?.let { provider ->
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_title, provider.name)) },
            text = if (provider.id == preferences.selected.id) {
                { Text(stringResource(R.string.delete_selected)) }
            } else {
                null
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(provider)
                    deletingId = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun StatusCard(state: HomeState, onSwitch: (Boolean) -> Unit) {
    val on = state.dns?.mode == DnsMode.ON
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (on) colors.primaryContainer else colors.surfaceContainerHigh,
        contentColor = if (on) colors.onPrimaryContainer else colors.onSurface,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .toggleable(on, role = Role.Switch, onValueChange = onSwitch)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The same icon as on the tile
            Box(
                Modifier.size(56.dp).background(if (on) colors.primary else colors.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(tileIcon(state.dns?.mode, state.noAnswer)), null, Modifier.size(30.dp),
                    tint = if (on) colors.onPrimary else colors.onSurface
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.tile_label), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(
                        when (state.dns?.mode) {
                            DnsMode.ON -> R.string.status_on
                            DnsMode.OFF -> R.string.status_off
                            DnsMode.AUTOMATIC -> R.string.status_automatic
                            null -> R.string.status_unknown
                        }
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    when (state.dns?.mode) {
                        DnsMode.ON -> state.dns.hostname ?: stringResource(R.string.detail_no_hostname)
                        DnsMode.OFF -> stringResource(R.string.detail_off)
                        DnsMode.AUTOMATIC -> stringResource(R.string.detail_automatic)
                        null -> stringResource(R.string.detail_unknown)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Switch(checked = on, onCheckedChange = null)
        }
    }
}

/** Stays in place while the update is downloaded, so the rows below don't jump. */
@Composable
private fun UpdateCard(update: UpdateState, onUpdate: () -> Unit) {
    val release = when (update) {
        is UpdateState.Available -> update.release
        is UpdateState.Downloading -> update.release
        is UpdateState.Installing -> update.release
        else -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.update_available, release.version), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (update is UpdateState.Available && update.failed) R.string.update_failed else R.string.update_text),
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = onUpdate, enabled = update is UpdateState.Available) {
                Text(
                    when (update) {
                        is UpdateState.Downloading -> stringResource(R.string.update_downloading, update.percent)
                        is UpdateState.Installing -> stringResource(R.string.update_installing)
                        else -> stringResource(R.string.update)
                    }
                )
            }
        }
    }
}

@Composable
private fun NoAnswerCard(provider: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.no_answer_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.no_answer_text, provider), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ProviderRow(
    provider: Provider,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 16.dp, top = 10.dp, bottom = 10.dp)) {
            Text(
                provider.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (provider.name != provider.hostname) {
                Text(
                    provider.hostname,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (provider.custom) {
            IconButton(onClick = onEdit) {
                Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_named, provider.name))
            }
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_named, provider.name))
            }
        }
    }
}
