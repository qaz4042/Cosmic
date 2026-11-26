#!/bin/sh
set -eu

case "${1:-}" in
    -h|--help) printf '用法\n  sh restart.sh [--check]\n'; exit 0 ;;
    --check) mode=status ;;
    '') mode=restart ;;
    *) printf '用法\n  sh restart.sh [--check]\n' >&2; exit 2 ;;
esac
[ "$#" -le 1 ] || exit 2

tool_dir=$(CDPATH='' cd -- "$(dirname -- "$0")" && pwd)
exec ssh -o BatchMode=yes -o ConnectTimeout=8 my4g "sh -s -- '$mode'" < "$tool_dir/remote.sh"
