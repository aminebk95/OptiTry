-- =============================================================================
-- OptiTry — functions.sql : triggers et fonctions RPC
-- À exécuter APRÈS schema.sql.
--
-- Conventions :
--  - Les fonctions SECURITY DEFINER fixent search_path = '' et qualifient tout
--    (public.xxx) : protection contre le détournement de search_path.
--  - Les erreurs métier sont levées avec un CODE en tête du message
--    (ex. 'STOCK_INSUFFISANT: ...'), interprété par l'application Kotlin.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- Utilitaires
-- -----------------------------------------------------------------------------

-- Met à jour updated_at à chaque modification
create or replace function public.set_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.updated_at := now();
  return new;
end;
$$;

create trigger shops_updated_at before update on public.shops
  for each row execute function public.set_updated_at();
create trigger frames_updated_at before update on public.frames
  for each row execute function public.set_updated_at();
create trigger orders_updated_at before update on public.orders
  for each row execute function public.set_updated_at();
create trigger reviews_updated_at before update on public.reviews
  for each row execute function public.set_updated_at();

-- Identifiant de la boutique de l'utilisateur connecté (NULL sinon).
-- SECURITY DEFINER : utilisable dans les politiques RLS sans récursion.
create or replace function public.my_shop_id()
returns uuid
language sql
stable
security definer
set search_path = ''
as $$
  select id from public.shops where owner_id = auth.uid();
$$;

create or replace function public.my_role()
returns public.user_role
language sql
stable
security definer
set search_path = ''
as $$
  select role from public.profiles where id = auth.uid();
$$;

-- -----------------------------------------------------------------------------
-- Profils et rôles
-- -----------------------------------------------------------------------------

