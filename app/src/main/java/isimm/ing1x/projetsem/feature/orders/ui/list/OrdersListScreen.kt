package isimm.ing1x.projetsem.feature.orders.ui.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import isimm.ing1x.projetsem.core.di.appContainer
import isimm.ing1x.projetsem.core.ui.components.EmptyView
import isimm.ing1x.projetsem.core.ui.components.ErrorView
import isimm.ing1x.projetsem.core.ui.components.LoadingView
import isimm.ing1x.projetsem.core.util.AppError
import isimm.ing1x.projetsem.core.util.runCatchingCancellable
import isimm.ing1x.projetsem.feature.auth.domain.AuthRepository
import isimm.ing1x.projetsem.feature.orders.domain.OrderRepository
import isimm.ing1x.projetsem.feature.orders.domain.model.Order
import isimm.ing1x.projetsem.feature.orders.domain.model.OrderStatus
import isimm.ing1x.projetsem.feature.orders.ui.components.OrderSummaryContent
import isimm.ing1x.projetsem.feature.shop.domain.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Filtres de la liste opticien. */
enum class OrderFilter(val label: String, val statuses: Set<OrderStatus>?) {
    TO_PROCESS("À traiter", setOf(OrderStatus.EN_ATTENTE)),
    IN_PROGRESS("En cours", setOf(OrderStatus.CONFIRMEE, OrderStatus.PRETE, OrderStatus.EXPEDIEE)),
    DONE("Livrées", setOf(OrderStatus.LIVREE)),
    CANCELLED("Annulées", setOf(OrderStatus.ANNULEE)),
    ALL("Toutes", null),
}

data class OrdersListUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val orders: List<Order> = emptyList(),
    val filter: OrderFilter = OrderFilter.ALL,
) {
    val visibleOrders: List<Order>
        get() = filter.statuses?.let { s -> orders.filter { it.status in s } } ?: orders

    fun count(filter: OrderFilter) = filter.statuses?.let { s -> orders.count { it.status in s } } ?: orders.size
}

/** Commandes du client ([asShop] = false) ou reçues par la boutique de l'opticien. */
class OrdersListViewModel(
    private val asShop: Boolean,
    private val authRepository: AuthRepository,
    private val shopRepository: ShopRepository,
    private val orderRepository: OrderRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OrdersListUiState(filter = if (asShop) OrderFilter.TO_PROCESS else OrderFilter.ALL)
    )
    val uiState: StateFlow<OrdersListUiState> = _uiState.asStateFlow()

    fun load(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.orders.isEmpty() && !isRefresh, isRefreshing = isRefresh, error = null) }
            runCatchingCancellable {
                if (asShop) {
                    val userId = authRepository.currentUserId() ?: error("Session expirée")
                    val shop = shopRepository.getShopByOwner(userId) ?: return@runCatchingCancellable emptyList()
                    orderRepository.shopOrders(shop.id)
                } else {
                    orderRepository.myOrders()
                }
            }
                .onSuccess { list -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, orders = list) } }
                .onFailure { e -> _uiState.update { it.copy(isLoading = false, isRefreshing = false, error = AppError.message(e)) } }
        }
    }

    fun setFilter(filter: OrderFilter) = _uiState.update { it.copy(filter = filter) }

    companion object {
        fun factory(asShop: Boolean): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                OrdersListViewModel(asShop, c.authRepository, c.shopRepository, c.orderRepository)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersListScreen(
    asShop: Boolean,
    onOpenOrder: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: OrdersListViewModel = viewModel(key = "orders-$asShop", factory = OrdersListViewModel.factory(asShop)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Rechargé à chaque affichage (retour du détail après un changement de statut).
    LaunchedEffect(Unit) { viewModel.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (asShop) "Commandes reçues" else "Mes commandes") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> LoadingView(modifier)
            state.error != null -> ErrorView(state.error!!, modifier, onRetry = { viewModel.load() })
            else -> Column(modifier) {
                if (asShop) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    ) {
                        OrderFilter.entries.forEach { f ->
                            FilterChip(
                                selected = state.filter == f,
                                onClick = { viewModel.setFilter(f) },
                                label = { Text("${f.label} (${state.count(f)})") },
                            )
                        }
                    }
                }
                PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = { viewModel.load(isRefresh = true) }) {
                    if (state.visibleOrders.isEmpty()) {
                        EmptyView(
                            title = if (asShop) "Aucune commande ici" else "Aucune commande",
                            message = if (asShop) "Les nouvelles commandes de vos clients apparaîtront dans « À traiter »."
                            else "Vos commandes et leur suivi apparaîtront ici.",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.visibleOrders, key = { it.id }) { order ->
                                Card(
                                    onClick = { onOpenOrder(order.id) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                ) {
                                    Column(Modifier.padding(16.dp)) { OrderSummaryContent(order, showClient = asShop) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
