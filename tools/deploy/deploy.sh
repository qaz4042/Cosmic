#!/bin/sh
set -eu

usage() {
    cat <<'HELP'
用法
  sh deploy.sh [--check] [--allow-migrations] <发布 JAR> [脚本目录]

脚本目录以 Cosmic 的 scripts/ 为根，例如其中的 npc/123.js 会发布到 scripts/npc/123.js。
--check 只上传到暂存缓存并检查发布内容，不改动线上文件。
--allow-migrations 允许启动时应用与线上不同的数据库迁移。
HELP
}

mode=deploy
migrations=deny
while [ "$#" -gt 0 ]; do
    case "$1" in
        --check) mode=check ;;
        --allow-migrations) migrations=allow ;;
        -h|--help) usage; exit 0 ;;
        --) shift; break ;;
        -*) usage >&2; exit 2 ;;
        *) break ;;
    esac
    shift
done
if [ "$#" -lt 1 ] || [ "$#" -gt 2 ] || [ ! -f "$1" ]; then
    usage >&2
    exit 2
fi

tool_dir=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
stage=$(mktemp -d)
cleanup() {
    rm -rf -- "$stage"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' HUP TERM

cp -- "$1" "$stage/Cosmic.jar"
if [ "$#" -eq 2 ]; then
    [ -d "$2" ] || { printf '脚本目录不存在：%s\n' "$2" >&2; exit 2; }
    mkdir "$stage/scripts"
    cp -R -- "$2/." "$stage/scripts/"
fi
cp "$tool_dir/release-files.py" "$stage/"

# 与远端上次上传的同名文件做增量比对；JAR 未变的字节块不再重传。
# 远端缓存仅作传输基线，线上文件仍由 remote.sh 在发布目录内备份和原子替换。
remote_cache=/opt/maple-poc/.cosmic-release-cache
rsync -a --delete -e "ssh -o BatchMode=yes -o ConnectTimeout=8" \
    "$stage/" "my4g:$remote_cache/"
ssh -o BatchMode=yes my4g "sh -s -- '$mode' '$remote_cache' '$migrations'" \
    < "$tool_dir/remote.sh"
