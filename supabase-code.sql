-- Notre budget : changer le code du foyer (à coller une seule fois dans Supabase › SQL Editor, puis Run)
-- Codes qui ne servent plus : seule leur empreinte est gardée.
create table if not exists nf_codes_finis(
  empreinte text primary key,
  fini_le timestamptz not null default clock_timestamp()
);
alter table nf_codes_finis enable row level security;
revoke all on nf_codes_finis from anon, authenticated;
create or replace function nf_code_actif(p_foyer text)
returns void language plpgsql security definer set search_path=public as $$
begin
  if exists(select 1 from nf_codes_finis where empreinte=encode(sha256(convert_to(p_foyer,'UTF8')),'hex')) then
    raise exception 'foyer_change';
  end if;
end $$;
create or replace function nf_pull(p_foyer text, p_since timestamptz)
returns setof nf_items language plpgsql security definer set search_path=public as $$
begin
  perform nf_code_actif(p_foyer);
  return query select * from nf_items
    where foyer=p_foyer and length(p_foyer)>=20 and updated_at>coalesce(p_since,'epoch'::timestamptz)
    order by updated_at;
end $$;
create or replace function nf_push(p_foyer text, p_items jsonb)
returns timestamptz language plpgsql security definer set search_path=public as $$
declare it jsonb;
begin
  if length(p_foyer)<20 then raise exception 'code foyer trop court'; end if;
  -- un envoi en cours se termine avant un changement de code, jamais au milieu
  perform pg_advisory_xact_lock_shared(hashtextextended(p_foyer,0));
  perform nf_code_actif(p_foyer);
  for it in select * from jsonb_array_elements(p_items) loop
    insert into nf_items(foyer,id,data,deleted,updated_at)
    values(p_foyer,it->>'id',it->'data',coalesce((it->>'deleted')::boolean,false),clock_timestamp())
    on conflict(foyer,id) do update set data=excluded.data,deleted=excluded.deleted,updated_at=clock_timestamp();
  end loop;
  return clock_timestamp();
end $$;
-- tout passe d'un coup sous le nouveau code ; l'ancien ne donne plus accès à rien
create or replace function nf_change_code(p_foyer text, p_nouveau text)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  if length(coalesce(p_nouveau,''))<32 or p_nouveau=p_foyer then raise exception 'nouveau code refusé'; end if;
  perform pg_advisory_xact_lock(hashtextextended(p_foyer,0));
  perform nf_code_actif(p_foyer);
  perform nf_code_actif(p_nouveau);
  if not exists(select 1 from nf_items where foyer=p_foyer) then raise exception 'foyer inconnu'; end if;
  if exists(select 1 from nf_items where foyer=p_nouveau) then raise exception 'nouveau code refusé'; end if;
  insert into nf_codes_finis(empreinte) values(encode(sha256(convert_to(p_foyer,'UTF8')),'hex'));
  update nf_items set foyer=p_nouveau where foyer=p_foyer;
  if to_regclass('public.nf_secrets') is not null then update nf_secrets set foyer=p_nouveau where foyer=p_foyer; end if;
  if to_regclass('public.nf_memos') is not null then update nf_memos set foyer=p_nouveau where foyer=p_foyer; end if;
  -- chaque téléphone relié de nouveau se réinscrit seul aux alertes
  if to_regclass('public.nf_alertes') is not null then delete from nf_alertes where foyer=p_foyer; end if;
  if to_regclass('public.nf_alertes_cle') is not null then delete from nf_alertes_cle where foyer=p_foyer; end if;
  return true;
end $$;
revoke all on function nf_code_actif(text) from public, anon, authenticated;
revoke all on function nf_pull(text,timestamptz), nf_push(text,jsonb), nf_change_code(text,text) from public;
grant execute on function nf_pull(text,timestamptz), nf_push(text,jsonb), nf_change_code(text,text) to anon, authenticated;
notify pgrst, 'reload schema';
