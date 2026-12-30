package com.boufnar.dnsswitch.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.apps.InstalledApp
import com.boufnar.dnsswitch.setup.ShizukuState
import kotlinx.coroutines.flow.Flow

/** [apps] is null while the list is loading. */
@Composable
fun AppsScreen(
    apps: List<InstalledApp>?,
    chosen: Set<String>,
    canWatch: Boolean,
    shizuku: ShizukuState,
    granting: Boolean,
    messages: Flow<Int>,
    loadIcon: suspend (packageName: String, size: Int) -> Bitmap?,
    onChoose: (packageName: String, chosen: Boolean) -> Unit,
    onAllow: () -> Unit,
    onAppInfo: () -> Unit,
    onAllowRestricted: () -> Unit,
    onOpenShizuku: () -> Unit,
    onGetShizuku: () -> Unit,
    onBack: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val found = apps.orEmpty().filter { it.name.contains(search.trim(), ignoreCase = true) }
    val (games, others) = found.partition { it.game }

    LaunchedEffect(messages, resources) {
        messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        Column(Modifier.padding(insets).imePadding().fillMaxSize()) {
            Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
                Text(
                    stringResource(R.string.apps_title),
                    Modifier.padding(start = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                if (!canWatch) item(key = "allow") {
                    AllowCard(shizuku, granting, onAllow, onAppInfo, onAllowRestricted, onOpenShizuku, onGetShizuku)
                }
                item(key = "search") {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        label = { Text(stringResource(R.string.apps_search)) },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                section(R.string.apps_games, games, chosen, loadIcon, onChoose)
                section(R.string.apps_other, others, chosen, loadIcon, onChoose)
                if (apps != null && found.isEmpty()) {
                    item(key = "none") { Text(stringResource(R.string.apps_no_match), Modifier.padding(20.dp)) }
                }
            }
        }
    }
}

private fun LazyListScope.section(
    @StringRes title: Int,
    apps: List<InstalledApp>,
    chosen: Set<String>,
    loadIcon: suspend (String, Int) -> Bitmap?,
    onChoose: (String, Boolean) -> Unit
) {
    if (apps.isEmpty()) return
    item(key = title) {
        Text(
            stringResource(title),
            Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall
        )
    }
    items(apps, key = { it.packageName }) { app ->
        AppRow(app, app.packageName in chosen, loadIcon) { onChoose(app.packageName, it) }
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    chosen: Boolean,
    loadIcon: suspend (String, Int) -> Bitmap?,
    onChoose: (Boolean) -> Unit
) {
    val size = with(LocalDensity.current) { 40.dp.roundToPx() }
    val icon by produceState<Bitmap?>(null, app.packageName, size) { value = loadIcon(app.packageName, size) }
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(chosen, role = Role.Checkbox, onValueChange = onChoose)
            .heightIn(min = 64.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp)) { icon?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) } }
        Text(app.name, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Checkbox(checked = chosen, onCheckedChange = null)
    }
}

/** Says what the permission is for before Android shows its own warning. */
@Composable
private fun AllowCard(
    shizuku: ShizukuState,
    granting: Boolean,
    onAllow: () -> Unit,
    onAppInfo: () -> Unit,
    onAllowRestricted: () -> Unit,
    onOpenShizuku: () -> Unit,
    onGetShizuku: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.padding(horizontal = 12.dp).fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.watch_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.watch_text), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAllow) { Text(stringResource(R.string.watch_allow)) }
            // Android 13 added this block for apps installed from a file
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Text(stringResource(R.string.watch_restricted), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onAppInfo) { Text(stringResource(R.string.watch_app_info)) }
                Text(stringResource(R.string.watch_no_dots), style = MaterialTheme.typography.bodyMedium)
                when (shizuku) {
                    ShizukuState.READY -> TextButton(onAllowRestricted, enabled = !granting) {
                        Text(stringResource(R.string.shizuku_allow))
                    }
                    ShizukuState.NOT_RUNNING -> TextButton(onOpenShizuku) { Text(stringResource(R.string.shizuku_open)) }
                    ShizukuState.NOT_INSTALLED -> TextButton(onGetShizuku) { Text(stringResource(R.string.shizuku_get)) }
                }
            }
        }
    }
}
