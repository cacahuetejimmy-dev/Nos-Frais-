-- Notre budget : IA du foyer (à coller une seule fois dans Supabase › SQL Editor, puis Run)
-- La clé d'IA est gardée sur votre serveur : les téléphones du foyer lisent les tickets sans clé.
create extension if not exists http with schema extensions;
create table if not exists nf_secrets(
  foyer text primary key,
  provider text not null default 'gemini',
  api_key text not null,
  model text
);
alter table nf_secrets enable row level security;
revoke all on nf_secrets from anon, authenticated;
create or replace function nf_set_key(p_foyer text, p_key text, p_model text default null)
returns boolean language plpgsql security definer set search_path=public as $$
begin
  if length(p_foyer)<20 then raise exception 'code foyer trop court'; end if;
  if coalesce(p_key,'')='' then delete from nf_secrets where foyer=p_foyer; return false; end if;
  insert into nf_secrets(foyer,api_key,model) values(p_foyer,p_key,nullif(p_model,''))
  on conflict(foyer) do update set api_key=excluded.api_key, model=excluded.model;
  return true;
end $$;
create or replace function nf_has_key(p_foyer text)
returns boolean language sql security definer set search_path=public as $$
  select exists(select 1 from nf_secrets where foyer=p_foyer)
$$;
create or replace function nf_ai(p_foyer text, p_body jsonb)
returns jsonb language plpgsql security definer set search_path=public, extensions as $$
declare k text; m text; r extensions.http_response;
begin
  select api_key, coalesce(model,'gemini-3.6-flash') into k, m from nf_secrets where foyer=p_foyer;
  -- modèle de secours demandé par l'appli quand le premier est surchargé
  if p_body->>'_model'='gemini-3.5-flash-lite' then m := 'gemini-3.5-flash-lite'; end if;
  if k is null then return jsonb_build_object('status',401,'body',jsonb_build_object('error',jsonb_build_object('message','no_key'))); end if;
  perform extensions.http_set_curlopt('CURLOPT_TIMEOUT_MS','90000');
  r := extensions.http((
    'POST',
    'https://generativelanguage.googleapis.com/v1beta/models/'||m||':generateContent',
    array[('x-goog-api-key',k)::extensions.http_header],
    'application/json',
    (p_body - '_model')::text
  )::extensions.http_request);
  return jsonb_build_object('status',r.status,'body',case when r.content is null or r.content='' then '{}'::jsonb else r.content::jsonb end);
end $$;
revoke all on function nf_set_key(text,text,text), nf_has_key(text), nf_ai(text,jsonb) from public;
grant execute on function nf_set_key(text,text,text), nf_has_key(text), nf_ai(text,jsonb) to anon, authenticated;
-- la lecture d'un ticket peut prendre 20 secondes : on laisse 60 secondes au lieu de 3
alter role anon set statement_timeout = '60s';
alter role authenticated set statement_timeout = '60s';
notify pgrst, 'reload config';
