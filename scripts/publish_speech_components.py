"""发布固定摘要的公开语音组件到现有更新主机；不读取或发布用户数据。"""
from pathlib import Path
import hashlib
import shlex
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[1]
SPECS = [
    ("sherpa-onnx-static-link-onnxruntime-1.13.8.aar", "runtime-1.13.8.aar", "b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471"),
    ("x-asr-480ms.tar.bz2", "x-asr-480ms-2026-06-05.tar.bz2", "fa5f63d618e5a01526e275a358bb7772e403f84808a4769fba52cffd8160bf74"),
    ("x-asr-160ms.tar.bz2", "x-asr-160ms-2026-06-05.tar.bz2", "8a6fca056e1a342546edd78be4d50274e2c01898e7b8ae8fc336f6410319c399"),
]

def main():
    props = {}
    for line in (ROOT / "local.properties").read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip().replace(r"\:", ":").replace(r"\\", "\\")
    def prop(name):
        return props["everythingdone.update." + name]
    remote = prop("user") + "@" + prop("host")
    directory = prop("remoteDir").rstrip("/") + "/speech/v1"
    if not directory.startswith("/") or ".." in directory.split("/"):
        raise ValueError("Invalid remote component directory")
    ssh, scp = ["ssh", "-o", "BatchMode=yes"], ["scp", "-q", "-o", "BatchMode=yes"]
    key = props.get("everythingdone.update.sshKey")
    if key:
        ssh += ["-i", key]
        scp += ["-i", key]
    port = props.get("everythingdone.update.port")
    if port:
        ssh += ["-p", port]
        scp += ["-P", port]
    def run(command):
        return subprocess.run(ssh + [remote, command], check=True, capture_output=True, text=True).stdout.strip()
    files = []
    for local, name, expected in SPECS:
        path = ROOT / "build/offline-speech-prototype" / local
        with path.open("rb") as stream:
            actual = hashlib.file_digest(stream, "sha256").hexdigest()
        if actual != expected:
            raise ValueError("Component checksum mismatch: " + local)
        files.append((path, name, expected))
    for path in sorted((ROOT / "app/src/main/assets/speech-licenses").glob("*")):
        files.append((path, path.name, hashlib.sha256(path.read_bytes()).hexdigest()))
    run("mkdir -p " + shlex.quote(directory))
    for path, name, expected in files:
        target = directory + "/" + name
        existing = run("if test -f " + shlex.quote(target) + "; then sha256sum " + shlex.quote(target) + "; fi")
        if existing.split(" ")[0] != expected:
            partial = target + "." + uuid.uuid4().hex + ".part"
            subprocess.run(scp + [str(path), remote + ":" + shlex.quote(partial)], check=True)
            run("set -e; printf '%s  %s\\n' " + shlex.quote(expected) + " " + shlex.quote(partial) +
                " | sha256sum -c - >/dev/null; chmod 644 " + shlex.quote(partial) + "; mv " + shlex.quote(partial) + " " + shlex.quote(target))
        print(name + " " + expected, flush=True)

if __name__ == "__main__":
    main()
