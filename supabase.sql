-- Nos frais : espace commun du foyer (à coller une seule fois dans Supabase › SQL Editor, puis Run)
create table if not exists nf_items(
  foyer text not null,
  id text not null,
  data jsonb,
  deleted boolean not null default false,
  updated_at timestamptz not null default clock_timestamp(),
  primary key(foyer,id)
);
alter table nf_items enable row level security;
revoke all on nf_items from anon, authenticated;
create or replace function nf_pull(p_foyer text, p_since timestamptz)
returns setof nf_items language sql security definer set search_path=public as $$
  select * from nf_items
  where foyer=p_foyer and length(p_foyer)>=20 and updated_at>coalesce(p_since,'epoch'::timestamptz)
  order by updated_at
$$;
create or replace function nf_push(p_foyer text, p_items jsonb)
returns timestamptz language plpgsql security definer set search_path=public as $$
declare it jsonb;
begin
  if length(p_foyer)<20 then raise exception 'code foyer trop court'; end if;
  for it in select * from jsonb_array_elements(p_items) loop
    insert into nf_items(foyer,id,data,deleted,updated_at)
    values(p_foyer,it->>'id',it->'data',coalesce((it->>'deleted')::boolean,false),clock_timestamp())
    on conflict(foyer,id) do update set data=excluded.data,deleted=excluded.deleted,updated_at=clock_timestamp();
  end loop;
  return clock_timestamp();
end $$;
revoke all on function nf_pull(text,timestamptz), nf_push(text,jsonb) from public;
grant execute on function nf_pull(text,timestamptz), nf_push(text,jsonb) to anon, authenticated;
