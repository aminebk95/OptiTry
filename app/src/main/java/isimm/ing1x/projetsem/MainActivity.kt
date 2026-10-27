package isimm.ing1x.projetsem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import isimm.ing1x.projetsem.core.navigation.RootScreen
import isimm.ing1x.projetsem.core.ui.theme.OptiTryTheme

/** Activité unique : toute l'interface est en Compose (cf. RootScreen). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OptiTryTheme {
                RootScreen()
            }
        }
    }
}
