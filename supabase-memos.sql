-- Notre budget : mémos vocaux et alertes (à coller une seule fois dans Supabase › SQL Editor, puis Run)
create extension if not exists http with schema extensions;
create table if not exists nf_memos(
  foyer text not null,
  id text not null,
  auteur text,
  dev text not null,
  mime text not null,
  duree int not null default 0,
  audio text not null,
  ecoute boolean not null default false,
  reponse text,
  reponse_par text,
  created_at timestamptz not null default clock_timestamp(),
  primary key(foyer,id)
);
create table if not exists nf_alertes(
  foyer text not null,
  dev text not null,
  adresse text not null,
  primary key(foyer,dev)
);
create table if not exists nf_alertes_cle(
  foyer text primary key,
  pub text not null,
  priv jsonb not null
);
alter table nf_memos enable row level security;
alter table nf_alertes enable row level security;
alter table nf_alertes_cle enable row level security;
revoke all on nf_memos, nf_alertes, nf_alertes_cle from anon, authenticated;

-- seul un foyer qui existe déjà dans l'espace commun peut écrire
create or replace function nf_foyer_ok(p_foyer text)
returns void language plpgsql security definer set search_path=public as $$
begin
  if length(coalesce(p_foyer,''))<20 or not exists(select 1 from nf_items where foyer=p_foyer) then
    raise exception 'foyer inconnu';
  end if;
end $$;

create or replace function nf_memo_add(p_foyer text, p_id text, p_auteur text, p_dev text, p_mime text, p_duree int, p_audio text)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  perform nf_foyer_ok(p_foyer);
  if length(p_audio)>4000000 then raise exception 'mémo trop long'; end if;
  -- les mémos s'effacent seuls au bout de 7 jours
  delete from nf_memos where foyer=p_foyer and created_at<now()-interval '7 days';
  insert into nf_memos(foyer,id,auteur,dev,mime,duree,audio)
  values(p_foyer,p_id,left(p_auteur,40),p_dev,left(p_mime,60),p_duree,p_audio)
  on conflict(foyer,id) do nothing;
  return true;
end $$;

create or replace function nf_memo_list(p_foyer text)
returns jsonb language sql security definer set search_path=public as $$
  select coalesce(jsonb_agg(jsonb_build_object('id',id,'auteur',auteur,'dev',dev,'mime',mime,'duree',duree,'ecoute',ecoute,
    'reponse',reponse,'reponse_par',reponse_par,'le',created_at) order by created_at desc),'[]'::jsonb)
  from (select * from nf_memos where foyer=p_foyer and length(p_foyer)>=20 and created_at>=now()-interval '7 days'
        order by created_at desc limit 20) t
$$;

create or replace function nf_memo_audio(p_foyer text, p_id text)
returns text language sql security definer set search_path=public as $$
  select audio from nf_memos where foyer=p_foyer and id=p_id and length(p_foyer)>=20
$$;

create or replace function nf_memo_mark(p_foyer text, p_id text, p_reponse text, p_par text)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  perform nf_foyer_ok(p_foyer);
  update nf_memos set ecoute=true, reponse=coalesce(left(p_reponse,80),reponse),
    reponse_par=case when p_reponse is null then reponse_par else left(p_par,40) end
  where foyer=p_foyer and id=p_id;
  return found;
end $$;

create or replace function nf_memo_del(p_foyer text, p_id text)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  perform nf_foyer_ok(p_foyer);
  delete from nf_memos where foyer=p_foyer and id=p_id;
  return found;
end $$;

-- clé qui signe les alertes : la première proposée est gardée pour tout le foyer
create or replace function nf_alerte_cle(p_foyer text, p_pub text, p_priv jsonb)
returns jsonb language plpgsql security definer set search_path=public as $$
begin
  perform nf_foyer_ok(p_foyer);
  insert into nf_alertes_cle(foyer,pub,priv) values(p_foyer,p_pub,p_priv) on conflict(foyer) do nothing;
  return (select jsonb_build_object('pub',pub,'priv',priv) from nf_alertes_cle where foyer=p_foyer);
end $$;

create or replace function nf_alerte_on(p_foyer text, p_dev text, p_adresse text)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  perform nf_foyer_ok(p_foyer);
  if p_adresse is null then delete from nf_alertes where foyer=p_foyer and dev=p_dev; return false; end if;
  -- seulement les services officiels de Google, Apple et Mozilla
  if p_adresse !~ '^https://(fcm\.googleapis\.com|web\.push\.apple\.com|updates\.push\.services\.mozilla\.com)/' then
    raise exception 'service d''alerte inconnu';
  end if;
  delete from nf_alertes where foyer=p_foyer and adresse=p_adresse;
  insert into nf_alertes(foyer,dev,adresse) values(p_foyer,p_dev,p_adresse)
  on conflict(foyer,dev) do update set adresse=excluded.adresse;
  return true;
end $$;

-- prévient les autres téléphones du foyer ; p_sig = {"https://service": "signature"}
create or replace function nf_alerte_envoi(p_foyer text, p_dev text, p_sig jsonb)
returns int language plpgsql security definer set search_path=public, extensions as $$
declare a record; k text; s text; r extensions.http_response; n int := 0;
begin
  perform nf_foyer_ok(p_foyer);
  select pub into k from nf_alertes_cle where foyer=p_foyer;
  if k is null then return 0; end if;
  perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','8000');
  for a in select * from nf_alertes where foyer=p_foyer and dev<>p_dev loop
    s := p_sig->>substring(a.adresse from '^https://[^/]+');
    if s is null then continue; end if;
    begin
      r := extensions.http((
        'POST', a.adresse,
        array[('Authorization','vapid t='||s||', k='||k)::extensions.http_header,
              ('TTL','86400')::extensions.http_header,
              ('Urgency','high')::extensions.http_header],
        'application/octet-stream', ''
      )::extensions.http_request);
      if r.status in (404,410) then delete from nf_alertes where foyer=a.foyer and dev=a.dev;
      elsif r.status between 200 and 299 then n := n+1; end if;
    exception when others then null;
    end;
  end loop;
  return n;
end $$;

revoke all on function nf_foyer_ok(text), nf_memo_add(text,text,text,text,text,int,text), nf_memo_list(text), nf_memo_audio(text,text),
  nf_memo_mark(text,text,text,text), nf_memo_del(text,text), nf_alerte_cle(text,text,jsonb), nf_alerte_on(text,text,text), nf_alerte_envoi(text,text,jsonb) from public;
grant execute on function nf_memo_add(text,text,text,text,text,int,text), nf_memo_list(text), nf_memo_audio(text,text),
  nf_memo_mark(text,text,text,text), nf_memo_del(text,text), nf_alerte_cle(text,text,jsonb), nf_alerte_on(text,text,text), nf_alerte_envoi(text,text,jsonb) to anon, authenticated;
notify pgrst, 'reload schema';
