package isimm.ing1x.projetsem.feature.orders.ui.checkout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.auth.domain.PhoneValidator
import isimm.ing1x.projetsem.feature.auth.domain.ProfileRepository
import isimm.ing1x.projetsem.feature.cart.domain.CartCalculator
import isimm.ing1x.projetsem.feature.cart.domain.CartRepository
import isimm.ing1x.projetsem.feature.catalog.domain.CatalogRepository
import isimm.ing1x.projetsem.feature.catalog.domain.FavoritesRepository
import isimm.ing1x.projetsem.feature.catalog.domain.model.RecommendedFrame
import isimm.ing1x.projetsem.feature.cart.domain.model.CartSummary
import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.DeliveryMode
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.PaymentMethod
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardDetails
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardErrors
import isimm.ing1x.projetsem.feature.orders.domain.payment.CardValidator
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentProvider
import isimm.ing1x.projetsem.feature.orders.domain.payment.PaymentResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Résultat affiché après validation. */
data class CheckoutResult(val orders: List<Order>, val payment: PaymentResult)

data class CheckoutUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val summary: CartSummary = CartSummary.EMPTY,
    /** Téléphone de contact (prérempli depuis le profil, obligatoire). */
    val phone: String = "",
    val phoneError: String? = null,
    val deliveryMode: DeliveryMode = DeliveryMode.RETRAIT,
    val address: String = "",
    val addressError: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.A_LA_LIVRAISON,
    val card: CardDetails = CardDetails("", "", "", ""),
    val cardErrors: CardErrors = CardErrors(),
    val isSubmitting: Boolean = false,
    val message: String? = null,
    val result: CheckoutResult? = null,
    /** Après l'achat : articles similaires au premier article acheté. */
    val alsoLike: List<RecommendedFrame> = emptyList(),
)

/**
 * Validation du panier : place_order (atomique, côté serveur) PUIS paiement
 * via le PaymentProvider choisi. Si le paiement simulé est refusé, les
 * commandes existent quand même et pourront être payées depuis leur détail.
 */
class CheckoutViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val cartRepository: CartRepository,
    private val orderRepository: OrderRepository,
    private val paymentProviders: Map<PaymentMethod, PaymentProvider>,
    private val catalogRepository: CatalogRepository,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CheckoutUiState())
    val uiState: StateFlow<CheckoutUiState> = _uiState.asStateFlow()

    /** Numéro enregistré dans le profil (pour ne le réécrire que s'il change). */
    private var savedPhone: String? = null

    init {
        load()
        loadPhone()
    }

    /** Préremplit le téléphone depuis le profil (vide pour un compte Google). */
    private fun loadPhone() {
        viewModelScope.launch {
            runCatchingCancellable {
                val userId = authRepository.currentUserId() ?: return@runCatchingCancellable null
                profileRepository.getMyProfile(userId, null).phone
            }.onSuccess { phone ->
                savedPhone = phone
                if (!phone.isNullOrBlank()) _uiState.update { if (it.phone.isBlank()) it.copy(phone = phone) else it }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatchingCancellable { CartCalculator.summarize(cartRepository.lines()) }
                .onSuccess { s -> _uiState.update { it.copy(isLoading = false, summary = s) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
        }
    }

    fun setPhone(value: String) = _uiState.update { it.copy(phone = value, phoneError = null) }
    fun setDeliveryMode(mode: DeliveryMode) = _uiState.update { it.copy(deliveryMode = mode, addressError = null) }
    fun setAddress(value: String) = _uiState.update { it.copy(address = value, addressError = null) }
    fun setPaymentMethod(method: PaymentMethod) = _uiState.update { it.copy(paymentMethod = method, cardErrors = CardErrors()) }
    fun setCard(card: CardDetails) = _uiState.update { it.copy(card = card, cardErrors = CardErrors()) }
    val favoriteIds: StateFlow<Set<String>> = favoritesRepository.favoriteIds

    fun toggleFavorite(frameId: String) {
        viewModelScope.launch { runCatchingCancellable { favoritesRepository.toggle(frameId) } }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    fun submit() {
        val s = _uiState.value
        if (s.isSubmitting || !s.summary.canCheckout) return

        // 1. Contrôles de saisie
        val addressError = if (s.deliveryMode == DeliveryMode.LIVRAISON && s.address.trim().length < 5) {
            "Indiquez une adresse de livraison complète."
        } else {
            null
        }
        val phoneError = PhoneValidator.error(s.phone)
        val cardErrors = if (s.paymentMethod == PaymentMethod.CARTE_SIMULEE) CardValidator.validate(s.card) else CardErrors()
        if (phoneError != null || addressError != null || cardErrors.hasErrors) {
            _uiState.update { it.copy(phoneError = phoneError, addressError = addressError, cardErrors = cardErrors) }
            return
        }
        val provider = paymentProviders.getValue(s.paymentMethod)

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            // 2. Téléphone enregistré dans le profil AVANT la commande : l'opticien
            //    le lit dans le profil du client (et place_order l'exige).
            val phone = s.phone.trim().replace(Regex("""\s+"""), " ")
            if (PhoneValidator.normalize(phone) != savedPhone?.let(PhoneValidator::normalize)) {
                val saved = runCatchingCancellable {
                    val userId = authRepository.currentUserId() ?: error("Session expirée")
                    profileRepository.updatePhone(userId, phone)
                }
                if (saved.isFailure) {
                    _uiState.update {
                        it.copy(isSubmitting = false, message = "Numéro non enregistré : ${AppError.message(saved.exceptionOrNull()!!)}")
                    }
                    return@launch
                }
                savedPhone = phone
            }
            // 3. Commande atomique (stock vérifié et décrémenté côté serveur)
            val orders = runCatchingCancellable {
                orderRepository.placeOrder(
                    mode = s.deliveryMode,
                    address = s.address.trim().takeIf { s.deliveryMode == DeliveryMode.LIVRAISON },
                    payment = s.paymentMethod,
                )
            }.getOrElse { e ->
                // Ex. stock épuisé entre-temps : on recharge le panier pour le montrer.
                _uiState.update { it.copy(isSubmitting = false, message = AppError.message(e)) }
                load()
                return@launch
            }
            runCatchingCancellable { cartRepository.refreshCount() }

            // 4. Paiement (les commandes existent déjà : un refus ne les annule pas)
            val payment = runCatchingCancellable {
                provider.pay(orders, s.card.takeIf { s.paymentMethod == PaymentMethod.CARTE_SIMULEE })
            }.getOrElse { e -> PaymentResult.Declined(AppError.message(e)) }

            _uiState.update { it.copy(isSubmitting = false, result = CheckoutResult(orders, payment)) }

            // 5. « Vous aimerez aussi » (secondaire : un échec n'affiche simplement rien)
            orders.firstOrNull()?.items?.firstOrNull()?.let { item ->
                runCatchingCancellable { catalogRepository.similar(item.frameId, 8) }
                    .onSuccess { list -> _uiState.update { it.copy(alsoLike = list) } }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                CheckoutViewModel(c.authRepository, c.profileRepository, c.cartRepository, c.orderRepository, c.paymentProviders, c.catalogRepository, c.favoritesRepository)
            }
        }
    }
}
