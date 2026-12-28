#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
javac --release 17 -encoding UTF-8 -d target/classes src/main/java/shop/*.java
javac --release 17 -encoding UTF-8 -cp target/classes -d target/test-classes src/test/java/shop/*.java
java -Djava.awt.headless=true -cp 'target/classes:target/test-classes:.local/*' shop.Preview
