-- =============================================================================
-- OptiTry — tests.sql : vérification des règles côté base (RLS, RPC, triggers)
-- À exécuter APRÈS seed.sql, dans le SQL Editor. Résultat : un tableau
-- (n, test, ok, détail). Toutes les lignes doivent avoir ok = true.
--
-- Le script se fait passer pour chaque utilisateur (SET ROLE + jeton JWT
-- simulé) : les politiques RLS s'appliquent exactement comme depuis l'app.
-- Il MODIFIE les données de démo (commande passée, statuts…) : ré-exécuter
-- seed.sql ensuite pour repartir d'une démo propre.
-- Nettoyage complet : drop schema optitry_tests cascade;
-- =============================================================================

reset role;
create schema if not exists optitry_tests;
create table if not exists optitry_tests.results (
  n      serial primary key,
  test   text not null,
  ok     boolean not null,
  detail text
);
truncate optitry_tests.results restart identity;

-- Se connecter comme un utilisateur (NULL = visiteur anonyme)
create or replace function optitry_tests.login(p_uid uuid)
returns void language plpgsql as $$
begin
  perform set_config('request.jwt.claims',
    case when p_uid is null then '{"role": "anon"}'
         else json_build_object('sub', p_uid, 'role', 'authenticated')::text end,
    false);
end;
$$;

-- Vérifie une condition
create or replace function optitry_tests.assert_true(p_cond boolean, p_test text)
returns void language sql as $$
  insert into optitry_tests.results (test, ok, detail)
  values (p_test, coalesce(p_cond, false), case when p_cond is null then 'condition NULL' end);
$$;

-- Exécute une requête qui DOIT réussir
create or replace function optitry_tests.expect_ok(p_sql text, p_test text)
returns void language plpgsql as $$
begin
  execute p_sql;
  insert into optitry_tests.results (test, ok) values (p_test, true);
exception when others then
  insert into optitry_tests.results (test, ok, detail) values (p_test, false, sqlerrm);
end;
$$;

-- Exécute une requête qui DOIT échouer avec un message correspondant au motif
create or replace function optitry_tests.expect_error(p_sql text, p_pattern text, p_test text)
returns void language plpgsql as $$
declare
  v_msg text;
begin
  begin
    execute p_sql;
  exception when others then
    v_msg := sqlerrm;
  end;
  insert into optitry_tests.results (test, ok, detail)
  values (p_test, v_msg ilike p_pattern, coalesce(v_msg, 'aucune erreur levée'));
end;
$$;

grant usage on schema optitry_tests to anon, authenticated;
grant all on all tables in schema optitry_tests to anon, authenticated;
grant all on all sequences in schema optitry_tests to anon, authenticated;
grant execute on all functions in schema optitry_tests to anon, authenticated;

-- =============================================================================
-- Visiteur non connecté
-- =============================================================================
set role anon;
select optitry_tests.login(null);

select optitry_tests.assert_true((select count(*) from public.frames) = 20,
  'anon : voit les 20 montures actives');
select optitry_tests.assert_true((select count(*) from public.reviews) = 8,
  'anon : lit les avis');
select optitry_tests.expect_error($q$ select * from public.orders $q$,
  '%permission denied%', 'anon : ne lit pas les commandes');
select optitry_tests.expect_error($q$ select * from public.profiles $q$,
  '%permission denied%', 'anon : ne lit pas les profils (téléphones)');
select optitry_tests.expect_ok($q$ select public.increment_frame_view('f0000000-0000-4000-8000-000000000001') $q$,
  'anon : compteur de vues');
select optitry_tests.assert_true(
  (select view_count from public.frames where id = 'f0000000-0000-4000-8000-000000000001') = 341,
  'anon : vue comptée (340 -> 341)');

-- =============================================================================
-- Client 1 (visage rond)
-- =============================================================================
set role authenticated;
select optitry_tests.login('c0000000-0000-4000-8000-000000000001');

select optitry_tests.assert_true((select count(*) from public.orders) = 3,
  'client1 : ne voit que SES 3 commandes');
select optitry_tests.assert_true((select count(*) from public.cart_items) = 2,
  'client1 : ne voit que SON panier');
