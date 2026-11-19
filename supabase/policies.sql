-- =============================================================================
-- OptiTry — policies.sql : droits, Row Level Security, Storage
-- À exécuter APRÈS functions.sql (les politiques utilisent my_shop_id, can_review…).
--
-- Deux niveaux de protection :
--  1. GRANT : quelles colonnes un rôle peut écrire (ex. un opticien ne peut pas
--     modifier rating_avg ou sales_count, personne ne peut écrire profiles.role
--     ni insérer dans orders directement).
--  2. RLS : quelles LIGNES il peut lire / écrire.
-- Rôles Supabase : anon (non connecté), authenticated (connecté).
-- Note de perf : (select auth.uid()) est évalué une fois par requête, pas par ligne.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Droits sur les tables (on repart de zéro, puis on accorde le strict nécessaire)
-- -----------------------------------------------------------------------------
revoke all on public.profiles, public.shops, public.frames, public.frame_photos,
  public.face_profiles, public.face_frame_match, public.favorites, public.cart_items,
  public.orders, public.order_items, public.reviews, public.public_profiles
  from anon, authenticated;

-- Catalogue public (lisible sans compte)
grant select on public.shops, public.frames, public.frame_photos, public.reviews,
  public.face_frame_match, public.public_profiles to anon, authenticated;

-- Profils : lecture filtrée par RLS ; seuls nom / téléphone / avatar modifiables
-- (le rôle passe exclusivement par la RPC choose_role)
grant select on public.profiles to authenticated;
grant update (full_name, phone, avatar_url) on public.profiles to authenticated;

-- Boutique de l'opticien
grant insert (owner_id, name, description, address, city, phone, opening_hours, lat, lng, logo_path)
  on public.shops to authenticated;
grant update (name, description, address, city, phone, opening_hours, lat, lng, logo_path)
  on public.shops to authenticated;
grant delete on public.shops to authenticated;

-- Montures : compteurs (vues, ventes, notes) non modifiables par l'opticien.
-- Côté Kotlin, utiliser un DTO d'écriture qui ne contient QUE ces colonnes.
grant insert (shop_id, brand, model, description, price, stock, shape, gender, material,
              color, color_hex, lens_width_mm, bridge_width_mm, temple_length_mm,
              model_path, library_model_id, thumbnail_path, is_active)
  on public.frames to authenticated;
grant update (brand, model, description, price, stock, shape, gender, material,
              color, color_hex, lens_width_mm, bridge_width_mm, temple_length_mm,
              model_path, library_model_id, thumbnail_path, is_active)
  on public.frames to authenticated;
grant delete on public.frames to authenticated;

grant insert, update, delete on public.frame_photos to authenticated;

-- Données personnelles du client (RLS : uniquement les siennes)
grant select, insert, update, delete on public.face_profiles, public.favorites,
  public.cart_items to authenticated;

-- Commandes : lecture seule ; création / statut uniquement via les RPC
grant select on public.orders, public.order_items to authenticated;

-- Avis
grant insert (user_id, frame_id, rating, comment) on public.reviews to authenticated;
grant update (rating, comment) on public.reviews to authenticated;
grant delete on public.reviews to authenticated;

-- -----------------------------------------------------------------------------
-- 2. Row Level Security (activée sur TOUTES les tables)
-- -----------------------------------------------------------------------------
alter table public.profiles         enable row level security;
alter table public.shops            enable row level security;
alter table public.frames           enable row level security;
alter table public.frame_photos     enable row level security;
alter table public.face_profiles    enable row level security;
alter table public.face_frame_match enable row level security;
alter table public.favorites        enable row level security;
alter table public.cart_items       enable row level security;
alter table public.orders           enable row level security;
alter table public.order_items      enable row level security;
alter table public.reviews          enable row level security;

-- profiles ---------------------------------------------------------------
create policy "profiles: lire son profil" on public.profiles
  for select to authenticated
  using (id = (select auth.uid()));

-- L'opticien voit nom / téléphone des clients qui ont commandé chez lui
create policy "profiles: l'opticien lit ses clients" on public.profiles
  for select to authenticated
  using (exists (
    select 1 from public.orders o
     where o.client_id = profiles.id
       and o.shop_id = (select public.my_shop_id())
  ));

