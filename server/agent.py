#!/usr/bin/env python3
"""
Annalab agent — a tiny, token-protected HTTP bridge between the Android app
and one Linux home server. Standard library only.

  ANNALAB_TOKEN=...            required, at least 12 characters
  ANNALAB_PORT=8787            default
  ANNALAB_BIND=0.0.0.0         default
  ANNALAB_ROOT=/home/you       directory the Files tab may see
  ANNALAB_ALLOW_SHELL=1        enable POST /api/v1/command (off by default)
  ANNALAB_ALLOW_POWER=1        enable POST /api/v1/power (off by default)
  ANNALAB_ALLOW_UPLOAD=1       enable file uploads (on by default)
  ANNALAB_MAX_UPLOAD_MB=2048   largest accepted upload, in MiB
  ANNALAB_SUDO_PASSWORD=...    sudo password when the agent is not root

Run:
  ANNALAB_TOKEN="$(openssl rand -hex 24)" ANNALAB_ALLOW_SHELL=1 python3 agent.py

Do not expose it to the internet without a reverse proxy and TLS.
"""
import hmac
import json
import mimetypes
import os
import platform
import re
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, quote, urlparse

TOKEN = os.environ.get("ANNALAB_TOKEN", "").strip()
PORT = int(os.environ.get("ANNALAB_PORT", "8787"))
BIND = os.environ.get("ANNALAB_BIND", "0.0.0.0")
ROOT = Path(os.environ.get("ANNALAB_ROOT", str(Path.home()))).resolve()
ALLOW_SHELL = os.environ.get("ANNALAB_ALLOW_SHELL", "0") == "1"
ALLOW_POWER = os.environ.get("ANNALAB_ALLOW_POWER", "0") == "1"
ALLOW_UPLOAD = os.environ.get("ANNALAB_ALLOW_UPLOAD", "1") == "1"
MAX_UPLOAD = max(1, int(os.environ.get("ANNALAB_MAX_UPLOAD_MB", "2048"))) * 1024 * 1024
SUDO_PASSWORD = os.environ.get("ANNALAB_SUDO_PASSWORD", "")
TEXT_LIMIT = 512 * 1024
UPLOAD_CHUNK = 256 * 1024
IMAGE_EXT = {
    ".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".heic", ".heif", ".avif",
}
BINARY_EXT = {
    ".pdf", ".zip", ".gz", ".zst", ".xz", ".7z", ".tar", ".rar",
    ".jpg", ".jpeg", ".png", ".gif", ".webp", ".heic", ".mp4", ".mkv",
    ".mp3", ".flac", ".ogg", ".iso", ".img", ".sqlite", ".db", ".xlsx",
    ".docx", ".pptx", ".bin", ".exe", ".apk",
}

_lock = threading.Lock()
_cpu_prev = None
_net_prev = None
_net_time = None


def run(cmd, timeout=6):
    try:
        return subprocess.run(
            cmd, shell=True, capture_output=True, text=True,
            timeout=timeout, cwd=str(ROOT),
        )
    except Exception as exc:  # noqa: BLE001 - the app wants a sentence, not a stack
        return subprocess.CompletedProcess(cmd, 1, "", str(exc))


def can_privileged():
    if os.geteuid() == 0:
        return True
    if SUDO_PASSWORD:
        return privileged_run("true", timeout=5).returncode == 0
    return run("sudo -n true", timeout=3).returncode == 0


def privileged_run(cmd, timeout=20):
    """Run a command as root, or through sudo when the agent is not root."""
    if os.geteuid() == 0:
        return run(cmd, timeout=timeout)
    if SUDO_PASSWORD:
        try:
            return subprocess.run(
                ["sudo", "-S", "-p", "", "sh", "-c", cmd],
                input=SUDO_PASSWORD + "\n",
                capture_output=True, text=True, timeout=timeout, cwd=str(ROOT),
            )
        except Exception as exc:  # noqa: BLE001
            return subprocess.CompletedProcess(cmd, 1, "", str(exc))
    return run("sudo -n " + cmd, timeout=timeout)


