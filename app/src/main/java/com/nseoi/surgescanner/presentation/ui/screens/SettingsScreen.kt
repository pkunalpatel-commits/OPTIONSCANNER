package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nseoi.surgescanner.data.local.SecureCredentialStore
import com.nseoi.surgescanner.data.remote.DhanConnect
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val store = remember { SecureCredentialStore(context) }

    var clientId by remember { mutableStateOf(store.getClientId() ?: "") }
    var accessToken by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var connectStatus by remember { mutableStateOf("") }
    var connectOk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("DhanHQ Credentials", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Tokens are stored with Android Keystore-backed encryption. Never hardcode or commit them.",
            style = MaterialTheme.typography.bodySmall
        )

        OutlinedTextField(
            value = clientId,
            onValueChange = { clientId = it },
            label = { Text("Client ID") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = accessToken,
            onValueChange = { accessToken = it },
            label = { Text("Access Token") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )

        Button(
            onClick = {
                if (clientId.isNotBlank() && accessToken.isNotBlank()) {
                    store.saveCredentials(clientId, accessToken)
                    saved = true
                    message = "Credentials saved securely."
                    accessToken = "" // clear from UI
                } else {
                    message = "Both fields required."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Credentials")
        }

        if (message.isNotEmpty()) {
            Text(message, color = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                if (clientId.isNotBlank() && accessToken.isNotBlank()) {
                    store.saveCredentials(clientId, accessToken)
                    accessToken = ""
                }
                val id = store.getClientId()
                val token = store.getAccessToken()
                if (id.isNullOrBlank() || token.isNullOrBlank()) {
                    connectOk = false
                    connectStatus = "Enter Client ID and Access Token first."
                } else {
                    connecting = true
                    connectStatus = "Connecting…"
                    scope.launch {
                        DhanConnect.test(id, token)
                            .onSuccess {
                                connectOk = true
                                connectStatus = "Connected. Client ${it.clientId}\nToken valid till: ${it.tokenValidity}\nData plan: ${it.dataPlan} (till ${it.dataValidity})"
                            }
                            .onFailure {
                                connectOk = false
                                connectStatus = "Connection failed: ${it.message}"
                            }
                        connecting = false
                    }
                }
            },
            enabled = !connecting,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (connecting) "Connecting…" else "Connect Data API")
        }

        if (connectStatus.isNotEmpty()) {
            Text(connectStatus, color = if (connectOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }

        HorizontalDivider()

        Text("Data API Note", style = MaterialTheme.typography.titleMedium)
        Text(
            "Live Market Feed, historical data and Option Chain usually require Dhan’s paid Data API plan (check current pricing on dhan.co). Trading APIs remain free.",
            style = MaterialTheme.typography.bodySmall
        )

        Text("Official docs: https://docs.dhanhq.co/", style = MaterialTheme.typography.bodySmall)
    }
}
