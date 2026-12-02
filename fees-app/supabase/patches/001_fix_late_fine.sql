-- Apply after schema.sql. Late fine is included only after it has been applied.
create or replace function public.invoice_balance(iid uuid) returns numeric
language sql stable security definer set search_path=public as $$
  select greatest(0,
    i.base_amount - i.concession
    + case when i.fine_applied then i.fine_amount else 0 end
    - coalesce((select sum(pa.amount) from public.payment_allocations pa where pa.invoice_id=i.id),0)
  )
  from public.invoices i where i.id=iid
$$;

create or replace function public.apply_overdue_fines(p_today date default current_date)
returns integer language plpgsql security definer set search_path=public as $$
declare n integer;
begin
  if public.current_staff_role()<>'admin' then raise exception 'Admin access required'; end if;
  update public.invoices i
  set fine_applied=true
  where i.fine_applied=false
    and i.due_date<p_today
    and (i.base_amount-i.concession-coalesce(
      (select sum(pa.amount) from public.payment_allocations pa where pa.invoice_id=i.id),0
    ))>0;
  get diagnostics n=row_count;
  return n;
end $$;
