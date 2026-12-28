declare
  n number;
  procedure ensure_user(u varchar2, auth varchar2) is
  begin
    select count(*) into n from dba_users where username=u;
    if n=0 then execute immediate 'create user '||u||' '||auth; end if;
  end;
  procedure demo(u varchar2, pw varchar2) is
    r varchar2(30) := 'R_'||u;
  begin
    ensure_user(u, 'identified by "'||pw||'"');
    select count(*) into n from dba_roles where role=r;
    if n=0 then execute immediate 'create role '||r; end if;
    execute immediate 'grant create session, '||r||' to '||u;
  end;
begin
  ensure_user('SHOP_OWNER','no authentication');
  demo('SHOP_SALES','&SHOP_SALES');
  demo('SHOP_FINANCE','&SHOP_FINANCE');
  demo('SHOP_MANAGER','&SHOP_MANAGER');
  demo('SHOP_REVIEW','&SHOP_REVIEW');
end;
/
alter user shop_owner quota 20M on users;
declare
  n number;
begin
  select count(*) into n from dba_tables where owner='SHOP_OWNER' and table_name='PRODUCTS';
  if n=0 then
    execute immediate 'create table shop_owner.products (
      product_id number(10) primary key, name varchar2(120 char) not null,
      price number(14) not null check(price>0), active number(1) default 1 not null check(active in (0,1)))';
  end if;
end;
/
merge into shop_owner.products p using (
  select 101 id, unistr('B\00E0n ph\00EDm') label, 600000 price from dual union all
  select 102, unistr('Chu\1ED9t'), 200000 from dual
) s on (p.product_id=s.id)
when not matched then insert(product_id,name,price) values(s.id,s.label,s.price);
commit;
create or replace view shop_owner.catalog as
select product_id,name,price from shop_owner.products where active=1;
grant select on shop_owner.catalog to r_shop_sales,r_shop_finance,r_shop_manager,r_shop_review;
select banner from v$version;