def restart_ssh():
    if shutil.which("rc-service"):
        return privileged_run("rc-service sshd restart")
    if shutil.which("systemctl"):
        result = privileged_run("systemctl restart sshd")
        if result.returncode != 0:
            result = privileged_run("systemctl restart ssh")
        return result
    if shutil.which("sv"):
        result = privileged_run("sv restart sshd")
        if result.returncode != 0:
            result = privileged_run("sv restart ssh")
        return result
    if shutil.which("service"):
        result = privileged_run("service sshd restart")
        if result.returncode != 0:
            result = privileged_run("service ssh restart")
        return result
    return subprocess.CompletedProcess("restart-ssh", 1, "", "Не нашёл службу SSH.")


def schedule_power(command):
    # Give the HTTP response a moment to leave the server before it goes down.
    time.sleep(2)
    privileged_run(command, timeout=30)


def cpu_percent():
    global _cpu_prev
    try:
        with open("/proc/stat", "r", encoding="utf-8") as fh:
            parts = fh.readline().split()
        values = [int(x) for x in parts[1:]]
        idle = values[3] + (values[4] if len(values) > 4 else 0)
        total = sum(values)
    except Exception:  # noqa: BLE001
        return 0.0
    with _lock:
        prev = _cpu_prev
        _cpu_prev = (total, idle)
    if not prev:
        return 0.0
    dt = total - prev[0]
    di = idle - prev[1]
    if dt <= 0:
        return 0.0
    return max(0.0, min(100.0, (1.0 - di / dt) * 100.0))


def memory():
    used = total = 0
    try:
        info = {}
        with open("/proc/meminfo", "r", encoding="utf-8") as fh:
            for line in fh:
                key, _, rest = line.partition(":")
                info[key] = int(rest.strip().split()[0]) * 1024
        total = info.get("MemTotal", 0)
        available = info.get("MemAvailable", info.get("MemFree", 0))
        used = max(0, total - available)
    except Exception:  # noqa: BLE001
        pass
    return used, total


def disk():
    try:
        usage = shutil.disk_usage("/")
        return usage.used, usage.total
    except Exception:  # noqa: BLE001
        return 0, 0


def network():
    global _net_prev, _net_time
    rx = tx = 0
    try:
        with open("/proc/net/dev", "r", encoding="utf-8") as fh:
            for line in fh.readlines()[2:]:
                iface, _, rest = line.partition(":")
                if iface.strip() == "lo":
                    continue
                fields = rest.split()
                rx += int(fields[0])
                tx += int(fields[8])
    except Exception:  # noqa: BLE001
        return 0, 0, 0, 0
    now = time.time()
    with _lock:
        prev = _net_prev
        prev_time = _net_time
        _net_prev = (rx, tx)
        _net_time = now
    if not prev or not prev_time:
        return 0, 0, rx, tx
    dt = max(0.001, now - prev_time)
    return int(max(0, rx - prev[0]) / dt), int(max(0, tx - prev[1]) / dt), rx, tx


def docker_counts():
    if not shutil.which("docker"):
        return 0, 0
    result = run("docker ps -a --format '{{.State}}'", timeout=8)
    if result.returncode != 0:
        return 0, 0
    states = [line.strip() for line in result.stdout.splitlines() if line.strip()]
    running = sum(1 for state in states if state.lower() == "running")
    return running, len(states)


