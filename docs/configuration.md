# Configuration : clés Supabase et connexion Google

Toutes les clés vont dans `local.properties` (à la racine du projet, **jamais commité**),
puis **Build → Rebuild Project** (elles sont copiées dans `BuildConfig` à la compilation).

```properties
sdk.dir=...                         # déjà présent, ne pas toucher
SUPABASE_URL=https://xxxxxxxx.supabase.co
SUPABASE_ANON_KEY=eyJhbGciOi...
GOOGLE_WEB_CLIENT_ID=1234567890-abcdef.apps.googleusercontent.com
```

## 1. Supabase (obligatoire)

**Project Settings → API** (ou **Data API**) : *Project URL* → `SUPABASE_URL`,
clé *anon public* → `SUPABASE_ANON_KEY`. Ne jamais utiliser la clé `service_role` dans l'app.

Pour le développement : **Authentication → Sign In / Providers → Email** → désactiver
*Confirm email* (sinon chaque inscription attend un clic dans un email ; l'app gère les deux cas).

## 2. Connexion Google (facultatif pour tester le reste)

Principe : l'app obtient un **ID token** Google via Credential Manager, puis l'échange
contre une session Supabase (`signInWith(IDToken)` avec un nonce). Il faut **deux**
clients OAuth dans le même projet Google Cloud :
- un client **Web** : son ID est donné à l'app (`GOOGLE_WEB_CLIENT_ID`) ET à Supabase,
  qui vérifie que le token lui est destiné ;
- un client **Android** : il n'apparaît pas dans le code, mais Google refuse de délivrer
  un token à une app (nom de package + empreinte SHA-1) qu'il ne connaît pas.

### 2.1 Google Cloud Console — https://console.cloud.google.com

1. **Créer un projet** (sélecteur de projet en haut → *Nouveau projet*) : `OptiTry`.
2. **Écran de consentement** : menu **Google Auth Platform** (anciennement *API et services →
   Écran de consentement OAuth*) → *Commencer* :
   - nom de l'application `OptiTry`, email d'assistance = votre Gmail ;
   - audience **Externe** ;
   - coordonnées du développeur = votre email → *Créer*.
   - **Audience → Utilisateurs test → Ajouter** : les adresses Gmail qui testeront l'app
     (tant que l'app est « en test », seules ces adresses peuvent se connecter).
   - Accès aux données : les champs d'application par défaut (`openid`, `email`, `profile`)
     suffisent, rien à ajouter.
3. **Client Web** : **Clients → Créer un client** :
   - type **Application Web**, nom `OptiTry Supabase` ;
   - *URI de redirection autorisés* : `https://<votre-ref>.supabase.co/auth/v1/callback`
     (copiable depuis la page du fournisseur Google dans Supabase, cf. 2.2) ;
   - *Créer* → notez **l'ID client** et le **code secret**.
4. **Client Android** : **Clients → Créer un client** :
   - type **Android**, nom `OptiTry Android (debug)` ;
   - nom du package : **`isimm.ing1x.projetsem`** ;
   - empreinte SHA-1 du certificat de debug de ce PC :
     ```
     DA:1D:8C:EA:AB:64:F7:8A:EA:AC:6D:6C:FA:31:FA:17:91:C3:9F:6B
     ```
     (pour la retrouver : `gradlew signingReport` dans le terminal d'Android Studio, ligne
     `SHA1` de la variante `debug` ; ou
     `keytool -list -v -keystore %USERPROFILE%\.android\debug.keystore -alias androiddebugkey -storepass android`).
     Un autre PC ou une version *release* signée a une autre empreinte : ajouter un client
     Android par empreinte.
   - *Créer*. Rien à copier.

### 2.2 Supabase

**Authentication → Sign In / Providers → Google** :
- activer **Enable Sign in with Google** ;
- **Client IDs** : l'ID client **Web** ;
- **Client Secret** : le code secret du client **Web** ;
- laisser **Skip nonce checks** désactivé (l'app envoie un nonce) ;
- *Save*.

### 2.3 Application

`GOOGLE_WEB_CLIENT_ID=<ID client Web>` dans `local.properties`, puis Rebuild.

### 2.4 Tester

L'appareil doit avoir les services Google Play et un compte Google **ajouté dans les
paramètres Android** (émulateur : image « Google Play » ou « Google APIs »,
puis Paramètres → Comptes → Ajouter un compte Google). Le compte doit faire partie des
utilisateurs test (2.1).

| Message / symptôme | Cause probable |
|---|---|
| « Connexion Google non configurée » | `GOOGLE_WEB_CLIENT_ID` absent, ou pas de Rebuild |
| « Aucun compte Google disponible » | aucun compte Google sur l'appareil, ou client Android (package / SHA-1) manquant ou erroné |
| « Connexion Google impossible : …DEVELOPER_ERROR… » | SHA-1 ou nom de package du client Android incorrect |
| « La connexion Google n'est pas activée dans Supabase » | fournisseur Google désactivé dans Supabase |
| « Échec de la vérification du compte Google » | Client ID dans Supabase ≠ client Web de l'app |

Les changements côté Google peuvent mettre quelques minutes à s'appliquer.

### 2.5 Photo de profil
Avec Google, la photo du compte Gmail devient la photo de profil OptiTry : elle s'affiche
à côté de « Bonjour » sur l'accueil et sur l'écran Profil (initiales sinon). Elle est
recopiée dans `profiles.avatar_url` à l'inscription, et aussi quand un compte créé par
e-mail se connecte ensuite avec Google (trigger `on_auth_user_updated`). Sur une base
installée avant le 17/11/2026, exécuter une fois `supabase/fix-google-avatar.sql`.

## 3. Mot de passe oublié

L'application n'a pas de page web : la réinitialisation se fait **par code**. L'utilisateur
saisit son email, reçoit un code à usage unique, puis le tape dans l'application avec son
nouveau mot de passe (il est alors connecté).

Par défaut, l'email de Supabase ne contient qu'un **lien**. Il faut y ajouter le **code** :

1. Supabase → **Authentication** → **Emails** (ou *Email Templates*) → **Reset Password**.
2. Remplacer le contenu (*Message body*) par :
   ```html
   <h2>OptiTry — nouveau mot de passe</h2>
   <p>Votre code : <strong style="font-size:24px">{{ .Token }}</strong></p>
   <p>Saisissez-le dans l'application. Il expire dans une heure.</p>
   <p>Vous n'avez rien demandé ? Ignorez cet email.</p>
   ```
3. **Save**.

À savoir :
- **Limite d'envoi** : avec le serveur d'email intégré de Supabase (offre gratuite), seuls
  quelques emails par heure sont envoyés, et uniquement aux adresses des **membres de
  l'équipe du projet**. Pour tester, utiliser l'adresse du compte Supabase, ou configurer
  un SMTP (*Authentication → Emails → SMTP Settings*).
- Les comptes de démo (`@demo.optitry.tn`) n'existent pas réellement : ils ne reçoivent
  aucun email.
- Longueur du code : 6 chiffres par défaut (*Authentication → Providers → Email → Email
  OTP Length*) ; l'application accepte de 6 à 10 chiffres.

## 4. Forme du visage par IA (« Trouver mes lunettes idéales »)

Le selfie est analysé **sur le téléphone** (modèle `ml/faceshape.tflite`, ML Kit pour
détecter le visage) : la photo n'est jamais envoyée. Seuls la forme, la confiance et les
5 probabilités sont enregistrées dans `face_profiles` (RLS : chaque client ne lit et
n'écrit que sa ligne).

### 4.1 Migration Supabase (base déjà installée)

Deux exécutions **séparées** dans **SQL Editor** (PostgreSQL interdit d'utiliser une
nouvelle valeur d'enum dans la transaction qui l'ajoute). Les deux scripts sont
relançables sans erreur.

1. **New query** → coller `supabase/migration-faceshape-ml-1-enum.sql` → **Run**.
   Résultat attendu : « Success. No rows returned » (aucune vérification dans ce Run :
   PostgreSQL refuse de lire une valeur d'enum dans la transaction qui l'ajoute).
2. **New query** (nouvel onglet) → coller `supabase/migration-faceshape-ml-2.sql` → **Run**.
   Résultats attendus :
   - `lignes = 55`, `score_min = -2`, `score_max = 2` ;
   - cas de référence : `wayfarer 1.800`, `carree 1.740`, `rectangulaire 1.730`… jusqu'à
     `ronde -1.320`.
3. (Facultatif) Vérifier tout le reste : exécuter `supabase/seed.sql` puis
   `supabase/tests.sql` ; toutes les lignes doivent avoir `ok = true`.

Nouvelle installation : `schema.sql`, `functions.sql`, `policies.sql`, `seed.sql`
contiennent déjà tout (pas besoin des migrations).

### 4.2 Modèle et règles

`ml/` est la source : `faceshape.tflite`, `labels.txt`, `face_shape_rules.json` sont
copiés dans l'APK à la compilation (tâche `copyMlAssets`, `.tflite` non compressé).
Après une modification des règles JSON, régénérer aussi `face_frame_match` (étape 2
ci-dessus, qui contient les mêmes scores) pour que le serveur calcule comme l'application.

### 4.3 Tester

- Tests unitaires (recommandation, recadrage) : `gradlew :app:testDebugUnitTest`.
- Test d'inférence sur appareil / émulateur : `gradlew :app:connectedDebugAndroidTest`.
- Émulateur : la caméra frontale virtuelle ne montre pas de vrai visage ; utiliser
  **Importer depuis la galerie** avec une photo de face (glisser l'image sur l'émulateur
  pour l'ajouter à la galerie).
