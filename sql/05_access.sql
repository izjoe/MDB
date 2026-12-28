-- Run as the local provisioning administrator. No catalog privileges for application users.
alter session set current_schema=shop_owner;
delete from access_snapshot;
insert into access_snapshot(account_name,via,priv_name,object_name)
with paths as (
 select distinct connect_by_root grantee account_name,grantee via,granted_role role_name
 from dba_role_privs start with grantee in ('SHOP_SALES','SHOP_FINANCE','SHOP_MANAGER','SHOP_REVIEW')
 connect by nocycle prior granted_role=grantee
), principals as (
 select account_name,role_name principal from paths
 union select account_name,account_name from expected_access
 union select account_name,'PUBLIC' from expected_access
)
select account_name,via,'ROLE',role_name from paths
union select p.account_name,p.principal,t.privilege,t.table_name from principals p
join dba_tab_privs t on p.principal=t.grantee where t.owner='SHOP_OWNER'
union select p.account_name,p.principal,t.privilege,t.table_name||'.'||t.column_name from principals p
join dba_col_privs t on p.principal=t.grantee where t.owner='SHOP_OWNER'
union select p.account_name,p.principal,'SYSTEM',t.privilege from principals p
join dba_sys_privs t on p.principal=t.grantee;
commit;
select result,count(*) from access_review group by result;
select name,line,text from dba_errors where owner='SHOP_OWNER' order by name,line;
declare
 n number;
begin
 select count(*) into n from dba_objects where owner='SHOP_OWNER' and status='INVALID';
 if n>0 then raise_application_error(-20099,'INVALID OBJECTS'); end if;
end;
/
exit
