package taskmanager.assist;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * TASK-159, F2 (separate review C2): what the driver really sent to the server, read from the wire. A forwarder between the
 * driver and PostgreSQL that forwards every byte unchanged and notes each frontend message that carries SQL or runs a function:
 * <ul>
 *   <li>{@code Q}, a simple query (the whole text, which may hold several statements),</li>
 *   <li>{@code P}, a parse message (one statement of the extended protocol, with the text the driver sends),</li>
 *   <li>{@code B}, the execution of a statement that was parsed earlier under a name (the driver names a statement after a few
 *       executions), with the text of that statement, which no parse message of the call carries,</li>
 *   <li>{@code F}, a function call (the fastpath interface, through which the driver reads and writes large objects, and which
 *       changes no column of {@code pg_stat_activity}).</li>
 * </ul>
 * The measurement the sweep of {@link JdbcSurfaceTest} used before looked at the last statement of the serving backend only; it saw
 * neither a fastpath call nor the first of several statements. This sees every one of them, in order, with the text.
 *
 * <p>The connection is made without TLS and without GSS encryption ({@code sslmode=disable}), so the frames are readable; the tap
 * is a test instrument and changes nothing the driver or the server sees.
 */
final class WireTap implements AutoCloseable {
    /**
     * One message: its type, the SQL text ({@code Q}, {@code P}, and {@code B} for the execution of a statement the driver parsed
     * earlier under a name, with the text of that statement) and the function OID ({@code F}).
     */
    record Message(char type, String text, int function) {
    }

    private final ServerSocket server;
    private final String host;
    private final int port;
    private final String base;
    private final String query;
    private final List<Message> events = Collections.synchronizedList(new ArrayList<>());
    private final ExecutorService pool = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "wire-tap");
        thread.setDaemon(true);
        return thread;
    });
    private volatile boolean closed;

    private WireTap(ServerSocket server, String host, int port, String base, String query) {
        this.server = server;
        this.host = host;
        this.port = port;
        this.base = base;
        this.query = query;
    }

    /** A tap in front of the server of the given JDBC URL ({@code jdbc:postgresql://host:port/db?...}). */
    static WireTap to(String jdbcUrl) throws IOException {
        URI uri = URI.create(jdbcUrl.substring("jdbc:".length()));
        ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        int port = uri.getPort() < 0 ? 5432 : uri.getPort();
        WireTap tap = new WireTap(server, uri.getHost(), port, uri.getPath(), uri.getRawQuery() == null ? "" : uri.getRawQuery());
        tap.pool.execute(tap::accept);
        return tap;
    }

    /** The JDBC URL that leads through the tap, without encryption of the connection. */
    String url() {
        String options = (query.isEmpty() ? "" : query + "&") + "sslmode=disable&gssEncMode=disable";
        return "jdbc:postgresql://127.0.0.1:" + server.getLocalPort() + base + "?" + options;
    }

    /**
     * The number of messages seen so far; a mark to read the messages of one call with {@link #between}. It waits until the count
     * stays the same for a moment, because a message the driver wrote just before the call returned may still be in the socket
     * buffer of the tap (a call that waits for the answer of the server has no such message: the answer comes after the tap noted it).
     */
    int mark() {
        int seen = events.size();
        for (int round = 0; round < 3; round++) {
            try {
                Thread.sleep(1);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
            int now = events.size();
            if (now == seen) {
                break;
            }
            seen = now;
        }
        return seen;
    }

    List<Message> between(int from, int to) {
        synchronized (events) {
            return new ArrayList<>(events.subList(from, Math.min(to, events.size())));
        }
    }

    private void accept() {
        while (!closed) {
            try {
                Socket client = server.accept();
                Socket upstream = new Socket(host, port);
                client.setTcpNoDelay(true);
                upstream.setTcpNoDelay(true);
                pool.execute(() -> pumpToClient(upstream, client));
                pool.execute(() -> pumpToServer(client, upstream));
            } catch (IOException ended) {
                return;
            }
        }
    }

    private static void pumpToClient(Socket upstream, Socket client) {
        byte[] buffer = new byte[16384];
        try (InputStream in = upstream.getInputStream(); OutputStream out = client.getOutputStream()) {
            int read;
            while ((read = in.read(buffer)) >= 0) {
                out.write(buffer, 0, read);
                out.flush();
            }
        } catch (IOException ended) {
            // the connection ended
        } finally {
            closeQuietly(client);
            closeQuietly(upstream);
        }
    }

    private void pumpToServer(Socket client, Socket upstream) {
        try (DataInputStream in = new DataInputStream(client.getInputStream()); OutputStream out = upstream.getOutputStream()) {
            // The startup packet has no type byte: its length, then the protocol version or a request code.
            int length = in.readInt();
            byte[] first = new byte[length - 4];
            in.readFully(first);
            out.write(ByteBuffer.allocate(4).putInt(length).array());
            out.write(first);
            out.flush();
            java.util.Map<String, String> named = new java.util.HashMap<>();
            while (true) {
                int type = in.read();
                if (type < 0) {
                    return;
                }
                int size = in.readInt();
                byte[] payload = new byte[size - 4];
                in.readFully(payload);
                note((char) type, payload, named);
                out.write(type);
                out.write(ByteBuffer.allocate(4).putInt(size).array());
                out.write(payload);
                out.flush();
            }
        } catch (IOException ended) {
            // the connection ended
        } finally {
            closeQuietly(client);
            closeQuietly(upstream);
        }
    }

    private void note(char type, byte[] payload, java.util.Map<String, String> named) {
        if (type == 'Q') {
            events.add(new Message('Q', cString(payload, 0), 0));
        } else if (type == 'P') {
            int nameEnd = indexOfZero(payload, 0);
            String name = cString(payload, 0);
            String text = cString(payload, nameEnd + 1);
            if (!name.isEmpty()) {
                named.put(name, text);
            }
            events.add(new Message('P', text, 0));
        } else if (type == 'B') {
            // portal name, then the name of the statement it executes: a named statement is run without a parse message
            int portalEnd = indexOfZero(payload, 0);
            String statement = cString(payload, portalEnd + 1);
            if (!statement.isEmpty()) {
                events.add(new Message('B', named.getOrDefault(statement, "<statement " + statement + " parsed before the tap>"), 0));
            }
        } else if (type == 'F') {
            events.add(new Message('F', "", ByteBuffer.wrap(payload, 0, 4).getInt()));
        }
    }

    private static int indexOfZero(byte[] bytes, int from) {
        int i = from;
        while (i < bytes.length && bytes[i] != 0) {
            i++;
        }
        return i;
    }

    private static String cString(byte[] bytes, int from) {
        return new String(bytes, from, indexOfZero(bytes, from) - from, StandardCharsets.UTF_8);
    }

    private static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {
            // already closed
        }
    }

    @Override
    public void close() throws IOException {
        closed = true;
        server.close();
        pool.shutdownNow();
    }
}