-- Crée le profil à l'inscription (email ou Google). Le rôle reste NULL :
-- l'application affiche alors l'écran « Je suis client / opticien ».
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  insert into public.profiles (id, full_name, avatar_url)
  values (
    new.id,
    coalesce(
      nullif(new.raw_user_meta_data ->> 'full_name', ''),
      nullif(new.raw_user_meta_data ->> 'name', ''),
      split_part(coalesce(new.email, ''), '@', 1)
    ),
    coalesce(new.raw_user_meta_data ->> 'avatar_url', new.raw_user_meta_data ->> 'picture')
  );
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- Photo du compte Google, aussi pour un compte EXISTANT (créé par e-mail) qui se
-- connecte plus tard avec Google : Supabase met alors à jour raw_user_meta_data.
-- La photo n'est remplacée que si le profil n'en a pas, ou s'il avait l'ancienne
-- photo Google (Google change parfois l'URL).
create or replace function public.sync_profile_avatar()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_new text := coalesce(new.raw_user_meta_data ->> 'avatar_url', new.raw_user_meta_data ->> 'picture');
  v_old text := coalesce(old.raw_user_meta_data ->> 'avatar_url', old.raw_user_meta_data ->> 'picture');
begin
  if v_new is not null and v_new is distinct from v_old then
    update public.profiles p
       set avatar_url = v_new
     where p.id = new.id
       and (p.avatar_url is null or p.avatar_url = v_old);
  end if;
  return new;
end;
$$;

drop trigger if exists on_auth_user_updated on auth.users;
create trigger on_auth_user_updated
  after update of raw_user_meta_data on auth.users
  for each row execute function public.sync_profile_avatar();

-- Choix du rôle, une seule fois. 'admin' ne peut pas être choisi.
create or replace function public.choose_role(p_role public.user_role)
returns public.profiles
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_profile public.profiles;
begin
  if auth.uid() is null then
    raise exception 'NON_AUTHENTIFIE: connexion requise';
  end if;
  if p_role not in ('client', 'opticien') then
    raise exception 'ROLE_INVALIDE: % ne peut pas être choisi', p_role;
  end if;

  update public.profiles
     set role = p_role
   where id = auth.uid() and role is null
  returning * into v_profile;

  if not found then
    raise exception 'ROLE_DEJA_DEFINI: le rôle ne peut plus être modifié';
  end if;
  return v_profile;
end;
$$;

-- Garde-fou : un rôle déjà défini ne change plus, sauf depuis le tableau de
-- bord Supabase (auth.uid() NULL = SQL editor / service_role = administrateur).
create or replace function public.prevent_role_change()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  if auth.uid() is not null
     and new.role is distinct from old.role
     and (old.role is not null or new.role = 'admin') then
    raise exception 'ROLE_DEJA_DEFINI: le rôle ne peut plus être modifié';
  end if;
  return new;
end;
$$;

create trigger profiles_role_guard before update of role on public.profiles
  for each row execute function public.prevent_role_change();

-- Seul un opticien peut posséder une boutique
create or replace function public.check_shop_owner_role()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if (select role from public.profiles where id = new.owner_id) is distinct from 'opticien' then
    raise exception 'ROLE_OPTICIEN_REQUIS: seul un opticien peut créer une boutique';
  end if;
  return new;
end;
$$;

create trigger shops_owner_role before insert or update of owner_id on public.shops
  for each row execute function public.check_shop_owner_role();

-- -----------------------------------------------------------------------------
-- Commandes
-- -----------------------------------------------------------------------------

-- Valide le panier du client connecté, ATOMIQUEMENT (toute la fonction
-- s'exécute dans la transaction de l'appel RPC : en cas d'erreur, rien n'est
-- écrit). Une commande est créée par boutique présente dans le panier.
create or replace function public.place_order(
  p_delivery_mode    public.delivery_mode,
  p_delivery_address text,
  p_payment_method   public.payment_method
)
returns setof public.orders
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid   uuid := auth.uid();
  v_line  record;
  v_shop  uuid;
  v_order public.orders;
begin
  if v_uid is null then
    raise exception 'NON_AUTHENTIFIE: connexion requise';
  end if;
  if public.my_role() is distinct from 'client' then
    raise exception 'ROLE_CLIENT_REQUIS: seul un client peut commander';
  end if;
  if p_delivery_mode = 'LIVRAISON'
     and char_length(trim(coalesce(p_delivery_address, ''))) < 5 then
    raise exception 'ADRESSE_REQUISE: adresse de livraison manquante';
  end if;
  -- Téléphone obligatoire (compte Google : pas de numéro au départ) : l'opticien
  -- et le livreur le lisent dans le profil du client.
  if not exists (select 1 from public.profiles p
                  where p.id = v_uid and char_length(trim(coalesce(p.phone, ''))) >= 8) then
    raise exception 'TELEPHONE_REQUIS: numéro de téléphone manquant dans le profil';
  end if;

  -- 1. Verrouille les montures du panier (ordre fixe : évite les interblocages
  --    entre deux clients qui achètent les mêmes articles en même temps).
  perform 1
     from public.frames f
     join public.cart_items c on c.frame_id = f.id
    where c.user_id = v_uid
    order by f.id
      for update of f;

  if not found then
    raise exception 'PANIER_VIDE: le panier est vide';
  end if;

  -- 2. Vérifie disponibilité et stock (sous verrou : valeurs fiables)
  for v_line in
    select f.brand, f.model, f.stock, f.is_active, c.quantity
      from public.cart_items c
      join public.frames f on f.id = c.frame_id
     where c.user_id = v_uid
  loop
    if not v_line.is_active then
      raise exception 'ARTICLE_INDISPONIBLE: % % n''est plus en vente', v_line.brand, v_line.model;
    end if;
    if v_line.stock < v_line.quantity then
      raise exception 'STOCK_INSUFFISANT: % % (reste %)', v_line.brand, v_line.model, v_line.stock;
    end if;
  end loop;

  -- 3. Une commande par boutique
  for v_shop in
    select distinct f.shop_id
      from public.cart_items c
      join public.frames f on f.id = c.frame_id
     where c.user_id = v_uid
  loop
    insert into public.orders (client_id, shop_id, delivery_mode, delivery_address, payment_method)
    values (
      v_uid, v_shop, p_delivery_mode,
      case when p_delivery_mode = 'LIVRAISON' then trim(p_delivery_address) end,
      p_payment_method
    )
    returning * into v_order;

    -- Prix copié au moment de l'achat
    insert into public.order_items (order_id, frame_id, quantity, unit_price)
    select v_order.id, f.id, c.quantity, f.price
      from public.cart_items c
      join public.frames f on f.id = c.frame_id
     where c.user_id = v_uid and f.shop_id = v_shop;

    update public.frames f
       set stock = f.stock - c.quantity,
           sales_count = f.sales_count + c.quantity
      from public.cart_items c
     where c.frame_id = f.id and c.user_id = v_uid and f.shop_id = v_shop;

    update public.orders o
       set total = (select sum(oi.quantity * oi.unit_price)
                      from public.order_items oi where oi.order_id = o.id)
     where o.id = v_order.id
    returning * into v_order;

    return next v_order;
  end loop;

  -- 4. Vide le panier
  delete from public.cart_items where user_id = v_uid;
  return;
end;
$$;

-- Transitions de statut autorisées (fonction pure, testable) :
--   EN_ATTENTE -> CONFIRMEE | ANNULEE
--   CONFIRMEE  -> PRETE (retrait) | EXPEDIEE (livraison) | ANNULEE
--   PRETE      -> LIVREE | ANNULEE (non retirée)
--   EXPEDIEE   -> LIVREE           (plus d'annulation après expédition)
create or replace function public.order_transition_allowed(
  p_from public.order_status,
  p_to   public.order_status,
  p_mode public.delivery_mode
)
returns boolean
language sql
immutable
set search_path = ''
as $$
  select case p_from
    when 'EN_ATTENTE' then p_to in ('CONFIRMEE', 'ANNULEE')
    when 'CONFIRMEE'  then p_to = 'ANNULEE'
                        or (p_to = 'PRETE' and p_mode = 'RETRAIT')
                        or (p_to = 'EXPEDIEE' and p_mode = 'LIVRAISON')
    when 'PRETE'      then p_to in ('LIVREE', 'ANNULEE')
    when 'EXPEDIEE'   then p_to = 'LIVREE'
    else false
  end;
$$;

-- Applique un changement de statut (horodatage, stock restitué si annulation,
-- paiement « à la livraison » encaissé à la livraison). Usage interne.
create or replace function public.apply_order_status(
  p_order  public.orders,
  p_status public.order_status
)
returns public.orders
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_order public.orders;
begin
  if not public.order_transition_allowed(p_order.status, p_status, p_order.delivery_mode) then
    raise exception 'TRANSITION_INTERDITE: % -> %', p_order.status, p_status;
  end if;

  if p_status = 'ANNULEE' then
    -- Restitution du stock
    update public.frames f
       set stock = f.stock + oi.quantity,
           sales_count = greatest(f.sales_count - oi.quantity, 0)
      from public.order_items oi
     where oi.order_id = p_order.id and oi.frame_id = f.id;
  end if;

  update public.orders
     set status = p_status,
         confirmed_at = case when p_status = 'CONFIRMEE' then now() else confirmed_at end,
         ready_at     = case when p_status = 'PRETE'     then now() else ready_at end,
         shipped_at   = case when p_status = 'EXPEDIEE'  then now() else shipped_at end,
         delivered_at = case when p_status = 'LIVREE'    then now() else delivered_at end,
         cancelled_at = case when p_status = 'ANNULEE'   then now() else cancelled_at end,
         payment_status = case
           when p_status = 'LIVREE' and payment_method = 'A_LA_LIVRAISON' then 'PAYE'
           when p_status = 'ANNULEE' and payment_status = 'PAYE' then 'REMBOURSE'
           else payment_status
         end
   where id = p_order.id
  returning * into v_order;

  return v_order;
end;
$$;

-- Opticien : fait avancer une commande de SA boutique
create or replace function public.update_order_status(
  p_order_id uuid,
  p_status   public.order_status
)
returns public.orders
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_order public.orders;
begin
  select * into v_order from public.orders where id = p_order_id for update;
  if not found then
    raise exception 'COMMANDE_INTROUVABLE: %', p_order_id;
  end if;
  if v_order.shop_id is distinct from public.my_shop_id() then
    raise exception 'ACCES_REFUSE: cette commande n''appartient pas à votre boutique';
  end if;
  return public.apply_order_status(v_order, p_status);
end;
$$;

-- Client : annule SA commande tant qu'elle n'est pas prête / expédiée
create or replace function public.cancel_my_order(p_order_id uuid)
returns public.orders
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_order public.orders;
begin
  select * into v_order from public.orders where id = p_order_id for update;
  if not found or v_order.client_id is distinct from auth.uid() then
    raise exception 'COMMANDE_INTROUVABLE: %', p_order_id;
  end if;
  if v_order.status not in ('EN_ATTENTE', 'CONFIRMEE') then
    raise exception 'TRANSITION_INTERDITE: annulation impossible au statut %', v_order.status;
  end if;
  return public.apply_order_status(v_order, 'ANNULEE');
end;
$$;

-- Paiement par carte SIMULÉ : aucune banque n'est contactée. L'application
-- appelle cette fonction après sa propre simulation (SimulatedCardProvider).
-- Non sécurisé par nature (le client peut l'appeler directement) : une vraie
-- passerelle passerait par une Edge Function + webhook signé.
create or replace function public.simulate_card_payment(
  p_order_ids uuid[],
  p_success   boolean default true
)
returns setof public.orders
language plpgsql
security definer
set search_path = ''
as $$
begin
  return query
  with paid as (
    update public.orders
       set payment_status = case when p_success then 'PAYE' else 'ECHEC' end::public.payment_status
     where id = any (p_order_ids)
       and client_id = auth.uid()
       and payment_method = 'CARTE_SIMULEE'
       and payment_status in ('EN_ATTENTE', 'ECHEC')
       and status <> 'ANNULEE'
    returning *
  )
  select * from paid;
end;
$$;

-- -----------------------------------------------------------------------------
-- Avis
-- -----------------------------------------------------------------------------

-- Le client connecté a-t-il une commande LIVREE contenant cet article ?
-- Utilisée par la politique RLS d'insertion des avis (et par l'UI).
create or replace function public.can_review(p_frame_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
  select exists (
    select 1
      from public.orders o
      join public.order_items oi on oi.order_id = o.id
     where o.client_id = auth.uid()
       and o.status = 'LIVREE'
       and oi.frame_id = p_frame_id
  );
$$;

-- Articles livrés que le client n'a pas encore notés (invitation à noter)
create or replace function public.frames_to_review()
returns table (frame_id uuid, order_id uuid, delivered_at timestamptz)
language sql
stable
security invoker
set search_path = ''
as $$
  select distinct on (oi.frame_id) oi.frame_id, o.id, o.delivered_at
    from public.orders o
    join public.order_items oi on oi.order_id = o.id
   where o.client_id = auth.uid()
     and o.status = 'LIVREE'
     and not exists (select 1 from public.reviews r
                      where r.user_id = auth.uid() and r.frame_id = oi.frame_id)
   order by oi.frame_id, o.delivered_at desc;
$$;

-- Note moyenne et nombre d'avis dénormalisés dans frames
create or replace function public.refresh_frame_rating()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_ids uuid[];
begin
  v_ids := case tg_op
    when 'INSERT' then array[new.frame_id]
    when 'DELETE' then array[old.frame_id]
    else array[old.frame_id, new.frame_id]
  end;

  -- La condition sur shops ignore les montures en cours de suppression en
  -- cascade (compte opticien -> boutique -> montures -> avis) : les mettre à
  -- jour échouerait sur la clé étrangère de leur boutique déjà supprimée.
  update public.frames f
     set rating_count = (select count(*) from public.reviews r where r.frame_id = f.id),
         rating_avg   = coalesce((select round(avg(r.rating), 2)
                                    from public.reviews r where r.frame_id = f.id), 0)
   where f.id = any (v_ids)
     and exists (select 1 from public.shops s where s.id = f.shop_id);
  return null;
end;
$$;

create trigger reviews_refresh_rating
  after insert or update or delete on public.reviews
  for each row execute function public.refresh_frame_rating();

-- -----------------------------------------------------------------------------
-- Popularité
-- -----------------------------------------------------------------------------
create or replace function public.increment_frame_view(p_frame_id uuid)
returns void
language sql
security definer
set search_path = ''
as $$
  update public.frames
     set view_count = view_count + 1
   where id = p_frame_id and is_active;
$$;

-- -----------------------------------------------------------------------------
-- Recommandations
-- -----------------------------------------------------------------------------

-- Libellé « visage xxx » pour les raisons affichées
create or replace function public.face_shape_label(p_shape public.face_shape)
returns text
language sql
immutable
set search_path = ''
as $$
  select case p_shape
    when 'ovale' then 'ovale'
    when 'ronde' then 'rond'
    when 'carree' then 'carré'
    when 'rectangulaire' then 'long'
    when 'coeur' then 'en cœur'
    when 'diamant' then 'diamant'
  end;
$$;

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

-- « Vous aimerez aussi » : articles similaires à un article donné
-- score = 0.4·même forme + 0.25·même marque + 0.15·même couleur + 0.2·proximité de prix
create or replace function public.similar_frames(
  p_frame_id uuid,
  p_limit    integer default 10
)
returns table (
  id             uuid,
  shop_id        uuid,
  brand          text,
  model          text,
  price          numeric,
  shape          public.frame_shape,
  color          text,
  thumbnail_path text,
  rating_avg     numeric,
  rating_count   integer,
  score          numeric,
  reasons        text[]
)
language sql
stable
security invoker
set search_path = ''
as $$
with ref as (
  select * from public.frames where id = p_frame_id
),
bought as (
  select oi.frame_id
    from public.orders o join public.order_items oi on oi.order_id = o.id
   where o.client_id = auth.uid() and o.status <> 'ANNULEE'
),
scored as (
  select f.*,
    (f.shape = ref.shape) as same_shape,
    (f.brand = ref.brand) as same_brand,
    (f.color <> '' and f.color = ref.color) as same_color,
    greatest(0, 1 - abs(f.price - ref.price) / ref.price) as price_fit
  from public.frames f, ref
  where f.id <> ref.id
    and f.is_active and f.stock > 0
    and f.id not in (select b.frame_id from bought b)
)
select s.id, s.shop_id, s.brand, s.model, s.price, s.shape, s.color, s.thumbnail_path,
       s.rating_avg, s.rating_count,
       round(0.4 * s.same_shape::int + 0.25 * s.same_brand::int
             + 0.15 * s.same_color::int + 0.2 * s.price_fit, 4) as score,
       array_remove(array[
         case when s.same_shape then 'Même forme' end,
         case when s.same_brand then 'Même marque' end,
         case when s.same_color then 'Même couleur' end,
         case when s.price_fit >= 0.8 then 'Prix similaire' end
       ], null) as reasons
from scored s
order by score desc, s.rating_avg desc
limit greatest(p_limit, 1);
$$;

-- -----------------------------------------------------------------------------
-- Tableau de bord opticien (lit sous RLS : uniquement SA boutique)
-- -----------------------------------------------------------------------------
create or replace function public.shop_dashboard()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
with shop as (select public.my_shop_id() as id),
my_orders as (
  select o.* from public.orders o, shop where o.shop_id = shop.id
),
my_frames as (
  select f.* from public.frames f, shop where f.shop_id = shop.id
)
select jsonb_build_object(
  'orders_pending', (select count(*) from my_orders where status = 'EN_ATTENTE'),
  'orders_in_progress', (select count(*) from my_orders where status in ('CONFIRMEE', 'PRETE', 'EXPEDIEE')),
  'items_sold', coalesce((select sum(oi.quantity) from my_orders o
                            join public.order_items oi on oi.order_id = o.id
                           where o.status = 'LIVREE'), 0),
  'revenue', coalesce((select sum(total) from my_orders where status = 'LIVREE'), 0),
  'rating_avg', coalesce((select round(avg(r.rating), 2) from public.reviews r
                            join my_frames f on f.id = r.frame_id), 0),
  'reviews_count', (select count(*) from public.reviews r join my_frames f on f.id = r.frame_id),
  'top_viewed', coalesce((select jsonb_agg(t) from (
      select id, brand, model, view_count from my_frames
       order by view_count desc limit 5) t), '[]'::jsonb),
  'top_sold', coalesce((select jsonb_agg(t) from (
      select id, brand, model, sales_count from my_frames
       where sales_count > 0 order by sales_count desc limit 5) t), '[]'::jsonb)
);
$$;