create policy "profiles: modifier son profil" on public.profiles
  for update to authenticated
  using (id = (select auth.uid()))
  with check (id = (select auth.uid()));

-- shops ------------------------------------------------------------------
create policy "shops: lecture publique" on public.shops
  for select to anon, authenticated
  using (true);

create policy "shops: l'opticien crée SA boutique" on public.shops
  for insert to authenticated
  with check (owner_id = (select auth.uid())
              and (select public.my_role()) = 'opticien');

create policy "shops: l'opticien modifie SA boutique" on public.shops
  for update to authenticated
  using (owner_id = (select auth.uid()))
  with check (owner_id = (select auth.uid()));

create policy "shops: l'opticien supprime SA boutique" on public.shops
  for delete to authenticated
  using (owner_id = (select auth.uid()));

-- frames -----------------------------------------------------------------
-- Visible par tous si active.
create policy "frames: lecture des montures actives" on public.frames
  for select to anon, authenticated
  using (is_active);

-- Montures désactivées : visibles par leur opticien, et par les clients qui
-- les ont achetées (historique des commandes). Politique séparée car anon n'a
-- aucun droit sur order_items (la sous-requête échouerait pour lui).
create policy "frames: inactives visibles par l'opticien et les acheteurs" on public.frames
  for select to authenticated
  using (
    shop_id = (select public.my_shop_id())
    or exists (select 1 from public.order_items oi
                 join public.orders o on o.id = oi.order_id
                where oi.frame_id = frames.id and o.client_id = (select auth.uid()))
  );

-- Insérer exige une boutique : c'est ainsi que « compléter le profil de la
-- boutique avant de publier » est imposé côté base.
create policy "frames: l'opticien publie dans SA boutique" on public.frames
  for insert to authenticated
  with check (shop_id = (select public.my_shop_id()));

create policy "frames: l'opticien modifie SES montures" on public.frames
  for update to authenticated
  using (shop_id = (select public.my_shop_id()))
  with check (shop_id = (select public.my_shop_id()));

-- Échoue (clé étrangère) si la monture a déjà été vendue : l'app propose
-- alors de la désactiver.
create policy "frames: l'opticien supprime SES montures" on public.frames
  for delete to authenticated
  using (shop_id = (select public.my_shop_id()));

-- frame_photos -----------------------------------------------------------
create policy "frame_photos: lecture publique" on public.frame_photos
  for select to anon, authenticated
  using (true);

create policy "frame_photos: l'opticien gère les photos de SES montures" on public.frame_photos
  for all to authenticated
  using (exists (select 1 from public.frames f
                  where f.id = frame_photos.frame_id
                    and f.shop_id = (select public.my_shop_id())))
  with check (exists (select 1 from public.frames f
                       where f.id = frame_photos.frame_id
                         and f.shop_id = (select public.my_shop_id())));

-- face_frame_match (référentiel) ----------------------------------------
create policy "face_frame_match: lecture publique" on public.face_frame_match
  for select to anon, authenticated
  using (true);

-- face_profiles, favorites, cart_items : uniquement ses propres lignes ----
create policy "face_profiles: uniquement le sien" on public.face_profiles
  for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy "favorites: uniquement les siens" on public.favorites
  for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy "cart_items: uniquement son panier" on public.cart_items
  for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

-- orders / order_items : lecture par le client ou par l'opticien concerné ---
-- (aucune politique INSERT / UPDATE / DELETE : seules les RPC écrivent)
create policy "orders: lecture client ou boutique" on public.orders
  for select to authenticated
  using (client_id = (select auth.uid())
         or shop_id = (select public.my_shop_id()));

create policy "order_items: lecture si la commande est visible" on public.order_items
  for select to authenticated
  using (exists (select 1 from public.orders o
                  where o.id = order_items.order_id
                    and (o.client_id = (select auth.uid())
                         or o.shop_id = (select public.my_shop_id()))));

-- reviews ----------------------------------------------------------------
create policy "reviews: lecture publique" on public.reviews
  for select to anon, authenticated
  using (true);

