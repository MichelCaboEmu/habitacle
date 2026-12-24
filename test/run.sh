#!/bin/bash
# exécute le vrai code de l'interface et de la scène (hors Habitacle, MainActivity et CanLink, qui parlent à Android) sur ce poste
cd "$(dirname "$0")/.."; mkdir -p build; unset JAVA_TOOL_OPTIONS; J=/usr/lib/jvm/default-java/include; [ -d $J ] || J=$(dirname $(dirname $(readlink -f $(which javac))))/include
[ build/gl.c -nt test/gen.py ] || python3 test/gen.py || exit 1; [ build/libgl.so -nt build/gl.c ] || gcc -O2 -shared -fPIC -I$J -I$J/linux build/gl.c -o build/libgl.so -lEGL -lGLESv2 || exit 1
mkdir -p build/t; javac -nowarn -encoding UTF-8 -cp /usr/share/java/com.android.json.jar -d build/t $(find test/shim -name "*.java") $(ls app/src/com/habitacle/launcher/*.java | grep -v "MainActivity\|MediaWatch\|UpdateReceiver\|CanLink\|Habitacle.java") test/*.java 2>&1 | grep -v "^Picked"
LIBGL_ALWAYS_SOFTWARE=1 java -Xmx${MEM:-2g} -Djava.awt.headless=true -cp build/t:/usr/share/java/com.android.json.jar "$@" 2>&1 | grep -v "^Picked"
