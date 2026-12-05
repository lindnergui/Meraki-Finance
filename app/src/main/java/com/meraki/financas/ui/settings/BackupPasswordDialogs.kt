package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.backup.BackupCrypto
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@Composable
fun ExportBackupChooserDialog(
    onChooseEncrypted: () -> Unit,
    onChoosePlainJson: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = "Escolha o formato do backup",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = onChooseEncrypted,
                    shape = RoundedCornerShape(16.dp),
                    color = MerakiAcidLime.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MerakiAcidLime.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MerakiAcidLime
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Backup Criptografado com Senha",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MerakiAcidLime
                            )
                        }
                        Text(
                            text = "Recomendado para guardar na nuvem (AES-256-GCM 100% offline).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextPrimary
                        )
                    }
                }

                Surface(
                    onClick = onChoosePlainJson,
                    shape = RoundedCornerShape(16.dp),
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Backup JSON Padrão (Sem senha)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiTextPrimary
                        )
                        Text(
                            text = "Arquivo legível em texto puro para transferência local rápida.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = MerakiTextSecondary)
            }
        }
    )
}

@Composable
fun ExportEncryptedPasswordDialog(
    onConfirmPassword: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val tooShort = password.isNotEmpty() && password.length < BackupCrypto.MIN_PASSWORD_LENGTH
    val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val canConfirm = password.length >= BackupCrypto.MIN_PASSWORD_LENGTH && password == confirmPassword

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = "Proteger backup com senha",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "A senha não pode ser recuperada depois. Guarde-a em local seguro para restaurar este backup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
                PasswordOutlinedField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Senha (mín. ${BackupCrypto.MIN_PASSWORD_LENGTH} caracteres)",
                    showPassword = showPassword,
                    onToggleVisibility = { showPassword = !showPassword }
                )
                PasswordOutlinedField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Confirmar senha",
                    showPassword = showPassword,
                    onToggleVisibility = { showPassword = !showPassword }
                )
                if (tooShort) {
                    Text(
                        text = "Use pelo menos ${BackupCrypto.MIN_PASSWORD_LENGTH} caracteres.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiAlertCritical
                    )
                } else if (mismatch) {
                    Text(
                        text = "As senhas não conferem.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiAlertCritical
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = { onConfirmPassword(password.toCharArray()) }
            ) {
                Text(
                    text = "Continuar",
                    color = if (canConfirm) MerakiAcidLime else MerakiTextSecondary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = MerakiTextSecondary)
            }
        }
    )
}

@Composable
fun RestoreEncryptedPasswordDialog(
    isBusy: Boolean,
    errorMessage: String?,
    onConfirmPassword: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = "Desbloquear backup",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Este backup está criptografado com AES-256-GCM. Informe a senha usada na exportação para restaurar seus dados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
                PasswordOutlinedField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Senha do backup",
                    showPassword = showPassword,
                    onToggleVisibility = { showPassword = !showPassword }
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiAlertCritical
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy && password.isNotEmpty(),
                onClick = { onConfirmPassword(password.toCharArray()) }
            ) {
                Text(
                    text = if (isBusy) "Descriptografando..." else "Restaurar",
                    color = if (!isBusy && password.isNotEmpty()) MerakiAcidLime else MerakiTextSecondary
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isBusy,
                onClick = onDismiss
            ) {
                Text("Cancelar", color = MerakiTextSecondary)
            }
        }
    )
}

@Composable
private fun PasswordOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    showPassword: Boolean,
    onToggleVisibility: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (showPassword) "Ocultar senha" else "Mostrar senha",
                    tint = MerakiTextSecondary
                )
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MerakiSurfaceElevated,
            unfocusedContainerColor = MerakiSurfaceElevated,
            focusedBorderColor = MerakiAcidLime,
            unfocusedBorderColor = MerakiBorder,
            focusedTextColor = MerakiTextPrimary,
            unfocusedTextColor = MerakiTextPrimary,
            focusedLabelColor = MerakiAcidLime,
            unfocusedLabelColor = MerakiTextSecondary,
            cursorColor = MerakiAcidLime
        )
    )
}
