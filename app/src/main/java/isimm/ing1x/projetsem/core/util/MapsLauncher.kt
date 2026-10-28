package isimm.ing1x.projetsem.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Bouton « Itinéraire » : ouvre Google Maps (application ou site web) sur
 * l'itinéraire vers la boutique. URL universelle Google Maps : aucune clé
 * d'API nécessaire.
 */
object MapsLauncher {

    fun directionsUri(lat: Double?, lng: Double?, address: String): Uri {
        val destination = if (lat != null && lng != null) "$lat,$lng" else address
        return Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destination)}")
    }

    /** @return false si aucune application ne peut ouvrir le lien. */
    fun openDirections(context: Context, lat: Double?, lng: Double?, address: String): Boolean =
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, directionsUri(lat, lng, address)))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
}
