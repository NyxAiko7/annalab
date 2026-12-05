package ru.annalab.server.data;

import java.util.ArrayList;
import java.util.List;

/** Plain data objects exchanged with the agent. Kept dependency-free on purpose. */
public final class Models {
    private Models() {
    }

    public static final class Event {
        public String title = "";
        public String detail = "";
        public String tone = "neutral";
        public long time = System.currentTimeMillis();
    }

    public static final class ServerStatus {
        public String name = "Домашний сервер";
        public String host = "";
        public String os = "";
        public long uptimeSeconds = 0;
        public double cpuUsage = 0;
        public double load1 = 0;
        public double load5 = 0;
        public double load15 = 0;
        public long memoryUsed = 0;
        public long memoryTotal = 0;
        public long diskUsed = 0;
        public long diskTotal = 0;
        public long netRx = 0;
        public long netTx = 0;
        public long netRxTotal = 0;
        public long netTxTotal = 0;
        public int servicesRunning = 0;
        public int servicesTotal = 0;
        public long updatedAt = System.currentTimeMillis();
        public List<Event> events = new ArrayList<>();
    }

    public static final class Service {
        public String id = "";
        public String name = "";
        public String image = "";
        public String status = "running";
        public double cpu = 0;
        public long memory = 0;
        public String uptime = "";
        public String ports = "";

        public boolean isRunning() {
            return "running".equalsIgnoreCase(status) || "up".equalsIgnoreCase(status);
        }

        public Service copy() {
            Service s = new Service();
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
    }

    public static final class FileEntry {
        public String name = "";
        public String path = "";
        public boolean directory = false;
        public long size = 0;
        public String modified = "";
        public boolean binary = false;
        public boolean image = false;

        public boolean isImage() {
            return image || looksLikeImage(name);
        }

        private static boolean looksLikeImage(String name) {
            if (name == null) return false;
            String lower = name.toLowerCase(java.util.Locale.ROOT);
            return lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                    || lower.endsWith(".png") || lower.endsWith(".gif")
                    || lower.endsWith(".webp") || lower.endsWith(".bmp")
                    || lower.endsWith(".heic") || lower.endsWith(".heif")
                    || lower.endsWith(".avif");
        }
    }

    public static final class FileContent {
        public String path = "";
        public String content = "";
        public boolean binary = false;
        public long size = 0;
    }

    public static final class CommandResult {
        public String output = "";
        public int exitCode = 0;
    }

    public static final class PowerResult {
        public String action = "";
        public String output = "";
        public boolean scheduled = false;
    }
}
