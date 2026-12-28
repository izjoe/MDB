whenever sqlerror exit failure rollback
set serveroutput on
alter session set container=FREEPDB1;
alter session set current_schema=shop_owner;
set serveroutput on
declare
 n number;
 x number;
 o number;
begin
 select count(*) into n from orders where customer_id=2;
 if n<>0 then raise_application_error(-20110,'Residual order'); end if;
 select count(*) into n from order_lines l where not exists(select 1 from orders o where o.order_id=l.order_id);
 if n<>0 then raise_application_error(-20111,'Residual line'); end if;
 dbms_output.put_line('T09 PASS no residual header or orphaned lines');
 select order_id into o from payments where reference_no='ACCEPT-01';
 savepoint self_test;
 shop_owner.request_refund(o,1,'QA only');
 select max(refund_id) into x from refunds where order_id=o;
 begin
  shop_owner.decide_refund(x,'APPROVED');
  raise_application_error(-20112,'Self approval accepted');
 exception when others then if sqlcode<>-20010 then raise; end if;
 end;
 select count(*) into n from refunds where refund_id=x and state='PENDING';
 if n<>1 then raise_application_error(-20113,'State changed'); end if;
 rollback to self_test;
 select count(*) into n from refund_events where refund_id=x;
 if n<>0 then raise_application_error(-20114,'Log retained'); end if;
 dbms_output.put_line('T03 PASS same-session self-approval ORA-20010, still pending');
 dbms_output.put_line('T06 PASS rollback to savepoint removed refund and audit record');
end;
/
rollback;
exit
