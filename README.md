# OptiTry — essayage virtuel de lunettes et marketplace d'opticiens

Application Android (Kotlin, Jetpack Compose) qui met en relation des **opticiens** et des
**clients** : catalogue de montures, **essayage virtuel en 3D** avec la caméra frontale,
**analyse de la forme du visage**, recommandations expliquées, commande et suivi, avis
vérifiés. Projet du module de développement mobile — 1re année du cycle ingénieur
(génie logiciel), ISIMM.

## Fonctionnalités

**Client**
- Accueil : recommandations personnalisées (avec leur raison : « Idéale pour votre visage
  rond »…), nouveautés, opticiens, invitation à noter les achats reçus.
- Catalogue : recherche, filtres (forme, prix, marque, public, couleur, boutique,
  « adapté à mon visage »), tri.
- Fiche article : photos, caractéristiques, boutique (appel, itinéraire Google Maps), avis,
  « Dans le même style ».
- **Essayage virtuel** : la monture 3D suit le visage en temps réel ; photo enregistrée dans
  la galerie et partageable.
- **Forme du visage** : analyse par la caméra (méthode par règles, indice de confiance),
  enregistrée dans le profil et utilisée par les recommandations.
- Favoris, panier (une commande par boutique), retrait ou livraison, paiement à la
  réception ou **carte bancaire simulée**, suivi des commandes, annulation.
- Avis 1 à 5 étoiles, **uniquement après livraison** (règle vérifiée par la base).

**Opticien**
- Tableau de bord : commandes à traiter, ventes, chiffre d'affaires, note moyenne,
  articles les plus vus / vendus, avis reçus.
- Profil de la boutique (logo, horaires, coordonnées GPS).
- Articles : création, photos, modèle 3D choisi dans une bibliothèque **ou numérisé à partir
  de la vraie monture** : scanner caméra (CameraX + détourage ML Kit Subject Segmentation),
  recadrage à 8 poignées, puis génération automatique du modèle d'essayage `.glb`.
- Commandes reçues : confirmation, préparation / expédition, livraison, annulation.

**Administrateur** : via le tableau de bord Supabase (pas d'écran dans l'application).

## Architecture

```
projetsem/
  app/          Application Android — Kotlin, Compose (Material 3), MVVM
  tryon/        Module web d'essayage (TypeScript, Vite, Three.js, MediaPipe, OpenCV.js)
  supabase/     Base PostgreSQL : schéma, RLS, fonctions, données de démo, tests SQL
  docs/         decisions.md (choix techniques justifiés), uml/ (PlantUML), configuration.md
```

- **Android** : un package par fonctionnalité (`feature/catalog`, `cart`, `orders`,
  `reviews`, `faceshape`, `tryon`, `dashboard`…), chacun en couches `data` / `domain` /
  `ui` ; ViewModel + `StateFlow` ; injection de dépendances manuelle (`AppContainer`) ;
  Navigation Compose (routes typées) ; Coil pour les images ; CameraX et ML Kit (détection
  du visage, détourage des montures).
- **Design « OptiTry Maison »** : thème Material 3 sur mesure (marine et champagne), polices
  Fraunces (titres) et Inter (texte) embarquées, transitions partagées entre catalogue et
  fiche article, squelettes de chargement ; toutes les couleurs passent par le thème.
- **Module web** embarqué dans l'APK (copie automatique par Gradle) et servi par
  `WebViewAssetLoader` en HTTPS (exigé pour la caméra) ; pont JavaScript ↔ Kotlin
  (`OptiTryAndroid.postMessage` / `evaluateJavascript`).
- **Supabase** : Auth (email + Google), PostgREST, Storage. Toute la sécurité est **côté
  base** : Row Level Security sur toutes les tables, droits par colonne, et fonctions
  `place_order` (commande atomique), `update_order_status`, `can_review`,
  `recommend_frames`, `similar_frames`, `shop_dashboard`.

