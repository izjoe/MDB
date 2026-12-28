#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
db=is210-shop-db
test "$(docker inspect -f '{{index .Config.Labels "is210.shop"}}' "$db")" = demo
{
  echo 'whenever sqlerror exit failure rollback'
  echo 'set sqlblanklines on'
  echo 'alter session set container=FREEPDB1;'
  sed '/^exit$/d' sql/05_access.sql
  cat sql/audit_verify.sql
} | docker exec -i "$db" sqlplus -s / as sysdba
