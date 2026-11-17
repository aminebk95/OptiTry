# Base de données OptiTry (Supabase)

| Fichier | Contenu |
|---|---|
| `schema.sql` | Types énumérés, tables, contraintes, index, table de correspondance visage ↔ monture |
| `functions.sql` | Triggers (profil auto, rôle figé, notes moyennes) et RPC (`choose_role`, `place_order`, `update_order_status`, `cancel_my_order`, `simulate_card_payment`, `can_review`, `frames_to_review`, `increment_frame_view`, `recommend_frames`, `similar_frames`, `shop_dashboard`) |
| `policies.sql` | Droits par colonne, Row Level Security sur toutes les tables, buckets Storage et leurs politiques |
| `seed.sql` | Démo : 3 opticiens, 4 clients, 20 montures, 9 commandes, 8 avis, favoris, paniers |
| `tests.sql` | ~50 vérifications automatiques des règles côté base (affiche OK / ÉCHEC) |

## 1. Créer le projet Supabase

1. https://supabase.com → **New project** (région : *Central EU (Frankfurt)*, la plus proche de la Tunisie).
   Notez le mot de passe de la base.
2. **Authentication → Sign In / Providers → Email** : pour le développement, désactivez
   **Confirm email** (sinon chaque inscription de test exige un clic dans un email).

## 2. Exécuter les scripts (dans cet ordre)

Dans **SQL Editor → New query**, pour chaque fichier : ouvrir le fichier dans un éditeur,
tout copier, coller, puis **Run**.

1. `schema.sql`
2. `functions.sql`
3. `policies.sql`
4. `seed.sql` → doit afficher `comptes 7 | boutiques 3 | montures 20 | commandes 9 | avis 8`
5. `tests.sql` → tableau de résultats : **toutes les lignes doivent avoir `ok = true`**
   (les éventuels échecs s'affichent en premier, avec le message d'erreur dans `detail`).
6. Ré-exécuter `seed.sql` (les tests modifient les données de démo).

`schema.sql` commence par supprimer les tables OptiTry : toute la séquence est
ré-exécutable à volonté (mais efface les données).

> Si l'éditeur signale « destructive operation », c'est à cause des `drop` / `delete` :
> confirmez.

## 3. Vérifications visuelles

- **Table Editor** : les tables `profiles`, `shops`, `frames`… sont remplies ; chaque table
  affiche le badge **RLS enabled**.
- **Storage** : trois buckets publics `shop-logos`, `frame-photos`, `frame-models`.
- **Authentication → Users** : 7 comptes `@demo.optitry.tn`.
- Une requête de recommandation, pour voir les scores et leurs raisons :
  ```sql
  select brand, model, shape, score, face_score, preference_score, quality_score, reasons
  from recommend_frames('c0000000-0000-4000-8000-000000000001', 10);
  ```
  (depuis le SQL Editor, vous êtes administrateur : la RLS ne s'applique pas.)

## 4. Clés pour l'application Android

**Project Settings → API** (ou **Data API**) : copiez *Project URL* et la clé *anon public*
dans `local.properties` (jamais commité) :

```properties
SUPABASE_URL=https://xxxxxxxx.supabase.co
SUPABASE_ANON_KEY=eyJhbGciOi...
```

La clé `service_role` ne doit **jamais** aller dans l'application.

## Comptes de démo

Mot de passe commun : `OptiTry2026!`

| Email | Rôle | Particularité |
|---|---|---|
| opticien1@demo.optitry.tn | opticien | Optique Carthage (Tunis) |
| opticien2@demo.optitry.tn | opticien | Vision Sahel (Sousse) |
| opticien3@demo.optitry.tn | opticien | Optique Ribat (Monastir) |
| client1@demo.optitry.tn | client | visage rond, panier sur 2 boutiques |
| client2@demo.optitry.tn | client | visage carré |
| client3@demo.optitry.tn | client | sans analyse du visage |
| client4@demo.optitry.tn | client | sans analyse du visage |

## Codes d'erreur renvoyés par les RPC

Le message commence par un code, que l'application traduit en français :
`NON_AUTHENTIFIE`, `ROLE_INVALIDE`, `ROLE_DEJA_DEFINI`, `ROLE_CLIENT_REQUIS`,
`ROLE_OPTICIEN_REQUIS`, `PANIER_VIDE`, `ADRESSE_REQUISE`, `ARTICLE_INDISPONIBLE`,
`STOCK_INSUFFISANT`, `COMMANDE_INTROUVABLE`, `ACCES_REFUSE`, `TRANSITION_INTERDITE`.

## Photos de démonstration (facultatif, une fois)

Les montures de démo ont des photos rendues à partir de leurs modèles 3D
(`demo-photos/`, décision D27). Pour les mettre en ligne, après `seed.sql` :

```bash
node supabase/upload-demo-photos.mjs     # depuis la racine du projet
```

puis relancer `seed.sql`. Le script se connecte comme les opticiens de démo et
n'utilise que la clé publique de `local.properties`. Pour refaire les rendus
(nouveau modèle ou nouvelle couleur) : `cd tryon && npm run demo-photos`.
