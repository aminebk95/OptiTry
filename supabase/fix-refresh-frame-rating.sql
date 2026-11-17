-- =============================================================================
-- Correctif (17/11/2026) : à exécuter UNE fois sur une base déjà installée,
-- avant de relancer seed.sql. (Une nouvelle installation n'en a pas besoin :
-- functions.sql contient déjà la correction.)
--
-- Problème : en supprimant la démo, la cascade compte -> boutique -> montures
-- -> avis déclenchait le recalcul de la note d'une monture dont la boutique
-- venait d'être supprimée (erreur 23503 frames_shop_id_fkey).
-- =============================================================================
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

  -- Montures en cours de suppression en cascade ignorées (boutique déjà supprimée).
  update public.frames f
     set rating_count = (select count(*) from public.reviews r where r.frame_id = f.id),
         rating_avg   = coalesce((select round(avg(r.rating), 2)
                                    from public.reviews r where r.frame_id = f.id), 0)
   where f.id = any (v_ids)
     and exists (select 1 from public.shops s where s.id = f.shop_id);
  return null;
end;
$$;
