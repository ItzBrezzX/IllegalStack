#!/usr/bin/env bash
# Builds both JARs into dist/. Needs JDK 21 and unzip.
set -euo pipefail
cd "$(dirname "$0")"
javac() { java -m jdk.compiler/com.sun.tools.javac.Main "$@"; }
jar() { java -m jdk.jartool/sun.tools.jar.Main "$@"; }
V=$(cat VERSION)
X=""; for p in asm asm.tree asm.commons; do X="$X --add-exports java.base/jdk.internal.org.objectweb.$p=ALL-UNNAMED"; done
rm -rf work dist; mkdir -p work/{stubs,compat,tools,classes} dist
javac -source 8 -target 8 -Xlint:-options -d work/stubs $(find common/stubs -name '*.java')
javac -source 8 -target 8 -Xlint:-options -nowarn -cp work/stubs -d work/compat $(find common/src -name '*.java')
javac $X -d work/tools common/tools/Patcher.java
unzip -q base/IlegalStack-1_0.jar -x 'META-INF/*' plugin.yml -d work/classes
java $X -cp work/tools Patcher work/classes
cp -r work/compat/me work/classes/
package() { # folder, jar suffix
  rm -rf work/$1; cp -r work/classes work/$1
  sed "s/@VERSION@/$V/" $1/plugin.yml > work/$1/plugin.yml
  jar --create --file "dist/IlegalStack-$V-$2.jar" --manifest $1/MANIFEST.MF -C work/$1 .
}
package legacy legacy-1.8-1.19
package modern modern-1.20-26.4
ls -l dist
