#!/bin/sh
set -eu

mode=$1
upload=${2:-}
migrations=${3:-deny}
cd /opt/maple-poc
live=$PWD/cosmic

fail() {
    printf '%s\n' "$*" >&2
    exit 1
}

compose() {
    docker compose --ansi never "$@"
}

game_id() {
    compose ps --all --quiet game
}

game_ports() {
    for port in 8484 7575 7576 7577; do
        mapping=$(compose port game "$port") || return 1
        host_port=${mapping##*:}
        case "$host_port" in
            ''|*[!0-9]*) return 1 ;;
        esac
        printf '%s\n' "$host_port"
    done
}

probe() {
    mapped_ports=$(game_ports) || return 1
    # Docker publishes these ports on IPv4, as verified in the live Compose project.
    # shellcheck disable=SC2086
    python3 - $mapped_ports <<'PY'
import socket
import struct
import sys

for value in sys.argv[1:]:
    port = int(value)
    try:
        with socket.create_connection(("127.0.0.1", port), timeout=2) as connection:
            with connection.makefile("rb") as stream:
                hello = stream.read(16)
            if len(hello) != 16 or struct.unpack_from("<HH", hello) != (14, 83):
                raise ValueError("invalid v83 handshake")
    except (OSError, ValueError) as error:
        sys.exit(f"端口 {port} 握手失败：{error}")
print("登录和三个频道均通过 v83 握手。")
PY
}

wait_online() {
    container=$(game_id) || return 1
    [ -n "$container" ] || return 1
    started=$(docker inspect --format '{{.State.StartedAt}}' "$container") || return 1
    attempts=0
    while [ "$attempts" -lt 60 ]; do
        [ "$(docker inspect --format '{{.State.Running}}' "$container")" = true ] || break
        if compose logs --no-color --since "$started" game 2>/dev/null |
            grep -q 'Cosmic is now online' && probe; then
            return 0
        fi
        attempts=$((attempts + 1))
        sleep 2
    done
    compose logs --no-color --since "$started" --tail 60 game >&2
    return 1
}

compose config --quiet
if [ "$mode" = status ]; then
    compose ps game db
    probe
    exit
fi

exec 9>.cosmic-maintenance.lock
flock -n 9 || fail '另一项 Cosmic 部署或重启正在运行。'
container=$(game_id)
[ -n "$container" ] || fail '找不到 game 容器。'
if [ "$mode" = restart ]; then
    compose restart -t 90 game
    wait_online || fail '重启后未通过在线检查，请查看 game 日志。'
    exit
fi

release=
backup=
files() {
    python3 "$upload/release-files.py" "$1" "$upload" "$live" "$backup" "$migrations"
}
files check
if [ "$mode" = check ]; then
    printf '发布检查通过。\n'
    exit
fi

mkdir -p releases
release=$(mktemp -d "$PWD/releases/$(date +%Y%m%d-%H%M%S)-XXXXXXXX")
mkdir "$release/candidate"
cp -R -- "$upload/." "$release/candidate/"
upload=$release/candidate
backup=$release/backup
files backup
printf '发布前备份保存在 %s\n' "$backup"

restore_needed=no
rollback() {
    result=$?
    trap - EXIT
    trap '' HUP INT TERM
    if [ "$result" -ne 0 ]; then
        if [ "$restore_needed" = yes ]; then
            printf '发布失败，正在恢复旧版文件。\n' >&2
            if ! compose stop -t 90 game || ! files restore; then
                printf '自动恢复文件失败。备份位于 %s\n' "$backup" >&2
                exit "$result"
            fi
        fi
        if compose start game && wait_online; then
            printf '旧版服务已恢复。\n' >&2
        else
            printf '旧版服务未通过在线检查。备份位于 %s\n' "$backup" >&2
        fi
    fi
    exit "$result"
}
trap rollback EXIT
trap 'exit 130' INT
trap 'exit 143' HUP TERM

compose stop -t 90 game
if [ "$(docker inspect --format '{{.State.ExitCode}}' "$container")" = 137 ]; then
    fail '游戏容器被强制终止，取消替换文件。'
fi
restore_needed=yes
files publish
compose start game
wait_online || fail '新版本未通过在线检查。'
printf '部署完成。备份保存在 %s\n' "$backup"
