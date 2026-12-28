package com.boufnar.dnsswitch.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.boufnar.dnsswitch.R
import com.boufnar.dnsswitch.data.Provider
import com.boufnar.dnsswitch.dns.Hostname
import com.boufnar.dnsswitch.dns.HostnameError
import com.boufnar.dnsswitch.dns.HostnameResult

private const val MAX_NAME = 40

/** [provider] is null when adding a new one. */
@Composable
fun ProviderDialog(
    provider: Provider?,
    existing: List<Provider>,
    onSave: (name: String, hostname: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(provider?.name?.takeIf { it != provider.hostname }.orEmpty()) }
    var hostname by rememberSaveable { mutableStateOf(provider?.hostname.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }

    fun save() {
        when (val result = Hostname.parse(hostname)) {
            is HostnameResult.Invalid -> error = messageFor(result.reason)
            is HostnameResult.Valid -> {
                if (existing.any { it.id != provider?.id && it.hostname == result.hostname }) {
                    error = R.string.error_duplicate
                } else {
                    onSave(name, result.hostname)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (provider == null) R.string.add_title else R.string.edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = hostname,
                    onValueChange = {
                        hostname = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.hostname)) },
                    placeholder = { Text("dns.example.com") },
                    supportingText = error?.let { { Text(stringResource(it)) } },
                    isError = error != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_NAME) },
                    label = { Text(stringResource(R.string.name_optional)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = ::save) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@StringRes
private fun messageFor(error: HostnameError): Int = when (error) {
    HostnameError.EMPTY -> R.string.error_empty
    HostnameError.IS_URL -> R.string.error_url
    HostnameError.IS_IP_ADDRESS -> R.string.error_ip
    HostnameError.TOO_LONG -> R.string.error_too_long
    HostnameError.MALFORMED -> R.string.error_malformed
}
