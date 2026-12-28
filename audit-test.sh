#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
./check.sh
javac --release 17 -encoding UTF-8 -cp target/classes -d target/test-classes src/test/java/shop/{FlowTest,AuditTest}.java
java -Djava.awt.headless=true -cp target/classes:target/test-classes:.local/ojdbc11.jar:.local/flatlaf.jar shop.AuditTest
./audit.sh
