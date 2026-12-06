package com.signa.app.ui.account

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signa.app.R
import com.signa.app.domain.model.auth.User
import com.signa.app.domain.model.settings.VehicleType
import com.signa.app.ui.account.components.AccountHeader
import com.signa.app.ui.account.components.vehicleLabel
import com.signa.app.ui.components.authErrorText
import com.signa.app.ui.components.SignaPage

@Composable
fun AccountScreen(
    state: AccountUiState,
    onLogout: () -> Unit,
    onContributions: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenProfile: () -> Unit,
    onUpdateProfile: (String) -> Unit,
    onSignIn: () -> Unit
) {
    val user = state.user
    if (!state.isLoading && user != null) {
        AccountContent(
            user, onLogout, onContributions, onChangePassword,
            errorMessage = state.operationError?.let { authErrorText(it, state.retryAfterSeconds) },
            isSigningOut = state.isSigningOut,
            vehicleType = state.vehicleType,
            onOpenProfile = onOpenProfile,
            onUpdateProfile = onUpdateProfile,
            isUpdatingProfile = state.isUpdatingProfile
        )
        return
    }
    SignaPage(stringResource(R.string.nav_account)) {
        when {
            state.isLoading -> CircularProgressIndicator()
            state.hasError -> Text(stringResource(R.string.data_load_error))
            else -> TextButton(onClick = onSignIn) { Text(stringResource(R.string.login)) }
        }
    }
}

@Composable
fun AccountContent(
    user: User, onClose: () -> Unit, onContributions: () -> Unit, onChangePassword: () -> Unit,
    errorMessage: String? = null, isSigningOut: Boolean = false,
    vehicleType: VehicleType = user.vehicleType,
    onOpenProfile: () -> Unit = {},
    onUpdateProfile: ((String) -> Unit)? = null,
    isUpdatingProfile: Boolean = false
) {
    var showInformation by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val initials = user.displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase()
    SignaPage(stringResource(R.string.nav_account)) {
        AccountHeader(initials, user.displayName, user.email, vehicleType)
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AccountRow(stringResource(R.string.personal_information), R.drawable.ic_account) {
                showInformation = true
                onOpenProfile()
            }
            AccountRow(stringResource(R.string.my_contributions), R.drawable.ic_location, onContributions)
            AccountRow(stringResource(R.string.change_password), R.drawable.ic_lock, onChangePassword)
            AccountRow(stringResource(R.string.help), R.drawable.ic_help) { showHelp = true }
        }
        if (!showInformation) errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = onClose, enabled = !isSigningOut && !isUpdatingProfile, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
            Icon(painterResource(R.drawable.ic_logout), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(16.dp))
            Text(stringResource(R.string.logout), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
    }
    if (showInformation) {
        var displayName by rememberSaveable(user.id, user.displayName) { mutableStateOf(user.displayName) }
        AlertDialog(
            onDismissRequest = { showInformation = false },
            title = { Text(stringResource(R.string.personal_information)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (onUpdateProfile == null) {
                        InformationValue(stringResource(R.string.display_name), user.displayName)
                    } else {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(100) },
                            label = { Text(stringResource(R.string.display_name)) },
                            enabled = !isUpdatingProfile && !isSigningOut,
                            singleLine = true
                        )
                    }
                    InformationValue(stringResource(R.string.email), user.email)
                    InformationValue(stringResource(R.string.vehicle_type), stringResource(vehicleLabel(vehicleType)))
                    if (isUpdatingProfile) LinearProgressIndicator(Modifier.fillMaxWidth())
                    errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                if (onUpdateProfile != null) {
                    val name = displayName.trim()
                    TextButton(
                        onClick = { onUpdateProfile(name) },
                        enabled = !isUpdatingProfile && !isSigningOut && name.isNotEmpty() && name != user.displayName
                    ) { Text(stringResource(R.string.save_profile)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showInformation = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }
    if (showHelp) AlertDialog(
        onDismissRequest = { showHelp = false }, title = { Text(stringResource(R.string.help)) },
        text = { Text(stringResource(R.string.help_account_message)) },
        confirmButton = { TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.close)) } }
    )
}

@Composable
private fun InformationValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AccountRow(label: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
