-- =============================================================================
-- OptiTry — Migration « téléphone obligatoire pour commander »
--
-- Une connexion Google ne fournit pas de numéro : sans lui, l'opticien ou le
-- livreur ne peut pas joindre le client. L'application le demande désormais
-- à la validation de la commande ; ce script fait respecter la règle côté
-- serveur (place_order refuse avec TELEPHONE_REQUIS).
--
-- SQL Editor -> New query -> coller -> Run. Relançable sans erreur
-- (create or replace ; les droits d'exécution existants sont conservés).
-- =============================================================================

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

-- Vérification : clients sans numéro (ils devront le saisir à leur prochaine commande)
select p.full_name, u.email
  from public.profiles p join auth.users u on u.id = p.id
 where p.role = 'client' and char_length(trim(coalesce(p.phone, ''))) < 8;
