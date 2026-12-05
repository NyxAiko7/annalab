package ru.annalab.server.data;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Prefs {
    private static final String FILE = "annalab";

    // Old single-server keys. Kept only for migration.
    private static final String KEY_URL = "base_url";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_DEMO = "demo";
    private static final String KEY_NAME = "server_name";

    private static final String KEY_ONBOARDED = "onboarded";
    private static final String KEY_THEME = "theme";
    private static final String KEY_TAB = "last_tab";
    private static final String KEY_FILES_PATH = "files_path";
    private static final String KEY_SERVERS = "servers";
    private static final String KEY_ACTIVE = "active_server";
    private static final String KEY_MIGRATED = "servers_migrated";
    private static final String KEY_NOTIFICATIONS = "notifications";
    private static final String KEY_ALERT_STATE = "alert_state_";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ── Servers ─────────────────────────────────────────────────────────────

    /** All saved servers, in the order the user added them. */
    public List<Server> servers() {
        List<Server> list = decode(sp.getString(KEY_SERVERS, ""));
        if (list.isEmpty() && !sp.getBoolean(KEY_MIGRATED, false)) {
            Server legacy = legacyServer();
            if (legacy != null) {
                list.add(legacy);
                saveServers(list);
                sp.edit().putString(KEY_ACTIVE, legacy.id).apply();
            }
            sp.edit()
                    .putBoolean(KEY_MIGRATED, true)
                    .remove(KEY_URL)
                    .remove(KEY_TOKEN)
                    .remove(KEY_DEMO)
                    .remove(KEY_NAME)
                    .apply();
        }
        return list;
    }

    /** The server the whole app is currently talking to, or null before setup. */
    public Server activeServer() {
        List<Server> list = servers();
        if (list.isEmpty()) return null;
        String id = sp.getString(KEY_ACTIVE, "");
        for (Server server : list) {
            if (server.id.equals(id)) return server;
        }
        return list.get(0);
    }

    public String activeServerId() {
        Server server = activeServer();
        return server == null ? "" : server.id;
    }

    public void selectServer(String id) {
        if (id == null || id.isEmpty()) return;
        for (Server server : servers()) {
            if (server.id.equals(id)) {
                sp.edit().putString(KEY_ACTIVE, id).putBoolean(KEY_ONBOARDED, true).apply();
                return;
            }
        }
    }

    public Server addServer(String name, String url, String token, boolean demo) {
        List<Server> list = servers();
        Server server = new Server();
        server.id = newId();
        server.url = normalizeUrl(url);
        server.token = trimmed(token);
        server.demo = demo;
        server.name = cleanName(name, server.url, demo);
        list.add(server);
        saveServers(list);
        sp.edit().putString(KEY_ACTIVE, server.id).putBoolean(KEY_ONBOARDED, true).apply();
        return server;
    }

    public void updateServer(Server server) {
        if (server == null || server.id == null || server.id.isEmpty()) return;
        List<Server> list = servers();
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).id.equals(server.id)) continue;
            Server copy = server.copy();
            copy.url = normalizeUrl(copy.url);
            copy.token = trimmed(copy.token);
            copy.name = cleanName(copy.name, copy.url, copy.demo);
            list.set(i, copy);
            saveServers(list);
            return;
        }
    }

    public void removeServer(String id) {
        if (id == null || id.isEmpty()) return;
        List<Server> list = servers();
        int removed = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                removed = i;
                list.remove(i);
                break;
            }
        }
        if (removed < 0) return;
        saveServers(list);
        SharedPreferences.Editor editor = sp.edit();
        if (list.isEmpty()) {
            editor.remove(KEY_ACTIVE).putBoolean(KEY_ONBOARDED, false);
        } else if (id.equals(sp.getString(KEY_ACTIVE, ""))) {
            editor.putString(KEY_ACTIVE, list.get(0).id).putBoolean(KEY_ONBOARDED, true);
        }
        editor.apply();
    }

    public void updateActiveConnection(String name, String url, String token, boolean demo) {
        Server server = activeServer();
        if (server == null) {
            addServer(name, url, token, demo);
            return;
        }
        server.name = name;
        server.url = url;
        server.token = token;
        server.demo = demo;
        updateServer(server);
        sp.edit().putBoolean(KEY_ONBOARDED, true).apply();
    }

    /** Compatibility helper: save a connection into the active server. */
    public void saveConnection(String url, String token, boolean demo) {
        Server server = activeServer();
        if (server == null) {
            addServer("", url, token, demo);
            return;
        }
        server.url = url;
        server.token = token;
        server.demo = demo;
        updateServer(server);
        sp.edit().putBoolean(KEY_ONBOARDED, true).apply();
    }

    public void forgetServer() {
        saveServers(new ArrayList<>());
        sp.edit().remove(KEY_ACTIVE).putBoolean(KEY_ONBOARDED, false).apply();
    }

    // ── Active connection ───────────────────────────────────────────────────

    public String url() {
        Server server = activeServer();
        return server == null ? "" : server.url;
    }

    public void setUrl(String value) {
        Server server = activeServer();
        if (server == null) return;
        server.url = normalizeUrl(value);
        updateServer(server);
    }

    public String token() {
        Server server = activeServer();
        return server == null ? "" : server.token;
    }

    public void setToken(String value) {
        Server server = activeServer();
        if (server == null) return;
        server.token = trimmed(value);
        updateServer(server);
    }

    public boolean demo() {
        Server server = activeServer();
        return server != null && server.demo;
    }

    public void setDemo(boolean value) {
        Server server = activeServer();
        if (server == null) {
            if (value) addServer("Деморежим", "", "", true);
            return;
        }
        server.demo = value;
        updateServer(server);
    }

    public boolean onboarded() {
        return sp.getBoolean(KEY_ONBOARDED, false) && activeServer() != null;
    }

    public void setOnboarded(boolean value) {
        sp.edit().putBoolean(KEY_ONBOARDED, value).apply();
    }

    public boolean notificationsEnabled() {
        return sp.getBoolean(KEY_NOTIFICATIONS, false);
    }

    public void setNotificationsEnabled(boolean value) {
        sp.edit().putBoolean(KEY_NOTIFICATIONS, value).apply();
    }

    public String alertState(String serverId) {
        if (serverId == null || serverId.isEmpty()) return "";
        return sp.getString(KEY_ALERT_STATE + serverId, "");
    }

    public void setAlertState(String serverId, String json) {
        if (serverId == null || serverId.isEmpty()) return;
        sp.edit().putString(KEY_ALERT_STATE + serverId, json == null ? "" : json).apply();
    }

    public String theme() {
        return sp.getString(KEY_THEME, THEME_SYSTEM);
    }

    public void setTheme(String value) {
        sp.edit().putString(KEY_THEME, value).apply();
    }

    public String serverName() {
        Server server = activeServer();
        return server == null ? "Домашний сервер" : server.name;
    }

    public void setServerName(String value) {
        Server server = activeServer();
        if (server == null || value == null || value.trim().isEmpty()) return;
        server.name = value.trim();
        updateServer(server);
    }

    public int lastTab() {
        int tab = sp.getInt(KEY_TAB, 0);
        return Math.max(0, Math.min(4, tab));
    }

    public void setLastTab(int value) {
        sp.edit().putInt(KEY_TAB, Math.max(0, Math.min(4, value))).apply();
    }

    /** Last folder the user opened in the Files tab. */
    public String filesPath() {
        String path = sp.getString(KEY_FILES_PATH, "/");
        return path == null || path.trim().isEmpty() ? "/" : path;
    }

    public void setFilesPath(String value) {
        if (value == null || value.trim().isEmpty()) return;
        sp.edit().putString(KEY_FILES_PATH, value.trim()).apply();
    }

    public static String normalizeUrl(String raw) {
        if (raw == null) return "";
        String value = raw.trim();
        if (value.isEmpty()) return "";
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "http://" + value;
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    // ── Storage ─────────────────────────────────────────────────────────────

    private Server legacyServer() {
        String url = normalizeUrl(sp.getString(KEY_URL, ""));
        boolean demo = sp.getBoolean(KEY_DEMO, false);
        if (url.isEmpty() && !demo) return null;
        Server server = new Server();
        server.id = newId();
        server.name = cleanName(sp.getString(KEY_NAME, ""), url, demo);
        server.url = url;
        server.token = trimmed(sp.getString(KEY_TOKEN, ""));
        server.demo = demo;
        return server;
    }

    private void saveServers(List<Server> list) {
        JSONArray array = new JSONArray();
        for (Server server : list) {
            JSONObject object = new JSONObject();
            try {
                object.put("id", server.id);
                object.put("name", server.name);
                object.put("url", server.url);
                object.put("token", server.token);
                object.put("demo", server.demo);
            } catch (Exception ignored) {
                // org.json only rejects non-finite numbers; all fields are strings.
            }
            array.put(object);
        }
        sp.edit().putString(KEY_SERVERS, array.toString()).apply();
    }

    private static List<Server> decode(String raw) {
        List<Server> list = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return list;
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.optJSONObject(i);
                if (object == null) continue;
                Server server = new Server();
                server.id = object.optString("id", "");
                if (server.id.isEmpty()) server.id = newId();
                server.url = normalizeUrl(object.optString("url", ""));
                server.token = trimmed(object.optString("token", ""));
                server.demo = object.optBoolean("demo", false);
                server.name = cleanName(object.optString("name", ""), server.url, server.demo);
                list.add(server);
            }
        } catch (Exception ignored) {
            // A damaged list should not lock the user out; start from scratch.
        }
        return list;
    }

    private static String cleanName(String name, String url, boolean demo) {
        String value = trimmed(name);
        if (!value.isEmpty()) return value;
        if (demo) return "Деморежим";
        String host = url == null ? "" : url;
        int scheme = host.indexOf("://");
        if (scheme >= 0) host = host.substring(scheme + 3);
        int slash = host.indexOf('/');
        if (slash >= 0) host = host.substring(0, slash);
        return host.isEmpty() ? "Сервер" : host;
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }
}
