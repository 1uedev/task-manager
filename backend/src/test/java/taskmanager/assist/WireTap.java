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
 * TASK-159, F2 (separate review C2) and TASK-160, F1: what the driver really sent to the server, read from the wire. A forwarder
 * between the driver and PostgreSQL that forwards every byte unchanged and notes each frontend message that carries SQL, runs SQL
 * or runs a function:
 * <ul>
 *   <li>{@code Q}, a simple query (the whole text, which may hold several statements),</li>
 *   <li>{@code P}, a parse message (one statement of the extended protocol, with the text the driver sends),</li>
 *   <li>{@code B}, the binding of a statement, parsed earlier or in the same batch, to a portal (the text is the one of that
 *       statement, which no parse message of the call carries when the driver reuses a statement it parsed under a name),</li>
 *   <li>{@code E}, the execution of a portal: the first block of rows and <strong>every further block</strong> of a cursor
 *       (pgjdbc with a fetch size inside a transaction continues a portal with {@code Execute} messages only, with no parse and no
 *       bind), noted with the portal and the text of the statement the portal was bound to (TASK-160, F1),</li>
 *   <li>{@code D} and {@code C}, the description and the closing of a statement or portal, which run nothing, noted so that a
 *       description can be told from an execution by the flow of the protocol and not by a text,</li>
 *   <li>{@code F}, a function call (the fastpath interface, through which the driver reads and writes large objects, and which
 *       changes no column of {@code pg_stat_activity}).</li>
 * </ul>
 * Every other frontend message of the protocol is in {@link #FRONTEND} with its class, and a message of a type that table does not
 * list is noted as {@code ?}, so nothing the driver sends is dropped silently. The measurement the sweep of
 * {@link JdbcSurfaceTest} used before looked at the last statement of the serving backend only; it saw neither a fastpath call nor
 * the first of several statements, and the first version of this tap saw no continuation of a portal.
 *
 * <p>The connection is made without TLS and without GSS encryption ({@code sslmode=disable}), so the frames are readable; the tap
 * is a test instrument and changes nothing the driver or the server sees.
 *
 * <p><strong>Limit, by name:</strong> the tap knows a portal by what it saw: a portal bound on a connection that did not pass the tap
 * from its startup message is unknown, and an {@code E} for it is noted with the text {@link #UNKNOWN}, which the accounting of the
 * sweep never accepts. The tap does not follow the end of a transaction (which destroys named portals on the server): an
 * {@code Execute} of a destroyed portal fails on the server and runs nothing, so a stale entry never makes a false statement about
 * a read.
 */
final class WireTap implements AutoCloseable {
    /**
     * One message: its type, the SQL text ({@code Q}; {@code P}; {@code B}, {@code E}, {@code D} and {@code C} with the text of the
     * statement they name, resolved by the tap) and the function OID ({@code F}). {@code target} is what the message names: the
     * statement of a parse, the portal of a bind or an execute, kind and name ({@code S:name}, {@code P:name}) of a describe or a
     * close; empty for the others.
     *
     * <p>{@code session} is the connection the message was sent on and {@code instance} the parse instance it belongs to (TASK-162,
     * F3): every {@code P} makes a new instance, numbered from 1 on its connection, a {@code D} or {@code C} of a statement names the
     * instance that statement has at that moment (0 when the tap never saw it parsed), and every other message carries 0. The identity
     * of a statement is the pair of connection and instance, and its name is none: the unnamed statement is replaced by the next
     * parse, a closed name can be parsed again, and two connections reuse the same names (and, being numbered per connection, the
     * same instance numbers). A message built by hand without them has session 0 and instance 0.
     */
    record Message(char type, String text, int function, String target, int session, long instance) {
        Message(char type, String text, int function, String target) {
            this(type, text, function, target, 0, 0L);
        }

        Message(char type, String text, int function) {
            this(type, text, function, "");
        }
    }

    private static final java.util.concurrent.atomic.AtomicInteger SESSIONS = new java.util.concurrent.atomic.AtomicInteger();

    /** The text of a {@code B}, {@code E} or {@code D} whose statement or portal the tap never saw parsed or bound. */
    static final String UNKNOWN = "<statement or portal the tap never saw parsed or bound>";

    /** What a frontend message does, by the type byte of the protocol. */
    enum Kind {
        /** Runs SQL: a simple query, the execution of a portal. */
        RUNS_SQL,
        /** Parses SQL into a prepared statement; runs nothing. */
        PREPARES,
        /** Binds a prepared statement to a portal; runs nothing. */
        BINDS,
        /** Asks for the description of a statement or portal; runs nothing. */
        DESCRIBES,
        /** Closes a statement or portal; runs nothing. */
        CLOSES,
        /** Calls a function by its OID (the fastpath interface). */
        CALLS_FUNCTION,
        /** Flush, sync, terminate: no SQL. */
        CONTROL,
        /** The data stream of a COPY (the SQL of the COPY is a simple query of its own). */
        COPY,
        /** A password, GSS or SASL response of the startup phase. */
        AUTHENTICATION
    }

    /**
     * Every message type a frontend sends after the startup packet, from the chapter "Message Formats" of the protocol
     * documentation of PostgreSQL (Bind B, Close C, CopyFail f, Describe D, Execute E, FunctionCall F, Flush H, Parse P, Query Q,
     * Sync S, Terminate X, CopyData d, CopyDone c, and the password, GSS and SASL responses p). {@code WireTapTest} checks the
     * table against that list; a type outside it is noted as {@code ?}.
     */
    static final java.util.Map<Character, Kind> FRONTEND = java.util.Map.ofEntries(
        java.util.Map.entry('Q', Kind.RUNS_SQL), java.util.Map.entry('E', Kind.RUNS_SQL), java.util.Map.entry('P', Kind.PREPARES),
        java.util.Map.entry('B', Kind.BINDS), java.util.Map.entry('D', Kind.DESCRIBES), java.util.Map.entry('C', Kind.CLOSES),
        java.util.Map.entry('F', Kind.CALLS_FUNCTION), java.util.Map.entry('H', Kind.CONTROL), java.util.Map.entry('S', Kind.CONTROL),
        java.util.Map.entry('X', Kind.CONTROL), java.util.Map.entry('d', Kind.COPY), java.util.Map.entry('c', Kind.COPY),
        java.util.Map.entry('f', Kind.COPY), java.util.Map.entry('p', Kind.AUTHENTICATION));

    /**
     * What the tap knows of one connection: the statements parsed (by name, the empty name is the unnamed statement) and the
     * portals bound (by name, with the statement they were bound to). Pure: it reads the payloads of the frontend messages and
     * answers the messages it notes, so it is tested with hand built payloads.
     */
    static final class Session {
        private record Bound(String statement, String text) {
        }

        private record Parsed(String text, long instance) {
        }

        /** The number of this connection (from 1), so that the messages of two connections are never taken for one flow. */
        private final int id = SESSIONS.incrementAndGet();
        /** The number of parses of this connection so far: the instance of a statement is its number on its connection. */
        private long parses;
        private final java.util.Map<String, Parsed> statements = new java.util.HashMap<>();
        private final java.util.Map<String, Bound> portals = new java.util.HashMap<>();

        List<Message> note(char type, byte[] payload) {
            Kind kind = FRONTEND.get(type);
            if (kind == null) {
                return List.of(new Message('?', "a frontend message of the unknown type '" + type + "'", 0, "", id, 0L));
            }
            return switch (type) {
                case 'Q' -> {
                    // a simple query destroys the unnamed statement and the unnamed portal
                    statements.remove("");
                    portals.remove("");
                    yield List.of(new Message('Q', cString(payload, 0), 0, "", id, 0L));
                }
                case 'P' -> {
                    int nameEnd = indexOfZero(payload, 0);
                    String name = cString(payload, 0);
                    String text = cString(payload, nameEnd + 1);
                    long instance = ++parses;
                    statements.put(name, new Parsed(text, instance));
                    yield List.of(new Message('P', text, 0, name, id, instance));
                }
                case 'B' -> {
                    int portalEnd = indexOfZero(payload, 0);
                    String portal = cString(payload, 0);
                    String statement = cString(payload, portalEnd + 1);
                    Parsed parsed = statements.get(statement);
                    String text = parsed == null ? null : parsed.text();
                    portals.put(portal, new Bound(statement, text == null ? UNKNOWN : text));
                    yield List.of(new Message('B', text == null ? UNKNOWN : text, 0, portal, id, 0L));
                }
                case 'E' -> {
                    String portal = cString(payload, 0);
                    Bound bound = portals.get(portal);
                    yield List.of(new Message('E', bound == null ? UNKNOWN : bound.text(), 0, portal, id, 0L));
                }
                case 'D' -> {
                    char what = payload.length > 0 ? (char) payload[0] : '?';
                    String name = cString(payload, 1);
                    Parsed parsed = what == 'S' ? statements.get(name) : null;
                    String text = what == 'S' ? parsed == null ? null : parsed.text()
                        : what == 'P' && portals.get(name) != null ? portals.get(name).text() : null;
                    yield List.of(new Message('D', text == null ? UNKNOWN : text, 0, what + ":" + name, id, parsed == null ? 0L : parsed.instance()));
                }
                case 'C' -> {
                    char what = payload.length > 0 ? (char) payload[0] : '?';
                    String name = cString(payload, 1);
                    Parsed parsed = what == 'S' ? statements.remove(name) : null;
                    String text = what == 'S' ? parsed == null ? null : parsed.text()
                        : what == 'P' && portals.get(name) != null ? portals.remove(name).text() : null;
                    if (what == 'S') {
                        // closing a prepared statement closes the portals made from it
                        portals.values().removeIf(bound -> bound.statement().equals(name));
                    }
                    yield List.of(new Message('C', text == null ? "" : text, 0, what + ":" + name, id, parsed == null ? 0L : parsed.instance()));
                }
                case 'F' -> List.of(new Message('F', "", ByteBuffer.wrap(payload, 0, 4).getInt(), "", id, 0L));
                default -> List.of();
            };
        }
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
            Session session = new Session();
            while (true) {
                int type = in.read();
                if (type < 0) {
                    return;
                }
                int size = in.readInt();
                byte[] payload = new byte[size - 4];
                in.readFully(payload);
                events.addAll(session.note((char) type, payload));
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
