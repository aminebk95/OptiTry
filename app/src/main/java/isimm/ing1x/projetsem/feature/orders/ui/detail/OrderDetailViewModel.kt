package isimm.ing1x.projetsem.feature.orders.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.navigation.OrderDetailRoute
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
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

data class OrderDetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val order: Order? = null,
    val isUpdating: Boolean = false,
    /** Statut en attente de confirmation (dialogue), ex. ANNULEE. */
    val pendingStatus: OrderStatus? = null,
    val showCancelDialog: Boolean = false,
    val showPaySheet: Boolean = false,
    val card: CardDetails = CardDetails("", "", "", ""),
    val cardErrors: CardErrors = CardErrors(),
    val message: String? = null,
)

/** Détail d'une commande : vue client ([asShop] = false) ou vue opticien. */
class OrderDetailViewModel(
    private val orderId: String,
    val asShop: Boolean,
    private val orderRepository: OrderRepository,
    private val paymentProviders: Map<PaymentMethod, PaymentProvider>,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderDetailUiState())
    val uiState: StateFlow<OrderDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.order == null, error = null) }
            runCatchingCancellable { orderRepository.order(orderId) }
                .onSuccess { o -> _uiState.update { it.copy(isLoading = false, order = o) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, error = AppError.message(e)) } }
        }
    }

    // --- Opticien -----------------------------------------------------------

    /** Avancer le statut ; l'annulation passe par une confirmation. */
    fun requestStatus(status: OrderStatus) {
        if (status == OrderStatus.ANNULEE) _uiState.update { it.copy(pendingStatus = status) } else applyStatus(status)
    }

    fun dismissPendingStatus() = _uiState.update { it.copy(pendingStatus = null) }

    fun applyStatus(status: OrderStatus) = runAction("Statut mis à jour : ${status.label}") {
        orderRepository.updateStatus(orderId, status)
    }

    // --- Client --------------------------------------------------------------

    fun showCancelDialog(visible: Boolean) = _uiState.update { it.copy(showCancelDialog = visible) }

    fun cancel() = runAction("Commande annulée") { orderRepository.cancelMyOrder(orderId) }

    fun showPaySheet(visible: Boolean) = _uiState.update { it.copy(showPaySheet = visible, cardErrors = CardErrors()) }

    fun setCard(card: CardDetails) = _uiState.update { it.copy(card = card, cardErrors = CardErrors()) }

    /** Nouveau paiement par carte (simulation), après un refus par exemple. */
    fun payByCard() {
        val s = _uiState.value
        val order = s.order ?: return
        val errors = CardValidator.validate(s.card)
        if (errors.hasErrors) {
            _uiState.update { it.copy(cardErrors = errors) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true) }
            runCatchingCancellable { paymentProviders.getValue(PaymentMethod.CARTE_SIMULEE).pay(listOf(order), s.card) }
                .onSuccess { result ->
                    val message = when (result) {
                        is PaymentResult.Declined -> result.reason
                        else -> "Paiement accepté (simulation)"
                    }
                    _uiState.update { it.copy(showPaySheet = result is PaymentResult.Declined, message = message) }
                }
                .onFailure { e -> _uiState.update { it.copy(message = AppError.message(e)) } }
            runCatchingCancellable { orderRepository.order(orderId) }
                .onSuccess { o -> _uiState.update { it.copy(order = o) } }
            _uiState.update { it.copy(isUpdating = false) }
        }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun runAction(successMessage: String, action: suspend () -> Order) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, pendingStatus = null, showCancelDialog = false) }
            runCatchingCancellable { action() }
                .onSuccess { o -> _uiState.update { it.copy(isUpdating = false, order = o, message = successMessage) } }
                .onFailure { e ->
                    _uiState.update { it.copy(isUpdating = false, message = AppError.message(e)) }
                    load() // le statut a peut-être changé entre-temps
                }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val route = createSavedStateHandle().toRoute<OrderDetailRoute>()
                val c = appContainer()
                OrderDetailViewModel(route.orderId, route.asShop, c.orderRepository, c.paymentProviders)
            }
        }
    }
}
