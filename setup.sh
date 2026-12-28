#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
mkdir -p .local
chmod 700 .local
docker info >/dev/null
db=is210-shop-db
if ! docker container inspect "$db" >/dev/null 2>&1; then
  for user in admin SHOP_SALES SHOP_FINANCE SHOP_MANAGER SHOP_REVIEW; do
    if [[ ! -s ".local/$user" ]]; then
      secret=$(openssl rand -hex 12)
      printf 'Az9%s\n' "$secret" > ".local/$user"
    fi
  done
  docker run -d --name "$db" --label is210.shop=demo -p 127.0.0.1:15219:1521 \
    -v "$PWD/.local/admin:/run/secrets/admin:ro" -e ORACLE_PASSWORD_FILE=/run/secrets/admin \
    gvenzl/oracle-free:23-slim-faststart
fi
test "$(docker inspect -f '{{index .Config.Labels "is210.shop"}}' "$db")" = demo
for user in SHOP_SALES SHOP_FINANCE SHOP_MANAGER SHOP_REVIEW; do
  grep -Eq '^Az9[0-9a-f]{24}$' ".local/$user" || { echo "Kiểm tra .local/$user"; exit 1; }
done
docker start "$db" >/dev/null
for i in {1..90}; do
  if docker exec "$db" healthcheck.sh >/dev/null 2>&1; then break; fi
  sleep 2
done
docker exec "$db" healthcheck.sh
{
  echo 'whenever sqlerror exit failure'
  echo 'set verify off echo off'
  echo 'alter session set container=FREEPDB1;'
  for user in SHOP_SALES SHOP_FINANCE SHOP_MANAGER SHOP_REVIEW; do
    echo "define $user = $(cat ".local/$user")"
  done
  cat sql/01_catalog.sql sql/02_sales.sql sql/03_money.sql sql/04_audit.sql sql/05_access.sql
} | docker exec -i "$db" sqlplus -s / as sysdba
