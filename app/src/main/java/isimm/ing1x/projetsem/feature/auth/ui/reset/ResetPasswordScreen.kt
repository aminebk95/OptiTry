package isimm.ing1x.projetsem.feature.auth.ui.reset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.FormTextField
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.PasswordTextField
import isimm.ing1x.projetsem.feature.auth.domain.CredentialsValidator
import isimm.ing1x.projetsem.feature.auth.ui.components.AuthLayout
import isimm.ing1x.projetsem.feature.auth.ui.components.ErrorBanner

/**
 * Mot de passe oublié, en deux temps sur le même écran :
 * 1. l'email -> Supabase y envoie un code ;
 * 2. le code + le nouveau mot de passe -> l'utilisateur est connecté.
 */
@Composable
fun ResetPasswordScreen(
    initialEmail: String,
    onBack: () -> Unit,
    viewModel: ResetPasswordViewModel = viewModel(factory = ResetPasswordViewModel.factory(initialEmail)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    AuthLayout(
        title = if (state.codeSent) "Vérifiez vos emails" else "Mot de passe oublié",
        subtitle = if (state.codeSent) {
            "Saisissez le code envoyé à ${state.email.trim()}, puis votre nouveau mot de passe."
        } else {
            "Indiquez l'email de votre compte : nous vous enverrons un code pour choisir un nouveau mot de passe."
        },
        onBack = onBack,
        showBrand = false,
    ) {
        if (!state.codeSent) {
            FormTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "Email",
                leadingIcon = Icons.Outlined.Email,
                error = state.emailError,
                enabled = !state.isLoading,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
                onImeAction = {
                    focusManager.clearFocus()
                    viewModel.sendCode()
                },
            )
            state.errorMessage?.let {
                Spacer(Modifier.height(12.dp))
                ErrorBanner(it)
            }
            Spacer(Modifier.height(24.dp))
            LoadingButton(
                text = "Recevoir le code",
                onClick = {
                    focusManager.clearFocus()
                    viewModel.sendCode()
                },
                isLoading = state.isLoading,
            )
        } else {
            FormTextField(
                value = state.code,
                onValueChange = viewModel::onCodeChange,
                label = "Code reçu par email",
                leadingIcon = Icons.Outlined.Pin,
                error = state.codeError,
                enabled = !state.isLoading,
                keyboardType = KeyboardType.NumberPassword,
            )
            Spacer(Modifier.height(12.dp))
            PasswordTextField(
                value = state.password,
                onValueChange = viewModel::onPasswordChange,
                label = "Nouveau mot de passe",
                error = state.passwordError,
                enabled = !state.isLoading,
                imeAction = ImeAction.Next,
                hint = "Au moins ${CredentialsValidator.MIN_PASSWORD_LENGTH} caractères, lettres et chiffres",
            )
            Spacer(Modifier.height(12.dp))
            PasswordTextField(
                value = state.confirmation,
                onValueChange = viewModel::onConfirmationChange,
                label = "Confirmer le mot de passe",
                error = state.confirmationError,
                enabled = !state.isLoading,
                onImeAction = {
                    focusManager.clearFocus()
                    viewModel.resetPassword()
                },
            )
            state.errorMessage?.let {
                Spacer(Modifier.height(12.dp))
                ErrorBanner(it)
            }
            Spacer(Modifier.height(24.dp))
            LoadingButton(
                text = "Changer le mot de passe",
                onClick = {
                    focusManager.clearFocus()
                    viewModel.resetPassword()
                },
                isLoading = state.isLoading,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Pas reçu ? Regardez dans les spams.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                TextButton(onClick = viewModel::editEmail, enabled = !state.isLoading) { Text("Changer d'email") }
                TextButton(onClick = viewModel::sendCode, enabled = !state.isLoading && state.resendIn == 0) {
                    Text(if (state.resendIn > 0) "Renvoyer (${state.resendIn} s)" else "Renvoyer le code")
                }
            }
        }
    }
}
