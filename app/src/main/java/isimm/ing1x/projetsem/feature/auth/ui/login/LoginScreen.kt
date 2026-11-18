package isimm.ing1x.projetsem.feature.auth.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.FormTextField
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.PasswordTextField
import isimm.ing1x.projetsem.feature.auth.ui.components.AuthHighlights
import isimm.ing1x.projetsem.feature.auth.ui.components.AuthLayout
import isimm.ing1x.projetsem.feature.auth.ui.components.ErrorBanner
import isimm.ing1x.projetsem.feature.auth.ui.components.GoogleButton
import isimm.ing1x.projetsem.feature.auth.ui.components.OrDivider

@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    onForgotPassword: (email: String) -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    AuthLayout(
        title = "Bon retour !",
        subtitle = "Connectez-vous pour essayer et commander vos lunettes.",
        bandExtra = {
            Spacer(Modifier.height(24.dp))
            AuthHighlights()
        },
    ) {
        FormTextField(
            value = state.email,
            onValueChange = viewModel::onEmailChange,
            label = "Email",
            leadingIcon = Icons.Outlined.Email,
            error = state.emailError,
            enabled = !state.isBusy,
            keyboardType = KeyboardType.Email,
        )
        Spacer(Modifier.height(12.dp))
        PasswordTextField(
            value = state.password,
            onValueChange = viewModel::onPasswordChange,
            label = "Mot de passe",
            error = state.passwordError,
            enabled = !state.isBusy,
            imeAction = ImeAction.Done,
            onImeAction = {
                focusManager.clearFocus()
                viewModel.signIn()
            },
        )

        TextButton(
            onClick = { onForgotPassword(state.email.trim()) },
            enabled = !state.isBusy,
            modifier = Modifier.align(Alignment.End),
        ) { Text("Mot de passe oublié ?") }

        state.errorMessage?.let {
            Spacer(Modifier.height(4.dp))
            ErrorBanner(it)
        }

        Spacer(Modifier.height(16.dp))
        LoadingButton(
            text = "Se connecter",
            onClick = {
                focusManager.clearFocus()
                viewModel.signIn()
            },
            isLoading = state.isLoading,
            enabled = !state.isBusy,
        )
        Spacer(Modifier.height(24.dp))
        OrDivider()
        Spacer(Modifier.height(24.dp))
        GoogleButton(
            onClick = { viewModel.signInWithGoogle(context) },
            isLoading = state.isGoogleLoading,
            enabled = !state.isBusy,
        )

        Spacer(Modifier.height(16.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                "Pas encore de compte ?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onNavigateToRegister, enabled = !state.isBusy) {
                Text("Créer un compte")
            }
        }
    }
}