select optitry_tests.assert_true((select count(*) from public.profiles) = 1,
  'client1 : ne voit que SON profil');
select optitry_tests.assert_true((select count(*) from public.face_profiles) = 1,
  'client1 : ne voit que SON profil de visage');

-- Forme du visage (modèle IA) : RLS de face_profiles
select optitry_tests.assert_true(
  (select probabilities ->> 'ronde' from public.face_profiles) = '0.80',
  'client1 : lit SES probabilités');
select optitry_tests.assert_true(
  not exists (select 1 from public.face_profiles where user_id <> auth.uid()),
  'client1 : aucune ligne face_profiles d''un autre client');
select optitry_tests.expect_error(
  $q$ insert into public.face_profiles (user_id, shape, confidence)
      values ('c0000000-0000-4000-8000-000000000003', 'ronde', 0.9) $q$,
  '%row-level security%', 'client1 : ne peut pas écrire le profil de visage d''un autre');
-- UPDATE silencieusement filtré par la RLS ; vérifié en fin de script.
select optitry_tests.expect_ok(
  $q$ update public.face_profiles set confidence = 0.5
      where user_id = 'c0000000-0000-4000-8000-000000000002' $q$,
  'client1 : UPDATE du profil de visage d''un autre (sans effet, cf. fin)');

-- Mêmes scores et même ordre que FaceShapeRecommender / optitry_recommender.py
-- (cas de référence du __main__ ; valeurs du script Python).
select optitry_tests.assert_true(
  (select array_agg(s.shape::text || '=' || public.face_frame_score(
            '{"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, "ronde": 0.80, "carree": 0.05}', s.shape)
          order by public.face_frame_score(
            '{"coeur": 0.03, "rectangulaire": 0.02, "ovale": 0.10, "ronde": 0.80, "carree": 0.05}', s.shape) desc)
     from unnest(array['wayfarer', 'ronde', 'rectangulaire', 'aviateur', 'papillon', 'sans_monture']::public.frame_shape[]) s(shape))
  = array['wayfarer=1.800', 'rectangulaire=1.730', 'papillon=0.940', 'aviateur=0.330', 'sans_monture=-0.630', 'ronde=-1.320'],
  'face_frame_score : cas 1 (rond 80 %) = script Python');
select optitry_tests.assert_true(
  (select array_agg(s.shape::text || '=' || public.face_frame_score(
            '{"coeur": 0.05, "rectangulaire": 0.05, "ovale": 0.42, "ronde": 0.38, "carree": 0.10}', s.shape)
          order by public.face_frame_score(
            '{"coeur": 0.05, "rectangulaire": 0.05, "ovale": 0.42, "ronde": 0.38, "carree": 0.10}', s.shape) desc)
     from unnest(array['wayfarer', 'ronde', 'rectangulaire', 'aviateur', 'papillon', 'sans_monture']::public.frame_shape[]) s(shape))
  = array['wayfarer=1.600', 'rectangulaire=1.450', 'aviateur=1.090', 'papillon=0.900', 'sans_monture=0.140', 'ronde=0.010'],
  'face_frame_score : cas 2 (ovale / rond) = script Python');
select optitry_tests.assert_true(
  (select count(*) from public.face_frame_match) = 55
    and (select count(*) from public.face_frame_match where weight < 0) > 0,
  'face_frame_match : 5 × 11 scores bruts, négatifs compris');

-- Rôle figé
select optitry_tests.expect_error($q$ select public.choose_role('opticien') $q$,
  'ROLE_DEJA_DEFINI%', 'client1 : choose_role refusé (rôle déjà défini)');
select optitry_tests.expect_error($q$ update public.profiles set role = 'opticien' where id = auth.uid() $q$,
  '%permission denied%', 'client1 : UPDATE direct du rôle refusé');

-- Avis : achat livré obligatoire, un seul avis par article
select optitry_tests.expect_error(
  $q$ insert into public.reviews (frame_id, rating) values ('f0000000-0000-4000-8000-000000000013', 5) $q$,
  '%row-level security%', 'client1 : avis refusé sans achat');
