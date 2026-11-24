# OptiTry — Décisions d'architecture (Phase 0)

> Document vivant : chaque décision est datée et justifiée. Il sert de base au rapport.

## 1. État des lieux du module web `tryon/`

Emplacement : `C:\Users\MSI\Desktop\PROJET\tryon` (dépôt git propre, 4 commits, branche
de travail avec **modifications non commitées** sur `add-frame` : `cutout.ts`, `main.ts`,
`styles.css`, `add-frame.html`, nouveau fichier `view-check.ts`).

Stack : TypeScript 5.6, Vite 5.4, Three.js 0.169, `@mediapipe/tasks-vision` 0.10.17,
OpenCV.js 4.10 (chargé à la demande). Deux pages Vite : `index.html` (essayage) et
`add-frame.html` (numérisation). Tous les binaires sont servis en local (pas de CDN) :
`public/models/face_landmarker.task`, `public/models/wasm/`, `public/vendor/opencv.js`
(ces trois-là sont régénérés par `npm install` + `npm run fetch-model`, ignorés par git).

### 1.1 API exacte du pont (`src/bridge.ts`)

| Sens | Nom | Signature | Émis / appelé où |
|---|---|---|---|
| Hôte → web | `window.loadFrame` | `(p: { modelId: string; color?: string; lensTint?: "clear"\|"dark"; size?: "standard"\|"large" })` | Cherche `modelId` **dans le catalogue chargé** (catalog.json + montures IndexedDB). Inconnu → `onError`. |
| Hôte → web | `window.setColor` | `(hex: string)` | Recolore le matériau « frame » (sans effet sur un .glb sans matériau nommé `frame`). |
| Hôte → web | `window.setLens` | `("clear" \| "dark")` | Teinte des verres. |
| Hôte → web | `window.setSize` | `("standard" \| "large")` | Facteur 0,95 / 1,03 de la largeur tempe-à-tempe. |
| Web → hôte | `onReady` | `()` | Après caméra + MediaPipe + 1re monture chargés. |
| Web → hôte | `onFaceDetected` | `(detected: boolean)` | À chaque changement visible/non visible. |
| Web → hôte | `onCapture` | `(base64Png: string)` | Clic sur le bouton capture (PNG composite vidéo + 3D, sans le préfixe `data:`). |
| Web → hôte | `onError` | `(message: string)` | Catalogue, caméra, MediaPipe, erreurs fatales, add-frame. |
| Web → hôte | `onFrameCreated` | `({ id, label, meta: OptiTryFrameMeta })` | add-frame, bouton « Essayer maintenant » (après enregistrement IndexedDB). |

Transport actuel des événements : `window.flutter_inappwebview.callHandler(name, ...args)`,
repli `console.log` dans un navigateur. **Ce transport est spécifique à Flutter.**

### 1.2 Autres points d'API

- `GlassesConfig` (`scene/glasses-loader.ts`) : `{ id, label, shape: "wayfarer"|"round"|"aviator",
  modelUrl?, offset, rotationDeg, glbSizeAdjust?, colors[] }`. Un `.glb` est calé
  automatiquement (heuristique « tranche avant » ou métadonnées `userData.optitry`
  `{ frontWidth, lensCenterY }` écrites par add-frame). Échec de chargement → monture
  procédurale de la forme `shape`.
- Catalogue de démo : **`public/demo/catalog.json`** (et non `public/models/catalog.json`) :
  6 entrées — 3 procédurales (`wayfarer-demo`, `round-demo`, `aviator-demo`) et 3 .glb
  (`aviator-glb`, `titanium-glb`, `black-glb` dans `public/glasses/glb/`).
- `custom-frames.ts` : montures générées stockées en IndexedDB (`optitry/customFrames`),
  `StoredFrame { id, label, createdAt, glb: Blob, thumbnail: Blob, meta }`.
- `add-frame/upload.ts` : `uploadFrame(frame: FrameUpload): Promise<{ modelUrl, thumbnailUrl }>`
  avec `FrameUpload { id, label, glb: Blob, thumbnail: Blob, meta: OptiTryFrameMeta }`,
  `UPLOAD_AVAILABLE = false` (bouton désactivé). Commentaires orientés Firebase.
- `OptiTryFrameMeta` : `{ version: 1, source: "photo", frontWidth, lensCenterY,
  measures: { lensWidthMm, bridgeWidthMm, templeLengthMm }, frameType, color, mmPerPx }`.
- add-frame accepte en URL `?photo=…&marking=52-18-140&type=metal` (dev).
- `face-tracking.ts` expose déjà `getFaceWidth()` (landmarks 234/454) « réservé à la
  forme du visage » : point d'entrée naturel pour le mode analyse.

### 1.3 Incompatibilités à corriger dans `tryon/` (modifications minimales)