def docker_services():
    if not shutil.which("docker"):
        return []
    result = run(
        "docker ps -a --format "
        "'{{.ID}}\t{{.Names}}\t{{.Image}}\t{{.State}}\t{{.Status}}\t{{.Ports}}'",
        timeout=8,
    )
    if result.returncode != 0:
        return []
    stats = {}
    stat_result = run(
        "docker stats --no-stream --format '{{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}'",
        timeout=8,
    )
    if stat_result.returncode == 0:
        for line in stat_result.stdout.splitlines():
            parts = line.split("\t")
            if len(parts) >= 3:
                stats[parts[0]] = (parts[1], parts[2])
    services = []
    for line in result.stdout.splitlines():
        parts = line.split("\t")
        while len(parts) < 6:
            parts.append("")
        container_id, name, image, state, status, ports = parts[:6]
        cpu_text, mem_text = stats.get(name, ("", ""))
        cpu = 0.0
        try:
            cpu = float(cpu_text.replace("%", "").strip())
        except Exception:  # noqa: BLE001
            pass
        services.append({
            "id": name or container_id[:12],
            "name": name or container_id[:12],
            "image": image,
            "status": state or status,
            "cpu": cpu,
            "memory": parse_size(mem_text.split("/")[0].strip()) if mem_text else 0,
            "uptime": status,
            "ports": ports,
        })
    return services


def parse_size(text):
    match = re.match(r"([0-9.]+)\s*([KMGTP]?i?B)", text or "", re.I)
    if not match:
        return 0
    value = float(match.group(1))
    unit = match.group(2).lower()
    factor = {
        "b": 1, "kb": 1000, "kib": 1024,
        "mb": 1000 ** 2, "mib": 1024 ** 2,
        "gb": 1000 ** 3, "gib": 1024 ** 3,
        "tb": 1000 ** 4, "tib": 1024 ** 4,
        "pb": 1000 ** 5, "pib": 1024 ** 5,
    }.get(unit, 1)
    return int(value * factor)


def local_ip():
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.connect(("8.8.8.8", 80))
        ip = sock.getsockname()[0]
        sock.close()
        return ip
    except Exception:  # noqa: BLE001
        try:
            return socket.gethostbyname(socket.gethostname())
        except Exception:  # noqa: BLE001
            return ""


def status_payload():
    running, total = docker_counts()
    used, total_mem = memory()
    dused, dtotal = disk()
    rx_rate, tx_rate, rx_total, tx_total = network()
    try:
        load = os.getloadavg()
    except Exception:  # noqa: BLE001
        load = (0.0, 0.0, 0.0)
    try:
        with open("/proc/uptime", "r", encoding="utf-8") as fh:
            uptime = int(float(fh.readline().split()[0]))
    except Exception:  # noqa: BLE001
        uptime = 0
    os_name = platform.platform()
    try:
        with open("/etc/os-release", "r", encoding="utf-8") as fh:
            for line in fh:
                if line.startswith("PRETTY_NAME="):
                    os_name = line.split("=", 1)[1].strip().strip('"')
                    break
    except Exception:  # noqa: BLE001
        pass
    hostname = socket.gethostname()
    ip = local_ip()
    return {
        "name": hostname or "Домашний сервер",
        "host": f"{hostname} · {ip}" if ip else hostname,
        "os": f"{os_name} · ядро {platform.release()}",
        "uptimeSeconds": uptime,
        "cpu": {"usage": round(cpu_percent(), 1)},
        "load": [round(x, 2) for x in load],
        "load1": round(load[0], 2),
        "load5": round(load[1], 2),
        "load15": round(load[2], 2),
        "memory": {"used": used, "total": total_mem},
        "disk": {"used": dused, "total": dtotal},
        "network": {
            "rxRate": rx_rate, "txRate": tx_rate,
            "rxTotal": rx_total, "txTotal": tx_total,
        },
        "services": {"running": running, "total": total},
        "updatedAt": int(time.time() * 1000),
        "events": [],
    }


def safe_path(raw):
    relative = (raw or "/").lstrip("/")
    target = (ROOT / relative).resolve()
    if target != ROOT and ROOT not in target.parents:
        raise ValueError("outside root")
    return target


