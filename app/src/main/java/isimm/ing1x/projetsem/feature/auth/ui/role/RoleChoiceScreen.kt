package isimm.ing1x.projetsem.feature.auth.ui.role

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import isimm.ing1x.projetsem.feature.auth.ui.components.ErrorBanner

/**
 * Première connexion (email ou Google) : choix définitif du rôle.
 * Le caractère définitif est imposé côté base (RPC choose_role + trigger).
 */
@Composable
fun RoleChoiceScreen(
    userName: String,
    onRoleChosen: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: RoleChoiceViewModel = viewModel(factory = RoleChoiceViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isDone) {
        if (state.isDone) onRoleChosen()
    }

    Scaffold { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Column(Modifier.widthIn(max = 480.dp)) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (userName.isBlank()) "Bienvenue !" else "Bienvenue, ${userName.substringBefore(' ')} !",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Comment allez-vous utiliser OptiTry ?",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                RoleCard(
                    title = "Je suis client",
                    description = "J'essaie des montures en réalité augmentée, je découvre celles qui " +
                        "vont à mon visage et je commande auprès des opticiens.",
                    icon = Icons.Outlined.Face,
                    selected = state.selected == UserRole.CLIENT,
                    onClick = { viewModel.select(UserRole.CLIENT) },
                )
                Spacer(Modifier.height(16.dp))
                RoleCard(
                    title = "Je suis opticien",
                    description = "Je présente ma boutique, je publie mes montures (avec leur modèle 3D) " +
                        "et je gère mes commandes.",
                    icon = Icons.Outlined.Storefront,
                    selected = state.selected == UserRole.OPTICIEN,
                    onClick = { viewModel.select(UserRole.OPTICIEN) },
                )

                state.errorMessage?.let {
                    Spacer(Modifier.height(16.dp))
                    ErrorBanner(it)
                }

                Spacer(Modifier.height(24.dp))
                LoadingButton(
                    text = "Continuer",
                    onClick = viewModel::askConfirmation,
                    isLoading = state.isSaving,
                    enabled = state.selected != null,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ce choix est définitif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = onSignOut,
                    enabled = !state.isSaving,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Se déconnecter") }
            }
        }
    }

    if (state.isConfirmDialogVisible) {
        val roleLabel = if (state.selected == UserRole.OPTICIEN) "opticien" else "client"
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirmation,
            title = { Text("Confirmer : $roleLabel ?") },
            text = { Text("Vous ne pourrez plus changer de rôle avec ce compte.") },
            confirmButton = { TextButton(onClick = viewModel::confirm) { Text("Confirmer") } },
            dismissButton = { TextButton(onClick = viewModel::dismissConfirmation) { Text("Annuler") } },
        )
    }
}

@Composable
private fun RoleCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        ),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .background(if (selected) colors.primary else colors.secondaryContainer, CircleShape),
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (selected) colors.onPrimary else colors.onSecondaryContainer,
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.CheckCircle, contentDescription = "Sélectionné", tint = colors.primary)
            }
        }
    }
}