| # | Problème | Correction prévue (phase) |
|---|---|---|
| T1 | Pont Flutter uniquement. | Ajouter un transport Android : `window.OptiTryAndroid.postMessage(event, jsonString)` (`addJavascriptInterface` n'accepte que des types primitifs → JSON). Flutter et console conservés en repli. (P3/P4) |
| T2 | Chemins absolus (`/demo/catalog.json`, `/models/...`, `/vendor/opencv.js`, `/glasses/glb/...`, `location.href = "/?frame="`). Cassés avec `base: './'` sous `/assets/tryon/`. | Passer par `import.meta.env.BASE_URL` / chemins relatifs ; `base: './'` dans `vite.config.ts`. (P4) |
| T3 | `loadFrame` ne connaît que les `modelId` du catalogue local. | Accepter aussi `{ modelUrl, shape, label }` (URL publique Storage) → `GlassesConfig` à la volée. (P4) |
| T4 | L'interface embarque son propre catalogue, bouton téléchargement `<a download>` (inopérant en WebView). | Mode `?embedded=1` : masque le panneau catalogue / partage web, la capture passe uniquement par `onCapture` ; `window.capture()` appelable par l'hôte. (P4) |
| T5 | `uploadFrame` vide. | Implémentation « via l'hôte » : envoie `{ label, meta, glbBase64, thumbnailBase64 }` dans l'événement `onFrameUpload` ; Kotlin uploade avec la session supabase-kt et répond par `window.onFrameUploaded({ ok, modelPath })`. (P3) |
| T6 | Pas d'analyse de forme du visage. | `src/face-shape/` (mesures + classification pure, testée avec Vitest) + `?mode=analyze` + événement `onFaceShape`. (P7) |

## 2. Décisions

### D1 — Emplacement du dépôt (choix de l'étudiant, 27/10/2026)
Le développement se fait dans `C:\Users\MSI\StudioProjects\projetsem` (dépôt git, branche
`main`), package `isimm.ing1x.projetsem` (figé : il sert à l'empreinte SHA-1 Google). Le
projet Android Studio existant (modèle *Views*) est converti en Jetpack Compose en Phase 2
(AGP 9.4.1, compileSdk 37, minSdk 26 conservés).

```
projetsem/
  app/          application Android (Kotlin, Compose)
  supabase/     schema.sql, functions.sql, policies.sql, seed.sql, tests.sql
  docs/         uml/ (PlantUML), decisions.md
```

Le module web reste pour l'instant dans `C:\Users\MSI\Desktop\PROJET\tryon` (son propre
dépôt) et sera intégré au moment de l'essayage virtuel : son chemin sera lu dans
`local.properties` (`tryon.dir=…`) par la tâche Gradle qui copie le build dans les assets.

### D2 — Git : dépôts séparés pour l'instant
`projetsem` et `tryon/` ont chacun leur dépôt. Lors de l'intégration, on pourra rapatrier
`tryon/` dans `projetsem/tryon` en conservant son historique
(`git subtree add --prefix=tryon <chemin du dépôt tryon> master`, après avoir commité le
travail en cours de `tryon/`). Décision à prendre à ce moment-là.

### D3 — Injection de dépendances : manuelle (`AppContainer`)
Un `AppContainer` créé dans `OptiTryApp : Application` instancie le client Supabase et
les repositories ; les ViewModels sont créés via `viewModelFactory { initializer { … } }`.
Justification : ~15 repositories/ViewModels seulement ; Hilt ajoute KSP + plugin Gradle,
dont la compatibilité avec AGP 9 / Kotlin intégré est récente et source de pertes de
temps de build ; la DI manuelle est explicite et facile à expliquer à la soutenance.
Le découpage par interfaces (`domain/…Repository`) rend une migration vers Hilt triviale.

### D4 — Architecture Android
MVVM + couches, **un package par fonctionnalité** :

```
isimm.ing1x.optitry/
  OptiTryApp.kt, MainActivity.kt
  core/
    di/AppContainer.kt
    supabase/SupabaseProvider.kt        (Auth, Postgrest, Storage, Functions)
    ui/theme/, ui/components/           (LoadingState, ErrorState, EmptyState, RatingBar…)
    navigation/OptiTryNavHost.kt, Routes.kt
    util/Result.kt, Formatters.kt (prix en TND, dates)
  feature/
    auth/       data/ domain/ ui/   (login, inscription, Google, choix du rôle)
    shop/       …                   (profil boutique opticien)
    frames/     …                   (CRUD articles opticien, photos, modèle 3D)
    catalog/    …                   (accueil, recherche, filtres, détail, favoris)
    tryon/      …                   (WebView essayage + add-frame, TryOnBridge)
    cart/       …                   (panier, CartCalculator)
    orders/     …                   (commandes client + opticien, PaymentProvider)
    reviews/    …
    faceshape/  …
    recommendations/ …
    dashboard/  …                   (statistiques opticien)
```
Chaque écran : `XxxScreen` (Compose, sans logique) ← `XxxViewModel` (`StateFlow<XxxUiState>`
avec `Loading / Error / Empty / Content`) ← `XxxRepository` (interface domain, implémentation
data qui parle à supabase-kt). La logique pure (calcul du panier, regroupement par boutique,
validation Luhn) vit dans `domain/` et est testée en JUnit sans Android.

Navigation : deux graphes (`client`, `opticien`) + un graphe `auth`. Au démarrage,
`SessionViewModel` observe `auth.sessionStatus` puis lit `profiles.role` :
non connecté → auth ; rôle `null` → choix du rôle ; opticien sans boutique complète →
formulaire boutique ; sinon accueil du rôle.

### D5 — WebView try-on
- `vite build` (base `./`) puis copie de `tryon/dist/` vers
  `android-app/app/src/main/assets/tryon/` par une tâche Gradle `syncTryonAssets`
  (dépend de `preBuild`, exécute `npm run build` si `tryon/dist` est plus ancien que
  `tryon/src`, ou option `-PskipTryonBuild`). Le dossier copié est ignoré par git.
- `WebViewAssetLoader` → `https://appassets.androidplatform.net/assets/tryon/index.html`
  (contexte sécurisé exigé par `getUserMedia`).
- Les .glb distants sont chargés depuis l'URL publique Supabase (bucket `frame-models`
  public en lecture, CORS `*` côté Supabase) ; les modèles de la bibliothèque restent dans
  les assets.
