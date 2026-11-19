package isimm.ing1x.projetsem.feature.account.ui

import isimm.ing1x.projetsem.core.ui.components.UserAvatar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import isimm.ing1x.projetsem.core.ui.components.FieldShape
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Compte de l'utilisateur connecté (commun aux deux rôles) + déconnexion. */
@Composable
fun AccountScreen(
    profile: Profile,
    onSignOut: () -> Unit,
    onOpenOrders: (() -> Unit)? = null,
    /** Non nul quand le profil est ouvert depuis l'accueil (client) plutôt que comme onglet. */
    onBack: (() -> Unit)? = null,
    /** Profil modifié (téléphone) : recharge la session. */
    onProfileChanged: () -> Unit = {},
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val phoneEdit by viewModel.phoneEdit.collectAsStateWithLifecycle()
    val isClient = profile.role == UserRole.CLIENT
    val missingPhone = profile.phone.isNullOrBlank()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        if (onBack != null) {
            FilledIconButton(
                onClick = onBack,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.align(Alignment.Start).size(44.dp),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
        }
        Spacer(Modifier.height(16.dp))
        UserAvatar(profile.fullName, profile.avatarUrl, size = 88.dp)
        Spacer(Modifier.height(12.dp))
        Text(profile.fullName.ifBlank { "Utilisateur" }, style = MaterialTheme.typography.titleLarge)
        profile.role?.let {
            Spacer(Modifier.height(8.dp))
            AssistChip(onClick = {}, label = { Text(it.label) }, enabled = false)
        }

        // Compte Google sans numéro : sans lui, l'opticien ne peut pas joindre le client.
        if (isClient && missingPhone) {
            Spacer(Modifier.height(24.dp))
            Surface(
                color = MaterialTheme.extraColors.warningContainer,
                contentColor = MaterialTheme.extraColors.onWarningContainer,
                shape = MaterialTheme.shapes.medium,
                onClick = { viewModel.startPhoneEdit(profile.phone) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Phone, contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Ajoutez votre numéro : l'opticien en a besoin pour le retrait ou la livraison de vos commandes.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            InfoRow(Icons.Outlined.Email, "Email", profile.email ?: "—")
            HorizontalDivider()
            ListItem(
                leadingContent = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                overlineContent = { Text("Téléphone") },
                headlineContent = { Text(profile.phone?.takeIf { it.isNotBlank() } ?: "Non renseigné") },
                trailingContent = {
                    TextButton(onClick = { viewModel.startPhoneEdit(profile.phone) }) {
                        Text(if (missingPhone) "Ajouter" else "Modifier")
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            HorizontalDivider()
            InfoRow(Icons.Outlined.Badge, "Type de compte", profile.role?.label ?: "—")
        }

        if (onOpenOrders != null) {
            Spacer(Modifier.height(16.dp))
            Card(
                onClick = onOpenOrders,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ListItem(
                    leadingContent = { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null) },
                    headlineContent = { Text("Mes commandes") },
                    supportingContent = { Text("Suivi, paiement, annulation") },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        Spacer(Modifier.height(32.dp))
        OutlinedButton(onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Se déconnecter")
        }
    }

    phoneEdit?.let { edit ->
        AlertDialog(
            onDismissRequest = { if (!edit.isSaving) viewModel.cancelPhoneEdit() },
            title = { Text("Numéro de téléphone") },
            text = {
                OutlinedTextField(
                    value = edit.value,
                    onValueChange = viewModel::onPhoneChange,
                    label = { Text("Téléphone") },
                    placeholder = { Text("20 123 456") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                    isError = edit.error != null,
                    supportingText = { Text(edit.error ?: "8 chiffres, ou +indicatif pour un numéro étranger.") },
                    singleLine = true,
                    enabled = !edit.isSaving,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = FieldShape,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.savePhone(onProfileChanged) }, enabled = !edit.isSaving) {
                    Text(if (edit.isSaving) "Enregistrement…" else "Enregistrer")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelPhoneEdit, enabled = !edit.isSaving) { Text("Annuler") }
            },
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Se déconnecter ?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text("Se déconnecter") }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        overlineContent = { Text(label) },
        headlineContent = { Text(value) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

