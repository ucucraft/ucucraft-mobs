#!/bin/sh
# Run from the Mobs checkout with JAVA_HOME pointing to JDK 25.
set -eu
root=$(pwd)
mkdir -p build/upstream libs
checkout() {
    dir=build/upstream/$1
    if [ ! -d "$dir/.git" ]; then
        git init -q "$dir"
        git -C "$dir" fetch --depth=1 "$2" "$3"
        git -C "$dir" checkout -q --detach FETCH_HEAD
    fi
    test "$(git -C "$dir" rev-parse HEAD)" = "$3"
    test -z "$(git -C "$dir" status --porcelain --untracked-files=no)"
}
checkout BetterMob https://github.com/HyperGaming99/bettermob.git d92cdd670c5302db770e5b4f011e904461d143a9
checkout BetterModel https://github.com/toxicity188/BetterModel.git ca61b8c3110fac7d2ac5526072e5c02e1dc8b978
(cd build/upstream/BetterMob && sh gradlew --no-daemon --configure-on-demand -I "$root/tools/java25.gradle" :bettermob-paper:shadowJar)
cp build/upstream/BetterMob/bettermob-paper/build/libs/bettermob-1.3.0.jar libs/
(
    cd build/upstream/BetterModel
    git apply "$root/tools/bettermodel-26.4.patch"
    trap 'git apply -R "$root/tools/bettermodel-26.4.patch"' EXIT
    sh gradlew --no-daemon --max-workers 3 -I "$root/tools/remap.gradle" :platform:bettermodel-paper:shadowJar
)
cp build/upstream/BetterModel/build/libs/bettermodel-3.10.0-paper.jar libs/
