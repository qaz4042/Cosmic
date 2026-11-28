#!/bin/sh
set -eu

if [ "$#" -ne 0 ]; then
    printf '此脚本无需参数，固定发布到 my4g。\n' >&2
    exit 2
fi

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
cd "$repo"
revision=$(git rev-parse HEAD)
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
trap 'exit 130' INT
trap 'exit 143' HUP TERM

if [ -x /usr/libexec/java_home ]; then
    JAVA_HOME=$(/usr/libexec/java_home -F -v 21)
    export JAVA_HOME
fi

printf '构建 Cosmic 提交 %s\n' "$revision"
git archive --output="$build/source.tar" "$revision" pom.xml src scripts wz config.yaml tools/deploy
tar -xf "$build/source.tar" -C "$build"
(
    cd "$build"
    mvn -B verify
)
jar="$build/target/Cosmic.jar"
digest=$(shasum -a 256 "$jar")
printf 'Cosmic.jar SHA-256 %s\n' "${digest%% *}"

while IFS= read -r path; do
    mkdir -p "$build/publish/scripts/$(dirname -- "$path")"
    cp "$build/scripts/$path" "$build/publish/scripts/$path"
done < "$build/tools/deploy/my4g-scripts.list"

sh "$build/tools/deploy/deploy.sh" "$jar" "$build/publish/scripts"
