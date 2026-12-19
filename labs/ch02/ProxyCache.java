import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** پراکسی وب با حافظهٔ نهان (تمرین برنامه‌نویسی ۴ کوروس) برای GET روی HTTP ساده.
 *  بار اول شیء را از کارساز اصلی می‌گیرد و نگه می‌دارد (MISS). بار بعد، اگر نسخه‌اش جوان‌تر از
 *  fresh ثانیه باشد همان را می‌دهد (HIT)؛ وگرنه با If-Modified-Since از کارساز می‌پرسد و اگر 304 آمد
 *  نسخهٔ خودش را می‌دهد (REVALIDATED). مفهوم‌ها از RFC 9111.
 *  java ProxyCache.java [port] [freshSeconds]
 *  آزمایش:  curl -x http://localhost:3128 http://www.example.com/ */
public class ProxyCache {
    record Entry(String statusLine, List<String> headers, byte[] body, String lastModified, long storedAt) { }
    record Response(String statusLine, List<String> headers, byte[] body) { }

    static final Map<String, Entry> cache = new ConcurrentHashMap<>();
    static long freshMillis;

    public static void main(String[] a) throws IOException {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 3128;
        freshMillis = 1000L * (a.length > 1 ? Integer.parseInt(a[1]) : 0);
        try (ServerSocket listener = new ServerSocket(port)) {
            System.out.println("proxy on port " + port + ", fresh for " + freshMillis / 1000 + " s");
            while (true) {
                Socket s = listener.accept();
                new Thread(() -> client(s)).start();
            }
        }
    }

    static void client(Socket s) {
        try (s) {
            InputStream in = new BufferedInputStream(s.getInputStream());
            String requestLine = readLine(in);
            if (requestLine == null) return;
            for (String line; (line = readLine(in)) != null && !line.isEmpty(); ) { }   // سرآیندهای کارخواه را لازم نداریم
            String[] part = requestLine.split(" ");
            // درخواست به پراکسی نشانی کامل دارد:  GET http://host/path HTTP/1.1
            if (part.length != 3 || !part[0].equals("GET") || !part[1].startsWith("http://")) {
                write(s, "HTTP/1.1 501 Not Implemented", List.of(), "proxy handles GET http:// only\n".getBytes(), "-");
                return;
            }
            String url = part[1];
            long start = System.nanoTime();
            Entry entry = cache.get(url);
            String verdict;
            if (entry != null && System.currentTimeMillis() - entry.storedAt < freshMillis) {
                verdict = "HIT";                                // هنوز تازه است؛ کارساز اصلی خبردار نمی‌شود
            } else {
                Response r = origin(url, entry == null ? null : entry.lastModified);
                if (r.statusLine.contains(" 304 ")) {
                    verdict = "REVALIDATED";                    // نسخهٔ ما هنوز درست است؛ فقط ساعتش را نو کن
                    entry = new Entry(entry.statusLine, entry.headers, entry.body, entry.lastModified,
                            System.currentTimeMillis());
                } else {
                    verdict = "MISS";
                    entry = new Entry(r.statusLine, r.headers, r.body, header(r.headers, "last-modified"),
                            System.currentTimeMillis());
                }
                // فقط پاسخ 200 که Last-Modified دارد نگه داشته می‌شود، تا بعداً بشود درباره‌اش پرسید
                if (entry.statusLine.contains(" 200 ") && entry.lastModified != null) cache.put(url, entry);
                else cache.remove(url);
            }
            write(s, entry.statusLine, entry.headers, entry.body, verdict);
            System.out.printf("%-11s %s  %d bytes  %.1f ms%n", verdict, url, entry.body.length,
                    (System.nanoTime() - start) / 1e6);
        } catch (IOException e) {
            System.err.println("error: " + e);
        }
    }

    /** درخواست تازه به کارساز اصلی، روی اتصالی جدا. ifModifiedSince اگر تهی نباشد، GET شرطی می‌شود. */
    static Response origin(String url, String ifModifiedSince) throws IOException {
        URI u = URI.create(url);
        String path = u.getRawPath().isEmpty() ? "/" : u.getRawPath();
        if (u.getRawQuery() != null) path += "?" + u.getRawQuery();
        try (Socket o = new Socket(u.getHost(), u.getPort() < 0 ? 80 : u.getPort())) {
            String request = "GET " + path + " HTTP/1.1\r\nHost: " + u.getAuthority() + "\r\n"
                    + (ifModifiedSince == null ? "" : "If-Modified-Since: " + ifModifiedSince + "\r\n")
                    + "Connection: close\r\n\r\n";
            o.getOutputStream().write(request.getBytes(StandardCharsets.ISO_8859_1));
            InputStream in = new BufferedInputStream(o.getInputStream());
            String statusLine = readLine(in);
            if (statusLine == null) throw new EOFException("origin closed the connection");
            List<String> headers = new ArrayList<>();
            for (String line; (line = readLine(in)) != null && !line.isEmpty(); ) headers.add(line);
            String length = header(headers, "content-length");
            boolean noBody = statusLine.contains(" 304 ") || statusLine.contains(" 204 ");
            byte[] body = noBody ? new byte[0]
                    : length != null ? in.readNBytes(Integer.parseInt(length)) : in.readAllBytes();
            return new Response(statusLine, headers, body);
        }
    }

    static void write(Socket s, String statusLine, List<String> headers, byte[] body, String verdict)
            throws IOException {
        StringBuilder h = new StringBuilder(statusLine + "\r\n");
        for (String line : headers) {                           // سرآیندهای خودِ اتصال و کوکیِ یک کاربر به نفر بعد نمی‌رسد
            String name = line.toLowerCase();
            if (!name.startsWith("connection:") && !name.startsWith("content-length:")
                    && !name.startsWith("set-cookie:")) h.append(line).append("\r\n");
        }
        h.append("Content-Length: ").append(body.length).append("\r\n");
        h.append("X-Cache: ").append(verdict).append("\r\nConnection: close\r\n\r\n");
        OutputStream out = new BufferedOutputStream(s.getOutputStream());
        out.write(h.toString().getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }

    static String header(List<String> headers, String lowerName) {
        for (String line : headers)
            if (line.toLowerCase().startsWith(lowerName + ":")) return line.substring(lowerName.length() + 1).trim();
        return null;
    }

    static String readLine(InputStream in) throws IOException {
        StringBuilder line = new StringBuilder();
        int c;
        while ((c = in.read()) != -1 && c != '\n') if (c != '\r') line.append((char) c);
        return c == -1 && line.isEmpty() ? null : line.toString();
    }
}