Choix détaillés et justifiés : [`docs/decisions.md`](docs/decisions.md). Diagrammes UML
(cas d'utilisation, classes, séquences « acheter » et « essayer ») : [`docs/uml/`](docs/uml).

## Installation

### Prérequis
- **Android Studio** (récent, avec SDK Android 37) — le JDK fourni suffit.
- **Node.js 22** (pour construire le module web d'essayage).
- Un projet **Supabase** (offre gratuite).
- Pour tester : un téléphone Android 8+ (recommandé pour la caméra) ou un émulateur.

### 1. Base de données
Suivre [`supabase/README.md`](supabase/README.md) : exécuter dans le SQL Editor
`schema.sql`, `functions.sql`, `policies.sql`, `seed.sql` (puis `tests.sql` pour vérifier,
et de nouveau `seed.sql`).

### 2. Clés
Dans `local.properties` (à la racine, **jamais commité**) — détails dans
[`docs/configuration.md`](docs/configuration.md) :
```properties
SUPABASE_URL=https://xxxxxxxx.supabase.co
SUPABASE_ANON_KEY=eyJhbGciOi...
GOOGLE_WEB_CLIENT_ID=xxxx.apps.googleusercontent.com   # facultatif (connexion Google)
```

### 3. Module web d'essayage
```bash
cd tryon
npm install            # dépendances + copie du runtime MediaPipe et d'OpenCV.js
npm run fetch-model    # modèle MediaPipe face_landmarker.task
```
Ensuite, chaque compilation Android reconstruit et embarque le module si ses sources ont
changé (tâches Gradle `buildTryon` et `copyTryonAssets`). Sans Node.js, un `tryon/dist/`
existant peut être réutilisé : `gradlew assembleDebug -PskipTryonBuild`.

### 4. Photos de démonstration (facultatif)
`node supabase/upload-demo-photos.mjs` depuis la racine, puis relancer `seed.sql` (voir
[`supabase/README.md`](supabase/README.md)).

### 5. Lancer
Ouvrir le dossier dans Android Studio, choisir l'appareil, **▶ Run**.

## Comptes de démonstration

Mot de passe commun : `OptiTry2026!` (données fictives créées par `seed.sql`)

| Compte | Rôle | Particularité |
|---|---|---|
| opticien1@demo.optitry.tn | Opticien | Optique Carthage (Tunis) |
| opticien2@demo.optitry.tn | Opticien | Vision Sahel (Sousse) |
| opticien3@demo.optitry.tn | Opticien | Optique Ribat (Monastir) |
| client1@demo.optitry.tn | Client | visage rond, panier sur 2 boutiques |
| client2@demo.optitry.tn | Client | visage carré |
| client3@demo.optitry.tn | Client | sans analyse du visage |

Paiement par carte **simulé** (aucun débit) : `4242 4242 4242 4242` est acceptée,
`4000 0000 0000 0002` est refusée.

## Tests

| Commande | Contenu |
|---|---|
| `gradlew testDebugUnitTest` | 82 tests JUnit : calcul du panier, score de recommandation, transitions de statut (matrice SQL complète), validation (cartes, formulaires, avis), filtres… |
| `cd tryon && npm test` | 14 tests de l'analyse de la forme du visage (mesures, règles, analyseur) |
| `supabase/tests.sql` | ~55 vérifications côté base : RLS par rôle, `place_order` atomique, avis réservés aux achats livrés, recommandations… |

## Captures d'écran

À placer dans `docs/screenshots/` (prises sur téléphone avec les comptes de démo) :
connexion · choix du rôle · accueil client (recommandations) · catalogue filtré · fiche
article · **essayage virtuel** · **analyse du visage (résultat)** · panier · paiement simulé ·
suivi de commande · tableau de bord opticien · numérisation d'une monture.

## Limites connues (assumées)

- **Forme du visage** : méthode **heuristique** (règles sur des rapports de mesures), pas un
  modèle entraîné ; les seuils sont des valeurs de départ à calibrer sur de vrais visages
  (les mesures s'affichent pendant l'analyse). Résultat présenté comme indicatif.
- **Paiement** : simulation uniquement. Une vraie passerelle (Konnect, Flouci…) se brancherait
  derrière l'interface `PaymentProvider`, avec confirmation par webhook côté serveur.
- **Émulateur** : sa caméra filme une scène virtuelle sans visage ; l'essayage et l'analyse du
  visage se testent sur un téléphone.
- **Supabase gratuit** : un projet inactif une semaine est mis **en pause** (l'application
  affiche alors « Connexion impossible ») ; le réactiver depuis le tableau de bord Supabase.
- Taille de l'APK (~47 Mo en debug) : runtime MediaPipe, OpenCV.js et modèles 3D embarqués
  pour fonctionner sans CDN.
