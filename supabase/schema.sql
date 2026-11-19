-- =============================================================================
-- OptiTry — schema.sql : types, tables, contraintes, index
-- Ordre d'exécution : schema.sql -> functions.sql -> policies.sql -> seed.sql
-- Ré-exécutable : le schéma OptiTry est d'abord supprimé (voir README).
-- =============================================================================

-- Nettoyage (ATTENTION : supprime toutes les données OptiTry)
drop table if exists public.reviews, public.order_items, public.orders,
  public.cart_items, public.favorites, public.face_profiles, public.frame_photos,
  public.frames, public.shops, public.face_frame_match, public.profiles cascade;
drop view if exists public.public_profiles;
drop type if exists public.user_role, public.frame_shape, public.frame_gender,
  public.face_shape, public.order_status, public.delivery_mode,
  public.payment_method, public.payment_status cascade;

-- Recherche approximative par marque / modèle (index trigramme)
create extension if not exists pg_trgm with schema extensions;

-- -----------------------------------------------------------------------------
-- Types énumérés
-- -----------------------------------------------------------------------------
create type public.user_role as enum ('client', 'opticien', 'admin');

-- Clés du modèle IA (ml/face_shape_rules.json) : rectangle, square, round,
-- oval, cat_eye (= papillon), aviator, wayfarer, browline, geometric
-- (= geometrique), oversized (= oversize), rimless (= sans_monture).
create type public.frame_shape as enum
  ('rectangulaire', 'carree', 'ronde', 'ovale', 'aviateur', 'papillon', 'wayfarer',
   'browline', 'geometrique', 'oversize', 'sans_monture');

create type public.frame_gender as enum ('homme', 'femme', 'unisexe', 'enfant');

-- « rectangulaire » = visage long
create type public.face_shape as enum
  ('ovale', 'ronde', 'carree', 'rectangulaire', 'coeur', 'diamant');

create type public.order_status as enum
  ('EN_ATTENTE', 'CONFIRMEE', 'PRETE', 'EXPEDIEE', 'LIVREE', 'ANNULEE');

create type public.delivery_mode as enum ('RETRAIT', 'LIVRAISON');

create type public.payment_method as enum ('A_LA_LIVRAISON', 'CARTE_SIMULEE');

create type public.payment_status as enum ('EN_ATTENTE', 'PAYE', 'ECHEC', 'REMBOURSE');

-- -----------------------------------------------------------------------------
-- Profils (1 ligne par compte auth.users, créée par trigger)
-- -----------------------------------------------------------------------------
create table public.profiles (
  id          uuid primary key references auth.users (id) on delete cascade,
  -- NULL tant que l'utilisateur n'a pas choisi ; figé ensuite (cf. functions.sql)
  role        public.user_role,
  full_name   text not null default '' check (char_length(full_name) <= 100),
  phone       text check (char_length(phone) <= 30),
  -- URL complète (photo Google) ou URL publique Storage
  avatar_url  text,
  created_at  timestamptz not null default now()
);

