package ru.annalab.server.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** In-memory home server so the app is usable before an agent is installed. */
public final class DemoData {
    private static final DemoData INSTANCE = new DemoData();
    private static final long GB = 1024L * 1024L * 1024L;
    private static final long MB = 1024L * 1024L;

    private final Random random = new Random();
    private final long bootAt = System.currentTimeMillis() - (37L * 86400 + 4L * 3600 + 12L * 60) * 1000;
    private final List<Models.Service> services = new ArrayList<>();
    private final Map<String, List<Models.FileEntry>> dirs = new LinkedHashMap<>();
    private final Map<String, String> contents = new LinkedHashMap<>();
    private final Map<String, Boolean> binary = new LinkedHashMap<>();

    private DemoData() {
        seedServices();
        seedFiles();
    }

    public static DemoData get() {
        return INSTANCE;
    }

    public Models.ServerStatus status() {
        Models.ServerStatus s = new Models.ServerStatus();
        s.name = "Домашний сервер";
        s.host = "home.local · 192.168.1.10";
        s.os = "Debian 12 · ядро 6.6.12";
        s.uptimeSeconds = (System.currentTimeMillis() - bootAt) / 1000;
        s.cpuUsage = 16 + random.nextDouble() * 20;
        s.load1 = 0.34 + random.nextDouble() * 0.35;
        s.load5 = 0.41 + random.nextDouble() * 0.22;
        s.load15 = 0.39 + random.nextDouble() * 0.18;
        s.memoryUsed = (long) ((5.4 + random.nextDouble() * 0.9) * GB);
        s.memoryTotal = 16L * GB;
        s.diskUsed = 412L * GB;
        s.diskTotal = 931L * GB;
        s.netRx = (long) ((0.8 + random.nextDouble() * 3.1) * MB);
        s.netTx = (long) ((0.09 + random.nextDouble() * 0.6) * MB);
        s.netRxTotal = 184L * GB;
        s.netTxTotal = 21L * GB;
        int running = 0;
        for (Models.Service service : services) if (service.isRunning()) running++;
        s.servicesRunning = running;
        s.servicesTotal = services.size();
        s.updatedAt = System.currentTimeMillis();
        s.events = events();
        return s;
    }

    public List<Models.Service> services() {
        List<Models.Service> out = new ArrayList<>();
        for (Models.Service service : services) out.add(service.copy());
        return out;
    }

    public Models.Service serviceAction(String id, String action) {
        for (Models.Service service : services) {
            if (!service.id.equals(id)) continue;
            if ("stop".equals(action)) {
                service.status = "stopped";
                service.cpu = 0;
                service.memory = 0;
                service.uptime = "";
            } else if ("start".equals(action)) {
                service.status = "running";
                service.uptime = "только что";
                service.cpu = 0.1 + random.nextDouble();
                service.memory = service.memory == 0 ? 96L * MB : service.memory;
            } else if ("restart".equals(action)) {
                service.status = "running";
                service.uptime = "только что";
                service.cpu = 0.3 + random.nextDouble();
            }
            return service.copy();
        }
        return null;
    }

    public Models.PowerResult power(String action) {
        Models.PowerResult result = new Models.PowerResult();
        result.action = action;
        result.scheduled = "shutdown".equals(action) || "reboot".equals(action);
        return result;
    }

