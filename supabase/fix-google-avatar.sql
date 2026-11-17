-- =============================================================================
-- Correctif (17/11/2026) : à exécuter UNE fois sur une base déjà installée.
-- (Une nouvelle installation n'en a pas besoin : functions.sql le contient.)
-- Photo du compte Google dans le profil, y compris pour les comptes existants.
-- =============================================================================

-- Compte EXISTANT (créé par e-mail) qui se connecte plus tard avec Google :
-- Supabase met alors à jour raw_user_meta_data. La photo n'est remplacée que si
-- le profil n'en a pas, ou s'il avait l'ancienne photo Google.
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

-- Comptes déjà connectés avec Google avant ce correctif : récupère leur photo.
update public.profiles p
   set avatar_url = coalesce(u.raw_user_meta_data ->> 'avatar_url', u.raw_user_meta_data ->> 'picture')
  from auth.users u
 where u.id = p.id
   and p.avatar_url is null
   and coalesce(u.raw_user_meta_data ->> 'avatar_url', u.raw_user_meta_data ->> 'picture') is not null;