select optitry_tests.expect_error(
  $q$ insert into public.reviews (frame_id, rating) values ('f0000000-0000-4000-8000-000000000016', 5) $q$,
  '%row-level security%', 'client1 : avis refusé si commande non livrée');
select optitry_tests.expect_error(
  $q$ insert into public.reviews (frame_id, rating) values ('f0000000-0000-4000-8000-000000000001', 4) $q$,
  '%duplicate key%', 'client1 : un seul avis par article');
select optitry_tests.expect_ok(
  $q$ update public.reviews set rating = 3 where frame_id = 'f0000000-0000-4000-8000-000000000004' $q$,
  'client1 : modifie son avis');
select optitry_tests.assert_true(
  (select rating_avg from public.frames where id = 'f0000000-0000-4000-8000-000000000004') = 3,
  'trigger : note moyenne recalculée (4 -> 3)');

-- Écritures interdites
select optitry_tests.expect_error(
  $q$ insert into public.orders (client_id, shop_id, delivery_mode, payment_method)
      values (auth.uid(), '50000000-0000-4000-8000-000000000001', 'RETRAIT', 'A_LA_LIVRAISON') $q$,
  '%permission denied%', 'client1 : INSERT direct dans orders refusé');
select optitry_tests.expect_ok(
  $q$ update public.frames set price = 1 where id = 'f0000000-0000-4000-8000-000000000001' $q$,
  'client1 : UPDATE d''une monture sans effet (RLS)');
select optitry_tests.assert_true(
  (select price from public.frames where id = 'f0000000-0000-4000-8000-000000000001') = 289,
  'client1 : prix inchangé');
select optitry_tests.expect_error(
  $q$ insert into public.shops (owner_id, name, address, city, phone)
      values (auth.uid(), 'Test', '1 rue Test', 'Tunis', '12345678') $q$,
  '%row-level security%', 'client1 : un client ne peut pas créer de boutique');

-- Recommandations
select optitry_tests.assert_true(
  (select count(*) from public.recommend_frames(auth.uid(), 10)) = 10,
  'reco : 10 résultats');
select optitry_tests.assert_true(not exists (
  select 1 from public.recommend_frames(auth.uid(), 50) r
   where r.id in ('f0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000004',
                  'f0000000-0000-4000-8000-000000000012', 'f0000000-0000-4000-8000-000000000016')),
  'reco : exclut les articles déjà achetés');
select optitry_tests.assert_true(not exists (
  select 1 from public.recommend_frames(auth.uid(), 50) r
   where r.id = 'f0000000-0000-4000-8000-000000000006'),
  'reco : exclut les articles hors stock');
select optitry_tests.assert_true(
  (select r.shape from public.recommend_frames(auth.uid(), 1) r) in ('rectangulaire', 'carree', 'wayfarer'),
  'reco : 1er résultat adapté au visage rond');
select optitry_tests.assert_true(exists (
  select 1 from public.recommend_frames(auth.uid(), 5) r
   where 'Idéale pour votre visage rond' = any (r.reasons)),
  'reco : raison « Idéale pour votre visage rond »');
select optitry_tests.assert_true(
  (select max(r.face_score) from public.recommend_frames('c0000000-0000-4000-8000-000000000002', 50) r) = 0,
  'reco : impossible d''exploiter le visage d''un autre client (RLS)');

-- Commande atomique : panier sur 2 boutiques -> 2 commandes
select optitry_tests.expect_ok(
  $q$ select public.place_order('LIVRAISON', '20 rue de Tunis, 1000 Tunis', 'CARTE_SIMULEE') $q$,
  'client1 : place_order');
select optitry_tests.assert_true(
  (select count(*) from public.orders where id::text not like 'd0000000-%') = 2,
  'place_order : 1 commande par boutique (2)');
select optitry_tests.assert_true((select count(*) from public.cart_items) = 0,
  'place_order : panier vidé');
select optitry_tests.assert_true(
  (select stock from public.frames where id = 'f0000000-0000-4000-8000-000000000013') = 4
  and (select stock from public.frames where id = 'f0000000-0000-4000-8000-000000000015') = 7,
  'place_order : stocks décrémentés');
