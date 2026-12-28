create or replace trigger log_refund after insert or update of state on refunds for each row
begin
 insert into refund_events(event_id,refund_id,actor,old_state,new_state)
 values(shop_ids.nextval,:new.refund_id,sys_context('USERENV','SESSION_USER'),:old.state,:new.state);
end;
/
create or replace function refund_limit(p_order number) return number as
 v_limit number;
begin
 select available into v_limit from order_list where order_id=p_order;
 return v_limit;
exception when no_data_found then raise_application_error(-20006,'ORDER');
end;
/
create or replace procedure collect_payment(p_order number,p_ref varchar2) as
 v_total number;
begin
 select total into v_total from order_list where order_id=p_order and state='CONFIRMED';
 insert into payments(order_id,reference_no,amount,cashier)
 values(p_order,upper(trim(p_ref)),v_total,sys_context('USERENV','SESSION_USER'));
exception
 when no_data_found then raise_application_error(-20006,'ORDER');
 when dup_val_on_index then raise_application_error(-20007,'DUPLICATE');
end;
/
create or replace procedure request_refund(p_order number,p_amount number,p_reason varchar2) as
begin
 if p_amount is null or p_amount<=0 or p_amount<>trunc(p_amount) or p_amount>refund_limit(p_order)
 then raise_application_error(-20008,'LIMIT'); end if;
 insert into refunds(refund_id,order_id,amount,reason,state,requester)
 values(shop_ids.nextval,p_order,p_amount,trim(p_reason),'PENDING',sys_context('USERENV','SESSION_USER'));
end;
/
create or replace procedure decide_refund(p_id number,p_decision varchar2) as
 v_row refunds%rowtype;
 v_paid number;
 v_actor varchar2(128):=sys_context('USERENV','SESSION_USER');
begin
 select * into v_row from refunds where refund_id=p_id for update wait 5;
 if v_row.state<>'PENDING' or p_decision is null or p_decision not in ('APPROVED','REJECTED')
 then raise_application_error(-20009,'STATE'); end if;
 if v_actor=v_row.requester then raise_application_error(-20010,'SELF'); end if;
 if p_decision='APPROVED' then
   select amount into v_paid from payments where order_id=v_row.order_id for update wait 5;
   if v_row.amount>refund_limit(v_row.order_id) then raise_application_error(-20008,'LIMIT'); end if;
 end if;
 update refunds set state=p_decision,reviewer=v_actor,reviewed_at=systimestamp where refund_id=p_id;
exception when no_data_found then raise_application_error(-20009,'STATE');
end;
/
create or replace procedure pay_refund(p_id number) as
begin
 update refunds set state='PAID',cashier=sys_context('USERENV','SESSION_USER'),paid_at=systimestamp
 where refund_id=p_id and state='APPROVED';
 if sql%rowcount=0 then raise_application_error(-20009,'STATE'); end if;
end;
/
grant execute on collect_payment to r_shop_finance;
grant execute on request_refund to r_shop_sales;
grant execute on decide_refund to r_shop_manager;
grant execute on pay_refund to r_shop_finance;
select name,line,text from dba_errors where owner='SHOP_OWNER' order by name,line;
declare
 n number;
begin
 select count(*) into n from dba_objects where owner='SHOP_OWNER' and status='INVALID';
 if n>0 then raise_application_error(-20099,'INVALID OBJECTS'); end if;
end;
/
