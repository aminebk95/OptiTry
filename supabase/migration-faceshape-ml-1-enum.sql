-- =============================================================================
-- OptiTry — Migration « forme du visage par IA », ÉTAPE 1 / 2 : enum frame_shape
--
-- À exécuter SEUL, en premier (SQL Editor -> Run), puis l'étape 2.
-- PostgreSQL interdit d'utiliser une valeur d'enum dans la même transaction
-- que son ajout : l'étape 2 (qui utilise ces valeurs) doit être un autre Run.
--
-- Relançable sans erreur (IF NOT EXISTS). Ne rien ajouter d'autre à ce Run.
--
-- Correspondance clés du modèle (ml/face_shape_rules.json) -> enum :
--   rectangle -> rectangulaire   square   -> carree      round    -> ronde
--   oval      -> ovale           cat_eye  -> papillon    aviator  -> aviateur
--   wayfarer  -> wayfarer        browline -> browline    (nouvelle)
--   geometric -> geometrique (nouvelle)   oversized -> oversize (nouvelle)
--   rimless   -> sans_monture (nouvelle)
-- =============================================================================

alter type public.frame_shape add value if not exists 'browline';
alter type public.frame_shape add value if not exists 'geometrique';
alter type public.frame_shape add value if not exists 'oversize';
alter type public.frame_shape add value if not exists 'sans_monture';

-- PAS de vérification ici : lire les nouvelles valeurs dans le même Run est
-- interdit (« unsafe use of new value »). Résultat attendu : « Success. No
-- rows returned ». La vérification se fait au début de l'étape 2.
