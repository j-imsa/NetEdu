import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** کارساز وب کوچک (تمرین برنامه‌نویسی ۱ کوروس، کمی کامل‌تر). قالب پیام‌ها از RFC 9110 و RFC 9112.
 *  GET و HEAD، پاسخ 200 و 404 و 304 (با Last-Modified و If-Modified-Since)، Content-Length،
 *  اتصال پایدار یا ناپایدار، و یک کوکی شمارنده (RFC 6265) در مسیر /visits.
 *  java WebServer.java [port] [root] [close]
 *  اگر واژهٔ close بیاید، کارساز بعد از هر پاسخ اتصال را می‌بندد؛ وگرنه به خواست کارخواه عمل می‌کند. */
public class WebServer {
    static final DateTimeFormatter HTTP_DATE = DateTimeFormatter
            .ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).withZone(ZoneOffset.UTC);
    static Path root;
    static boolean alwaysClose;
    static final AtomicInteger nextId = new AtomicInteger(1001);
    static final Map<String, Integer> visits = new ConcurrentHashMap<>();   // شناسهٔ کوکی -> تعداد بازدید

    public static void main(String[] a) throws IOException {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8080;
        root = Path.of(a.length > 1 ? a[1] : "www").toAbsolutePath().normalize();
        alwaysClose = a.length > 2 && a[2].equals("close");
        try (ServerSocket listener = new ServerSocket(port)) {
            System.out.println("serving " + root + " on port " + port + (alwaysClose ? " (non-persistent)" : ""));
            while (true) {
                Socket s = listener.accept();
                new Thread(() -> connection(s)).start();        // هر اتصال یک نخ، تا اتصال‌های موازی معطل هم نشوند
            }
        }
    }

    /** روی یک اتصال TCP تا وقتی پایدار است، درخواست پشت درخواست جواب می‌دهد. */
    static void connection(Socket s) {
        try (s) {
            s.setSoTimeout(5000);                               // اتصال پایدارِ بی‌کار را نگه نمی‌داریم
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = new BufferedOutputStream(s.getOutputStream());
            while (request(in, out, s.getInetAddress().getHostAddress())) { }
        } catch (IOException e) {
            // کارخواه رفت یا مهلت تمام شد
        }
    }

    /** یک درخواست را می‌خواند و جواب می‌دهد. اگر اتصال باید باز بماند true برمی‌گرداند. */
    static boolean request(InputStream in, OutputStream out, String peer) throws IOException {
        String requestLine = readLine(in);
        if (requestLine == null || requestLine.isEmpty()) return false;
        Map<String, String> headers = new HashMap<>();
        for (String line; (line = readLine(in)) != null && !line.isEmpty(); ) {
            int colon = line.indexOf(':');
            if (colon > 0) headers.put(line.substring(0, colon).trim().toLowerCase(), line.substring(colon + 1).trim());
        }
        String[] part = requestLine.split(" ");
        if (part.length != 3 || !part[2].startsWith("HTTP/1.")) {
            send(out, "400 Bad Request", false, false, text("bad request\n"), List.of());
            return false;
        }
        String method = part[0], target = part[1].split("\\?")[0];
        boolean head = method.equals("HEAD");
        // HTTP/1.1 پایدار است مگر یکی از دو طرف Connection: close بگوید
        boolean keep = !alwaysClose && part[2].equals("HTTP/1.1")
                && !"close".equalsIgnoreCase(headers.get("connection"));
        List<String> extra = new ArrayList<>();
        String status;
        byte[] body;

        // کوکی: کارخواه ناشناس یک شناسه می‌گیرد و از آن به بعد خودش آن را می‌فرستد
        String id = cookieId(headers.get("cookie"));
        if (id == null) {
            id = String.valueOf(nextId.getAndIncrement());
            extra.add("Set-Cookie: id=" + id);
        }

        if (!method.equals("GET") && !head) {
            status = "501 Not Implemented";
            body = text("only GET and HEAD\n");
        } else if (target.equals("/visits")) {
            status = "200 OK";
            body = text("id=" + id + " visits=" + visits.merge(id, 1, Integer::sum) + "\n");
            extra.add("Content-Type: text/plain");
            extra.add("Cache-Control: no-store");
        } else {
            Path file = root.resolve(target.equals("/") ? "index.html" : target.substring(1)).normalize();
            if (!file.startsWith(root) || !Files.isRegularFile(file)) {   // بیرون از ریشه یا ناموجود
                status = "404 Not Found";
                body = text("404 Not Found: " + target + "\n");
                extra.add("Content-Type: text/plain");
            } else {
                Instant modified = Files.getLastModifiedTime(file).toInstant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
                extra.add("Last-Modified: " + HTTP_DATE.format(modified));
                Instant since = parseDate(headers.get("if-modified-since"));
                if (since != null && !modified.isAfter(since)) {          // GET شرطی: نسخهٔ کارخواه تازه است
                    status = "304 Not Modified";
                    body = null;
                } else {
                    status = "200 OK";
                    body = Files.readAllBytes(file);
                    extra.add("Content-Type: " + contentType(file.toString()));
                }
            }
        }
        send(out, status, keep, head, body, extra);
        System.out.println(peer + " " + requestLine + " -> " + status.substring(0, 3)
                + " " + (body == null || head ? 0 : body.length));
        return keep;
    }

    /** خط وضعیت، سرآیندها و بدنه را در یک نوبت می‌فرستد. body تهی یعنی پاسخ بی‌بدنه (304). */
    static void send(OutputStream out, String status, boolean keep, boolean head, byte[] body, List<String> extra)
            throws IOException {
        StringBuilder h = new StringBuilder("HTTP/1.1 " + status + "\r\n");
        h.append("Date: ").append(HTTP_DATE.format(Instant.now())).append("\r\n");
        h.append("Server: NetEdu-ch02\r\n");
        for (String line : extra) h.append(line).append("\r\n");
        if (body != null) h.append("Content-Length: ").append(body.length).append("\r\n");
        h.append("Connection: ").append(keep ? "keep-alive" : "close").append("\r\n\r\n");
        out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
        if (body != null && !head) out.write(body);
        out.flush();
    }

    static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int c; (c = in.read()) != -1; ) {
            if (c == '\n') return line.toString(StandardCharsets.ISO_8859_1).stripTrailing();
            line.write(c);
        }
        return line.size() > 0 ? line.toString(StandardCharsets.ISO_8859_1) : null;
    }

    static String cookieId(String cookie) {
        if (cookie == null) return null;
        for (String pair : cookie.split(";")) {
            String[] kv = pair.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals("id") && kv[1].matches("\\d+")) return kv[1];
        }
        return null;
    }

    static Instant parseDate(String value) {
        try {
            return value == null ? null : Instant.from(HTTP_DATE.parse(value));
        } catch (RuntimeException e) {
            return null;                                        // تاریخ ناخوانا نادیده گرفته می‌شود
        }
    }

    static byte[] text(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    static String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".css")) return "text/css";
        if (name.endsWith(".js")) return "text/javascript";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".txt")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }
}