-- Règle métier vérifiée CÔTÉ BASE : achat livré obligatoire
create policy "reviews: noter un article acheté et livré" on public.reviews
  for insert to authenticated
  with check (user_id = (select auth.uid())
              and public.can_review(frame_id));

create policy "reviews: modifier son avis" on public.reviews
  for update to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));

create policy "reviews: supprimer son avis" on public.reviews
  for delete to authenticated
  using (user_id = (select auth.uid()));

-- -----------------------------------------------------------------------------
-- 3. Droits d'exécution des fonctions
-- -----------------------------------------------------------------------------
-- Par défaut, PUBLIC peut exécuter toute fonction : on ferme tout...
revoke execute on all functions in schema public from public, anon, authenticated;

-- ... puis on ouvre uniquement l'API RPC.
grant execute on function
  public.my_shop_id(),
  public.my_role(),
  public.can_review(uuid),
  public.face_shape_label(public.face_shape),
  public.face_frame_score(jsonb, public.frame_shape),
  public.order_transition_allowed(public.order_status, public.order_status, public.delivery_mode)
  to anon, authenticated;

grant execute on function
  public.recommend_frames(uuid, integer),
  public.similar_frames(uuid, integer),
  public.increment_frame_view(uuid)
  to anon, authenticated;

grant execute on function
  public.choose_role(public.user_role),
  public.place_order(public.delivery_mode, text, public.payment_method),
  public.update_order_status(uuid, public.order_status),
  public.cancel_my_order(uuid),
  public.simulate_card_payment(uuid[], boolean),
  public.frames_to_review(),
  public.shop_dashboard()
  to authenticated;

-- apply_order_status, handle_new_user, refresh_frame_rating… restent internes.

-- -----------------------------------------------------------------------------
-- 4. Storage : buckets et politiques
-- Convention de chemins : le 1er dossier est l'id de la boutique
--   shop-logos/{shop_id}/logo.jpg
--   frame-photos/{shop_id}/{frame_id}/{n}.jpg
--   frame-models/{shop_id}/{frame_id}/model.glb (+ thumbnail.png)
-- Lecture publique (buckets publics), écriture réservée au propriétaire.
-- -----------------------------------------------------------------------------
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
  ('shop-logos',   'shop-logos',   true,  2097152, array['image/jpeg', 'image/png', 'image/webp']),
  ('frame-photos', 'frame-photos', true,  5242880, array['image/jpeg', 'image/png', 'image/webp']),
  ('frame-models', 'frame-models', true, 20971520, array['model/gltf-binary', 'application/octet-stream', 'image/png'])
on conflict (id) do update
  set public = excluded.public,
      file_size_limit = excluded.file_size_limit,
      allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "optitry: lecture publique des fichiers" on storage.objects;
drop policy if exists "optitry: l'opticien ajoute ses fichiers" on storage.objects;
drop policy if exists "optitry: l'opticien remplace ses fichiers" on storage.objects;
drop policy if exists "optitry: l'opticien supprime ses fichiers" on storage.objects;

create policy "optitry: lecture publique des fichiers" on storage.objects
  for select to anon, authenticated
  using (bucket_id in ('shop-logos', 'frame-photos', 'frame-models'));

create policy "optitry: l'opticien ajoute ses fichiers" on storage.objects
  for insert to authenticated
  with check (bucket_id in ('shop-logos', 'frame-photos', 'frame-models')
              and (storage.foldername(name))[1] = (select public.my_shop_id())::text);

create policy "optitry: l'opticien remplace ses fichiers" on storage.objects
  for update to authenticated
  using (bucket_id in ('shop-logos', 'frame-photos', 'frame-models')
         and (storage.foldername(name))[1] = (select public.my_shop_id())::text)
  with check (bucket_id in ('shop-logos', 'frame-photos', 'frame-models')
              and (storage.foldername(name))[1] = (select public.my_shop_id())::text);

create policy "optitry: l'opticien supprime ses fichiers" on storage.objects
  for delete to authenticated
  using (bucket_id in ('shop-logos', 'frame-photos', 'frame-models')
         and (storage.foldername(name))[1] = (select public.my_shop_id())::text);
