set sqlblanklines on
alter session set current_schema=shop_owner;
create sequence if not exists shop_ids start with 1001 nocache;
create table if not exists customers (
 customer_id number primary key, name varchar2(120 char) not null, phone varchar2(24 char));
create table if not exists orders (
 order_id number primary key, customer_id number not null references customers,
 state varchar2(12) not null check(state in ('DRAFT','CONFIRMED')),
 creator varchar2(128) not null, created_at timestamp default systimestamp not null,
 revision number default 1 not null);
create table if not exists order_lines (
 order_id number references orders, product_id number references products,
 quantity number(6) not null check(quantity>0), price number(14) not null check(price>0),
 primary key(order_id,product_id));
create table if not exists payments (
 order_id number primary key references orders, reference_no varchar2(60 char) not null unique,
 amount number(22) not null check(amount>0), cashier varchar2(128) not null,
 paid_at timestamp default systimestamp not null);
create table if not exists refunds (
 refund_id number primary key, order_id number not null references payments,
 amount number(22) not null check(amount>0), reason varchar2(250 char) not null,
 state varchar2(12) not null check(state in ('PENDING','APPROVED','REJECTED','PAID')),
 requester varchar2(128) not null, reviewer varchar2(128), cashier varchar2(128),
 requested_at timestamp default systimestamp not null, reviewed_at timestamp, paid_at timestamp,
 check(requester<>reviewer));
create table if not exists refund_events (
 event_id number primary key, refund_id number not null references refunds,
 actor varchar2(128) not null, changed_at timestamp default systimestamp not null,
 old_state varchar2(12), new_state varchar2(12) not null);
merge into customers c using (select 1 id from dual union all select 2 from dual) d
on(c.customer_id=d.id) when not matched then insert(customer_id,name,phone)
values(d.id,'Minh Anh','090000000'||d.id);
commit;

create or replace view product_list as select product_id,name,price,active from products;
create or replace view customer_list as select customer_id,name,phone from customers;
create or replace view line_list as
 select l.order_id,l.product_id,p.name,l.quantity,l.price,l.quantity*l.price subtotal
 from order_lines l join products p on p.product_id=l.product_id;
create or replace view order_list as
 select o.order_id,o.customer_id,c.name,o.state,l.total,nvl(p.amount,0) received,
 nvl(r.spent,0) refunded,nvl(p.amount,0)-nvl(r.spent,0) retained,
 nvl(p.amount,0)-nvl(r.reserved,0) available,p.reference_no,o.revision,o.created_at
 from orders o join customers c on c.customer_id=o.customer_id
 join (select order_id,sum(quantity*price) total from order_lines group by order_id) l on l.order_id=o.order_id
 left join payments p on p.order_id=o.order_id
 left join (select order_id,sum(case when state='PAID' then amount else 0 end) spent,
 sum(case when state in ('APPROVED','PAID') then amount else 0 end) reserved
 from refunds group by order_id) r on r.order_id=o.order_id;
create or replace view refund_list as
 select refund_id,order_id,amount,reason,state,requester,reviewer,cashier,requested_at,reviewed_at,paid_at from refunds;
create or replace view event_list as select * from refund_events;
grant select on product_list to r_shop_manager;
grant select on customer_list to r_shop_sales;
grant select on line_list to r_shop_sales,r_shop_finance,r_shop_manager,r_shop_review;
grant select on order_list to r_shop_sales,r_shop_finance,r_shop_manager,r_shop_review;
grant select on refund_list to r_shop_sales,r_shop_finance,r_shop_manager,r_shop_review;
grant select on event_list to r_shop_manager,r_shop_review;

create or replace procedure save_product(p_id number,p_name varchar2,p_price number,p_active number) as
begin
 if p_price<>trunc(p_price) or p_price<=0 then raise_application_error(-20001,'PRICE'); end if;
 if p_id is null then
   insert into products values(shop_ids.nextval,trim(p_name),p_price,p_active);
 else
   update products set name=trim(p_name),price=p_price,active=p_active where product_id=p_id;
   if sql%rowcount=0 then raise_application_error(-20002,'PRODUCT'); end if;
 end if;
end;
/
create or replace procedure remove_product(p_id number) as
begin
 delete from products where product_id=p_id;
 if sql%rowcount=0 then raise_application_error(-20002,'PRODUCT'); end if;
end;
/
create or replace procedure save_customer(p_id number,p_name varchar2,p_phone varchar2) as
begin
 if p_id is null then
   insert into customers values(shop_ids.nextval,trim(p_name),trim(p_phone));
 else
   update customers set name=trim(p_name),phone=trim(p_phone) where customer_id=p_id;
   if sql%rowcount=0 then raise_application_error(-20003,'CUSTOMER'); end if;
 end if;
end;
/
-- Replace a draft atomically. The revision prevents stale edits from overwriting newer ones.
create or replace procedure save_order(p_id in out number,p_customer number,p_revision number,p_lines clob) as
 v_price number;
 v_count number:=0;
begin
 if p_id is null then
   p_id:=shop_ids.nextval;
   insert into orders(order_id,customer_id,state,creator)
   values(p_id,p_customer,'DRAFT',sys_context('USERENV','SESSION_USER'));
 else
   update orders set customer_id=p_customer,revision=revision+1
   where order_id=p_id and state='DRAFT' and revision=p_revision;
   if sql%rowcount=0 then raise_application_error(-20004,'STALE'); end if;
   delete from order_lines where order_id=p_id;
 end if;
 for x in (select pid,qty from json_table(p_lines,'$[*]' error on error
   columns(pid number path '$.id', qty number path '$.qty')) order by pid) loop
   if x.qty is null or x.qty<>trunc(x.qty) or x.qty<=0 then raise_application_error(-20005,'QUANTITY'); end if;
   select price into v_price from products where product_id=x.pid and active=1 for update wait 5;
   insert into order_lines values(p_id,x.pid,x.qty,v_price);
   v_count:=v_count+1;
 end loop;
 if v_count=0 then raise_application_error(-20005,'EMPTY'); end if;
exception when no_data_found then raise_application_error(-20002,'PRODUCT');
end;
/
create or replace procedure confirm_order(p_id number,p_revision number) as
begin
 update orders set state='CONFIRMED',revision=revision+1
 where order_id=p_id and revision=p_revision and state='DRAFT';
 if sql%rowcount=0 then raise_application_error(-20004,'STALE'); end if;
end;
/
grant execute on save_product to r_shop_manager;
grant execute on remove_product to r_shop_manager;
grant execute on save_customer to r_shop_sales;
grant execute on save_order to r_shop_sales;
grant execute on confirm_order to r_shop_sales;
