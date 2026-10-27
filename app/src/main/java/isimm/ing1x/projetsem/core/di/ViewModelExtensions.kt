package isimm.ing1x.projetsem.core.di

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import isimm.ing1x.projetsem.OptiTryApp

/** Accès au conteneur depuis un `initializer { }` de viewModelFactory. */
fun CreationExtras.appContainer(): AppContainer =
    (this[APPLICATION_KEY] as OptiTryApp).container
