#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p .local target/classes
if [[ "${1:-}" != --demo && "${1:-}" != --test && ! -f .local/ojdbc11.jar ]]; then
  curl -fsSL https://repo.maven.apache.org/maven2/com/oracle/database/jdbc/ojdbc11/23.6.0.24.10/ojdbc11-23.6.0.24.10.jar -o .local/driver.tmp
  mv .local/driver.tmp .local/ojdbc11.jar
fi
if [[ ! -f .local/flatlaf.jar ]]; then
  curl -fsSL https://repo.maven.apache.org/maven2/com/formdev/flatlaf/3.6.1/flatlaf-3.6.1.jar -o .local/theme.tmp
  mv .local/theme.tmp .local/flatlaf.jar
fi
javac --release 17 -encoding UTF-8 -d target/classes src/main/java/shop/*.java
exec java -cp target/classes:.local/ojdbc11.jar:.local/flatlaf.jar shop.App "$@"
