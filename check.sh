#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_TOOL_OPTIONS="-Djava.awt.headless=true"
./run.sh --check
javac --release 17 -encoding UTF-8 -cp target/classes -d target/test-classes src/test/java/shop/LoginTest.java
java -cp target/classes:target/test-classes:.local/ojdbc11.jar:.local/flatlaf.jar shop.LoginTest
