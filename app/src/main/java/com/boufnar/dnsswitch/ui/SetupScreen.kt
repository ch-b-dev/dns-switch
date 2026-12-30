package com.boufnar.dnsswitch.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.setup.ShizukuState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    packageName: String,
    shizuku: ShizukuState,
    granting: Boolean,
    messages: Flow<Int>,
    onGrant: () -> Unit,
    onOpenShizuku: () -> Unit,
    onGetShizuku: () -> Unit
) {
    val command = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(R.string.command_copied)
    val resources = LocalResources.current

    LaunchedEffect(messages, resources) {
        messages.collect { snackbar.showSnackbar(resources.getString(it)) }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { insets ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(insets)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.setup_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Title(stringResource(R.string.shizuku_title))
            Text(
                stringResource(
                    when (shizuku) {
                        ShizukuState.READY -> R.string.shizuku_ready
                        ShizukuState.NOT_RUNNING -> R.string.shizuku_not_running
                        ShizukuState.NOT_INSTALLED -> R.string.shizuku_not_installed
                    }
                ),
                style = MaterialTheme.typography.bodyLarge
            )
            when (shizuku) {
                ShizukuState.READY -> Button(onGrant, Modifier.fillMaxWidth(), enabled = !granting) {
                    Text(stringResource(R.string.shizuku_allow))
                }
                ShizukuState.NOT_RUNNING -> OutlinedButton(onOpenShizuku, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shizuku_open))
                }
                ShizukuState.NOT_INSTALLED -> OutlinedButton(onGetShizuku, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.shizuku_get))
                }
            }
            Title(stringResource(R.string.computer_title))
            Step(1, stringResource(R.string.setup_step_debugging))
            Step(2, stringResource(R.string.setup_step_connect))
            Step(3, stringResource(R.string.setup_step_command))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        command,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            Button(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("adb", command))
                    // Android 13 and newer show their own confirmation
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        scope.launch { snackbar.showSnackbar(copied) }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painterResource(R.drawable.ic_copy), contentDescription = null, Modifier.size(18.dp))
                Text(stringResource(R.string.copy_command), Modifier.padding(start = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    stringResource(R.string.setup_waiting),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 12.dp)
                )
            }
            Text(
                stringResource(R.string.setup_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() }
    )
}

@Composable
private fun Step(number: Int, text: String) {
    Row {
        Text(
            "$number.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(28.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
