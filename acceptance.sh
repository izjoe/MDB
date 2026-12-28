#!/bin/bash
# A separate checkout and a disposable Oracle server keep acceptance data out of the demo.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p target
dir=$(mktemp -d "$PWD/target/qa.XXXXXXXX")
name="is210-qa-$(openssl rand -hex 6)"
docker info >/dev/null
cp -R src sql check.sh flow-test.sh audit-test.sh run.sh "$dir/"
sed -e "s/is210-shop-db/$name/g" -e 's/15219/15229/g' -e 's/docker run -d/docker run --rm -d/' setup.sh > "$dir/setup.sh"
sed "s/is210-shop-db/$name/g" audit.sh > "$dir/audit.sh"
chmod +x "$dir/audit.sh"
sed 's/15219/15229/g' src/main/java/shop/Catalog.java > "$dir/src/main/java/shop/Catalog.java"
grep -q ':15229/FREEPDB1' "$dir/src/main/java/shop/Catalog.java"
if [[ -f .local/flatlaf.jar && -f .local/ojdbc11.jar ]]; then
  mkdir -p "$dir/.local"
  cp .local/flatlaf.jar .local/ojdbc11.jar "$dir/.local/"
fi
cd "$dir"
trap 'docker stop "$name" >/dev/null 2>&1 || true' EXIT
bash setup.sh
./flow-test.sh
./audit-test.sh
javac --release 17 -encoding UTF-8 -cp target/classes:target/test-classes -d target/test-classes src/test/java/shop/Acceptance.java
java -Djava.awt.headless=true -cp 'target/classes:target/test-classes:.local/*' shop.Acceptance
docker exec -i "$name" sqlplus -s / as sysdba <sql/acceptance.sql
