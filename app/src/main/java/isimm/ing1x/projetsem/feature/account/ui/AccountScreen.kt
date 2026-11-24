package isimm.ing1x.projetsem.feature.account.ui

import isimm.ing1x.projetsem.core.ui.theme.spacing
import isimm.ing1x.projetsem.core.ui.components.brandGradient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import isimm.ing1x.projetsem.core.ui.components.CardShape
import isimm.ing1x.projetsem.core.ui.components.FieldShape
import isimm.ing1x.projetsem.core.ui.components.IconCircle
import isimm.ing1x.projetsem.core.ui.components.UserAvatar
import isimm.ing1x.projetsem.core.ui.theme.extraColors
import isimm.ing1x.projetsem.feature.auth.domain.model.Profile
import isimm.ing1x.projetsem.feature.auth.domain.model.UserRole
import isimm.ing1x.projetsem.feature.auth.ui.components.ScreenStatusBarIcons

/** Hauteur du bandeau marine sous la barre d'état ; la feuille blanche le chevauche. */
private val BandHeight = 112.dp
private val AvatarSize = 104.dp

/**
 * Profil (commun aux deux rôles) : bandeau marine, avatar à cheval sur la
 * feuille, salutation, coordonnées, chiffres clés, raccourcis et déconnexion.
 * Les raccourcis s'affichent seulement si leur action est fournie.
 */
@Composable
fun AccountScreen(
    profile: Profile,
    onSignOut: () -> Unit,
    onOpenOrders: (() -> Unit)? = null,
    /** Non nul quand le profil est ouvert depuis l'accueil plutôt que comme onglet. */
    onBack: (() -> Unit)? = null,
    /** Profil modifié (téléphone) : recharge la session. */
    onProfileChanged: () -> Unit = {},
    onOpenFavorites: (() -> Unit)? = null,
    onOpenCart: (() -> Unit)? = null,
    onAnalyzeFace: (() -> Unit)? = null,
    onOpenShop: (() -> Unit)? = null,
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val phoneEdit by viewModel.phoneEdit.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val isClient = profile.role == UserRole.CLIENT
    val missingPhone = profile.phone.isNullOrBlank()
    LaunchedEffect(profile.role) { viewModel.loadStats(profile.role) }

    // Bandeau marine sous la barre d'état : icônes blanches.
    ScreenStatusBarIcons(darkIcons = false)
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val sheetTop = statusBar + BandHeight

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Header(onBack = onBack, onSignOut = { confirmSignOut = true }, height = sheetTop + 40.dp)

        // Feuille claire aux coins arrondis, qui remonte sur le bandeau.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(top = sheetTop)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(AvatarSize / 2 + 12.dp))
            Text(
                "Bonjour, ${profile.fullName.substringBefore(' ').ifBlank { "à vous" }} !",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                when (profile.role) {
                    UserRole.CLIENT -> "Client OptiTry"
                    UserRole.OPTICIEN -> "Opticien partenaire"
                    else -> profile.role?.label ?: "Compte OptiTry"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
            ContactCard(profile, missingPhone, onEditPhone = { viewModel.startPhoneEdit(profile.phone) })

            if (stats.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                StatsCard(stats)
            }

            // Numéro absent : la ligne de contact et l'encadré ci-dessous suffisent.
            if (!missingPhone) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { viewModel.startPhoneEdit(profile.phone) },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Modifier mon numéro")
                }
            }

            // Compte Google sans numéro : sans lui, l'opticien ne peut pas joindre le client.
            if (isClient && missingPhone) {
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardShape)
                        .background(MaterialTheme.extraColors.warningContainer)
                        .clickable { viewModel.startPhoneEdit(profile.phone) }
                        .padding(16.dp),
                ) {
                    Icon(Icons.Outlined.Phone, contentDescription = null, tint = MaterialTheme.extraColors.onWarningContainer)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Ajoutez votre numéro : l'opticien en a besoin pour le retrait ou la livraison de vos commandes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.extraColors.onWarningContainer,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            onOpenOrders?.let {
                MenuRow(Icons.AutoMirrored.Outlined.ReceiptLong, "Mes commandes",
                    if (isClient) "Suivi, paiement, annulation" else "Confirmer, préparer, expédier", it)
            }
            onAnalyzeFace?.let { MenuRow(Icons.Outlined.Face, "Mes lunettes idéales", "Forme du visage et montures conseillées", it) }
            onOpenFavorites?.let { MenuRow(Icons.Outlined.FavoriteBorder, "Mes favoris", "Les montures que vous aimez", it) }
            onOpenCart?.let { MenuRow(Icons.Outlined.ShoppingCart, "Mon panier", "Articles en attente de commande", it) }
            onOpenShop?.let { MenuRow(Icons.Outlined.Storefront, "Ma boutique", "Nom, adresse, horaires, logo", it) }
            MenuRow(
                Icons.AutoMirrored.Outlined.Logout, "Se déconnecter", null,
                onClick = { confirmSignOut = true },
                destructive = true,
            )

            Spacer(Modifier.height(8.dp))
            Text(
                "OptiTry · version 1.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }

        // Avatar à cheval sur le bandeau et la feuille, cerclé de blanc.
        UserAvatar(
            profile.fullName,
            profile.avatarUrl,
            size = AvatarSize,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = sheetTop - AvatarSize / 2)
                .border(4.dp, MaterialTheme.colorScheme.background, CircleShape),
        )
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

