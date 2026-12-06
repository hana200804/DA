import gzip
import hashlib
import os
import shutil
import subprocess
import tarfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "download_models.sh"
MODELS = ("yolov5s", "yolov8s-960-syn", "detr-r50")
ARCHIVE = "signa-models-v1.1.tar.gz"


def test_download_models_verifies_and_reuses_files(tmp_path, monkeypatch):
    script = shutil.copy2(SCRIPT, tmp_path)
    release = tmp_path / "release"
    release.mkdir()
    members = []
    with tarfile.open(release / ARCHIVE, "w:gz") as archive:
        for model in MODELS:
            for name in ("best.pt", "model_card.json"):
                member = Path(model) / name
                file = release / member
                file.parent.mkdir(exist_ok=True)
                file.write_text(str(member), encoding="utf-8")
                archive.add(file, arcname=member)
                members.append(member)
    for model in MODELS:
        card = release / model / "model_card.json"
        card.write_text(model + " cập nhật", encoding="utf-8")
        shutil.copy2(card, release / f"{model}-model_card.json")
    sums = "".join(
        f"{hashlib.sha256((release / file).read_bytes()).hexdigest()}  {file.as_posix()}\n"
        for file in [Path(ARCHIVE), *members]
    )
    (tmp_path / "models-v1.1.sha256").write_text(sums, encoding="ascii")

    curl = tmp_path / "curl"
    curl.write_text(
        '#!/bin/sh\n[ "${TEST_OFFLINE:-}" != 1 ] || exit 1\n'
        'cp "$TEST_RELEASE/${4##*/}" "$3"\n',
        encoding="ascii",
    )
    curl.chmod(0o755)
    monkeypatch.setenv("TEST_RELEASE", str(release))
    monkeypatch.setenv("PATH", str(tmp_path), prepend=os.pathsep)
    dest = tmp_path / "model directory"
    command = ["bash", script, dest]

    subprocess.run(command, check=True)
    for member in members:
        assert (dest / member).read_bytes() == (release / member).read_bytes()

    monkeypatch.setenv("TEST_OFFLINE", "1")
    subprocess.run(command, check=True)
    monkeypatch.delenv("TEST_OFFLINE")

    archive_path = release / ARCHIVE
    archive_backup = release / "offline-archive"
    archive_path.rename(archive_backup)
    weight = dest / MODELS[0] / "best.pt"
    prior_inode = weight.stat().st_ino
    (dest / MODELS[0] / "model_card.json").write_text("stale", encoding="utf-8")
    subprocess.run(command, check=True)
    assert weight.stat().st_ino == prior_inode
    assert (dest / MODELS[0] / "model_card.json").read_bytes() == (
        release / f"{MODELS[0]}-model_card.json"
    ).read_bytes()
    archive_backup.rename(archive_path)

    archive_bytes = archive_path.read_bytes()
    (release / ARCHIVE).write_bytes(archive_bytes + gzip.compress(b""))
    (dest / members[0]).unlink()
    assert subprocess.run(command, check=False).returncode != 0
    assert not (dest / members[0]).exists()
    assert not list(dest.glob(".download-models.*"))

    (release / ARCHIVE).write_bytes(archive_bytes)
    subprocess.run(command, check=True)
    assert (dest / members[0]).read_bytes() == (release / members[0]).read_bytes()
