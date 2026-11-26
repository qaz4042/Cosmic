#!/bin/sh
set -eu

usage() {
    cat <<'HELP'
用法
  sh deploy.sh [--check] [--allow-migrations] <发布 JAR> [脚本目录]

脚本目录以 Cosmic 的 scripts/ 为根，例如其中的 npc/123.js 会发布到 scripts/npc/123.js。
--check 只上传到临时目录并检查发布内容。
--allow-migrations 允许启动时应用与线上不同的 Liquibase 资源。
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
remote_stage=
cleanup() {
    rm -rf -- "$stage"
    if [ -n "$remote_stage" ]; then
        ssh -o BatchMode=yes my4g "rm -rf -- '$remote_stage'" </dev/null || true
    fi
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
COPYFILE_DISABLE=1 tar --format ustar -C "$stage" -czf "$stage/upload.tar.gz" \
    Cosmic.jar release-files.py ${2:+scripts}

remote_stage=$(ssh -o BatchMode=yes -o ConnectTimeout=8 my4g \
    'mktemp -d /opt/maple-poc/.cosmic-upload.XXXXXXXX')
case "$remote_stage" in
    /opt/maple-poc/.cosmic-upload.????????) ;;
    *) remote_stage=; printf '服务器返回了无效的暂存路径。\n' >&2; exit 1 ;;
esac
scp -q -o BatchMode=yes "$stage/upload.tar.gz" "my4g:$remote_stage/upload.tar.gz"
ssh -o BatchMode=yes my4g "tar -xzf '$remote_stage/upload.tar.gz' -C '$remote_stage' && rm '$remote_stage/upload.tar.gz'"
ssh -o BatchMode=yes my4g "sh -s -- '$mode' '$remote_stage' '$migrations'" \
    < "$tool_dir/remote.sh"