    public List<Models.FileEntry> files(String rawPath) {
        String path = normalize(rawPath);
        List<Models.FileEntry> list = dirs.get(path);
        if (list == null) return new ArrayList<>();
        List<Models.FileEntry> out = new ArrayList<>();
        for (Models.FileEntry e : list) out.add(copy(e));
        Collections.sort(out, (a, b) -> {
            if (a.directory != b.directory) return a.directory ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        return out;
    }

    public Models.FileContent content(String rawPath) {
        String path = normalize(rawPath);
        Models.FileContent out = new Models.FileContent();
        out.path = path;
        String data = contents.get(path);
        if (data != null) {
            out.content = data;
            out.size = data.length();
            return out;
        }
        Models.FileEntry entry = find(path);
        if (entry != null) {
            out.binary = binary.getOrDefault(path, false);
            out.size = entry.size;
            out.content = out.binary
                    ? "Двоичный файл. Annalab показывает только текст."
                    : "Файл пуст.";
        } else {
            out.content = "Файл не найден.";
        }
        return out;
    }

    public Models.CommandResult command(String raw) {
        String command = raw == null ? "" : raw.trim();
        Models.CommandResult r = new Models.CommandResult();
        if (command.isEmpty()) {
            r.output = "Пустая команда.";
            r.exitCode = 2;
            return r;
        }
        String low = command.toLowerCase(Locale.ROOT);
        if (low.startsWith("echo ")) {
            r.output = command.substring(5);
        } else if (low.startsWith("uptime")) {
            r.output = " 19:41:02 up 37 days,  4:12,  1 user,  load average: 0,42, 0,51, 0,48";
        } else if (low.startsWith("df")) {
            r.output = "Filesystem      Size  Used Avail Use% Mounted on\n"
                    + "/dev/nvme0n1p2  931G  412G  472G  47% /\n"
                    + "/dev/nvme0n1p1  511M  6,1M  505M   2% /boot/efi\n"
                    + "tmpfs            16G   32M   16G   1% /dev/shm";
        } else if (low.startsWith("free")) {
            r.output = "               total        used        free      shared  buff/cache   available\n"
                    + "Mem:           16384        6120        2344         412        7919       10021\n"
                    + "Swap:           2048         128        1920";
        } else if (low.startsWith("docker ps")) {
            r.output = "CONTAINER ID   IMAGE                           STATUS          NAMES\n"
                    + "8f2a1c40d1a2   immich/server:release           Up 12 days      immich\n"
                    + "2b91c6e40fd1   jellyfin/jellyfin:latest        Up 4 days       jellyfin\n"
                    + "71d0a8f2be33   ghcr.io/home-assistant/home-assistant   Up 4 days   home-assistant\n"
                    + "ab62d2c0dd14   syncthing/syncthing:latest      Up 21 days      syncthing";
        } else if (low.startsWith("ls")) {
            r.output = "backups  docker  docs  media  README.md  docker-compose.yml";
        } else if (low.startsWith("uname")) {
            r.output = "Linux home 6.6.12-1-amd64 #1 SMP PREEMPT_DYNAMIC Debian 6.6.12-1 x86_64 GNU/Linux";
        } else if (low.startsWith("whoami")) {
            r.output = "annalab";
        } else if (low.startsWith("pwd")) {
            r.output = "/home/annalab";
        } else if (low.startsWith("date")) {
            r.output = "Wed Dec  3 19:41:02 MSK 2026";
        } else if (low.startsWith("systemctl status")) {
            r.output = "● docker.service - Docker Application Container Engine\n"
                    + "     Loaded: loaded (/lib/systemd/system/docker.service; enabled)\n"
                    + "     Active: active (running) since Tue 2026-10-27 15:29:04 MSK";
        } else {
            r.output = "bash: " + command + ": command not found";
            r.exitCode = 127;
        }
        return r;
    }

    private List<Models.Event> events() {
        long now = System.currentTimeMillis();
        List<Models.Event> list = new ArrayList<>();
        list.add(event("Резервная копия готова", "43 ГБ · /backups/2026-12-01",
                "ok", now - 2L * 3600_000));
        list.add(event("Обновился образ Immich", "release · перезапуск не нужен",
                "neutral", now - 9L * 3600_000));
        list.add(event("Jellyfin перезапущен", "после обновления библиотеки",
                "neutral", now - 26L * 3600_000));
        list.add(event("Диск заполнен на 44 %", "порог 80 % не достигнут",
                "ok", now - 52L * 3600_000));
        return list;
    }

    private static Models.Event event(String title, String detail, String tone, long time) {
        Models.Event e = new Models.Event();
        e.title = title;
        e.detail = detail;
        e.tone = tone;
        e.time = time;
        return e;
    }

    private void seedServices() {
        services.add(service("immich", "Immich", "immich/server:release", "running",
                1.4, 1_420 * MB, "12 д", "2283"));
        services.add(service("jellyfin", "Jellyfin", "jellyfin/jellyfin:latest", "running",
                0.8, 612 * MB, "4 д", "8096"));
        services.add(service("home-assistant", "Home Assistant",
                "ghcr.io/home-assistant/home-assistant", "running",
                0.6, 486 * MB, "4 д", "8123"));
        services.add(service("syncthing", "Syncthing", "syncthing/syncthing:latest", "running",
                0.3, 148 * MB, "21 д", "8384"));
        services.add(service("paperless", "Paperless-ngx", "ghcr.io/paperless-ngx/paperless-ngx",
                "running", 0.5, 338 * MB, "8 д", "8000"));
        services.add(service("nginx-proxy", "Nginx Proxy Manager",
                "jc21/nginx-proxy-manager:latest", "running", 0.1, 96 * MB, "37 д", "81, 443"));
        services.add(service("adguard", "AdGuard Home", "adguard/adguardhome:latest", "running",
                0.2, 84 * MB, "37 д", "53"));
        services.add(service("watchtower", "Watchtower", "containrrr/watchtower:latest", "stopped",
                0.0, 0, "", ""));
        services.add(service("paperless-redis", "Paperless Redis", "redis:7-alpine", "stopped",
                0.0, 0, "", ""));
    }

    private static Models.Service service(String id, String name, String image, String status,
                                          double cpu, long memory, String uptime, String ports) {
        Models.Service s = new Models.Service();
        s.id = id;
        s.name = name;
        s.image = image;
        s.status = status;
        s.cpu = cpu;
        s.memory = memory;
        s.uptime = uptime;
        s.ports = ports;
        return s;
    }

    private void seedFiles() {
        dirs.put("/", new ArrayList<>());
        add("/", dir("docker", "/docker"));
        add("/", dir("media", "/media"));
        add("/", dir("backups", "/backups"));
        add("/", dir("docs", "/docs"));
        add("/", file("docker-compose.yml", "/docker-compose.yml", 1840, "сегодня, 12:04", false));
        add("/", file("README.md", "/README.md", 2140, "1 декабря", false));
        add("/", file(".env", "/.env", 320, "1 декабря", false));

        dirs.put("/docker", new ArrayList<>());
        add("/docker", dir("immich", "/docker/immich"));
        add("/docker", dir("jellyfin", "/docker/jellyfin"));
        add("/docker", dir("home-assistant", "/docker/home-assistant"));
        add("/docker", file("compose.yml", "/docker/compose.yml", 2640, "сегодня, 12:04", false));
        add("/docker", file(".env", "/docker/.env", 512, "1 декабря", false));

        dirs.put("/docker/immich", new ArrayList<>());
        add("/docker/immich", file("compose.yml", "/docker/immich/compose.yml", 1480, "8 дней назад", false));
        add("/docker/immich", file(".env", "/docker/immich/.env", 240, "8 дней назад", false));
        dirs.put("/docker/jellyfin", new ArrayList<>());
        add("/docker/jellyfin", file("compose.yml", "/docker/jellyfin/compose.yml", 980, "4 дня назад", false));
        dirs.put("/docker/home-assistant", new ArrayList<>());
        add("/docker/home-assistant", dir("config", "/docker/home-assistant/config"));

        dirs.put("/media", new ArrayList<>());
        add("/media", dir("films", "/media/films"));
        add("/media", dir("music", "/media/music"));
        add("/media", dir("photos", "/media/photos"));
        dirs.put("/media/films", new ArrayList<>());
        add("/media/films", file("README.txt", "/media/films/README.txt", 220, "12 ноября", false));
        dirs.put("/media/music", new ArrayList<>());
        dirs.put("/media/photos", new ArrayList<>());

        dirs.put("/backups", new ArrayList<>());
        add("/backups", file("2026-12-01.tar.zst", "/backups/2026-12-01.tar.zst",
                43L * GB, "1 декабря", true));
        add("/backups", file("2026-11-24.tar.zst", "/backups/2026-11-24.tar.zst",
                42L * GB, "24 ноября", true));

        dirs.put("/docs", new ArrayList<>());
        add("/docs", file("notes.md", "/docs/notes.md", 1260, "вчера", false));
        add("/docs", file("смета.xlsx", "/docs/смета.xlsx", 18400, "3 ноября", true));
        add("/docs", file("passport.pdf", "/docs/passport.pdf", 920_000, "12 октября", true));

        contents.put("/README.md", "# Annalab\n\nДомашний сервер под рукой.\n\n"
                + "## Что лежит рядом\n\n"
                + "- `docker/` — compose-файлы служб;\n"
                + "- `media/` — фильмы и музыка;\n"
                + "- `backups/` — ночные копии;\n"
                + "- `docs/` — заметки и документы.\n\n"
                + "Агент отвечает на `http://192.168.1.10:8787`.\n");
        contents.put("/docker/compose.yml",
                "services:\n"
                        + "  immich:\n"
                        + "    image: immich/server:release\n"
                        + "    restart: unless-stopped\n"
                        + "    ports:\n"
                        + "      - \"2283:2283\"\n"
                        + "    volumes:\n"
                        + "      - ./immich:/data\n\n"
                        + "  jellyfin:\n"
                        + "    image: jellyfin/jellyfin:latest\n"
                        + "    restart: unless-stopped\n"
                        + "    ports:\n"
                        + "      - \"8096:8096\"\n");
        contents.put("/docker/immich/compose.yml",
                "services:\n  immich:\n    image: immich/server:release\n    ports:\n      - \"2283:2283\"\n");
        contents.put("/docker/jellyfin/compose.yml",
                "services:\n  jellyfin:\n    image: jellyfin/jellyfin:latest\n    ports:\n      - \"8096:8096\"\n");
        contents.put("/media/films/README.txt",
                "Фильмы лежат в подпапках. Не переименовывать: Jellyfin следит за библиотекой.\n");
        contents.put("/docs/notes.md",
                "# Заметки\n\n- Проверить бэкап в воскресенье.\n"
                        + "- Обновить AdGuard после релиза.\n- Купить ещё один диск.\n");
        contents.put("/.env", "TZ=Europe/Moscow\nPUID=1000\nPGID=1000\n");
        contents.put("/docker/.env", "TZ=Europe/Moscow\nPUID=1000\nPGID=1000\n");
        binary.put("/docs/смета.xlsx", true);
        binary.put("/docs/passport.pdf", true);
        binary.put("/backups/2026-12-01.tar.zst", true);
        binary.put("/backups/2026-11-24.tar.zst", true);
    }

    private void add(String parent, Models.FileEntry entry) {
        List<Models.FileEntry> list = dirs.get(parent);
        if (list != null) list.add(entry);
    }

    private static Models.FileEntry dir(String name, String path) {
        Models.FileEntry e = new Models.FileEntry();
        e.name = name;
        e.path = path;
        e.directory = true;
        return e;
    }

    private static Models.FileEntry file(String name, String path, long size, String modified,
                                         boolean binary) {
        Models.FileEntry e = new Models.FileEntry();
        e.name = name;
        e.path = path;
        e.size = size;
        e.modified = modified;
        e.binary = binary;
        return e;
    }

    private Models.FileEntry find(String path) {
        int slash = path.lastIndexOf('/');
        String parent = slash <= 0 ? "/" : path.substring(0, slash);
        List<Models.FileEntry> list = dirs.get(parent);
        if (list == null) return null;
        for (Models.FileEntry e : list) if (e.path.equals(path)) return e;
        return null;
    }

    private static Models.FileEntry copy(Models.FileEntry e) {
        Models.FileEntry c = new Models.FileEntry();
        c.name = e.name;
        c.path = e.path;
        c.directory = e.directory;
        c.size = e.size;
        c.modified = e.modified;
        c.binary = e.binary;
        return c;
    }

    public static String normalize(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "/";
        String path = raw.trim();
        if (!path.startsWith("/")) path = "/" + path;
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
}
