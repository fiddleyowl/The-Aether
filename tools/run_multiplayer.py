#!/usr/bin/env python3
"""Run an isolated, loopback-only dedicated server and two actual NeoForge clients."""
from pathlib import Path
import argparse
import hashlib
import json
import os
import re
import signal
import socket
import subprocess
import time

ROOT = Path(__file__).resolve().parents[1]
ROLES = ("Server", "Alice", "Bob")


def prepare():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    run = ROOT / "build" / "multiplayer" / str(port)
    run.mkdir(parents=True)
    print("Multiplayer logs:", run, flush=True)
    for role in ROLES:
        (run / role).mkdir()
    (run / "Server/server.properties").write_text(f"""server-ip=127.0.0.1
server-port={port}
online-mode=false
enforce-secure-profile=false
enable-query=false
enable-rcon=false
max-players=2
motd=Aether regression
spawn-protection=0
pause-when-empty-seconds=-1
level-seed=26012
gamemode=survival
difficulty=normal
view-distance=6
simulation-distance=6
""")
    for role in ROLES[1:]:
        (run / role / "options.txt").write_text("""version:4790
onboardAccessibility:false
tutorialStep:none
enableVsync:false
maxFps:40
renderDistance:5
pauseOnLostFocus:false
guiScale:2
""")
    subprocess.run([str(ROOT / "gradlew"), "--offline", f"-PmultiplayerPort={port}", "multiplayerClasses",
                    *(f"createMp{role}LaunchScript" for role in ROLES)], cwd=ROOT, check=True)
    return run


def verify(run, first, rate, client_checks):
    logs = {role: (run / f"{role}.log").read_text(errors="replace") for role in ROLES}
    jar = None
    for role, log in logs.items():
        match = re.search(r" - aether \(jar\((.+?\.jar)\)\)", log)
        if not match or (jar and jar != Path(match[1])) or "AETHER_MP_PASS" not in log:
            raise RuntimeError(f"Missing pass or wrong distribution jar in {role}.log")
        jar = Path(match[1])
    if client_checks:
        if "[Swet] Both clients verified capture and release" not in logs["Server"]:
            raise RuntimeError("Missing Swet regression")
        for image in range(4):
            if not (run / "screenshots" / f"inventory-{image}.png").is_file():
                raise RuntimeError(f"Missing inventory capture {image}")
        for role, log in logs.items():
            if "Aerbunny mount and dismount verified" not in log:
                raise RuntimeError(f"Missing Aerbunny verification in {role}.log")
        print("AETHER_MP_PASS", run, flush=True)
        return
    ids = re.findall(r"\[Party\] Fighting (\S+) uuid=([0-9a-f-]+)", logs["Server"])
    if [name for name, _ in ids] != ["bronze", "silver", "gold"][first:]:
        raise RuntimeError("Missing fights")
    for role in ROLES[1:]:
        for grade, (_, uid) in enumerate(ids, first):
            if f"confirmed death {uid}" not in logs[role] or f"confirmed loot-{grade}" not in logs[role]:
                raise RuntimeError(f"{role} missed the death or rewards of {uid}")
        if "confirmed rejoined" not in logs[role]:
            raise RuntimeError(f"{role} missed the rejoin")
    if first <= 1 and len(re.findall(r"\[Queen\] tick=\d+ won duel=", logs["Server"])) < 10:
        raise RuntimeError("Missing medal duels")
    summary = re.compile(r"\[(?:Slider|Queen|Sun)\] defeated tick=|\[Movement\]|\[Party\] (?!FIGHT t=)")
    result = {
        "jar": jar.name,
        "sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
        "directory": str(run.relative_to(ROOT)),
        "ticks_per_second": rate,
        "clients": list(ROLES[1:]),
        "bosses": dict(ids),
        "checks": [line.split("]: ", 1)[-1] for line in logs["Server"].splitlines() if summary.search(line)],
    }
    (run / "result.json").write_text(json.dumps(result, indent=2) + "\n")
    print("AETHER_MP_PASS", run / "result.json", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--from-boss", choices=["bronze", "silver", "gold"], default="bronze")
    parser.add_argument("--rate", choices=[20, 40, 60], type=int, default=20)
    parser.add_argument("--client-checks", action="store_true", help="Test Aerbunny sync, Swet combat and inventory rendering instead of boss fights")
    args = parser.parse_args()
    first = ["bronze", "silver", "gold"].index(args.from_boss)
    env = dict(os.environ, AETHER_MP_FIRST=str(first), AETHER_MP_RATE=str(args.rate))
    env["AETHER_MP_CLIENT_CHECKS"] = str(args.client_checks).lower()
    run = prepare()
    processes = {}

    def launch(role):
        script = ROOT / "build/moddev" / f"runMp{role}.sh"
        with (run / f"{role}.log").open("w") as log:
            processes[role] = subprocess.Popen(["/bin/sh", str(script)], cwd=ROOT, stdout=log,
                                                stderr=subprocess.STDOUT, start_new_session=True, env=env)
        print("Started", role, flush=True)

    def wait_for(marker, timeout):
        deadline = time.monotonic() + timeout
        while not (run / marker).exists():
            if (run / "failed").exists():
                raise RuntimeError((run / "failed").read_text())
            for role, process in processes.items():
                if process.poll() is not None and not (run / marker).exists():
                    raise RuntimeError(f"{role} exited early, see {run}/{role}.log")
            if time.monotonic() >= deadline:
                raise TimeoutError(f"Timed out waiting for {marker}")
            time.sleep(0.5)

    try:
        launch("Server")
        wait_for("listening", 120)
        launch("Alice")
        launch("Bob")
        wait_for("complete", 1000)
        for role, process in processes.items():
            if process.wait(timeout=60):
                raise RuntimeError(f"{role} failed")
        verify(run, first, args.rate, args.client_checks)
    finally:
        for process in processes.values():
            if process.poll() is None:
                os.killpg(process.pid, signal.SIGTERM)
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
                    process.wait()


if __name__ == "__main__":
    main()
