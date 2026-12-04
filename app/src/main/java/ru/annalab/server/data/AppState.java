package ru.annalab.server.data;

import java.util.ArrayList;
import java.util.List;

/** Session-only state that must survive a tab change. */
public final class AppState {
    private AppState() {
    }

    public static final List<ConsoleEntry> CONSOLE = new ArrayList<>();

    public static void addConsole(String command) {
        ConsoleEntry e = new ConsoleEntry();
        e.id = System.nanoTime();
        e.command = command;
        e.time = System.currentTimeMillis();
        CONSOLE.add(e);
        while (CONSOLE.size() > 120) CONSOLE.remove(0);
    }

    public static void clearConsole() {
        CONSOLE.clear();
    }

    public static ConsoleEntry findConsole(long id) {
        for (int i = CONSOLE.size() - 1; i >= 0; i--) {
            if (CONSOLE.get(i).id == id) return CONSOLE.get(i);
        }
        return null;
    }

    public static final class ConsoleEntry {
        public long id;
        public String command = "";
        public String output;
        public String code;
        public int exitCode;
        public boolean pending;
        public long time;
    }
}
