-- =============================================================================
-- OptiTry — Migration « forme du visage par IA », ÉTAPE 2 / 2
--
-- À exécuter APRÈS l'étape 1 (migration-faceshape-ml-1-enum.sql), dans un
-- AUTRE Run du SQL Editor. Tout le script est relançable sans erreur.
--
--  1. face_profiles.probabilities (probabilités du modèle ; jamais de photo)
--  2. face_frame_match : scores BRUTS des règles (-2 à 2, 0 et négatifs compris)
--  3. RLS : chaque client lit / écrit uniquement SA ligne de face_profiles
--  4. face_frame_score + recommend_frames (même calcul que l'application)
--  5. Données de démo : formes de monture variées, probabilités des profils
-- =============================================================================

-- Garde-fou : l'étape 1 doit avoir été exécutée (sinon arrêt, rien n'est modifié).
do $$
begin
  if not exists (select 1 from pg_enum e join pg_type t on t.oid = e.enumtypid
                  where t.typname = 'frame_shape' and e.enumlabel = 'sans_monture') then
    raise exception 'Exécutez d''abord migration-faceshape-ml-1-enum.sql (étape 1), puis relancez ce script.';
  end if;
end $$;

begin;

-- 1. Probabilités du modèle --------------------------------------------------
alter table public.face_profiles add column if not exists probabilities jsonb;
alter table public.face_profiles drop constraint if exists face_profiles_probabilities_check;
alter table public.face_profiles add constraint face_profiles_probabilities_check
  check (probabilities is null or jsonb_typeof(probabilities) = 'object');
comment on column public.face_profiles.probabilities is
  'Probabilités du modèle IA, clés = valeurs de face_shape. NULL = analyse heuristique.';

-- 2. Scores bruts ------------------------------------------------------------
alter table public.face_frame_match drop constraint if exists face_frame_match_weight_check;
alter table public.face_frame_match add constraint face_frame_match_weight_check
  check (weight between -2 and 2);
comment on column public.face_frame_match.weight is
  'Score brut des règles (ml/face_shape_rules.json) : -2 à éviter, 0 neutre, 2 idéal.';

delete from public.face_frame_match;
insert into public.face_frame_match (face_shape, frame_shape, weight) values
  -- Cœur (Heart) : Réduire la largeur du haut du visage et équilibrer le bas.
  ('coeur', 'rectangulaire', 1), ('coeur', 'carree', 0), ('coeur', 'ronde', 2), ('coeur', 'ovale', 2),
  ('coeur', 'papillon', -2), ('coeur', 'aviateur', 2), ('coeur', 'browline', -2), ('coeur', 'wayfarer', 1),
  ('coeur', 'geometrique', -1), ('coeur', 'oversize', -1), ('coeur', 'sans_monture', 2),
  -- Allongé (Oblong) : Raccourcir visuellement le visage et ajouter de la largeur.
  ('rectangulaire', 'rectangulaire', 0), ('rectangulaire', 'carree', 2), ('rectangulaire', 'ronde', 1), ('rectangulaire', 'ovale', -1),
  ('rectangulaire', 'papillon', 0), ('rectangulaire', 'aviateur', 1), ('rectangulaire', 'browline', 2), ('rectangulaire', 'wayfarer', 1),
  ('rectangulaire', 'geometrique', 1), ('rectangulaire', 'oversize', 2), ('rectangulaire', 'sans_monture', -2),
  -- Ovale (Oval) : Conserver l'équilibre naturel : presque toutes les formes conviennent.
  ('ovale', 'rectangulaire', 2), ('ovale', 'carree', 2), ('ovale', 'ronde', 1), ('ovale', 'ovale', 1),
  ('ovale', 'papillon', 1), ('ovale', 'aviateur', 2), ('ovale', 'browline', 1), ('ovale', 'wayfarer', 2),
  ('ovale', 'geometrique', 1), ('ovale', 'oversize', 0), ('ovale', 'sans_monture', 1),
  -- Rond (Round) : Structurer et allonger le visage avec des lignes droites.
  ('ronde', 'rectangulaire', 2), ('ronde', 'carree', 2), ('ronde', 'ronde', -2), ('ronde', 'ovale', -1),
  ('ronde', 'papillon', 1), ('ronde', 'aviateur', 0), ('ronde', 'browline', 1), ('ronde', 'wayfarer', 2),
  ('ronde', 'geometrique', 2), ('ronde', 'oversize', 0), ('ronde', 'sans_monture', -1),
  -- Carré (Square) : Adoucir les angles avec des courbes.
  ('carree', 'rectangulaire', -2), ('carree', 'carree', -2), ('carree', 'ronde', 2), ('carree', 'ovale', 2),
  ('carree', 'papillon', 2), ('carree', 'aviateur', 1), ('carree', 'browline', 0), ('carree', 'wayfarer', -1),
  ('carree', 'geometrique', -2), ('carree', 'oversize', 0), ('carree', 'sans_monture', 1);

-- 3. RLS (réaffirmée) --------------------------------------------------------
alter table public.face_profiles    enable row level security;
alter table public.face_frame_match enable row level security;