select optitry_tests.assert_true(
  (select oi.unit_price from public.order_items oi join public.orders o on o.id = oi.order_id
    where o.id::text not like 'd0000000-%' and oi.frame_id = 'f0000000-0000-4000-8000-000000000013') = 359,
  'place_order : prix copié dans order_items');
select optitry_tests.assert_true(
  (select sum(total) from public.orders where id::text not like 'd0000000-%') = 359 + 239,
  'place_order : totaux corrects');
select optitry_tests.expect_ok(
  $q$ select public.simulate_card_payment(array(select id from public.orders where id::text not like 'd0000000-%')) $q$,
  'client1 : paiement carte simulé');
select optitry_tests.assert_true(
  (select count(*) from public.orders where id::text not like 'd0000000-%' and payment_status = 'PAYE') = 2,
  'paiement simulé : commandes PAYE');

-- Annulation par le client : stock restitué, paiement remboursé
select optitry_tests.expect_ok(
  $q$ select public.cancel_my_order((select id from public.orders
        where id::text not like 'd0000000-%' and shop_id = '50000000-0000-4000-8000-000000000003')) $q$,
  'client1 : annule sa commande en attente');
select optitry_tests.assert_true(
  (select stock from public.frames where id = 'f0000000-0000-4000-8000-000000000015') = 8,
  'annulation : stock restitué');
select optitry_tests.assert_true(
  (select payment_status from public.orders
    where id::text not like 'd0000000-%' and shop_id = '50000000-0000-4000-8000-000000000003') = 'REMBOURSE',
  'annulation : paiement remboursé');
select optitry_tests.expect_error(
  $q$ select public.cancel_my_order('d0000000-0000-4000-8000-000000000001') $q$,
  'TRANSITION_INTERDITE%', 'client1 : annulation refusée après livraison');
select optitry_tests.expect_error(
  $q$ select public.place_order('RETRAIT', null, 'A_LA_LIVRAISON') $q$,
  'PANIER_VIDE%', 'client1 : commande refusée si panier vide');

-- =============================================================================
-- Client 3 : stock insuffisant -> rien n'est écrit
-- =============================================================================
select optitry_tests.login('c0000000-0000-4000-8000-000000000003');

select optitry_tests.expect_ok(
  $q$ insert into public.cart_items (frame_id, quantity) values ('f0000000-0000-4000-8000-000000000020', 1) $q$,
  'client3 : ajoute au panier');
select optitry_tests.expect_ok(
  $q$ update public.cart_items set quantity = 5 where frame_id = 'f0000000-0000-4000-8000-000000000011' $q$,
  'client3 : quantité 5 (stock 3)');
select optitry_tests.expect_error(
  $q$ select public.place_order('RETRAIT', null, 'A_LA_LIVRAISON') $q$,
  'STOCK_INSUFFISANT%', 'client3 : commande refusée (stock insuffisant)');
select optitry_tests.assert_true(
  (select stock from public.frames where id = 'f0000000-0000-4000-8000-000000000020') = 9
  and (select count(*) from public.cart_items) = 2,
  'atomicité : aucun stock décrémenté, panier intact');
select optitry_tests.expect_error(
  $q$ select public.place_order('LIVRAISON', '', 'A_LA_LIVRAISON') $q$,
  'ADRESSE_REQUISE%', 'client3 : adresse obligatoire en livraison');
