package isimm.ing1x.projetsem.core.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import isimm.ing1x.projetsem.BuildConfig
import kotlinx.serialization.json.Json

/** Création du client Supabase à partir des clés de local.properties (BuildConfig). */
object SupabaseProvider {

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.startsWith("https://") &&
            BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    fun create(): SupabaseClient = createSupabaseClient(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
    ) {
        // Session enregistrée sur l'appareil et rafraîchie automatiquement :
        // l'utilisateur reste connecté après redémarrage de l'application.
        install(Auth)
        install(Postgrest)
        install(Storage)
        // ignoreUnknownKeys : tolérant aux colonnes ajoutées côté base.
        // encodeDefaults : envoie aussi les valeurs par défaut (ex. description
        // = null), sinon effacer un champ ne serait jamais enregistré.
        defaultSerializer = KotlinXSerializer(Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        })
    }
}