/** Bandeau marine (dégradé + quadrillage discret) : retour, titre, déconnexion. */
@Composable
private fun Header(onBack: (() -> Unit)?, onSignOut: () -> Unit, height: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(brandGradient()),
    ) {
        // Quadrillage léger, teinté champagne.
        val line = MaterialTheme.extraColors.brandGold.copy(alpha = 0.08f)
        Canvas(Modifier.matchParentSize()) {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = 0f
            while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += step }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (onBack != null) {
                HeaderButton(Icons.AutoMirrored.Filled.ArrowBack, "Retour", onBack)
                Spacer(Modifier.width(12.dp))
            }
            Text("Mon profil", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.extraColors.onBrand, modifier = Modifier.weight(1f))
            HeaderButton(Icons.AutoMirrored.Outlined.Logout, "Se déconnecter", onSignOut)
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.extraColors.brandGlass,
            contentColor = MaterialTheme.extraColors.onBrand,
        ),
        modifier = Modifier.size(MaterialTheme.spacing.touch),
    ) { Icon(icon, contentDescription = label) }
}

/** Coordonnées en deux pastilles : e-mail et téléphone (ou « Ajouter » si absent). */
@Composable
private fun ContactCard(profile: Profile, missingPhone: Boolean, onEditPhone: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = CardShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(8.dp)) {
            ContactLine(Icons.Outlined.Email, profile.email ?: "—")
            ContactLine(
                Icons.Outlined.Phone,
                if (missingPhone) "Ajouter un numéro de téléphone" else profile.phone.orEmpty(),
                highlighted = missingPhone,
                onClick = onEditPhone,
            )
        }
    }
}

@Composable
private fun ContactLine(icon: ImageVector, text: String, highlighted: Boolean = false, onClick: (() -> Unit)? = null) {
    val color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        IconCircle(icon, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Trois chiffres clés séparés par des traits verticaux. */
@Composable
private fun StatsCard(stats: List<ProfileStat>) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        shape = CardShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(80.dp).padding(vertical = 12.dp),
        ) {
            stats.forEachIndexed { index, stat ->
                if (index > 0) VerticalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(stat.value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stat.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Ligne de menu en carte blanche : icône ronde, titre, sous-titre, chevron. */
@Composable
private fun MenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = c.surfaceContainerLowest),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            IconCircle(
                icon,
                size = 40.dp,
                container = if (destructive) c.errorContainer else c.primaryContainer,
                content = if (destructive) c.onErrorContainer else c.onPrimaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = if (destructive) c.error else c.onSurface)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            if (!destructive) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = c.onSurfaceVariant)
            }
        }
    }
}
