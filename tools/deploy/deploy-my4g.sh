#!/bin/sh
set -eu

usage() {
    cat <<'HELP'
用法
  sh deploy-my4g.sh [--test] [--allow-migrations]

在当前工作区增量构建 Cosmic 并部署到 my4g；默认跳过单元测试直接打包。
--test 先运行完整单元测试再部署。
--allow-migrations 允许启动时应用与线上不同的数据库迁移。
HELP
}

tests=no
migrations=deny
while [ "$#" -gt 0 ]; do
    case "$1" in
        --test) tests=yes ;;
        --allow-migrations) migrations=allow ;;
        -h|--help) usage; exit 0 ;;
        *) usage >&2; exit 2 ;;
    esac
    shift
done

repo=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
cd "$repo"

if [ -x /usr/libexec/java_home ]; then
    JAVA_HOME=$(/usr/libexec/java_home -F -v 21)
    export JAVA_HOME
fi

revision=$(git rev-parse --short HEAD)
if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
    source_state='工作区含未提交改动'
else
    source_state='工作区干净'
fi
printf '构建 Cosmic %s（%s）\n' "$revision" "$source_state"

if [ "$tests" = yes ]; then
    mvn -B verify
else
    mvn -B -DskipTests package
fi

jar=target/Cosmic.jar
[ -f "$jar" ] || { printf '构建产物缺失：%s\n' "$jar" >&2; exit 1; }
digest=$(shasum -a 256 "$jar")
printf 'Cosmic.jar SHA-256 %s\n' "${digest%% *}"

publish=$(mktemp -d)
trap 'rm -rf -- "$publish"' EXIT
trap 'exit 130' INT
trap 'exit 143' HUP TERM
mkdir -p "$publish/scripts"
while IFS= read -r script_path; do
    mkdir -p "$publish/scripts/$(dirname -- "$script_path")"
    cp "scripts/$script_path" "$publish/scripts/$script_path"
done < tools/deploy/my4g-scripts.list

if [ "$migrations" = allow ]; then
    sh tools/deploy/deploy.sh --allow-migrations "$jar" "$publish/scripts"
else
    sh tools/deploy/deploy.sh "$jar" "$publish/scripts"
fi
