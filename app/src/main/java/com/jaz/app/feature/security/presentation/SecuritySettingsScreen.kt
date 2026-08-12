package com.jaz.app.feature.security.presentation

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.stringResource
import com.jaz.app.R
import com.jaz.app.core.ui.components.ErrorDialog
import com.jaz.app.core.utils.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SecuritySettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showUnenrollDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.security_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TotpCard(
                uiState = uiState,
                onEnable = viewModel::startEnroll,
                onVerifyChange = viewModel::onVerifyInputChange,
                onVerify = viewModel::verifyEnrollment,
                onCancel = viewModel::cancelEnroll,
                onDisable = { showUnenrollDialog = true }
            )

            EncryptionStatusCard()
        }
    }

    if (showUnenrollDialog) {
        AlertDialog(
            onDismissRequest = { showUnenrollDialog = false },
            title = { Text(stringResource(R.string.security_disable_2fa_title)) },
            text = { Text(stringResource(R.string.security_disable_2fa_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showUnenrollDialog = false
                    viewModel.unenroll()
                }) { Text(stringResource(R.string.security_disable_2fa_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showUnenrollDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    uiState.error?.let { ErrorDialog(message = it, onDismiss = viewModel::clearError) }

    uiState.successMessage?.let { msg ->
        LaunchedEffect(msg) {
            kotlinx.coroutines.delay(2500)
            viewModel.clearSuccess()
        }
        Snackbar(modifier = Modifier.padding(16.dp)) { Text(msg) }
    }
}

@Composable
private fun TotpCard(
    uiState: SecurityUiState,
    onEnable: () -> Unit,
    onVerifyChange: (String) -> Unit,
    onVerify: () -> Unit,
    onCancel: () -> Unit,
    onDisable: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.security_2fa_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            when (uiState.totpStatus) {
                TotpStatus.LOADING -> {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                }

                TotpStatus.NONE -> {
                    Text(
                        stringResource(R.string.security_2fa_none_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onEnable, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.LockOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.security_2fa_enable_btn))
                    }
                }

                TotpStatus.ENROLLING -> {
                    val enroll = uiState.enrollResult
                    if (enroll != null) {
                        Text(stringResource(R.string.security_2fa_enroll_step1), style = MaterialTheme.typography.bodyMedium)
                        QrCodeImage(otpAuthUri = enroll.otpAuthUri, modifier = Modifier.fillMaxWidth().height(220.dp))
                        Text(stringResource(R.string.security_2fa_enroll_manual), style = MaterialTheme.typography.bodySmall)
                        SelectionContainer {
                            Text(
                                enroll.secret,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider()
                        Text(stringResource(R.string.security_2fa_enroll_step2), style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = uiState.verifyInput,
                            onValueChange = onVerifyChange,
                            label = { Text(stringResource(R.string.security_2fa_code_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
                            Button(
                                onClick = onVerify,
                                enabled = uiState.verifyInput.length == 6 && !uiState.isVerifying,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (uiState.isVerifying) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                else Text(stringResource(R.string.security_2fa_confirm_btn))
                            }
                        }
                    }
                }

                TotpStatus.ACTIVE -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.security_2fa_active), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        stringResource(R.string.security_2fa_active_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onDisable,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        if (uiState.isUnenrolling) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        else Text(stringResource(R.string.security_2fa_disable_btn))
                    }
                }
            }
        }
    }
}

@Composable
private fun EncryptionStatusCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.security_encryption_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(
                stringResource(R.string.security_encryption_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.security_encryption_active), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun QrCodeImage(otpAuthUri: String, modifier: Modifier = Modifier) {
    val bitmap: Bitmap? = remember(otpAuthUri) {
        runCatching { QrCodeGenerator.generate(otpAuthUri, sizePx = 512) }.getOrNull()
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR code 2FA",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun SelectionContainer(content: @Composable () -> Unit) {
    androidx.compose.foundation.text.selection.SelectionContainer(content = content)
}
