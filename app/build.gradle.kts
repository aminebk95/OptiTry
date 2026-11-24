import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Secrets lus dans local.properties (jamais commité), à défaut dans les
// variables d'environnement. Vides si absents : l'application affiche alors
// un écran « configuration manquante » au lieu de planter.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun secret(name: String): String =
    (localProperties.getProperty(name) ?: System.getenv(name) ?: "").trim()

// ---------------------------------------------------------------------------
// Module web tryon/ (essayage virtuel + « Ajouter une monture »)
// 1. buildTryon : `npm run build` (Vite) -> tryon/dist. Relancé seulement si
//    les sources web ont changé (entrées / sorties déclarées).
//    `-PskipTryonBuild` : réutilise le dist existant (machine sans Node.js).
// 2. copyTryonAssets : copie dist/ dans les assets générés de l'APK, sous
//    tryon/ -> servis par WebViewAssetLoader à
//    https://appassets.androidplatform.net/assets/tryon/index.html
// ---------------------------------------------------------------------------
val tryonDir: Directory = rootProject.layout.projectDirectory.dir("tryon")
val skipTryonBuild = providers.gradleProperty("skipTryonBuild").isPresent
val npmCommand = if (System.getProperty("os.name").startsWith("Windows")) "npm.cmd" else "npm"

val buildTryon = tasks.register<Exec>("buildTryon") {
    group = "tryon"
    description = "Compile le module web tryon (npm run build)."
    workingDir = tryonDir.asFile
    commandLine(npmCommand, "run", "build")
    inputs.dir(tryonDir.dir("src"))
    inputs.dir(tryonDir.dir("public"))
    inputs.files(
        tryonDir.file("index.html"),
        tryonDir.file("add-frame.html"),
        tryonDir.file("vite.config.ts"),
        tryonDir.file("package.json"),
    )
    outputs.dir(tryonDir.dir("dist"))
    // Copie locale : la condition ne doit pas référencer le script (cache de configuration).
    val skip = skipTryonBuild
    onlyIf { !skip }
}

/** Copie le build web dans un dossier d'assets généré (jamais commité). */
abstract class CopyTryonAssetsTask : DefaultTask() {
    @get:InputDirectory
    abstract val distDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            from(distDir)
            into(outputDir.dir("tryon"))
        }
    }
}

val copyTryonAssets = tasks.register<CopyTryonAssetsTask>("copyTryonAssets") {
    group = "tryon"
    description = "Copie tryon/dist dans les assets de l'application."
    dependsOn(buildTryon)
    distDir.set(tryonDir.dir("dist"))
}

// ---------------------------------------------------------------------------
// Modèle de forme du visage (dossier ml/ à la racine, source de vérité) :
// seuls le .tflite, labels.txt et les règles JSON sont copiés dans les
// assets, sous ml/ (le script Python de référence n'est pas embarqué).
// ---------------------------------------------------------------------------
val mlDir: Directory = rootProject.layout.projectDirectory.dir("ml")

abstract class CopyMlAssetsTask : DefaultTask() {
    @get:InputFiles
    abstract val sources: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            from(sources)
            into(outputDir.dir("ml"))
        }
    }
}

val copyMlAssets = tasks.register<CopyMlAssetsTask>("copyMlAssets") {
    group = "ml"
    description = "Copie le modèle de forme du visage (ml/) dans les assets."
    sources.from(
        mlDir.file("faceshape.tflite"),
        mlDir.file("labels.txt"),
        mlDir.file("face_shape_rules.json"),
    )
}

android {
    namespace = "isimm.ing1x.projetsem"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "isimm.ing1x.projetsem"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"${secret("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${secret("SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${secret("GOOGLE_WEB_CLIENT_ID")}\"")
    }

    buildTypes {
        // Debug : seulement les processeurs des appareils de test (le Galaxy A11
        // est en 32 bits armeabi-v7a, l'émulateur en x86_64) -> APK bien plus
        // léger à installer par Wi-Fi. -Pabi=armeabi-v7a pour un seul type.
        debug {
            ndk {
                abiFilters += providers.gradleProperty("abi").orNull?.split(",")?.map(String::trim)
                    ?: listOf("armeabi-v7a", "x86_64")
            }
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Le modèle est lu directement depuis l'APK (mappé en mémoire) : il ne
    // doit pas être compressé.
    androidResources {
        noCompress += "tflite"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.ktor.client.okhttp)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.webkit)

    // Forme du visage : inférence TFLite (LiteRT), détection de visage, caméra
    implementation(libs.litert)
    implementation(libs.mlkit.face.detection)
    // Scanner de lunettes (ajout d'une monture) : détourage du sujet
    implementation(libs.mlkit.subject.segmentation)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

// Les assets générés (module tryon) sont ajoutés à toutes les variantes ;
// Gradle câble automatiquement la dépendance vers copyTryonAssets.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyTryonAssets, CopyTryonAssetsTask::outputDir)
        variant.sources.assets?.addGeneratedSourceDirectory(copyMlAssets, CopyMlAssetsTask::outputDir)
    }
}