drop policy if exists "face_profiles: uniquement le sien" on public.face_profiles;
create policy "face_profiles: uniquement le sien" on public.face_profiles
  for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

drop policy if exists "face_frame_match: lecture publique" on public.face_frame_match;
create policy "face_frame_match: lecture publique" on public.face_frame_match
  for select to anon, authenticated
  using (true);

revoke all on public.face_profiles from anon;
grant select, insert, update, delete on public.face_profiles to authenticated;
grant select on public.face_frame_match to anon, authenticated;

-- 4. Fonctions ---------------------------------------------------------------
-- Score d'une forme de monture pour un visage, IDENTIQUE à
-- FaceShapeRecommender.frameScores (app) et à ml/optitry_recommender.py :
--   score = Σ_forme (p[forme] / Σ p) × face_frame_match.weight (absent = 0),
--   arrondi à 3 décimales, de -2 (à éviter) à 2 (idéal).
-- p_probs : {"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, ...}
-- (clés = valeurs de l'enum face_shape ; les autres clés sont ignorées).
create or replace function public.face_frame_score(p_probs jsonb, p_frame_shape public.frame_shape)
returns numeric
language sql
stable
security invoker
set search_path = ''
as $$
  with probs as (
    select e.key, e.value::numeric as p
      from jsonb_each_text(coalesce(p_probs, '{}'::jsonb)) e
     where e.key in ('coeur', 'rectangulaire', 'ovale', 'ronde', 'carree')
  ),
  total as (select sum(p) as t from probs)
  select coalesce(round(sum(pr.p / nullif((select t from total), 0) * coalesce(m.weight, 0)::numeric), 3), 0)
    from probs pr
    left join public.face_frame_match m
      on m.face_shape::text = pr.key and m.frame_shape = p_frame_shape;
$$;

-- Recommandations personnalisées, calculées côté serveur et explicables.
--
-- score = (wF·forme + wP·préférences + wQ·qualité) / (wF + wP + wQ)
--   forme        : face_frame_score (de -2 à 2, probabilités du modèle ; à
--                  défaut 100 % sur la forme enregistrée), ramené à 0..1 par
--                  (s + 2) / 4 ; wF = 0.45 si le client a une forme, sinon 0
--   préférences  : 0.4·marque + 0.3·couleur + 0.3·prix, d'après ses favoris et
--                  achats ; wP = 0.30 s'il en a, sinon 0
--   qualité      : 0.7·note bayésienne normalisée + 0.3·popularité ; wQ = 0.25
--     note bayésienne = (C·m + n·moyenne) / (C + n), C = 5, m = moyenne globale
--     -> un article avec un seul avis 5/5 n'écrase pas un 4,6/5 sur 40 avis
--     popularité = ln(1 + ventes + vues/10) / max sur le catalogue
-- Exclus : articles inactifs, hors stock, déjà achetés.
-- Sans forme ni historique : seule la qualité compte (mieux notés + populaires).
--
-- SECURITY INVOKER : les données personnelles sont lues sous RLS, un client ne
-- peut donc pas obtenir les recommandations (et indirectement la forme du
-- visage) d'un autre utilisateur.
create or replace function public.recommend_frames(
  p_user_id uuid default auth.uid(),
  p_limit   integer default 20
)
returns table (
  id               uuid,
  shop_id          uuid,
  brand            text,
  model            text,
  price            numeric,
  shape            public.frame_shape,
  color            text,
  thumbnail_path   text,
  rating_avg       numeric,
  rating_count     integer,
  score            numeric,
  face_score       numeric,
  preference_score numeric,
  quality_score    numeric,
  reasons          text[]
)
language sql
stable
security invoker
set search_path = ''
as $$
with
face as (
  select fp.shape,
         coalesce(fp.probabilities, jsonb_build_object(fp.shape::text, 1)) as probs
    from public.face_profiles fp where fp.user_id = p_user_id
),
bought as (
  select oi.frame_id
    from public.orders o
    join public.order_items oi on oi.order_id = o.id
   where o.client_id = p_user_id and o.status <> 'ANNULEE'
),
-- articles « aimés » : favoris + achats
liked as (
  select f.id, f.brand, f.color, f.price
    from public.favorites fav join public.frames f on f.id = fav.frame_id
   where fav.user_id = p_user_id
  union
  select f.id, f.brand, f.color, f.price
    from bought b join public.frames f on f.id = b.frame_id
),
liked_stats as (
  select count(*) as n,
         percentile_cont(0.5) within group (order by price) as median_price
    from liked
),
global_stats as (
  select coalesce(avg(r.rating), 3.5)::numeric as m from public.reviews r
),
max_pop as (
  select greatest(max(ln(1 + f.sales_count + f.view_count / 10.0)), 1e-9) as v
    from public.frames f where f.is_active
),
candidates as (
  select f.*,
    coalesce((select public.face_frame_score(face.probs, f.shape) from face), 0) as s_face,
    (select count(*) from liked l where l.brand = f.brand)::numeric
      / greatest((select n from liked_stats), 1) as brand_share,
    (select count(*) from liked l where l.color <> '' and l.color = f.color)::numeric
      / greatest((select n from liked_stats), 1) as color_share,
    coalesce(greatest(0, 1 - abs(f.price - (select median_price from liked_stats)::numeric)
                             / nullif((select median_price from liked_stats)::numeric, 0)), 0) as price_fit,
    ((5 * (select m from global_stats) + f.rating_count * f.rating_avg) / (5 + f.rating_count)) as bayes,
    ln(1 + f.sales_count + f.view_count / 10.0) / (select v from max_pop) as pop
  from public.frames f
  where f.is_active
    and f.stock > 0
    and f.id not in (select b.frame_id from bought b)
),
scored as (
  select c.*,
    (c.s_face + 2) / 4 as s_face_norm,
    (0.4 * least(c.brand_share * 2, 1) + 0.3 * least(c.color_share * 2, 1) + 0.3 * c.price_fit) as s_pref,
    (0.7 * (c.bayes - 1) / 4 + 0.3 * c.pop) as s_quality,
    case when exists (select 1 from face) then 0.45 else 0 end as w_face,
    case when (select n from liked_stats) > 0 then 0.30 else 0 end as w_pref
  from candidates c
)
select s.id, s.shop_id, s.brand, s.model, s.price, s.shape, s.color, s.thumbnail_path,
       s.rating_avg, s.rating_count,
       round((s.w_face * s.s_face_norm + s.w_pref * s.s_pref + 0.25 * s.s_quality)
             / (s.w_face + s.w_pref + 0.25), 4) as score,
       round(s.s_face, 4), round(s.s_pref, 4), round(s.s_quality, 4),
       coalesce(nullif(array_remove(array[
         case when s.w_face > 0 and s.s_face >= 1.5
              then 'Idéale pour votre visage ' || public.face_shape_label((select shape from face))
              when s.w_face > 0 and s.s_face >= 1
              then 'Recommandée pour votre visage ' || public.face_shape_label((select shape from face)) end,
         case when s.w_pref > 0 and s.brand_share > 0
              then 'Dans le style de vos favoris (' || s.brand || ')'
              when s.w_pref > 0 and s.color_share > 0
              then 'Une couleur que vous aimez' end,
         case when s.rating_count >= 3 and s.bayes >= 4
              then 'Très bien notée (' || replace(to_char(s.rating_avg, 'FM0.0'), '.', ',') || '/5)' end,
         case when s.pop >= 0.6 then 'Populaire' end,
         case when s.created_at > now() - interval '14 days' then 'Nouveauté' end
       ], null), '{}'), array['Sélection OptiTry']) as reasons
from scored s
order by score desc, s.rating_count desc, s.created_at desc
limit greatest(p_limit, 1);
$$;

revoke execute on function public.face_frame_score(jsonb, public.frame_shape) from public;
grant execute on function public.face_frame_score(jsonb, public.frame_shape) to anon, authenticated;

-- 5. Démo --------------------------------------------------------------------
update public.frames set shape = 'sans_monture' where id = 'f0000000-0000-4000-8000-000000000004';
update public.frames set shape = 'browline' where id = 'f0000000-0000-4000-8000-000000000005';
update public.frames set shape = 'papillon' where id = 'f0000000-0000-4000-8000-000000000006';
update public.frames set shape = 'ovale' where id = 'f0000000-0000-4000-8000-000000000008';
update public.frames set shape = 'ronde' where id = 'f0000000-0000-4000-8000-000000000009';
update public.frames set shape = 'oversize' where id = 'f0000000-0000-4000-8000-000000000011';
update public.frames set shape = 'geometrique' where id = 'f0000000-0000-4000-8000-000000000012';
update public.frames set shape = 'ronde' where id = 'f0000000-0000-4000-8000-000000000016';
update public.frames set shape = 'sans_monture' where id = 'f0000000-0000-4000-8000-000000000018';
update public.frames set shape = 'papillon' where id = 'f0000000-0000-4000-8000-000000000019';

update public.face_profiles
   set probabilities = '{"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, "ronde": 0.80, "carree": 0.05}',
       confidence = 0.80
 where user_id = 'c0000000-0000-4000-8000-000000000001';
update public.face_profiles
   set probabilities = '{"coeur": 0.04, "rectangulaire": 0.08, "ovale": 0.12, "ronde": 0.04, "carree": 0.72}',
       confidence = 0.72
 where user_id = 'c0000000-0000-4000-8000-000000000002';

commit;

-- Vérifications --------------------------------------------------------------
-- a) 55 lignes, dont des scores négatifs :
select count(*) as lignes, min(weight) as score_min, max(weight) as score_max from public.face_frame_match;
-- b) cas de référence n° 1 (rond 80 %), même ordre que l'application :
--    wayfarer 1.800, carree 1.740, rectangulaire 1.730, geometrique 1.590,
--    papillon 0.940, browline 0.880, aviateur 0.330, oversize 0.010,
--    ovale -0.560, sans_monture -0.630, ronde -1.320
select s.shape, public.face_frame_score(
         '{"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, "ronde": 0.80, "carree": 0.05}', s.shape) as score
  from unnest(enum_range(null::public.frame_shape)) s(shape)
 order by score desc;
