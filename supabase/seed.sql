-- =============================================================================
-- OptiTry — seed.sql : données de démonstration
-- À exécuter APRÈS policies.sql. Ré-exécutable (supprime d'abord la démo).
--
-- Comptes (mot de passe commun : OptiTry2026!)
--   opticien1@demo.optitry.tn  Optique Carthage (Tunis)
--   opticien2@demo.optitry.tn  Vision Sahel (Sousse)
--   opticien3@demo.optitry.tn  Optique Ribat (Monastir)
--   client1@demo.optitry.tn    visage rond, 2 articles au panier (2 boutiques)
--   client2@demo.optitry.tn    visage carré
--   client3@demo.optitry.tn    sans analyse du visage
--   client4@demo.optitry.tn    sans analyse du visage
-- Toutes les personnes, boutiques et marques sont fictives.
--
-- Chaque monture utilise l'un des 3 modèles 3D réalistes de la bibliothèque
-- (aviator-glb, titanium-glb, black-glb ; docs/decisions.md, D27) avec une couleur
-- que ce modèle sait afficher : la photo, l'essayage et la fiche concordent.
-- Les modèles 3D viennent de la bibliothèque du module tryon (library_model_id
-- = id de catalog.json). Les photos seront ajoutées par l'application (Phase 3) :
-- sans photo, l'application affiche une illustration de la forme.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 0. Suppression de la démo précédente (les commandes d'abord : clés RESTRICT)
-- -----------------------------------------------------------------------------
-- Avis d'abord, tant que boutiques et montures existent encore (trigger de note).
delete from public.reviews
 where user_id in (select id from auth.users where email like '%@demo.optitry.tn')
    or frame_id in (select f.id from public.frames f join public.shops s on s.id = f.shop_id
                     where s.owner_id in (select id from auth.users where email like '%@demo.optitry.tn'));
delete from public.orders
 where client_id in (select id from auth.users where email like '%@demo.optitry.tn');
delete from auth.users where email like '%@demo.optitry.tn';   -- cascade : profils, boutiques, montures...

-- -----------------------------------------------------------------------------
-- 1. Comptes (auth.users + auth.identities ; le trigger crée les profils)
-- -----------------------------------------------------------------------------
create or replace function pg_temp.seed_user(p_id uuid, p_email text, p_name text)
returns void
language plpgsql
as $$
begin
  insert into auth.users (
    instance_id, id, aud, role, email, encrypted_password, email_confirmed_at,
    raw_app_meta_data, raw_user_meta_data, created_at, updated_at,
    confirmation_token, recovery_token, email_change, email_change_token_new,
    email_change_token_current, phone_change, phone_change_token, reauthentication_token
  ) values (
    '00000000-0000-0000-0000-000000000000', p_id, 'authenticated', 'authenticated', p_email,
    extensions.crypt('OptiTry2026!', extensions.gen_salt('bf')), now(),
    '{"provider": "email", "providers": ["email"]}'::jsonb,
    jsonb_build_object('full_name', p_name), now() - interval '90 days', now(),
    '', '', '', '', '', '', '', ''
  );

  insert into auth.identities (id, user_id, provider_id, provider, identity_data,
                               last_sign_in_at, created_at, updated_at)
  values (gen_random_uuid(), p_id, p_id::text, 'email',
          jsonb_build_object('sub', p_id::text, 'email', p_email, 'email_verified', true),
          now(), now(), now());
end;
$$;

select pg_temp.seed_user('a0000000-0000-4000-8000-000000000001', 'opticien1@demo.optitry.tn', 'Sami Ben Salah');
select pg_temp.seed_user('a0000000-0000-4000-8000-000000000002', 'opticien2@demo.optitry.tn', 'Leila Mansour');
select pg_temp.seed_user('a0000000-0000-4000-8000-000000000003', 'opticien3@demo.optitry.tn', 'Hédi Khelifi');
select pg_temp.seed_user('c0000000-0000-4000-8000-000000000001', 'client1@demo.optitry.tn', 'Salma Ben Ali');
select pg_temp.seed_user('c0000000-0000-4000-8000-000000000002', 'client2@demo.optitry.tn', 'Youssef Trabelsi');
select pg_temp.seed_user('c0000000-0000-4000-8000-000000000003', 'client3@demo.optitry.tn', 'Ines Gharbi');
select pg_temp.seed_user('c0000000-0000-4000-8000-000000000004', 'client4@demo.optitry.tn', 'Karim Jaziri');

