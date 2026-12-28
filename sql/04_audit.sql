-- The demo container records timestamp columns in UTC. Group by Vietnam business date.
create or replace view cash_daily as
with movements as (
 select trunc(paid_at+interval '7' hour) business_day, amount inflow,0 outflow,1 sales_count
 from payments
 union all
 select trunc(paid_at+interval '7' hour),0,amount,0 from refunds where state='PAID'
)
select business_day,sum(sales_count) paid_orders,sum(inflow) received,sum(outflow) refunded,
 sum(inflow-outflow) net from movements group by business_day;

create or replace view cash_monthly as
with months as (
 select trunc(business_day,'MM') period,sum(paid_orders) paid_orders,sum(received) received,
 sum(refunded) refunded,sum(net) net from cash_daily group by trunc(business_day,'MM')
)
select m.*, net-lag(net) over(order by period) net_change from months m;
create or replace synonym monthly_report for shop_owner.cash_monthly;
grant select on cash_daily to r_shop_manager,r_shop_review;
grant select on cash_monthly to r_shop_manager,r_shop_review;

create or replace view audit_trail as
 select e.event_id,r.order_id,e.refund_id,r.amount,e.actor,e.old_state,e.new_state,
 e.changed_at+interval '7' hour changed_local
 from refund_events e join refunds r on r.refund_id=e.refund_id;
grant select on audit_trail to r_shop_manager,r_shop_review;

-- Isolated review samples. No test transaction enters the accounting tables.
create table if not exists audit_samples(
 sample_id varchar2(12) primary key, reference_no varchar2(60), total number, received number,
 requester varchar2(128),reviewer varchar2(128), reserved number, extra_access varchar2(160));
merge into audit_samples s using (
 select 'D01' id,'DUP' ref,100 t,100 p,'S' a,'M' b,30 r,cast(null as varchar2(160)) x from dual
 union all select 'D02','DUP',100,100,'S','M',0,null from dual
 union all select 'M01','M1',100,90,'S','M',0,null from dual
 union all select 'S01','S1',100,100,'S','S',20,null from dual
 union all select 'L01','L1',100,100,'S','M',110,null from dual
 union all select 'A01','A1',100,100,'S','M',0,'SHOP_REVIEW UPDATE PAYMENTS' from dual
 union all select 'OK1','OK1',100,100,'S','M',100,null from dual
 union all select 'OK2',null,100,null,null,null,0,null from dual
) d on(s.sample_id=d.id)
when not matched then insert values(d.id,d.ref,d.t,d.p,d.a,d.b,d.r,d.x);
commit;

create table if not exists access_snapshot(
 account_name varchar2(128),via varchar2(128),priv_name varchar2(128),object_name varchar2(128),
 checked_at timestamp default systimestamp);
create or replace view expected_access as
with accounts as (
 select 'SHOP_SALES' u from dual union all select 'SHOP_MANAGER' from dual
 union all select 'SHOP_REVIEW' from dual union all select 'SHOP_FINANCE' from dual
), rules as (
 select u, 'SELECT' priv, column_value obj from accounts cross join
 table(sys.odcivarchar2list('CATALOG','LINE_LIST','ORDER_LIST','REFUND_LIST'))
 union all select u,'SELECT',column_value from accounts cross join
 table(sys.odcivarchar2list('EVENT_LIST','CASH_DAILY','CASH_MONTHLY','AUDIT_TRAIL','AUDIT_FINDINGS','ACCESS_REVIEW'))
 where u in ('SHOP_MANAGER','SHOP_REVIEW')
 union all select 'SHOP_MANAGER','SELECT','PRODUCT_LIST' from dual
 union all select 'SHOP_SALES','SELECT','CUSTOMER_LIST' from dual
 union all select 'SHOP_SALES','EXECUTE',column_value from table(sys.odcivarchar2list('SAVE_ORDER','CONFIRM_ORDER','SAVE_CUSTOMER','REQUEST_REFUND'))
 union all select 'SHOP_MANAGER','EXECUTE',column_value from table(sys.odcivarchar2list('SAVE_PRODUCT','REMOVE_PRODUCT','DECIDE_REFUND'))
 union all select 'SHOP_FINANCE','EXECUTE',column_value from table(sys.odcivarchar2list('COLLECT_PAYMENT','PAY_REFUND'))
 union all select u,'SYSTEM','CREATE SESSION' from accounts
 union all select u,'ROLE','R_'||u from accounts
)
select u account_name,case when priv in ('SYSTEM','ROLE') then u else 'R_'||u end via,priv priv_name,obj object_name from rules;
create or replace view access_review as
 select coalesce(s.account_name,e.account_name) account_name,coalesce(s.via,e.via) via,
 coalesce(s.priv_name,e.priv_name) priv_name,coalesce(s.object_name,e.object_name) object_name,
 case when s.account_name is null then 'MISSING' when e.account_name is null then 'EXTRA' else 'OK' end result,
 (select max(checked_at) from access_snapshot)+interval '7' hour checked_local
 from access_snapshot s full outer join expected_access e
 on s.account_name=e.account_name and s.via=e.via and s.priv_name=e.priv_name and s.object_name=e.object_name;
grant select on access_review to r_shop_manager,r_shop_review;

create or replace view audit_findings as
with facts as (
 select 'DB' src,to_char(o.order_id) id,o.reference_no ref,o.total,o.received,o.received-o.available reserved
 from order_list o where o.reference_no is not null
 union all select 'LAB',sample_id,reference_no,total,received,reserved from audit_samples
), counted as (
 select f.*,count(*) over(partition by src,ref) copies from facts f
)
select src,id,'DUPLICATE' rule_code,ref detail from counted where ref is not null and copies>1
union all select src,id,'MISMATCH',total||' / '||received from facts where total<>received
union all select src,id,'OVER_LIMIT',reserved||' / '||received from facts where reserved>received
union all select 'DB',to_char(refund_id),'SELF_APPROVAL',requester from refunds where requester=reviewer
union all select 'LAB',sample_id,'SELF_APPROVAL',requester from audit_samples where requester=reviewer
union all select 'LAB',sample_id,'ACCESS',extra_access from audit_samples where extra_access is not null
union all select 'DB',account_name,'ACCESS',result||' '||via||' '||priv_name||' '||object_name from access_review where result<>'OK';
grant select on audit_findings to r_shop_manager,r_shop_review;
