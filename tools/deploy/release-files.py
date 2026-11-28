"""Validate a Cosmic release and back up or atomically replace its files."""

import filecmp
import os
from pathlib import Path
import shutil
import sys
import tempfile
from zipfile import ZipFile

# Removed with the job-switch combat cooldown in 3dd047e0d.
RETIRED_CLASSES = {"server/JobSwitchQuietPeriod.class"}

action, upload_arg, live_arg, backup_arg, migrations = sys.argv[1:]
upload, live, backup = map(Path, (upload_arg, live_arg, backup_arg))
live = live.resolve()

paths = [Path("target/Cosmic.jar")]
scripts = upload / "scripts"
for item in sorted(scripts.rglob("*")):
    if item.is_symlink():
        raise SystemExit(f"脚本目录中有符号链接：{item.relative_to(upload)}")
    if item.is_file() and item.suffix == ".js":
        paths.append(item.relative_to(upload))


def candidate(path):
    return upload / "Cosmic.jar" if path == paths[0] else upload / path


def replace(source, destination, mode):
    destination.parent.mkdir(parents=True, exist_ok=True)
    fd, name = tempfile.mkstemp(dir=destination.parent, prefix=".release-")
    os.close(fd)
    temp = Path(name)
    try:
        shutil.copyfile(source, temp)
        temp.chmod(mode)
        temp.replace(destination)
    finally:
        temp.unlink(missing_ok=True)


if action == "check":
    for path in paths:
        destination = live / path
        if destination.resolve() != destination or (
            destination.exists() and not destination.is_file()
        ):
            raise SystemExit(f"发布目标不是普通文件路径：{destination}")

    with ZipFile(live / paths[0]) as current, ZipFile(candidate(paths[0])) as release:
        if bad_entry := release.testzip():
            raise SystemExit(f"JAR 文件损坏：{bad_entry}")
        if "Main-Class: net.server.Server" not in release.read("META-INF/MANIFEST.MF").decode():
            raise SystemExit("JAR 缺少 Cosmic 主类入口。")
        old = {entry.filename: entry.CRC for entry in current.infolist() if not entry.is_dir()}
        new = {entry.filename: entry.CRC for entry in release.infolist() if not entry.is_dir()}

    removed_classes = {name for name in old.keys() - new.keys() if name.endswith(".class")}
    for name in sorted(removed_classes & RETIRED_CLASSES):
        print(f"发布将移除已废弃类：{name}", flush=True)
    missing = sorted(removed_classes - RETIRED_CLASSES)
    if missing:
        print("候选 JAR 缺少线上类，请先将线上补丁合入发布包。", file=sys.stderr)
        for name in missing[:20]:
            print(f"  {name}", file=sys.stderr)
        raise SystemExit(f"共缺少 {len(missing)} 个类。")
    changed_db = sorted(
        name for name in old.keys() | new.keys()
        if name.startswith("db/") and old.get(name) != new.get(name)
    )
    for name in changed_db:
        print(f"Liquibase 资源变更：{name}", flush=True)
    if changed_db and migrations != "allow":
        raise SystemExit("请先核对迁移并备份数据库，再用 --allow-migrations 发布。")

    for path in paths:
        destination = live / path
        if not destination.exists() or not filecmp.cmp(candidate(path), destination, shallow=False):
            print(f"发布文件：{path}")
elif action == "backup":
    backup.mkdir()
    for path in paths:
        destination = live / path
        if destination.exists():
            previous = backup / path
            previous.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(destination, previous)
elif action == "publish":
    for path in paths:
        destination = live / path
        mode = destination.stat().st_mode & 0o777 if destination.exists() else 0o644
        replace(candidate(path), destination, mode)
elif action == "restore":
    for path in paths:
        previous = backup / path
        destination = live / path
        if previous.exists():
            replace(previous, destination, previous.stat().st_mode & 0o777)
        else:
            destination.unlink(missing_ok=True)
else:
    raise SystemExit(f"未知文件操作：{action}")