- Taille APK : opencv.js (~10 Mo) + wasm MediaPipe (~20 Mo ×2 variantes SIMD/non-SIMD)
  → APK ~45–60 Mo, acceptable pour un projet ; à mentionner dans le rapport.

### D6 — Upload d'un modèle numérisé : par l'hôte Kotlin (cf. T5)
Le web n'embarque pas le SDK Supabase ni de jeton : il transmet le .glb (quelques
centaines de Ko à ~2 Mo) en base64 via le pont, Kotlin l'envoie dans Storage avec la
session de l'opticien (les politiques Storage s'appliquent naturellement). Plus simple et
plus sûr qu'injecter le jeton d'accès dans la page.

### D7 — Rôles figés côté base
`profiles.role` est `NULL` à la création (trigger sur `auth.users`). Le rôle est fixé par
la RPC `choose_role(role)` qui n'agit que si `role IS NULL` et refuse `admin` ; un trigger
`BEFORE UPDATE` interdit toute modification ultérieure de `role` (sauf `service_role`).

### D8 — Paiement
Interface `PaymentProvider` (Kotlin) + `CashOnDeliveryProvider` et `SimulatedCardProvider`
(contrôle Luhn, délai, carte de test refusée `4000 0000 0000 0002`). La RPC
`simulate_card_payment` marque la commande `PAYE` : **assumé comme non sécurisé** (le
client peut l'appeler lui-même) car c'est une démonstration ; une vraie passerelle
(Konnect/Flouci) passerait par une Edge Function + webhook signé qui seule peut écrire
`payment_status`. Bandeau « Démonstration — aucun débit réel » dans l'UI.

### D9 — Données de démo et licences
Montures 3D disponibles : 3 procédurales + 3 .glb (dont l'origine/licence est à vérifier
pour le rapport : `aviator-poly-google.glb` = Poly by Google, CC-BY). Les ~20 montures de
démo réutilisent ces 6 modèles (`library_model_id`) et éventuellement des modèles numérisés.
Photos : les images de `tryon/test/` proviennent de sites marchands → **ne pas les publier**
dans la démo ; on utilise les miniatures rendues des modèles 3D (add-frame sait les générer)
ou des photos libres de droits (Unsplash/Pexels) — à trancher en Phase 1.

## 3. Modèle de données (PostgreSQL / Supabase)

Types énumérés : `user_role (client, opticien, admin)`,
`frame_shape (rectangulaire, carree, ronde, ovale, aviateur, papillon, wayfarer)`,
`frame_gender (homme, femme, unisexe, enfant)`,
`face_shape (ovale, ronde, carree, rectangulaire, coeur, diamant)`,
`order_status (EN_ATTENTE, CONFIRMEE, PRETE, EXPEDIEE, LIVREE, ANNULEE)`,
`delivery_mode (RETRAIT, LIVRAISON)`, `payment_method (A_LA_LIVRAISON, CARTE_SIMULEE)`,
`payment_status (EN_ATTENTE, PAYE, ECHEC, REMBOURSE)`.

| Table | Colonnes principales | Contraintes / index |
|---|---|---|
| `profiles` | `id` PK = `auth.users.id`, `role user_role NULL`, `full_name`, `phone`, `avatar_url` (photo Google ou Storage), `created_at` | rôle figé (D7) |
| `shops` | `id`, `owner_id` UNIQUE → profiles, `name`, `description`, `address`, `city`, `phone`, `lat`, `lng`, `opening_hours`, `logo_path`, `created_at` | `lat ∈ [-90,90]`, `lng ∈ [-180,180]` ; owner doit être opticien (trigger) ; index `city` |
| `frames` | `id`, `shop_id`, `brand`, `model`, `price numeric(10,3)` (TND, millimes), `stock`, `shape`, `gender`, `material`, `color`, `color_hex`, `lens_width_mm`, `bridge_width_mm`, `temple_length_mm`, `model_path`, `library_model_id`, `thumbnail_path`, `is_active`, `view_count`, `sales_count`, `rating_avg`, `rating_count`, `created_at`, `updated_at` | `price > 0`, `stock ≥ 0`, mesures > 0 ; index `(shop_id)`, `(is_active, shape)`, `(brand)`, trigram sur `brand‖model` pour la recherche |
| `frame_photos` | `id`, `frame_id` (cascade), `path`, `position` | unique `(frame_id, position)` |
| `face_profiles` | `user_id` PK, `shape`, `confidence ∈ [0,1]`, `measures jsonb`, `created_at` | dernier résultat (upsert) |
| `favorites` | PK `(user_id, frame_id)`, `created_at` | |
| `cart_items` | PK `(user_id, frame_id)`, `quantity > 0` | |
| `orders` | `id`, `client_id`, `shop_id`, `status`, `delivery_mode`, `delivery_address`, `payment_method`, `payment_status`, `total`, `created_at`, `updated_at`, `confirmed_at`, `ready_at`, `shipped_at`, `delivered_at`, `cancelled_at` | adresse obligatoire si LIVRAISON ; index `(client_id, created_at)`, `(shop_id, status)` |
| `order_items` | PK `(order_id, frame_id)`, `quantity > 0`, `unit_price ≥ 0` | `frame_id ON DELETE RESTRICT` (les montures vendues sont désactivées, pas supprimées) |
| `reviews` | `id`, `user_id`, `frame_id`, `rating 1..5`, `comment`, `created_at`, `updated_at` | UNIQUE `(user_id, frame_id)` |

Fonctions / triggers (Phase 1) :
- `handle_new_user()` (trigger `auth.users`) → crée `profiles` (nom issu des métadonnées Google).
- `choose_role(r)`, `prevent_role_change()`.
- `place_order(p_delivery_mode, p_address, p_payment_method) returns setof orders` —
  `SECURITY DEFINER`, `FOR UPDATE` sur les montures, un `orders` par boutique, prix copié,
  stock décrémenté, panier vidé, le tout dans la transaction de l'appel RPC.
- `update_order_status(order_id, new_status)` — opticien propriétaire, matrice de transitions :
  `EN_ATTENTE→CONFIRMEE|ANNULEE`, `CONFIRMEE→PRETE(retrait)|EXPEDIEE(livraison)|ANNULEE`,
  `PRETE→LIVREE|ANNULEE`, `EXPEDIEE→LIVREE` ; annulation ⇒ stock restitué.
  `cancel_my_order(order_id)` pour le client (EN_ATTENTE ou CONFIRMEE uniquement).
- `can_review(frame_id)` utilisé par la politique RLS d'insertion de `reviews`.
- `refresh_frame_rating()` trigger sur `reviews` → `frames.rating_avg / rating_count`.
- `increment_frame_view(frame_id)` → popularité / tableau de bord.
- `recommend_frames(p_user_id, p_limit)` et `similar_frames(p_frame_id, p_limit)`.
- `shop_dashboard()` → ventes, CA (commandes LIVREE), note moyenne, top vus / vendus.

RLS (résumé) : lecture publique de `shops`, `frames WHERE is_active` (+ ses propres
montures inactives pour l'opticien), `frame_photos`, `reviews`, `profiles` (nom/avatar
seulement via une vue `public_profiles`) ; écriture opticien limitée à `shops.owner_id =
auth.uid()` et aux `frames` de sa boutique ; `favorites`, `cart_items`, `face_profiles` :
`user_id = auth.uid()` ; `orders` : lecture par le client ou l'opticien de la boutique,
**aucun INSERT/UPDATE direct** (uniquement via les RPC) ; `reviews` : insert si
`can_review`, update/delete de son propre avis. Storage : `shop-logos/{shop_id}/…`,
`frame-photos/{shop_id}/{frame_id}/…`, `frame-models/{shop_id}/{frame_id}/…` — lecture
publique, écriture si `{shop_id}` appartient à `auth.uid()`.

## 4. Recommandations (esquisse, détaillée en Phase 7)

`score = 0,45·forme + 0,30·préférences + 0,25·qualité`, articles achetés et `stock = 0`
exclus.
- **Forme** : table `face_frame_match(face_shape, frame_shape, weight)` — 1 = idéale,
  0,5 = convient. Ex. : ronde → rectangulaire/carrée/wayfarer (1) ; carrée → ronde/ovale/
  aviateur (1), papillon (0,5) ; ovale → toutes (0,5 à 1) ; rectangulaire (longue) →
  aviateur/ronde/wayfarer (1) ; cœur → ovale/ronde/aviateur (1) ; diamant → papillon/ovale (1).
  Sources à citer dans le rapport (guides d'opticiens) — heuristique assumée.
- **Préférences** : part des favoris + achats partageant la marque / la couleur, et
  proximité du prix avec la médiane des prix de ces articles.
- **Qualité** : moyenne bayésienne `(C·m + Σnotes) / (C + n)` avec `m` = moyenne globale,
  `C = 5`, normalisée sur [0,1], combinée à `log(1 + ventes + vues/10)` normalisé.
- **Raisons** : tableau de libellés selon la composante dominante
  (« Adaptée à votre visage rond », « Dans le style de vos favoris », « Très bien notée »).
- Sans forme ni historique : seule la qualité compte (meilleures notes + populaires).

## 5. Planning (≈ 3 semaines = 15 jours ouvrés de dev)

| Phase | Contenu | Estimation |
|---|---|---|
| 0 | Analyse, architecture, UML | 0,5 j (fait) |
| 1 | SQL complet + RLS + RPC + seed | 2 j |
| 2 | Squelette Compose, thème, navigation, auth email + Google, rôle | 2,5 j (Google = risque n°1) |
| 3 | Opticien : boutique, CRUD articles + photos, add-frame + upload | 2,5 j |
| 4 | Client : accueil, catalogue/filtres, détail, favoris, essayage WebView | 3 j |
| 5 | Panier, commande, paiement simulé, statuts | 2 j |
| 6 | Avis | 0,5 j |
| 7 | Forme du visage + recommandations | 2 j |
| 8 | Dashboard, README, captures, nettoyage | 1,5 j |
| **Total** | | **≈ 16,5 j** + rapport |

C'est **serré** (16,5 j > 15 j, et le rapport en plus). Ordre de coupe si besoin, du moins
au plus coûteux pour la note :
1. Classifieur entraîné (déjà optionnel) — abandonné d'office.
2. Tableau de bord opticien réduit à 3 compteurs (ventes, CA, note) ; « plus vus » abandonné.
3. « Vous aimerez aussi » = même forme ou même marque, sans score.
4. Coordonnées GPS saisies à la main (pas de sélection sur carte) — déjà prévu ainsi.
5. Couleurs multiples par monture / tailles — une seule couleur par article.
6. En dernier recours : la livraison (garder uniquement le retrait en boutique).

À **ne pas** couper (cœur du sujet) : essayage virtuel, place_order atomique, RLS des avis,
forme du visage + recommandations expliquées.

## 6. Phase 2 — authentification et navigation

### D10 — Aiguillage par état de session (pas de « splash » qui navigue)
`SessionViewModel` observe `auth.sessionStatus` de supabase-kt (session sauvegardée sur
l'appareil et rafraîchie automatiquement), charge `profiles` et produit un `SessionState` :
`Loading`, `SignedOut`, `NeedsRole`, `Client`, `Opticien(hasShop)`, `Admin`, `Error`.
`RootScreen` affiche l'espace correspondant ; **chaque espace a son propre NavHost**
(authentification, client, opticien). Avantages : connexion, déconnexion, choix du rôle
ou expiration de session redirigent automatiquement, sans manipuler de pile de navigation,
et aucun écran d'un rôle n'est atteignable depuis l'autre.

### D11 — Google : Credential Manager + ID token + nonce
`GetSignInWithGoogleOption` (bouton explicite « Continuer avec Google ») avec le client
OAuth **Web** ; le hash SHA-256 d'un nonce aléatoire est envoyé à Google, le nonce en clair
à Supabase (`signInWith(IDToken)`), qui vérifie la correspondance (protection anti-rejeu).
Configuration pas à pas : `docs/configuration.md`.

### D12 — Versions
AGP 9.4.1 (Kotlin intégré, Kotlin 2.2.20 pour les plugins Compose / Serialization),
Compose BOM 2025.08.00 (Material 3 1.3.2), Navigation 2.9.3 (routes typées),
supabase-kt 3.2.2 + Ktor 3.2.2 (OkHttp), Credential Manager 1.5.0, googleid 1.1.1.

## 7. Phase 3 — espace opticien

### D13 — Fichiers dans Storage
- Chemins `{shop_id}/…` imposés par les politiques Storage ; noms de fichiers **uniques**
  (UUID) plutôt que réécrits : une image remplacée change d'URL, le cache d'images (Coil)
  n'affiche donc jamais l'ancienne version. L'ancien fichier est supprimé ensuite.
- Photos compressées sur le téléphone avant envoi (côté max 1280 px, JPEG 85 %,
  orientation EXIF appliquée) : ~200 Ko au lieu de ~4 Mo.
- `frames.thumbnail_path` désigne **toujours** un fichier du bucket `frame-photos` (la 1re
  photo, maintenue par l'application à chaque ajout / suppression).
- Sans photo, l'application dessine la forme de la monture (Canvas Compose) : la démo reste
  lisible sans images protégées par le droit d'auteur.

### D14 — Une monture vendue n'est jamais supprimée
`order_items.frame_id` est `ON DELETE RESTRICT` : la suppression échoue côté base et
l'application propose alors « Retirer du catalogue » (`is_active = false`), ce qui
préserve l'historique des commandes et les avis.

### D15 — Bibliothèque 3D
`ModelLibrary` (Kotlin) reflète `tryon/public/demo/catalog.json` (mêmes ids). Une monture a
au plus un modèle : `library_model_id` OU `model_path` (contrainte `frames_one_model_ck`).
La numérisation (add-frame) est réalisée en Phase 3b, avec l'intégration du module web.

### D16 — Intégration du module web tryon (Phase 3b)
- `tryon/` est rapatrié dans ce dépôt par `git subtree` (historique conservé). Les
  binaires volumineux (modèle MediaPipe, WASM, OpenCV.js, node_modules) restent hors git
  et sont régénérés par `npm install` + `npm run fetch-model`.
- Build : tâche Gradle `buildTryon` (`npm run build`, incrémentale : relancée seulement si
  les sources web changent ; `-PskipTryonBuild` pour réutiliser `dist/`) puis
  `copyTryonAssets`, branchée comme **dossier d'assets généré** de chaque variante
  (`androidComponents … addGeneratedSourceDirectory`) : rien n'est copié dans `src/`,
  et toutes les tâches qui lisent les assets dépendent automatiquement de la copie.
  Coût : APK debug ≈ 49 Mo (OpenCV.js 10 Mo, runtime WASM MediaPipe, modèles 3D).
- Chemins web relatifs (`base: './'`, `assetUrl()`) : le build est servi sous
  `https://appassets.androidplatform.net/assets/tryon/` par `WebViewAssetLoader`
  (contexte sécurisé HTTPS exigé par `getUserMedia`).
- Pont : `addJavascriptInterface(TryonJsBridge, "OptiTryAndroid")` ; le web appelle
  `OptiTryAndroid.postMessage(événement, json)` (une interface Java n'accepte que des types
  simples). Kotlin répond par `evaluateJavascript`. Repli Flutter / console conservé.
- Numérisation : `uploadFrame` (web) envoie `.glb` + miniature en base64 via
  `onFrameUpload` ; Kotlin les envoie dans Storage avec la session de l'opticien
  (`frame-models/{shop}/{frame}/model-<uuid>.glb`), met à jour `frames.model_path`
  (et retire `library_model_id`), utilise la miniature comme vignette si l'article n'a pas
  de photo, puis répond `window.onFrameUploaded({ requestId, ok })`.
- `<input type="file">` de la page : `WebChromeClient.onShowFileChooser` ouvre le sélecteur
  Android. Caméra (Phase 4) : `onPermissionRequest` n'accorde la vidéo que si la permission
  CAMERA de l'application est déjà donnée.
- Test de bout en bout réalisé sur émulateur (API 35) : détourage OpenCV 2,2 s, génération
  du .glb (644 Ko) 1 s, envoi 2,7 s.

## 8. Phase 4 — espace client

### D17 — Catalogue et recommandations
- Recherche, filtres et tri exécutés **côté serveur** (PostgREST : `ilike`, `in`, `gte/lte`,
  `order`), avec la boutique jointe (`shops(name, city)`) ; recherche relancée 300 ms après
  la dernière frappe (`debounce` + `collectLatest` qui annule la requête précédente).
- Filtre « adapté à mon visage » : formes de `face_frame_match` (poids ≥ 0,5) ; si
  l'utilisateur a aussi choisi des formes, on garde l'**intersection** (logique pure testée
  dans `CatalogFiltersTest`).
- Accueil : `recommend_frames` (raisons affichées sur chaque vignette), nouveautés,
  boutiques ; sections chargées en parallèle et indépendantes (une erreur n'en bloque pas
  une autre). Fiche article : `similar_frames` (« Dans le même style »).
- Favoris : identifiants partagés en mémoire par tous les écrans (`StateFlow`), mise à jour
  optimiste annulée si la base refuse.

### D18 — Essayage virtuel
- Page `index.html?embedded=1&modelId=…|modelUrl=…&shape=…&color=…` : la monture de
  l'article est chargée d'emblée (pas de catalogue de démo affiché).
- Permission CAMERA demandée par l'application **avant** d'ouvrir la page (écran
  explicatif, renvoi vers les paramètres si refus définitif) ; la WebView n'accorde
  ensuite la vidéo qu'à cette condition.
- Capture : la page envoie le PNG (base64) via `onCapture` ; l'application l'enregistre
  dans la galerie (MediaStore, `Pictures/OptiTry`, sans permission dès Android 10) et
  propose « Partager » (`ACTION_SEND`).
- Bug corrigé : une WebView sans `LayoutParams` explicites se comporte en `wrap_content`
  et l'unité CSS `100vh` y vaut 0 (page noire) -> `MATCH_PARENT`.
- Limite de test : la caméra de l'émulateur filme une scène virtuelle sans visage ; le
  suivi du visage se teste sur un téléphone réel.

## 9. Phase 5 — panier, commande, paiement, suivi

### D19 — Commande et paiement
- Panier : `CartCalculator` (pur, testé) regroupe les lignes **par boutique** (= une commande
  chacune, comme `place_order`), arrondit au millime et signale les lignes que la base
  refuserait (inactive, rupture, stock insuffisant) : le bouton « Passer commande » reste
  désactivé tant qu'elles ne sont pas corrigées.
- Validation : `place_order` (transaction serveur) **puis** paiement par le `PaymentProvider`
  choisi (`CashOnDeliveryProvider`, `SimulatedCardProvider`). Un refus de paiement n'annule
  pas les commandes : le client peut repayer depuis le détail (`simulate_card_payment`
  accepte EN_ATTENTE et ECHEC). Carte de test refusée : 4000 0000 0000 0002.
- Saisie de carte : le champ ne stocke que les chiffres ; espaces et « / » sont ajoutés par
  une `VisualTransformation` (les insérer dans la valeur décalait le curseur — bug constaté
  en test : « 4242 2424 4242 2424 »). Aucune donnée de carte n'est envoyée au serveur.
- Statuts : `OrderStatusFlow` reproduit la matrice SQL `order_transition_allowed`
  (test exhaustif de toutes les combinaisons statut × statut × mode) : l'opticien ne voit que
  les actions valides ; la base reste l'autorité (`update_order_status`).
- Une requête par écran : commande + boutique + client (RLS : l'opticien voit le nom et le
  téléphone de ses clients) + articles (`order_items(frames(...))`).

## 10. Phase 6 — avis

### D20 — Avis vérifiés
- Règle « noter seulement un article **reçu** » : imposée par la base (politique RLS
  d'insertion appelant `can_review`). L'application interroge `can_review` pour n'afficher
  le bouton « Noter » qu'aux clients concernés, et traduit un éventuel refus RLS en message
  clair (« vous pourrez noter cet article une fois votre commande livrée »).
- Un avis par client et par article (contrainte UNIQUE) : la saisie crée l'avis s'il
  n'existe pas, sinon le modifie (UPDATE limité à `rating` et `comment` par les droits
  par colonne) ; suppression possible.
- Note moyenne et nombre d'avis tenus à jour par le trigger `refresh_frame_rating`
  (vérifié : 5,00 / 1 avis après publication).
- Invitation à noter : `frames_to_review()` (articles livrés non notés) affichée sur
  l'accueil client ; bouton « Noter » aussi sur chaque article d'une commande livrée.
- Saisie réutilisable (`ReviewEditorSheet`) avec son propre ViewModel : un seul code pour
  les trois points d'entrée (fiche, accueil, commande).
- Opticien : « Avis reçus » (jointure interne `frames!inner` filtrée sur sa boutique),
  note moyenne et répartition par étoiles ; ce contenu rejoindra le tableau de bord (Phase 8).
- Données de démo : `updated_at = created_at` pour les avis du seed (sinon tous étaient
  affichés « modifié »).

## 11. Phase 7 — forme du visage et recommandations

### D21 — Analyse de la forme du visage (méthode heuristique)
- Module web `tryon/src/face-shape/` (logique pure, 14 tests `npm test`) :
  - mesures sur les landmarks MediaPipe, rapportées à la largeur aux pommettes
    (234–454) : longueur 10–152, front 54–284, mâchoire 172–397, angle de la mâchoire au
    gonion (132–172–152 et 361–397–152) ;
  - classification par **règles ordonnées** sur ces rapports (seuils regroupés dans
    `THRESHOLDS`, valeurs de départ tirées des proportions usuelles, à calibrer : les
    mesures sont affichées pendant l'analyse) ;
  - 30 images retenues seulement si le visage est de face (asymétrie nez/pommettes < 8 %),
    droit (roulis < 8°), bien cadré (30 à 85 % de la largeur) et immobile ;
  - résultat = classification de la **moyenne** ; confiance = part des images qui donnent
    la même forme (une forme « limite » donne une confiance faible, signalée à l'écran).
  Même entrée / même sortie qu'un futur classifieur entraîné : seul `classify()` changerait.
- `index.html?mode=analyze` → événement `onFaceShape({ shape, confidence, measures })` ;
  l'application enregistre dans `face_profiles` (upsert, un profil par client) puis affiche
  la forme, la confiance, le conseil, les formes de monture idéales et un avertissement
  « analyse indicative ». « Voir les montures adaptées » ouvre le catalogue filtré.
- Permission caméra factorisée (`rememberCameraPermission`) pour l'essayage et l'analyse.

### D22 — Recommandations expliquées
- `RecommendationScore` (Kotlin) : implémentation de référence de la formule SQL
  (poids 45/30/25, moyenne bayésienne C = 5), testée unitairement et utilisée pour
  expliquer la formule dans l'application (« Pourquoi ? » sur l'accueil).
- « Vous aimerez aussi » après un achat : `similar_frames` du premier article acheté,
  sur l'écran de confirmation de commande.

## 12. Phase 8 — tableau de bord, finitions

### D23 — Tableau de bord opticien
- Une seule requête : la fonction SQL `shop_dashboard()` (SECURITY INVOKER : elle ne voit que
  la boutique de l'opticien connecté grâce à la RLS) renvoie un objet JSON — commandes à
  traiter / en cours, articles vendus et chiffre d'affaires (commandes **livrées**), note
  moyenne, top 5 des articles les plus vus et les plus vendus.
- L'écran « Avis reçus » de la Phase 6 est intégré au tableau de bord (accueil opticien).

### D24 — Nettoyage
- Suppression du code mort (écran provisoire `ComingSoonScreen`, tests d'exemple du modèle
  Android Studio) ; aucun avertissement de compilation Kotlin.
- README racine : installation pas à pas, comptes de démo, tests, limites assumées.

## 13. Finitions de l'interface

### D25 — Une couleur par rôle, échelle de texte réduite
Revue écran par écran (hiérarchie, couleurs 60/30/10, typographie) : le corail servait à
la fois à la sélection, aux actions, aux recommandations et au statut « En attente » (lu
comme une erreur) ; 12 styles de texte et 3 graisses étaient utilisés.
- **Couleurs** (`Theme.kt`) : `secondaryContainer` (que Material 3 utilise pour la
  sélection : onglet actif, puces) passe en bleu-gris ; le corail devient une couleur
  « accent » hors schéma, réservée à la mise en avant (raisons des recommandations,
  invitation à noter) ; nouvelle couleur « warning » (ambre) pour ce qui attend
  (commande en attente, stock faible, paiement de démonstration). Statuts : ambre = en
  attente, bleu = en cours, vert = livrée, gris = annulée. Couleurs supplémentaires
  fournies par `MaterialTheme.extraColors` (clair et sombre).
- **Texte** : 4 tailles (22 / 16 / 14 / 12) et 2 graisses (Regular, SemiBold), plus 32
  pour les chiffres héros. Les 15 styles Material restent utilisables mais retombent sur
  ces tailles : la règle est tenue par le thème, pas par la discipline de chaque écran.
- **Fiche article** : modèle en titre et marque au-dessus (plus dans la barre du haut) ;
  pas d'étoiles vides sans avis ; taille « Verre 51 · Pont 19 · Branche 145 » au lieu du
  marquage 51□19 145, dont le symbole ressemblait à un caractère manquant.
- **Actions destructives** (annuler une commande) : texte rouge, plus jamais un bouton
  qui ressemble à l'action principale.

### D26 — Animations aux moments forts
Le parcours a deux moments mémorables (règle « pic-fin ») : le **résultat de l'analyse
du visage** (le pic) et la **commande confirmée** (la fin). Ce sont eux qui sont animés,
avec deux petits retours d'action : l'onglet Panier rebondit quand un article est ajouté,
le cœur rebondit quand on ajoute un favori.
- `core/ui/components/Motion.kt` : `popIn`, `fadeInUp`, `animateFromZero`,
  `bounceOnIncrease`, `bounceWhenActivated` — des modificateurs réutilisables, courts
  (< 1 s), sans bibliothèque supplémentaire.
- Résultat d'analyse : l'icône puis la forme apparaissent, la jauge de confiance se
  remplit et son pourcentage défile. Confirmation : la coche « pop », puis le texte et
  les commandes arrivent l'un après l'autre.
- Pas d'animation décorative ailleurs ; si les animations sont désactivées dans Android,
  Compose les rend instantanées.

### D27 — Photos de démonstration rendues depuis les modèles 3D
Le catalogue de démo n'avait aucune photo (même dessin pour toutes les montures). Faute
de photos de vraies montures sous licence, les photos sont des **rendus des modèles 3D
de l'essayage** : l'image du catalogue est exactement ce que le client essaie.
- `tryon/tools/render-photos.*` (outil de développement, hors build) : même chargeur et
  mêmes matériaux que l'essayage, mise en scène identique pour tout le catalogue (fond
  uni clair, éclairage studio, ombre douce, monture à 78 % de la largeur), 2 vues :
  trois quarts et face. `npm run demo-photos` (Chrome/Edge sans interface) écrit
  `supabase/demo-photos/*.webp` (40 images, 0,8 Mo).
- `supabase/upload-demo-photos.mjs` les envoie dans Storage en se connectant comme chaque
  opticien de démo (aucune clé secrète : la RLS s'applique). `seed.sql` ne rattache les
  photos que si les fichiers existent : jamais d'image cassée.
- Seuls les 3 modèles importés (.glb) sont réalistes ; les modèles générés par le code
  font « jouet » en gros plan. Les 20 montures de démo utilisent donc les 3 .glb, avec
  une couleur que le modèle sait afficher (choix validé : réalisme plutôt que variété des
  formes ; la démo compte surtout des montures rectangulaires, wayfarer et aviateur).
- Correctif de l'essayage trouvé en route : un .glb sans matériau nommé « frame »
  ignorait la couleur (Marina « Bleu » s'affichait noire). `GlassesConfig.frameMaterials`
  désigne les matériaux de la monture (modèle titane) ; le modèle noir, à texture
  unique, n'est proposé qu'en noir.

## 14. Refonte visuelle « OptiTry Maison »

### D28 — Identité de boutique d'opticien haut de gamme
Remplace la palette et la typographie de D25 (les rôles de couleur restent les mêmes).
- **Palette** : marine du logo + champagne/laiton (couleur des montures métal) sur un fond
  ivoire « porcelaine » ; thème sombre « encre de nuit » bleutée. Rôle `accent` = laiton
  (texte) / champagne (fonds). Nouveaux jetons `extraColors` : `brand*` (bandeaux marine),
  `media*` (écrans caméra), `star`, `favorite`, `halo`, `shadow`. Contraste AA vérifié.
- **Polices** (SIL OFL, intégrées dans `res/font`, environ 1,4 Mo, sans téléchargement) :
  Fraunces pour les titres, les chiffres héros et les noms de monture (`ProductNameStyle`) ;
  Inter pour le texte, les prix et les boutons. Choisie par l'utilisateur sur des aperçus
  comparatifs (écartées : Bodoni Moda + Albert Sans, Playfair Display + DM Sans,
  Cormorant Garamond + Manrope, Sora + Inter).
- **Formes** : cartes 24 dp, panneaux et bandeaux 32 dp, pilules pour ce qui se touche ;
  `MaterialTheme.spacing` (grille de 4 dp) pour les marges.
- **Signature** : halo « verre » derrière les montures, motif « double cercle » (lunettes)
  dans les états vides / erreurs / chargement, ombres douces teintées sur les seuls
  éléments héros.
- **Animations** : axe partagé horizontal entre écrans, fondu entre onglets, entrée en
  cascade jouée une seule fois par carte, appui « tassé » avec rebond, squelettes
  lumineux pendant les chargements. Toutes neutralisées si l'utilisateur a désactivé les
  animations d'Android.
- **Transition partagée carte -> fiche** (`SharedTransitions.kt`) : transformation de
  conteneur. La fiche se charge depuis le réseau : son emplacement héros existe dès la
  première image (shimmer) avec la clé de la monture (`frameId` lu dans la route), la photo
  arrive ensuite. Sur l'accueil, une monture présente à la fois dans « Recommandé » et
  « Nouveautés » ne vole que depuis la première rangée.
- **Essayage « miroir magique »** : vidéo plein écran, vignettage doux (dessin sans
  pointerInput : les touchers passent à la page web), panneau de verre fumé **en haut**
  (vignette, maison, modèle, prix, « Changer » -> catalogue). Pas en bas comme prévu :
  la page web y garde ses commandes (couleurs, taille, bouton photo). Pas de swipe entre
  montures (option A : le ViewModel ne connaît qu'une monture).
- **Résultat de forme du visage** : « Visage ovale » en grand, silhouette de la forme tracée
  en champagne, « Ces montures vous vont bien » + formes conseillées en puces dorées.
- **Reste de l'application** : connexion (bandeau en dégradé, filigrane de verres, marque en
  Fraunces), panier / commande / commandes / tableau de bord / profil (bandeaux marine lus
  dans le thème, squelettes), écrans caméra de l'opticien (jetons `media*`, `scanAccent`).
  Plus aucune couleur en dur hors du thème, sauf les 4 couleurs officielles du logo Google.
