package ru.annalab.server.data;

/** One saved agent connection. Stored on the phone, never on the server. */
public final class Server {
    public String id = "";
    public String name = "";
    public String url = "";
    public String token = "";
    public boolean demo = false;

    public Server copy() {
        Server s = new Server();
        s.id = id;
        s.name = name;
        s.url = url;
        s.token = token;
        s.demo = demo;
        return s;
    }
}