-- Compte sans téléphone (cas d'une connexion Google) : commande refusée
update public.profiles set phone = null where id = auth.uid();
select optitry_tests.expect_error(
  $q$ select public.place_order('RETRAIT', null, 'A_LA_LIVRAISON') $q$,
  'TELEPHONE_REQUIS%', 'client3 : téléphone obligatoire pour commander');
update public.profiles set phone = '+216 20 000 003' where id = auth.uid();

-- =============================================================================
-- Opticien 3 (Optique Ribat, Monastir)
-- =============================================================================
select optitry_tests.login('a0000000-0000-4000-8000-000000000003');

select optitry_tests.assert_true((select count(*) from public.orders) = 3,
  'opticien3 : ne voit que les commandes de SA boutique');
select optitry_tests.assert_true((select count(*) from public.profiles) = 3,
  'opticien3 : voit son profil + ses 2 clients');
select optitry_tests.expect_error(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000002', 'CONFIRMEE') $q$,
  'ACCES_REFUSE%', 'opticien3 : commande d''une autre boutique refusée');
select optitry_tests.expect_ok(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000006', 'CONFIRMEE') $q$,
  'opticien3 : EN_ATTENTE -> CONFIRMEE');
select optitry_tests.expect_error(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000006', 'PRETE') $q$,
  'TRANSITION_INTERDITE%', 'opticien3 : PRETE interdit pour une livraison');
select optitry_tests.expect_ok(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000006', 'EXPEDIEE') $q$,
  'opticien3 : CONFIRMEE -> EXPEDIEE');
select optitry_tests.expect_error(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000006', 'ANNULEE') $q$,
  'TRANSITION_INTERDITE%', 'opticien3 : annulation interdite après expédition');
select optitry_tests.expect_ok(
  $q$ select public.update_order_status('d0000000-0000-4000-8000-000000000006', 'LIVREE') $q$,
  'opticien3 : EXPEDIEE -> LIVREE');
select optitry_tests.assert_true(
  (select payment_status from public.orders where id = 'd0000000-0000-4000-8000-000000000006') = 'PAYE',
  'livraison : paiement à la livraison encaissé');
select optitry_tests.assert_true(
  (public.shop_dashboard() ->> 'items_sold')::int = 1
  and (public.shop_dashboard() ->> 'revenue')::numeric = 269,
  'opticien3 : tableau de bord (1 vente, 269 TND)');

-- Montures
select optitry_tests.expect_error(
  $q$ update public.frames set rating_avg = 5 where id = 'f0000000-0000-4000-8000-000000000015' $q$,
  '%permission denied%', 'opticien3 : ne peut pas modifier la note moyenne');
select optitry_tests.expect_error(
  $q$ insert into public.frames (shop_id, brand, model, price, shape)
      values ('50000000-0000-4000-8000-000000000001', 'X', 'Y', 100, 'ronde') $q$,
  '%row-level security%', 'opticien3 : ne publie pas dans une autre boutique');
select optitry_tests.expect_ok(
  $q$ insert into public.frames (shop_id, brand, model, price, shape, is_active)
      values ('50000000-0000-4000-8000-000000000003', 'Test', 'Brouillon', 100, 'ronde', false) $q$,
  'opticien3 : publie une monture (inactive) dans SA boutique');
select optitry_tests.assert_true(
  (select count(*) from public.frames where model = 'Brouillon') = 1,
  'opticien3 : voit sa monture inactive');
select optitry_tests.expect_error(
  $q$ delete from public.frames where id = 'f0000000-0000-4000-8000-000000000016' $q$,
  '%foreign key%', 'opticien3 : monture vendue non supprimable');

-- =============================================================================
-- Retour client 1 : la commande est livrée, il peut noter
-- =============================================================================
select optitry_tests.login('c0000000-0000-4000-8000-000000000001');

select optitry_tests.assert_true((select count(*) from public.frames where model = 'Brouillon') = 0,
  'client1 : ne voit pas la monture inactive');
select optitry_tests.assert_true(exists (
  select 1 from public.frames_to_review() where frame_id = 'f0000000-0000-4000-8000-000000000016'),
  'client1 : invité à noter l''article livré');
select optitry_tests.expect_ok(
  $q$ insert into public.reviews (frame_id, rating, comment)
      values ('f0000000-0000-4000-8000-000000000016', 5, 'Parfaites !') $q$,
  'client1 : avis accepté après livraison');
select optitry_tests.assert_true(
  (select rating_count from public.frames where id = 'f0000000-0000-4000-8000-000000000016') = 1,
  'trigger : nombre d''avis mis à jour');

-- =============================================================================
reset role;
select optitry_tests.assert_true(
  (select confidence from public.face_profiles where user_id = 'c0000000-0000-4000-8000-000000000002') = 0.72::real,
  'face_profiles : le profil de client2 n''a pas été modifié par client1');
select n, test, ok, detail from optitry_tests.results order by ok, n;