-- Rôles (depuis le SQL editor, auth.uid() est NULL : le garde-fou l'autorise)
update public.profiles set role = 'opticien', phone = '+216 70 000 00' || right(id::text, 1)
 where id::text like 'a0000000-%';
update public.profiles set role = 'client', phone = '+216 20 000 00' || right(id::text, 1)
 where id::text like 'c0000000-%';

-- -----------------------------------------------------------------------------
-- 2. Boutiques
-- -----------------------------------------------------------------------------
insert into public.shops (id, owner_id, name, description, address, city, phone, opening_hours, lat, lng) values
  ('50000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001',
   'Optique Carthage', 'Opticien diplômé, montures de créateurs et examen de vue sur rendez-vous.',
   '45 avenue Habib Bourguiba', 'Tunis', '+216 70 000 001',
   'Lun–Sam 9h–19h', 36.8001, 10.1857),
  ('50000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000002',
   'Vision Sahel', 'Large choix de montures solaires et optiques, atelier de montage sur place.',
   '12 avenue Léopold Sédar Senghor', 'Sousse', '+216 70 000 002',
   'Lun–Sam 8h30–19h30', 35.8256, 10.6084),
  ('50000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000003',
   'Optique Ribat', 'Votre opticien de proximité au centre de Monastir.',
   '8 rue de l''Indépendance', 'Monastir', '+216 70 000 003',
   'Lun–Ven 9h–18h, Sam 9h–13h', 35.7770, 10.8262);

-- -----------------------------------------------------------------------------
-- 3. Montures (20)
-- -----------------------------------------------------------------------------
insert into public.frames (id, shop_id, brand, model, price, stock, shape, gender, material, color, color_hex,
                           lens_width_mm, bridge_width_mm, temple_length_mm, library_model_id,
                           view_count, created_at)
select v.id::uuid, v.shop::uuid, v.brand, v.model, v.price, v.stock, v.shape::public.frame_shape,
       v.gender::public.frame_gender, v.material, v.color, v.hex, v.lens, v.bridge, v.temple,
       v.lib, v.views, now() - make_interval(days => v.age_days)
from (values
  -- Optique Carthage (Tunis)
  ('f0000000-0000-4000-8000-000000000001', '50000000-0000-4000-8000-000000000001', 'Carthage Eyewear', 'Byrsa',          289, 8,  'wayfarer',      'unisexe', 'Acétate', 'Noir',    '#1a1a1a', 52, 18, 145, 'black-glb',    340, 80),
  ('f0000000-0000-4000-8000-000000000002', '50000000-0000-4000-8000-000000000001', 'Carthage Eyewear', 'Salammbô',       319, 6,  'aviateur',      'femme',   'Métal',   'Doré',    '#d4af37', 56, 15, 140, 'aviator-glb',  210, 75),
  ('f0000000-0000-4000-8000-000000000003', '50000000-0000-4000-8000-000000000001', 'Atlas Vision',     'Pilote',         449, 5,  'aviateur',      'homme',   'Métal',   'Doré',    '#d4af37', 58, 14, 140, 'aviator-glb',  420, 70),
  ('f0000000-0000-4000-8000-000000000004', '50000000-0000-4000-8000-000000000001', 'Atlas Vision',     'Horizon',        259, 10, 'sans_monture',  'unisexe', 'Métal',   'Argent',  '#c8c9cc', 53, 18, 145, 'titanium-glb', 150, 65),
  ('f0000000-0000-4000-8000-000000000005', '50000000-0000-4000-8000-000000000001', 'Medina Optic',     'Kasbah',         199, 12, 'browline',      'homme',   'Acétate', 'Noir',    '#1a1a1a', 54, 17, 145, 'black-glb',    95,  60),
  ('f0000000-0000-4000-8000-000000000006', '50000000-0000-4000-8000-000000000001', 'Medina Optic',     'Jasmin',         229, 0,  'papillon',      'femme',   'Métal',   'Rose',    '#d1495b', 51, 18, 140, 'titanium-glb', 60,  55),
  ('f0000000-0000-4000-8000-000000000007', '50000000-0000-4000-8000-000000000001', 'Nordlys',          'Fjord',          379, 4,  'carree',        'unisexe', 'Titane',  'Bleu',    '#4a6fa5', 52, 19, 145, 'titanium-glb', 80,  50),
  -- Vision Sahel (Sousse)
  ('f0000000-0000-4000-8000-000000000008', '50000000-0000-4000-8000-000000000002', 'Sidi Bou Design',  'Azur',           349, 7,  'ovale',         'femme',   'Métal',   'Bleu',    '#4a6fa5', 52, 18, 140, 'titanium-glb', 190, 85),
  ('f0000000-0000-4000-8000-000000000009', '50000000-0000-4000-8000-000000000002', 'Sidi Bou Design',  'Blanc',          279, 9,  'ronde',         'femme',   'Métal',   'Écaille', '#6b3f2a', 48, 20, 140, 'titanium-glb', 130, 80),
  ('f0000000-0000-4000-8000-000000000010', '50000000-0000-4000-8000-000000000002', 'Atlas Vision',     'Pilote Classic', 399, 6,  'aviateur',      'unisexe', 'Métal',   'Argent',  '#c8c9cc', 58, 14, 140, 'aviator-glb',  260, 75),
  ('f0000000-0000-4000-8000-000000000011', '50000000-0000-4000-8000-000000000002', 'Nordlys',          'Aurora',         429, 3,  'oversize',      'homme',   'Acétate', 'Noir',    '#1a1a1a', 55, 17, 145, 'black-glb',    70,  60),
  ('f0000000-0000-4000-8000-000000000012', '50000000-0000-4000-8000-000000000002', 'Medina Optic',     'Souk',           189, 15, 'geometrique',   'unisexe', 'Métal',   'Écaille', '#6b3f2a', 50, 20, 145, 'titanium-glb', 300, 90),
  ('f0000000-0000-4000-8000-000000000013', '50000000-0000-4000-8000-000000000002', 'Carthage Eyewear', 'Hannibal',       359, 5,  'carree',        'homme',   'Acétate', 'Noir',    '#1a1a1a', 53, 19, 145, 'black-glb',    110, 45),
  ('f0000000-0000-4000-8000-000000000014', '50000000-0000-4000-8000-000000000002', 'Kids Vision',      'Mini Flex',      129, 10, 'rectangulaire', 'enfant',  'Métal',   'Bleu',    '#4a6fa5', 44, 16, 125, 'titanium-glb', 40,  40),
  -- Optique Ribat (Monastir)
  ('f0000000-0000-4000-8000-000000000015', '50000000-0000-4000-8000-000000000003', 'Ribat Eyewear',    'Ribat',          239, 8,  'rectangulaire', 'unisexe', 'Acétate', 'Noir',    '#1a1a1a', 53, 18, 145, 'black-glb',    120, 70),
  ('f0000000-0000-4000-8000-000000000016', '50000000-0000-4000-8000-000000000003', 'Ribat Eyewear',    'Corniche',       269, 6,  'ronde',         'femme',   'Métal',   'Doré',    '#c9a24b', 50, 19, 140, 'titanium-glb', 85,  65),
  ('f0000000-0000-4000-8000-000000000017', '50000000-0000-4000-8000-000000000003', 'Atlas Vision',     'Altitude',       469, 4,  'aviateur',      'homme',   'Titane',  'Gris',    '#53565c', 60, 14, 145, 'aviator-glb',  150, 60),
  ('f0000000-0000-4000-8000-000000000018', '50000000-0000-4000-8000-000000000003', 'Nordlys',          'Polaris',        399, 5,  'sans_monture',  'unisexe', 'Titane',  'Argent',  '#c8c9cc', 49, 21, 145, 'titanium-glb', 65,  50),
  ('f0000000-0000-4000-8000-000000000019', '50000000-0000-4000-8000-000000000003', 'Sidi Bou Design',  'Médina Chic',    309, 7,  'papillon',      'femme',   'Métal',   'Rouge',   '#d1495b', 54, 16, 140, 'titanium-glb', 55,  3),
  ('f0000000-0000-4000-8000-000000000020', '50000000-0000-4000-8000-000000000003', 'Ribat Eyewear',    'Marina',         219, 9,  'wayfarer',      'unisexe', 'Acétate', 'Noir',    '#1a1a1a', 51, 19, 145, 'black-glb',    30,  2)
) as v(id, shop, brand, model, price, stock, shape, gender, material, color, hex, lens, bridge, temple, lib, views, age_days);

-- Photos catalogue : rendus des modèles 3D (supabase/demo-photos, D27), 2 vues par
-- monture. Insérées seulement si les fichiers sont déjà dans Storage
-- (node supabase/upload-demo-photos.mjs, une fois) : jamais d'image cassée.
insert into public.frame_photos (frame_id, path, position)
select f.id, p.path, p.n - 1
from public.frames f
cross join lateral (
  select n, f.shop_id || '/' || f.id || '/demo-' || n || '.webp' as path
  from generate_series(1, 2) as n
) p
where f.id::text like 'f0000000-%'
  and exists (select 1 from storage.objects o where o.bucket_id = 'frame-photos' and o.name = p.path);

update public.frames f
   set thumbnail_path = ph.path
  from public.frame_photos ph
 where ph.frame_id = f.id and ph.position = 0 and f.id::text like 'f0000000-%';

-- -----------------------------------------------------------------------------
-- 4. Forme du visage (2 clients sur 4)
-- -----------------------------------------------------------------------------
-- Profils issus du modèle IA : forme, confiance et probabilités (jamais de photo).
-- client1 = cas de référence n° 1 de ml/optitry_recommender.py (rond à 80 %).
insert into public.face_profiles (user_id, shape, confidence, probabilities, created_at) values
  ('c0000000-0000-4000-8000-000000000001', 'ronde', 0.80,
   '{"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, "ronde": 0.80, "carree": 0.05}',
   now() - interval '35 days'),
  ('c0000000-0000-4000-8000-000000000002', 'carree', 0.72,
   '{"coeur": 0.04, "rectangulaire": 0.08, "ovale": 0.12, "ronde": 0.04, "carree": 0.72}',
   now() - interval '28 days');

-- -----------------------------------------------------------------------------
-- 5. Commandes (tous les statuts sont représentés)
--    Le stock des montures ci-dessus est le stock APRÈS ces ventes.
-- -----------------------------------------------------------------------------
insert into public.orders (id, client_id, shop_id, status, delivery_mode, delivery_address,
                           payment_method, payment_status, created_at,
                           confirmed_at, ready_at, shipped_at, delivered_at, cancelled_at)
select v.id::uuid, v.client::uuid, v.shop::uuid, v.status::public.order_status,
       v.mode::public.delivery_mode, v.address, v.pay::public.payment_method,
       v.pay_status::public.payment_status,
       now() - make_interval(days => v.d),
       case when v.status not in ('EN_ATTENTE') and v.status <> 'ANNULEE' then now() - make_interval(days => v.d) + interval '3 hours' end,
       case when v.status in ('PRETE', 'LIVREE') and v.mode = 'RETRAIT' then now() - make_interval(days => v.d) + interval '1 day' end,
       case when v.status in ('EXPEDIEE', 'LIVREE') and v.mode = 'LIVRAISON' then now() - make_interval(days => v.d) + interval '1 day' end,
       case when v.status = 'LIVREE' then now() - make_interval(days => v.d) + interval '3 days' end,
       case when v.status = 'ANNULEE' then now() - make_interval(days => v.d) + interval '5 hours' end
from (values
  ('d0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', '50000000-0000-4000-8000-000000000001', 'LIVREE',     'RETRAIT',   null,                                  'A_LA_LIVRAISON', 'PAYE',       40),
  ('d0000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000002', '50000000-0000-4000-8000-000000000002', 'LIVREE',     'LIVRAISON', '12 rue de Marseille, 4000 Sousse',    'CARTE_SIMULEE',  'PAYE',       30),
  ('d0000000-0000-4000-8000-000000000003', 'c0000000-0000-4000-8000-000000000003', '50000000-0000-4000-8000-000000000002', 'LIVREE',     'RETRAIT',   null,                                  'A_LA_LIVRAISON', 'PAYE',       20),
  ('d0000000-0000-4000-8000-000000000004', 'c0000000-0000-4000-8000-000000000003', '50000000-0000-4000-8000-000000000001', 'EXPEDIEE',   'LIVRAISON', '5 rue Ibn Khaldoun, 1000 Tunis',      'CARTE_SIMULEE',  'PAYE',        3),
  ('d0000000-0000-4000-8000-000000000005', 'c0000000-0000-4000-8000-000000000004', '50000000-0000-4000-8000-000000000003', 'CONFIRMEE',  'RETRAIT',   null,                                  'A_LA_LIVRAISON', 'EN_ATTENTE',  1),
  ('d0000000-0000-4000-8000-000000000006', 'c0000000-0000-4000-8000-000000000001', '50000000-0000-4000-8000-000000000003', 'EN_ATTENTE', 'LIVRAISON', '20 avenue de la Corniche, 5000 Monastir', 'A_LA_LIVRAISON', 'EN_ATTENTE',  0),
  ('d0000000-0000-4000-8000-000000000007', 'c0000000-0000-4000-8000-000000000002', '50000000-0000-4000-8000-000000000001', 'ANNULEE',    'RETRAIT',   null,                                  'CARTE_SIMULEE',  'REMBOURSE',  10),
  ('d0000000-0000-4000-8000-000000000008', 'c0000000-0000-4000-8000-000000000004', '50000000-0000-4000-8000-000000000001', 'LIVREE',     'RETRAIT',   null,                                  'A_LA_LIVRAISON', 'PAYE',       25),
  ('d0000000-0000-4000-8000-000000000009', 'c0000000-0000-4000-8000-000000000001', '50000000-0000-4000-8000-000000000002', 'LIVREE',     'LIVRAISON', '3 rue des Jasmins, 2080 Ariana',      'CARTE_SIMULEE',  'PAYE',       15)
) as v(id, client, shop, status, mode, address, pay, pay_status, d);

-- Lignes : prix unitaire = prix de la monture au moment de l'achat
insert into public.order_items (order_id, frame_id, quantity, unit_price)
select v.o::uuid, v.f::uuid, v.q, fr.price
from (values
  ('d0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000001', 1),
  ('d0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000004', 1),
  ('d0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000010', 1),
  ('d0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000012', 1),
  ('d0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000008', 1),
  ('d0000000-0000-4000-8000-000000000004', 'f0000000-0000-4000-8000-000000000003', 1),
  ('d0000000-0000-4000-8000-000000000005', 'f0000000-0000-4000-8000-000000000017', 1),
  ('d0000000-0000-4000-8000-000000000006', 'f0000000-0000-4000-8000-000000000016', 1),
  ('d0000000-0000-4000-8000-000000000007', 'f0000000-0000-4000-8000-000000000007', 1),
  ('d0000000-0000-4000-8000-000000000008', 'f0000000-0000-4000-8000-000000000003', 1),
  ('d0000000-0000-4000-8000-000000000008', 'f0000000-0000-4000-8000-000000000005', 2),
  ('d0000000-0000-4000-8000-000000000009', 'f0000000-0000-4000-8000-000000000012', 1)
) as v(o, f, q)
join public.frames fr on fr.id = v.f::uuid;

update public.orders o
   set total = (select sum(oi.quantity * oi.unit_price) from public.order_items oi where oi.order_id = o.id)
 where o.id::text like 'd0000000-%';

-- Compteur de ventes (commandes non annulées)
update public.frames f
   set sales_count = coalesce((
     select sum(oi.quantity) from public.order_items oi
       join public.orders o on o.id = oi.order_id
      where oi.frame_id = f.id and o.status <> 'ANNULEE'), 0)
 where f.id::text like 'f0000000-%';

-- -----------------------------------------------------------------------------
-- 6. Avis (uniquement sur des achats LIVRÉS ; le trigger met à jour les notes)
-- -----------------------------------------------------------------------------
insert into public.reviews (user_id, frame_id, rating, comment, created_at, updated_at)
select v.u::uuid, v.f::uuid, v.r, v.c, v.d, v.d   -- updated_at = created_at : avis jamais modifiés
from (values
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000001', 5, 'Très confortables, et le rendu de l''essayage virtuel était fidèle.', now() - interval '35 days'),
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000004', 4, 'Légères et élégantes.',                                                 now() - interval '35 days'),
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000012', 4, null,                                                                     now() - interval '10 days'),
  ('c0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000010', 5, 'Qualité impeccable, livraison rapide.',                                 now() - interval '25 days'),
  ('c0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000012', 3, 'Correctes, mais un peu larges pour moi.',                               now() - interval '25 days'),
  ('c0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000008', 5, 'Je les adore, la couleur est magnifique.',                              now() - interval '15 days'),
  ('c0000000-0000-4000-8000-000000000004', 'f0000000-0000-4000-8000-000000000003', 5, 'Superbe aviateur, finition au top.',                                    now() - interval '20 days'),
  ('c0000000-0000-4000-8000-000000000004', 'f0000000-0000-4000-8000-000000000005', 4, 'Bon rapport qualité/prix.',                                             now() - interval '20 days')
) as v(u, f, r, c, d);

-- -----------------------------------------------------------------------------
-- 7. Favoris et paniers
-- -----------------------------------------------------------------------------
insert into public.favorites (user_id, frame_id) values
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000007'),
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000013'),
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000015'),
  ('c0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000009'),
  ('c0000000-0000-4000-8000-000000000002', 'f0000000-0000-4000-8000-000000000018'),
  ('c0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000002'),
  ('c0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000019');

-- client1 : panier sur 2 boutiques -> la validation crée 2 commandes
insert into public.cart_items (user_id, frame_id, quantity) values
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000013', 1),
  ('c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000015', 1),
  ('c0000000-0000-4000-8000-000000000003', 'f0000000-0000-4000-8000-000000000011', 1);

-- Résumé
select (select count(*) from public.profiles p join auth.users u on u.id = p.id
         where u.email like '%@demo.optitry.tn') as comptes,
       (select count(*) from public.shops)   as boutiques,
       (select count(*) from public.frames)  as montures,
       (select count(*) from public.orders)  as commandes,
       (select count(*) from public.reviews) as avis;
