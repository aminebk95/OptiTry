package isimm.ing1x.projetsem.feature.shop.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.statusBarsPadding
import isimm.ing1x.projetsem.core.ui.components.PageHeader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.FormTextField
import isimm.ing1x.projetsem.core.ui.components.LoadingButton
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.MapsLauncher
import isimm.ing1x.projetsem.feature.shop.domain.model.Shop

/**
 * Profil de la boutique : création (obligatoire avant de publier) puis
 * modification, logo, coordonnées GPS et bouton « Itinéraire ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopEditScreen(
    onShopCreated: () -> Unit,
    viewModel: ShopEditViewModel = viewModel(factory = ShopEditViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onLogoPicked)
    }

    Scaffold(
        topBar = {
            PageHeader(
                title = if (state.isCreation) "Créer ma boutique" else "Ma boutique",
                subtitle = if (state.isCreation) "Vos clients la verront dans le catalogue" else "Informations visibles par vos clients",
                modifier = Modifier.statusBarsPadding(),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.isLoading -> LoadingView(Modifier.padding(padding))
            state.loadError != null -> ErrorView(state.loadError!!, Modifier.padding(padding), onRetry = viewModel::load)
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                val shop = state.shop
                if (shop == null) {
                    IntroCard()
                } else {
                    LogoHeader(
                        shop = shop,
                        isUploading = state.isUploadingLogo,
                        onPickLogo = {
                            pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
                ShopFormFields(state, viewModel)

                Spacer(Modifier.height(16.dp))
                LoadingButton(
                    text = if (state.isCreation) "Créer ma boutique" else "Enregistrer",
                    onClick = { viewModel.save(onShopCreated) },
                    isLoading = state.isSaving,
                )
                if (shop != null) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { MapsLauncher.openDirections(context, shop.lat, shop.lng, "${shop.address}, ${shop.city}") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Directions, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Itinéraire (aperçu client)")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ShopFormFields(state: ShopEditUiState, viewModel: ShopEditViewModel) {
    val form = state.form
    val errors = state.errors
    val enabled = !state.isSaving

    FormTextField(form.name, { viewModel.onFormChange(form.copy(name = it)) }, "Nom de la boutique *",
        Icons.Outlined.Storefront, error = errors.name, enabled = enabled)
    OutlinedTextField(
        value = form.description,
        onValueChange = { viewModel.onFormChange(form.copy(description = it)) },
        label = { Text("Description") },
        isError = errors.description != null,
        supportingText = errors.description?.let { { Text(it) } },
        minLines = 3,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(4.dp))
    FormTextField(form.address, { viewModel.onFormChange(form.copy(address = it)) }, "Adresse *",
        Icons.Outlined.Home, error = errors.address, enabled = enabled)
    FormTextField(form.city, { viewModel.onFormChange(form.copy(city = it)) }, "Ville *",
        Icons.Outlined.LocationCity, error = errors.city, enabled = enabled)
    FormTextField(form.phone, { viewModel.onFormChange(form.copy(phone = it)) }, "Téléphone *",
        Icons.Outlined.Phone, error = errors.phone, enabled = enabled, keyboardType = KeyboardType.Phone)
    FormTextField(form.openingHours, { viewModel.onFormChange(form.copy(openingHours = it)) },
        "Horaires (ex : Lun–Sam 9h–19h)", Icons.Outlined.Schedule, enabled = enabled)
    OutlinedTextField(
        value = form.coordinates,
        onValueChange = { viewModel.onFormChange(form.copy(coordinates = it)) },
        label = { Text("Coordonnées GPS") },
        placeholder = { Text("35.7770, 10.8262") },
        leadingIcon = { Icon(Icons.Outlined.Place, contentDescription = null) },
        isError = errors.coordinates != null,
        supportingText = {
            Text(
                errors.coordinates
                    ?: "Dans Google Maps, faites un appui long sur votre boutique, puis copiez les chiffres affichés."
            )
        },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun IntroCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Bienvenue sur OptiTry !", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Présentez votre boutique : c'est nécessaire avant de publier vos montures.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun LogoHeader(shop: Shop, isUploading: Boolean, onPickLogo: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(enabled = !isUploading, onClick = onPickLogo),
        ) {
            if (shop.logoUrl != null) {
                AsyncImage(
                    model = shop.logoUrl,
                    contentDescription = "Logo de ${shop.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(36.dp))
            }
            if (isUploading) CircularProgressIndicator()
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.Center) {
            Text(
                if (shop.logoUrl == null) "Ajouter un logo" else "Changer le logo",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(enabled = !isUploading, onClick = onPickLogo),
            )
        }
    }
}
