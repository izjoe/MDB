#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
./check.sh
javac --release 17 -encoding UTF-8 -cp target/classes:target/test-classes -d target/test-classes src/test/java/shop/FlowTest.java src/test/java/shop/ScreenTest.java
java -cp target/classes:target/test-classes:.local/ojdbc11.jar:.local/flatlaf.jar shop.FlowTest
java -Djava.awt.headless=true -cp target/classes:target/test-classes:.local/ojdbc11.jar:.local/flatlaf.jar shop.ScreenTest
