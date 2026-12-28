set serveroutput on
set linesize 220
set pagesize 100
set feedback off
set trimspool on
alter session set current_schema=shop_owner;
select to_char(systimestamp,'YYYY-MM-DD HH24:MI:SS TZH:TZM') checked_at from dual;
select account_name,result,count(*) items from access_review group by account_name,result order by account_name;
select to_char(period,'YYYY-MM') period,paid_orders,received,refunded,net,net_change from monthly_report order by period;
declare
 cursor findings is select src,id,rule_code,detail from audit_findings order by src,id;
 n number;
 missed number;
 unexpected number;
 total_in number;
 total_out number;
begin
 for r in findings loop
  dbms_output.put_line(r.src||' '||r.id||' '||r.rule_code||' '||r.detail);
 end loop;
 with expected as (
  select 'D01' id,'DUPLICATE' code from dual union all select 'D02','DUPLICATE' from dual
  union all select 'M01','MISMATCH' from dual union all select 'S01','SELF_APPROVAL' from dual
  union all select 'L01','OVER_LIMIT' from dual union all select 'A01','ACCESS' from dual
 ), found as (select id,rule_code from audit_findings where src='LAB')
 select count(case when f.id is null then 1 end),count(case when e.id is null then 1 end)
 into missed,unexpected from expected e full outer join found f on f.id=e.id and f.rule_code=e.code;
 dbms_output.put_line('LAB missed='||missed||' unexpected='||unexpected);
 if missed+unexpected<>0 then raise_application_error(-20101,'LAB mismatch'); end if;
 select count(*) into n from audit_findings where src='DB';
 dbms_output.put_line('DB findings='||n);
 select nvl(sum(amount),0) into total_in from payments;
 select nvl(sum(amount),0) into total_out from refunds where state='PAID';
 select count(*) into n from (select nvl(sum(received),0) a,nvl(sum(refunded),0) b,nvl(sum(net),0) c from cash_daily)
 where a=total_in and b=total_out and c=total_in-total_out;
 if n<>1 then raise_application_error(-20102,'Independent totals mismatch'); end if;
 dbms_output.put_line('BASE payments='||total_in||' refunds='||total_out||' net='||(total_in-total_out)||' reconciled');
 select count(*) into n from (
  select order_id,received,refunded,available,retained from order_list
  minus
  select o.order_id,nvl(p.amount,0),nvl(r.paid,0),nvl(p.amount,0)-nvl(r.reserved,0),nvl(p.amount,0)-nvl(r.paid,0)
  from orders o left join payments p on p.order_id=o.order_id
  left join (select order_id,sum(case when state='PAID' then amount else 0 end) paid,
   sum(case when state in ('PAID','APPROVED') then amount else 0 end) reserved from refunds group by order_id) r
  on r.order_id=o.order_id);
 if n<>0 then raise_application_error(-20103,'Order mismatch'); end if;
 dbms_output.put_line('Order reconciliation: PASS');
 savepoint lab;
 update audit_samples set received=total where sample_id='M01';
 select count(*) into n from audit_findings where src='LAB' and id='M01';
 dbms_output.put_line('M01 corrected 100 / 100; exceptions='||n);
 if n<>0 then raise_application_error(-20104,'Correction failed'); end if;
 rollback to lab;
 select count(*) into n from audit_findings where src='LAB' and id='M01';
 if n<>1 then raise_application_error(-20105,'Fixture restore failed'); end if;
 dbms_output.put_line('M01 fixture restored after retest');
 -- Simulate a nested privilege only in the snapshot. No actual write access is granted.
 insert into access_snapshot(account_name,via,priv_name,object_name) values('SHOP_REVIEW','LAB_NESTED','UPDATE','PAYMENTS');
 select count(*) into n from access_review where via='LAB_NESTED' and result='EXTRA';
 dbms_output.put_line('Simulated excess UPDATE on PAYMENTS before removal='||n);
 if n<>1 then raise_application_error(-20106,'Privilege not detected'); end if;
 rollback to lab;
 select count(*) into n from access_review where via='LAB_NESTED';
 dbms_output.put_line('Simulated excess after removal='||n);
 if n<>0 then raise_application_error(-20107,'Privilege retest failed'); end if;
end;
/
rollback;
exit
