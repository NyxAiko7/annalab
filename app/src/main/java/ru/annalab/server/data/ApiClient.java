package ru.annalab.server.data;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLException;

/**
 * The companion agent contract. It is intentionally small and versioned:
 * status, services, files, command. The app never shells out locally.
 */
public final class ApiClient {
    public interface Progress {
        void onProgress(long done, long total);
    }

    private static final int TIMEOUT = 10_000;
    private static final int TRANSFER_TIMEOUT = 30_000;
    private final String base;
    private final String token;

    public ApiClient(String base, String token) {
        this.base = Prefs.normalizeUrl(base);
        this.token = token == null ? "" : token.trim();
    }

    public Models.ServerStatus status() throws ApiException {
        Response r = request("GET", "/api/v1/status", null);
        try {
            return parseStatus(new JSONObject(r.body));
        } catch (JSONException e) {
            throw ApiException.data();
        }
    }

    public List<Models.Service> services() throws ApiException {
        Response r = request("GET", "/api/v1/services", null);
        try {
            Object root = new org.json.JSONTokener(r.body).nextValue();
            JSONArray arr;
            if (root instanceof JSONArray) {
                arr = (JSONArray) root;
            } else if (root instanceof JSONObject) {
                JSONObject o = (JSONObject) root;
                arr = o.optJSONArray("items");
                if (arr == null) arr = o.optJSONArray("services");
                if (arr == null) arr = o.optJSONArray("containers");
            } else {
                arr = null;
            }
            if (arr == null) throw ApiException.data();
            List<Models.Service> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Models.Service s = new Models.Service();
                s.id = str(o, "id", str(o, "name", "service-" + i));
                s.name = str(o, "name", str(o, "title", s.id));
                s.image = str(o, "image", str(o, "imageName", ""));
                s.status = normalizeStatus(str(o, "status", str(o, "state", "running")));
                s.cpu = num(o, "cpu", num(o, "cpuPercent", 0));
                JSONObject mem = obj(o, "memory");
                if (mem != null) {
                    s.memory = lng(mem, "used", lng(mem, "usage", 0));
                } else {
                    s.memory = lng(o, "memory", lng(o, "mem", 0));
                }
                s.uptime = str(o, "uptime", str(o, "runningFor", ""));
                s.ports = str(o, "ports", "");
                list.add(s);
            }
            return list;
        } catch (JSONException e) {
            throw ApiException.data();
        }
    }

    public List<Models.FileEntry> files(String path) throws ApiException {
        String query = "/api/v1/files?path=" + encode(path);
        Response r = request("GET", query, null);
        try {
            Object root = new org.json.JSONTokener(r.body).nextValue();
            JSONArray arr;
            String parent = path;
            if (root instanceof JSONArray) {
                arr = (JSONArray) root;
            } else if (root instanceof JSONObject) {
                JSONObject o = (JSONObject) root;
                parent = str(o, "path", path);
                arr = o.optJSONArray("items");
                if (arr == null) arr = o.optJSONArray("files");
            } else {
                arr = null;
            }
            if (arr == null) throw ApiException.data();
            List<Models.FileEntry> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Models.FileEntry f = new Models.FileEntry();
                f.name = str(o, "name", "");
                if (f.name.isEmpty()) continue;
                f.path = str(o, "path", join(parent, f.name));
                String type = str(o, "type", str(o, "kind", ""));
                f.directory = o.optBoolean("directory", "dir".equalsIgnoreCase(type)
                        || "directory".equalsIgnoreCase(type) || "folder".equalsIgnoreCase(type));
                f.binary = o.optBoolean("binary", false);
                f.image = o.optBoolean("image", false);
                f.size = lng(o, "size", 0);
                Object modified = o.opt("modified");
                if (modified instanceof Number) {
                    f.modified = ru.annalab.server.util.Format.shortDate(
                            ((Number) modified).longValue());
                } else {
                    f.modified = modified == null ? "" : String.valueOf(modified);
                }
                list.add(f);
            }
            return list;
        } catch (JSONException e) {
            throw ApiException.data();
        }
    }

    public Models.FileContent readFile(String path) throws ApiException {
        String query = "/api/v1/files/content?path=" + encode(path);
        Response r = request("GET", query, null);
        Models.FileContent out = new Models.FileContent();
        out.path = path;
        String type = r.contentType == null ? "" : r.contentType.toLowerCase();
        if (type.contains("json")) {
            try {
                JSONObject o = new JSONObject(r.body);
                out.content = str(o, "content", str(o, "data", ""));
                out.binary = o.optBoolean("binary", false);
                out.size = lng(o, "size", out.content.length());
            } catch (JSONException e) {
                throw ApiException.data();
            }
        } else {
            out.content = r.body;
            out.size = r.body.length();
        }
        return out;
    }

    /**
     * Streams a remote file into {@code out}. The caller owns the stream.
     * {@code maxBytes} is a safety limit for in-memory previews; pass 0 for no limit.
     */
    public long downloadFile(String path, OutputStream out, long maxBytes, Progress progress)
            throws ApiException {
        if (TextUtils.isEmpty(base)) throw new ApiException("Сервер не настроен.", "CFG-01");
        HttpURLConnection connection = null;
        try {
            URL url = new URL(base + "/api/v1/files/raw?path=" + encode(path));
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT);
            connection.setReadTimeout(TRANSFER_TIMEOUT);
            connection.setRequestProperty("Accept", "*/*");
            connection.setRequestProperty("User-Agent", "Annalab/1.0 (Android)");
            if (!token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw httpError(connection, code);
            }
            long total = connection.getContentLengthLong();
            if (maxBytes > 0 && total > maxBytes) {
                throw new ApiException("Файл слишком большой для просмотра.", "FILE-02");
            }
            InputStream input = connection.getInputStream();
            byte[] buffer = new byte[128 * 1024];
            long done = 0;
            long lastReport = 0;
            int n;
            while ((n = input.read(buffer)) > 0) {
                if (maxBytes > 0 && done + n > maxBytes) {
                    throw new ApiException("Файл слишком большой для просмотра.", "FILE-02");
                }
                try {
                    out.write(buffer, 0, n);
                } catch (IOException e) {
                    throw new ApiException("Не удалось сохранить файл на телефоне.", "FILE-01");
                }
                done += n;
                long now = System.currentTimeMillis();
                if (progress != null && (now - lastReport >= 150 || (total > 0 && done >= total))) {
                    lastReport = now;
                    progress.onProgress(done, total);
                }
            }
            out.flush();
            if (progress != null) progress.onProgress(done, total > 0 ? total : done);
            return done;
        } catch (SocketTimeoutException e) {
            throw new ApiException("Сервер не ответил за 10 секунд.", "NET-02");
        } catch (UnknownHostException e) {
            throw new ApiException("Сервер не найден. Проверь адрес.", "NET-03");
        } catch (SSLException e) {
            throw new ApiException("Не удалось установить защищённое соединение.", "NET-04");
        } catch (MalformedURLException e) {
            throw new ApiException("Адрес выглядит неполным.", "CFG-02");
        } catch (IOException e) {
            throw new ApiException("Связь с сервером прервалась.", "NET-01");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /**
     * Uploads a stream with a known size. Returns the path reported by the agent.
     */
    public String uploadFile(String directory, String name, InputStream in, long size,
                             boolean overwrite, Progress progress) throws ApiException {
        if (TextUtils.isEmpty(base)) throw new ApiException("Сервер не настроен.", "CFG-01");
        if (size < 0) throw new ApiException("Не удалось определить размер файла.", "FILE-03");
        HttpURLConnection connection = null;
        try {
            String query = "/api/v1/files/upload?path=" + encode(directory)
                    + "&name=" + encode(name) + (overwrite ? "&overwrite=1" : "");
            URL url = new URL(base + query);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(TIMEOUT);
            connection.setReadTimeout(TRANSFER_TIMEOUT);
            connection.setDoOutput(true);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "application/octet-stream");
            connection.setRequestProperty("Connection", "close");
            connection.setRequestProperty("User-Agent", "Annalab/1.0 (Android)");
            if (!token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            connection.setFixedLengthStreamingMode(size);
            OutputStream out = connection.getOutputStream();
            byte[] buffer = new byte[128 * 1024];
            long done = 0;
            long lastReport = 0;
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (progress != null && (now - lastReport >= 150 || done >= size)) {
                    lastReport = now;
                    progress.onProgress(done, size);
                }
            }
            out.flush();
            out.close();
            if (done != size) {
                throw new ApiException("Файл изменился во время загрузки.", "FILE-03");
            }
            if (progress != null) progress.onProgress(size, size);
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw httpError(connection, code);
            }
            Response r = new Response();
            r.contentType = connection.getContentType();
            r.body = read(connection.getInputStream());
            try {
                JSONObject o = new JSONObject(r.body);
                return str(o, "path", join(directory, name));
            } catch (JSONException e) {
                return join(directory, name);
            }
        } catch (SocketTimeoutException e) {
            throw new ApiException("Сервер не ответил вовремя.", "NET-02");
        } catch (UnknownHostException e) {
            throw new ApiException("Сервер не найден. Проверь адрес.", "NET-03");
        } catch (SSLException e) {
            throw new ApiException("Не удалось установить защищённое соединение.", "NET-04");
        } catch (MalformedURLException e) {
            throw new ApiException("Адрес выглядит неполным.", "CFG-02");
        } catch (IOException e) {
            throw new ApiException("Связь с сервером прервалась.", "NET-01");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static ApiException httpError(HttpURLConnection connection, int code) {
        String message = "";
        try {
            InputStream stream = connection.getErrorStream();
            if (stream != null) {
                String body = read(stream);
                try {
                    message = new JSONObject(body).optString("error", "");
                } catch (JSONException ignored) {
                    message = body.trim();
                }
            }
        } catch (Exception ignored) {
        }
        if (code == 409) {
            return new ApiException("Файл уже существует на сервере.", "HTTP-409");
        }
        if (code == 413) {
            return new ApiException(
                    message.isEmpty() ? "Файл больше лимита агента." : message, "HTTP-413");
        }
        if (code == 411) {
            return new ApiException("Агент не получил размер файла.", "HTTP-411");
        }
        if (code == 403) {
            return new ApiException(
                    message.isEmpty() ? "Сервер запретил это действие." : message, "HTTP-403");
        }
        if (code == 400) {
            return new ApiException(
                    message.isEmpty() ? "Сервер отклонил запрос." : message, "HTTP-400");
        }
        return ApiException.http(code);
    }

    public Models.CommandResult command(String command) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("command", command);
        } catch (JSONException ignored) {
        }
        Response r = request("POST", "/api/v1/command", body.toString());
        Models.CommandResult result = new Models.CommandResult();
        String type = r.contentType == null ? "" : r.contentType.toLowerCase();
        if (type.contains("json") || r.body.trim().startsWith("{")) {
            try {
                JSONObject o = new JSONObject(r.body);
                result.output = str(o, "output", str(o, "stdout", ""));
                String err = str(o, "error", "");
                if (!err.isEmpty()) {
                    result.output = result.output.isEmpty() ? err : result.output + "\n" + err;
                }
                result.exitCode = (int) lng(o, "exitCode", lng(o, "code", 0));
            } catch (JSONException e) {
                throw ApiException.data();
            }
        } else {
            result.output = r.body;
            result.exitCode = 0;
        }
        return result;
    }

    public void serviceAction(String id, String action) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("action", action);
        } catch (JSONException ignored) {
        }
        request("POST", "/api/v1/services/" + encodeSegment(id) + "/action", body.toString());
    }

    public Models.PowerResult power(String action) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("action", action);
        } catch (JSONException ignored) {
        }
        Response r = request("POST", "/api/v1/power", body.toString());
        Models.PowerResult result = new Models.PowerResult();
        result.action = action;
        String type = r.contentType == null ? "" : r.contentType.toLowerCase();
        if (type.contains("json") || r.body.trim().startsWith("{")) {
            try {
                JSONObject o = new JSONObject(r.body);
                result.action = str(o, "action", action);
                result.output = str(o, "output", "");
                result.scheduled = o.optBoolean("scheduled", false);
            } catch (JSONException e) {
                throw ApiException.data();
            }
        }
        return result;
    }

    // ── Transport ───────────────────────────────────────────────────────────

    private Response request(String method, String pathAndQuery, String jsonBody)
            throws ApiException {
        if (TextUtils.isEmpty(base)) throw new ApiException("Сервер не настроен.", "CFG-01");
        HttpURLConnection connection = null;
        try {
            URL url = new URL(base + pathAndQuery);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT);
            connection.setReadTimeout(TIMEOUT);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "Annalab/1.0 (Android)");
            if (!token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (jsonBody != null) {
                byte[] payload = jsonBody.getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setFixedLengthStreamingMode(payload.length);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload);
                }
            }
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw ApiException.http(code);
            }
            Response r = new Response();
            r.contentType = connection.getContentType();
            r.body = read(connection.getInputStream());
            return r;
        } catch (SocketTimeoutException e) {
            throw new ApiException("Сервер не ответил за 10 секунд.", "NET-02");
        } catch (UnknownHostException e) {
            throw new ApiException("Сервер не найден. Проверь адрес.", "NET-03");
        } catch (SSLException e) {
            throw new ApiException("Не удалось установить защищённое соединение.", "NET-04");
        } catch (MalformedURLException e) {
            throw new ApiException("Адрес выглядит неполным.", "CFG-02");
        } catch (IOException e) {
            throw new ApiException("Связь с сервером прервалась.", "NET-01");
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static String read(InputStream input) throws IOException {
        if (input == null) return "";
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
            return sb.toString();
        }
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static String encodeSegment(String value) {
        return encode(value).replace("+", "%20");
    }

    private static String join(String parent, String name) {
        if (parent == null || parent.isEmpty()) parent = "/";
        if (parent.endsWith("/")) return parent + name;
        return parent + "/" + name;
    }

    private static final class Response {
        String body;
        String contentType;
    }

    // ── Parsing helpers ─────────────────────────────────────────────────────

    private static Models.ServerStatus parseStatus(JSONObject o) {
        Models.ServerStatus s = new Models.ServerStatus();
        s.name = str(o, "name", str(o, "hostname", str(o, "server", "Домашний сервер")));
        s.host = str(o, "host", str(o, "address", str(o, "ip", "")));
        s.os = str(o, "os", str(o, "platform", ""));
        Object uptime = o.opt("uptimeSeconds");
        if (uptime == null) uptime = o.opt("uptime");
        s.uptimeSeconds = seconds(uptime);

        Object cpu = o.opt("cpu");
        if (cpu instanceof JSONObject) {
            s.cpuUsage = num((JSONObject) cpu, "usage", num((JSONObject) cpu, "percent", 0));
        } else {
            s.cpuUsage = number(cpu, num(o, "cpuUsage", 0));
        }
        s.load1 = num(o, "load1", 0);
        s.load5 = num(o, "load5", 0);
        s.load15 = num(o, "load15", 0);
        Object load = o.opt("load");
        if (load instanceof JSONArray) {
            JSONArray a = (JSONArray) load;
            s.load1 = a.optDouble(0, s.load1);
            s.load5 = a.optDouble(1, s.load5);
            s.load15 = a.optDouble(2, s.load15);
        } else if (load instanceof JSONObject) {
            s.load1 = num((JSONObject) load, "1", s.load1);
            s.load5 = num((JSONObject) load, "5", s.load5);
            s.load15 = num((JSONObject) load, "15", s.load15);
        }

        JSONObject mem = obj(o, "memory");
        if (mem == null) mem = obj(o, "mem");
        if (mem != null) {
            s.memoryUsed = lng(mem, "used", lng(mem, "usedBytes", 0));
            s.memoryTotal = lng(mem, "total", lng(mem, "totalBytes", 0));
        }
        JSONObject disk = obj(o, "disk");
        if (disk == null) disk = obj(o, "storage");
        if (disk != null) {
            s.diskUsed = lng(disk, "used", lng(disk, "usedBytes", 0));
            s.diskTotal = lng(disk, "total", lng(disk, "totalBytes", 0));
        }
        JSONObject net = obj(o, "network");
        if (net == null) net = obj(o, "net");
        if (net != null) {
            s.netRx = lng(net, "rxRate", lng(net, "rx", 0));
            s.netTx = lng(net, "txRate", lng(net, "tx", 0));
            s.netRxTotal = lng(net, "rxTotal", 0);
            s.netTxTotal = lng(net, "txTotal", 0);
        }
        JSONObject services = obj(o, "services");
        if (services != null) {
            s.servicesRunning = (int) lng(services, "running", 0);
            s.servicesTotal = (int) lng(services, "total", 0);
        } else {
            s.servicesRunning = (int) lng(o, "servicesRunning", 0);
            s.servicesTotal = (int) lng(o, "servicesTotal", 0);
        }
        JSONArray events = o.optJSONArray("events");
        if (events == null) events = o.optJSONArray("activity");
        if (events != null) {
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                Models.Event event = new Models.Event();
                event.title = str(e, "title", str(e, "message", ""));
                event.detail = str(e, "detail", str(e, "description", ""));
                event.tone = str(e, "tone", str(e, "level", "neutral"));
                Object time = e.opt("time");
                if (time == null) time = e.opt("at");
                event.time = millis(time);
                s.events.add(event);
            }
        }
        Object updated = o.opt("updatedAt");
        s.updatedAt = millis(updated);
        if (s.updatedAt <= 0) s.updatedAt = System.currentTimeMillis();
        return s;
    }

    private static String normalizeStatus(String raw) {
        String v = raw == null ? "" : raw.toLowerCase();
        if (v.contains("restart")) return "restarting";
        if (v.contains("paus")) return "paused";
        if (v.contains("exited") || v.contains("stop") || v.contains("dead")) return "stopped";
        if (v.contains("up") || v.contains("run") || v.contains("start")) return "running";
        return raw == null ? "running" : raw;
    }

    private static JSONObject obj(JSONObject o, String key) {
        return o.optJSONObject(key);
    }

    private static String str(JSONObject o, String key, String fallback) {
        if (o == null || !o.has(key) || o.isNull(key)) return fallback;
        Object value = o.opt(key);
        if (value instanceof Number) {
            double d = ((Number) value).doubleValue();
            if (d == Math.rint(d)) return String.valueOf((long) d);
            return String.valueOf(d);
        }
        String s = String.valueOf(value);
        return s.isEmpty() ? fallback : s;
    }

    private static double num(JSONObject o, String key, double fallback) {
        if (o == null) return fallback;
        return number(o.opt(key), fallback);
    }

    private static double number(Object value, double fallback) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static long lng(JSONObject o, String key, long fallback) {
        if (o == null) return fallback;
        return lnumber(o.opt(key), fallback);
    }

    private static long lnumber(Object value, long fallback) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value instanceof String) {
            try {
                return (long) Double.parseDouble((String) value);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static long seconds(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return (long) Double.parseDouble((String) value);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static long millis(Object value) {
        long v = lnumber(value, 0);
        if (v <= 0) return 0;
        if (v < 100000000000L) v *= 1000;
        return v;
    }

    public static final class ApiException extends Exception {
        public final String code;

        public ApiException(String message, String code) {
            super(message);
            this.code = code;
        }

        public static ApiException data() {
            return new ApiException("Сервер ответил не по контракту.", "DATA-01");
        }

        public static ApiException http(int code) {
            if (code == 401) {
                return new ApiException("Сервер отклонил токен.", "HTTP-401");
            }
            if (code == 403) {
                return new ApiException("Сервер запретил это действие.", "HTTP-403");
            }
            if (code == 404) {
                return new ApiException("Агент не нашёл этот адрес.", "HTTP-404");
            }
            if (code == 409) {
                return new ApiException("Файл уже существует на сервере.", "HTTP-409");
            }
            if (code == 413) {
                return new ApiException("Файл больше лимита агента.", "HTTP-413");
            }
            if (code >= 500) {
                return new ApiException("Сервер не смог выполнить запрос.", "HTTP-" + code);
            }
            return new ApiException("Сервер ответил ошибкой " + code + ".", "HTTP-" + code);
        }
    }
}