-- Infos publiques seulement (affichage des auteurs d'avis) : pas de téléphone.
-- Vue sans security_invoker : elle lit profiles avec les droits de son
-- propriétaire, ce qui est voulu ici car elle n'expose que nom + avatar.
create view public.public_profiles as
  select id, full_name, avatar_url from public.profiles;

-- -----------------------------------------------------------------------------
-- Boutiques (une par opticien)
-- -----------------------------------------------------------------------------
create table public.shops (
  id             uuid primary key default gen_random_uuid(),
  owner_id       uuid not null unique references public.profiles (id) on delete cascade,
  name           text not null check (char_length(trim(name)) between 2 and 80),
  description    text check (char_length(description) <= 1000),
  address        text not null check (char_length(trim(address)) >= 3),
  city           text not null check (char_length(trim(city)) >= 2),
  phone          text not null check (char_length(trim(phone)) >= 6),
  opening_hours  text not null default '',
  lat            double precision check (lat between -90 and 90),
  lng            double precision check (lng between -180 and 180),
  logo_path      text,
  created_at     timestamptz not null default now(),
  updated_at     timestamptz not null default now(),
  -- coordonnées : les deux ou aucune
  constraint shops_coords_ck check ((lat is null) = (lng is null))
);
create index shops_city_idx on public.shops (city);

-- -----------------------------------------------------------------------------
-- Montures (articles)
-- -----------------------------------------------------------------------------
create table public.frames (
  id                uuid primary key default gen_random_uuid(),
  shop_id           uuid not null references public.shops (id) on delete cascade,
  brand             text not null check (char_length(trim(brand)) between 1 and 60),
  model             text not null check (char_length(trim(model)) between 1 and 80),
  description       text check (char_length(description) <= 2000),
  price             numeric(10, 3) not null check (price > 0),          -- en TND
  stock             integer not null default 0 check (stock >= 0),
  shape             public.frame_shape not null,
  gender            public.frame_gender not null default 'unisexe',
  material          text not null default '' check (char_length(material) <= 40),
  color             text not null default '' check (char_length(color) <= 40),
  color_hex         text check (color_hex ~ '^#[0-9A-Fa-f]{6}$'),
  lens_width_mm     smallint check (lens_width_mm between 30 and 80),
  bridge_width_mm   smallint check (bridge_width_mm between 10 and 30),
  temple_length_mm  smallint check (temple_length_mm between 100 and 170),
  -- Modèle 3D : soit un .glb numérisé (bucket frame-models), soit un modèle
  -- de la bibliothèque du module tryon (id de catalog.json), soit rien.
  model_path        text,
  library_model_id  text,
  thumbnail_path    text,                                -- bucket frame-photos
  is_active         boolean not null default true,
  -- Compteurs maintenus côté serveur (non modifiables par l'opticien)
  view_count        integer not null default 0 check (view_count >= 0),
  sales_count       integer not null default 0 check (sales_count >= 0),
  rating_avg        numeric(3, 2) not null default 0,
  rating_count      integer not null default 0,
  created_at        timestamptz not null default now(),
  updated_at        timestamptz not null default now(),
  constraint frames_one_model_ck check (num_nonnulls(model_path, library_model_id) <= 1)
);
create index frames_shop_idx on public.frames (shop_id);
create index frames_active_shape_idx on public.frames (is_active, shape);
create index frames_brand_idx on public.frames (brand);
create index frames_price_idx on public.frames (price);
create index frames_created_idx on public.frames (created_at desc);
create index frames_search_idx on public.frames
  using gin ((brand || ' ' || model) extensions.gin_trgm_ops);

create table public.frame_photos (
  id         uuid primary key default gen_random_uuid(),
  frame_id   uuid not null references public.frames (id) on delete cascade,
  path       text not null,                            -- bucket frame-photos
  position   smallint not null default 0 check (position >= 0),
  created_at timestamptz not null default now(),
  unique (frame_id, position)
);

-- -----------------------------------------------------------------------------
-- Forme du visage (dernier résultat d'analyse par client)
-- -----------------------------------------------------------------------------
create table public.face_profiles (
  user_id     uuid primary key default auth.uid() references public.profiles (id) on delete cascade,
  shape       public.face_shape not null,
  confidence  real not null check (confidence between 0 and 1),
  measures    jsonb not null default '{}'::jsonb,
  -- Probabilités du modèle IA, clés = valeurs de face_shape (« coeur »…).
  -- NULL pour une analyse heuristique. Jamais de photo en base.
  probabilities jsonb check (probabilities is null or jsonb_typeof(probabilities) = 'object'),
  created_at  timestamptz not null default now()
);

-- Table de correspondance forme du visage -> forme de monture (recommandations)
-- weight : score BRUT des règles du modèle (ml/face_shape_rules.json), de -2
-- (à éviter) à 2 (idéal), 0 = neutre. Règle du contraste des opticiens :
-- la monture compense la forme du visage. Combiné aux probabilités du modèle
-- par public.face_frame_score (même calcul que l'application).
create table public.face_frame_match (
  face_shape   public.face_shape not null,
  frame_shape  public.frame_shape not null,
  weight       real not null,
  constraint face_frame_match_weight_check check (weight between -2 and 2),
  primary key (face_shape, frame_shape)
);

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

-- -----------------------------------------------------------------------------
-- Favoris et panier
-- -----------------------------------------------------------------------------
create table public.favorites (
  user_id     uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  frame_id    uuid not null references public.frames (id) on delete cascade,
  created_at  timestamptz not null default now(),
  primary key (user_id, frame_id)
);
create index favorites_frame_idx on public.favorites (frame_id);

create table public.cart_items (
  user_id     uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  frame_id    uuid not null references public.frames (id) on delete cascade,
  quantity    integer not null default 1 check (quantity between 1 and 10),
  added_at    timestamptz not null default now(),
  primary key (user_id, frame_id)
);

-- -----------------------------------------------------------------------------
-- Commandes (une par boutique ; créées UNIQUEMENT par place_order)
-- -----------------------------------------------------------------------------
create table public.orders (
  id                uuid primary key default gen_random_uuid(),
  client_id         uuid not null references public.profiles (id) on delete restrict,
  shop_id           uuid not null references public.shops (id) on delete restrict,
  status            public.order_status not null default 'EN_ATTENTE',
  delivery_mode     public.delivery_mode not null,
  delivery_address  text,
  payment_method    public.payment_method not null,
  payment_status    public.payment_status not null default 'EN_ATTENTE',
  total             numeric(12, 3) not null default 0 check (total >= 0),
  created_at        timestamptz not null default now(),
  updated_at        timestamptz not null default now(),
  confirmed_at      timestamptz,
  ready_at          timestamptz,
  shipped_at        timestamptz,
  delivered_at      timestamptz,
  cancelled_at      timestamptz,
  constraint orders_address_ck check (
    delivery_mode = 'RETRAIT' or char_length(trim(coalesce(delivery_address, ''))) >= 5),
  -- cohérence statut / mode de réception
  constraint orders_status_mode_ck check (
    not (status = 'PRETE' and delivery_mode = 'LIVRAISON')
    and not (status = 'EXPEDIEE' and delivery_mode = 'RETRAIT'))
);
create index orders_client_idx on public.orders (client_id, created_at desc);
create index orders_shop_idx on public.orders (shop_id, status);

create table public.order_items (
  order_id    uuid not null references public.orders (id) on delete cascade,
  -- RESTRICT : une monture vendue est désactivée, jamais supprimée
  frame_id    uuid not null references public.frames (id) on delete restrict,
  quantity    integer not null check (quantity > 0),
  unit_price  numeric(10, 3) not null check (unit_price >= 0),   -- prix au moment de l'achat
  primary key (order_id, frame_id)
);
create index order_items_frame_idx on public.order_items (frame_id);

-- -----------------------------------------------------------------------------
-- Avis (un par client et par article ; modifiable)
-- -----------------------------------------------------------------------------
create table public.reviews (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  frame_id    uuid not null references public.frames (id) on delete cascade,
  rating      smallint not null check (rating between 1 and 5),
  comment     text check (char_length(comment) <= 1000),
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  unique (user_id, frame_id)
);
create index reviews_frame_idx on public.reviews (frame_id, created_at desc);