def rel_path(target):
    relative = target.relative_to(ROOT).as_posix()
    return "/" if relative == "." else "/" + relative


def file_entry(target):
    stat = target.stat()
    is_dir = target.is_dir()
    suffix = target.suffix.lower()
    mime = mimetypes.guess_type(target.name)[0] or ""
    return {
        "name": target.name if target != ROOT else "/",
        "path": rel_path(target),
        "type": "directory" if is_dir else "file",
        "directory": is_dir,
        "size": 0 if is_dir else stat.st_size,
        "modified": int(stat.st_mtime * 1000),
        "binary": (not is_dir) and suffix in BINARY_EXT,
        "image": (not is_dir) and suffix in IMAGE_EXT,
        "mime": "" if is_dir else mime,
    }


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    server_version = "AnnalabAgent/1.1"

    def log_message(self, fmt, *args):
        sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))

    def do_GET(self):  # noqa: N802
        self.route("GET")

    def do_POST(self):  # noqa: N802
        self.route("POST")

    def route(self, method):
        try:
            parsed = urlparse(self.path)
            path = parsed.path.rstrip("/") or "/"
            query = parse_qs(parsed.query)
            if not path.startswith("/api/v1"):
                self.send_json({"error": "not found"}, 404)
                return
            if not self.authorized():
                self.send_json({"error": "unauthorized"}, 401)
                return

            if method == "GET" and path == "/api/v1/status":
                self.send_json(status_payload())
            elif method == "GET" and path == "/api/v1/services":
                self.send_json({"items": docker_services()})
            elif method == "POST" and path.startswith("/api/v1/services/") \
                    and path.endswith("/action"):
                self.service_action(path)
            elif method == "POST" and path == "/api/v1/power":
                self.power()
            elif method == "GET" and path == "/api/v1/files":
                self.list_files(query.get("path", ["/"])[0])
            elif method == "GET" and path == "/api/v1/files/content":
                self.file_content(query.get("path", ["/"])[0])
            elif method == "GET" and path == "/api/v1/files/raw":
                self.raw_file(query.get("path", ["/"])[0])
            elif method == "POST" and path == "/api/v1/files/upload":
                self.upload_file(query)
            elif method == "POST" and path == "/api/v1/command":
                self.run_command()
            else:
                self.send_json({"error": "not found"}, 404)
        except BrokenPipeError:
            pass
        except ValueError as exc:
            self.send_json({"error": str(exc)}, 400)
        except Exception as exc:  # noqa: BLE001
            self.log_message("error: %s", exc)
            self.send_json({"error": "internal error"}, 500)

    def authorized(self):
        header = self.headers.get("Authorization", "")
        if not header.startswith("Bearer "):
            return False
        return hmac.compare_digest(header[7:].strip(), TOKEN)

    def body(self):
        length = int(self.headers.get("Content-Length", "0") or 0)
        if length <= 0:
            return {}
        raw = self.rfile.read(min(length, 1024 * 1024))
        try:
            return json.loads(raw.decode("utf-8"))
        except Exception:  # noqa: BLE001
            return {}

    def send_json(self, payload, code=200):
        raw = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(raw)

    def service_action(self, path):
        name = path[len("/api/v1/services/"):-len("/action")].strip("/")
        if not re.fullmatch(r"[A-Za-z0-9_.-]{1,128}", name or ""):
            self.send_json({"error": "bad service"}, 400)
            return
        data = self.body()
        action = str(data.get("action", ""))
        if action not in ("start", "stop", "restart"):
            self.send_json({"error": "bad action"}, 400)
            return
        result = run(f"docker {action} {name}", timeout=30)
        if result.returncode != 0:
            self.send_json({"error": result.stderr.strip() or "docker failed"}, 502)
            return
        self.send_json({"ok": True, "action": action, "id": name})

    def power(self):
        if not ALLOW_POWER:
            self.send_json({"error": "power actions disabled"}, 403)
            return
        action = str(self.body().get("action", ""))
        if action == "restart-ssh":
            result = restart_ssh()
            if result.returncode != 0:
                message = (result.stderr or result.stdout or "sshd failed").strip()
                self.send_json({"error": message}, 502)
                return
            self.send_json({
                "ok": True, "action": action,
                "output": (result.stdout or "").strip(),
            })
            return
        if action in ("shutdown", "reboot"):
            if not can_privileged():
                self.send_json({
                    "error": "Нет прав на выключение. Запусти агент от root "
                             "или задай ANNALAB_SUDO_PASSWORD.",
                }, 403)
                return
            self.send_json({"ok": True, "action": action, "scheduled": True})
            threading.Thread(
                target=schedule_power,
                args=("poweroff" if action == "shutdown" else "reboot",),
                daemon=True,
            ).start()
            return
        self.send_json({"error": "bad action"}, 400)

    def list_files(self, raw_path):
        target = safe_path(raw_path)
        if not target.is_dir():
            self.send_json({"error": "not a directory"}, 400)
            return
        items = []
        for entry in sorted(target.iterdir(), key=lambda p: (not p.is_dir(), p.name.lower())):
            try:
                items.append(file_entry(entry))
            except OSError:
                continue
        self.send_json({"path": rel_path(target), "items": items})

    def file_content(self, raw_path):
        target = safe_path(raw_path)
        if not target.is_file():
            self.send_json({"error": "not a file"}, 404)
            return
        size = target.stat().st_size
        binary = target.suffix.lower() in BINARY_EXT
        if binary:
            self.send_json({
                "path": rel_path(target), "binary": True, "size": size,
                "content": "Двоичный файл. Annalab показывает только текст.",
            })
            return
        if size > TEXT_LIMIT:
            self.send_json({
                "path": rel_path(target), "binary": False, "size": size,
                "content": "Файл больше 512 КБ. Открой его на сервере.",
            })
            return
        try:
            text = target.read_text(encoding="utf-8", errors="replace")
        except OSError as exc:
            self.send_json({"error": str(exc)}, 500)
            return
        self.send_json({"path": rel_path(target), "binary": False,
                        "size": size, "content": text})

    def raw_file(self, raw_path):
        target = safe_path(raw_path)
        if not target.is_file():
            self.send_json({"error": "not a file"}, 404)
            return
        try:
            size = target.stat().st_size
            mime = mimetypes.guess_type(target.name)[0] or "application/octet-stream"
            self.send_response(200)
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(size))
            self.send_header(
                "Content-Disposition",
                "inline; filename*=UTF-8''" + quote(target.name),
            )
            self.send_header("Cache-Control", "no-store")
            self.send_header("X-Content-Type-Options", "nosniff")
            self.end_headers()
            with open(target, "rb") as fh:
                shutil.copyfileobj(fh, self.wfile, 256 * 1024)
        except OSError as exc:
            # Headers may already be out; the connection cannot be repaired.
            self.log_message("raw file error: %s", exc)
            self.close_connection = True

    def upload_file(self, query):
        # Error paths (for example "file exists") answer before the request
        # body is read. Keeping the connection alive would make the server
        # parse the leftover body as the next request, so always close it.
        self.close_connection = True
        if not ALLOW_UPLOAD:
            self.send_json({"error": "uploads disabled"}, 403)
            return
        directory = safe_path(query.get("path", ["/"])[0])
        if not directory.is_dir():
            self.send_json({"error": "not a directory"}, 400)
            return
        name = (query.get("name", [""])[0] or "").strip()
        if (not name or name in (".", "..") or "/" in name or "\\" in name
                or "\x00" in name or len(name.encode("utf-8")) > 255):
            self.send_json({"error": "bad file name"}, 400)
            return
        overwrite = query.get("overwrite", ["0"])[0] == "1"
        target = (directory / name).resolve()
        if target != ROOT and ROOT not in target.parents:
            self.send_json({"error": "outside root"}, 400)
            return
        if target.exists():
            if not target.is_file():
                self.send_json({"error": "target is not a file"}, 400)
                return
            if not overwrite:
                self.send_json({"error": "file exists", "exists": True}, 409)
                return
        raw_length = self.headers.get("Content-Length")
        if raw_length is None:
            self.send_json({"error": "Content-Length required"}, 411)
            self.close_connection = True
            return
        try:
            length = int(raw_length)
        except ValueError:
            length = -1
        if length < 0:
            self.send_json({"error": "bad Content-Length"}, 400)
            self.close_connection = True
            return
        if length > MAX_UPLOAD:
            self.send_json({
                "error": f"file is larger than {MAX_UPLOAD // (1024 * 1024)} MiB",
            }, 413)
            self.close_connection = True
            return

        tmp_path = None
        try:
            with tempfile.NamedTemporaryFile(
                    prefix=".annalab-upload-", dir=str(directory), delete=False) as tmp:
                tmp_path = Path(tmp.name)
                remaining = length
                while remaining > 0:
                    chunk = self.rfile.read(min(UPLOAD_CHUNK, remaining))
                    if not chunk:
                        raise ValueError("upload interrupted")
                    tmp.write(chunk)
                    remaining -= len(chunk)
                tmp.flush()
                os.fsync(tmp.fileno())
            os.replace(tmp_path, target)
            tmp_path = None
            self.send_json({
                "ok": True,
                "path": rel_path(target),
                "name": target.name,
                "size": length,
                "image": target.suffix.lower() in IMAGE_EXT,
                "mime": mimetypes.guess_type(target.name)[0] or "",
            })
        except ValueError:
            self.close_connection = True
            self.send_json({"error": "upload interrupted"}, 400)
        except OSError as exc:
            self.send_json({"error": str(exc)}, 500)
        finally:
            if tmp_path is not None:
                try:
                    tmp_path.unlink()
                except OSError:
                    pass

    def run_command(self):
        command = str(self.body().get("command", "")).strip()
        if not command:
            self.send_json({"output": "Пустая команда.", "exitCode": 2})
            return
        if not ALLOW_SHELL:
            self.send_json({
                "output": "Команды выключены на агенте. Запусти его с "
                          "ANNALAB_ALLOW_SHELL=1, если это нужно.",
                "exitCode": 1,
            })
            return
        try:
            result = subprocess.run(
                command, shell=True, capture_output=True, text=True,
                timeout=20, cwd=str(ROOT),
            )
            output = (result.stdout or "") + (result.stderr or "")
            self.send_json({"output": output.rstrip(), "exitCode": result.returncode})
        except subprocess.TimeoutExpired:
            self.send_json({"output": "Команда не уложилась в 20 секунд.", "exitCode": 124})


def main():
    if len(TOKEN) < 12:
        print("Set ANNALAB_TOKEN to a secret of at least 12 characters.", file=sys.stderr)
        print('  ANNALAB_TOKEN="$(openssl rand -hex 24)" python3 agent.py', file=sys.stderr)
        sys.exit(2)
    ROOT.mkdir(parents=True, exist_ok=True)
    server = ThreadingHTTPServer((BIND, PORT), Handler)
    print(f"Annalab agent on http://{BIND}:{PORT}")
    print(f"Root: {ROOT}")
    print(f"Shell commands: {'on' if ALLOW_SHELL else 'off'}")
    print(f"Power actions: {'on' if ALLOW_POWER else 'off'}")
    print(f"File uploads: {'on' if ALLOW_UPLOAD else 'off'} "
          f"(max {MAX_UPLOAD // (1024 * 1024)} MiB)")
    print("Token: " + TOKEN[:4] + "…" + TOKEN[-4:])
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nBye.")
        server.server_close()


if __name__ == "__main__":
    main()
