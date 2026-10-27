package isimm.ing1x.projetsem.feature.auth.ui.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.FormTextField
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.PasswordTextField
import isimm.ing1x.projetsem.feature.auth.domain.CredentialsValidator
import isimm.ing1x.projetsem.feature.auth.ui.components.AuthHeader
import isimm.ing1x.projetsem.feature.auth.ui.components.ErrorBanner
import isimm.ing1x.projetsem.feature.auth.ui.components.GoogleButton
import isimm.ing1x.projetsem.feature.auth.ui.components.OrDivider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
            )
        },
    ) { padding ->
        val sentTo = state.confirmationSentTo
        if (sentTo != null) {
            EmptyView(
                title = "Vérifiez votre boîte mail",
                message = "Un lien de confirmation a été envoyé à $sentTo. " +
                    "Cliquez dessus, puis connectez-vous.",
                icon = Icons.Outlined.MarkEmailRead,
                actionLabel = "Retour à la connexion",
                onAction = onBack,
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Column(Modifier.widthIn(max = 480.dp)) {
                AuthHeader(
                    title = "Créer un compte",
                    subtitle = "Vous choisirez ensuite si vous êtes client ou opticien.",
                )
                Spacer(Modifier.height(24.dp))

                FormTextField(
                    value = state.fullName,
                    onValueChange = viewModel::onFullNameChange,
                    label = "Nom complet",
                    leadingIcon = Icons.Outlined.Person,
                    error = state.fullNameError,
                    enabled = !state.isBusy,
                )
                Spacer(Modifier.height(4.dp))
                FormTextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "Email",
                    leadingIcon = Icons.Outlined.Email,
                    error = state.emailError,
                    enabled = !state.isBusy,
                    keyboardType = KeyboardType.Email,
                )
                Spacer(Modifier.height(4.dp))
                PasswordTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "Mot de passe",
                    error = state.passwordError,
                    enabled = !state.isBusy,
                    imeAction = ImeAction.Next,
                )
                Spacer(Modifier.height(4.dp))
                PasswordTextField(
                    value = state.confirmation,
                    onValueChange = viewModel::onConfirmationChange,
                    label = "Confirmer le mot de passe",
                    error = state.confirmationError,
                    enabled = !state.isBusy,
                    onImeAction = {
                        focusManager.clearFocus()
                        viewModel.signUp()
                    },
                )
                Text(
                    "Au moins ${CredentialsValidator.MIN_PASSWORD_LENGTH} caractères, avec des lettres et des chiffres.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )

                state.errorMessage?.let {
                    Spacer(Modifier.height(12.dp))
                    ErrorBanner(it)
                }

                Spacer(Modifier.height(20.dp))
                LoadingButton(
                    text = "Créer mon compte",
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.signUp()
                    },
                    isLoading = state.isLoading,
                    enabled = !state.isBusy,
                )
                Spacer(Modifier.height(16.dp))
                OrDivider()
                Spacer(Modifier.height(16.dp))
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
                    Text("Déjà inscrit ?", style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onBack, enabled = !state.isBusy) { Text("Se connecter") }
                }
            }
        }
    }
}
