package isimm.ing1x.projetsem

import android.app.Application
import isimm.ing1x.projetsem.core.di.AppContainer

/**
 * Point d'entrée de l'application : crée le conteneur de dépendances unique,
 * accessible partout via (application as OptiTryApp).container.
 */
class OptiTryApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
