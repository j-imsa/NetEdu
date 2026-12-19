import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** زمان بار شدن یک صفحه و شیءهایش را به سه روش می‌سنجد:
 *    serial      هر شیء یک اتصال TCP تازه، یکی پس از دیگری (HTTP ناپایدار)
 *    persistent  همهٔ شیءها پشت سر هم روی یک اتصال (HTTP پایدار، بدون pipelining)
 *    parallel    صفحهٔ پایه روی یک اتصال، بعد هر شیء روی اتصال جدای خودش و همه هم‌زمان
 *  java PageLoad.java serial http://www.example.com/ [runs] */
public class PageLoad {
    public static void main(String[] a) throws Exception {
        String mode = a[0];
        URI page = URI.create(a[1]);
        int runs = a.length > 2 ? Integer.parseInt(a[2]) : 3;
        String host = page.getHost();
        int port = page.getPort() < 0 ? 80 : page.getPort();
        for (int run = 1; run <= runs; run++) {
            long start = System.nanoTime();
            int[] total = {0};
            List<String> objects;
            switch (mode) {
                case "serial" -> {
                    objects = objectsOf(fetchOne(host, port, page.getPath(), total));
                    for (String path : objects) fetchOne(host, port, path, total);
                }
                case "persistent" -> {
                    try (Socket s = new Socket(host, port)) {
                        objects = objectsOf(get(s, host, page.getPath(), true, total));
                        for (int i = 0; i < objects.size(); i++)
                            get(s, host, objects.get(i), i < objects.size() - 1, total);
                    }
                }
                case "parallel" -> {
                    objects = objectsOf(fetchOne(host, port, page.getPath(), total));
                    List<Thread> threads = new ArrayList<>();
                    for (String path : objects) {
                        Thread t = new Thread(() -> {
                            try { fetchOne(host, port, path, total); }
                            catch (IOException e) { System.err.println(path + ": " + e); }
                        });
                        t.start();
                        threads.add(t);
                    }
                    for (Thread t : threads) t.join();
                }
                default -> throw new IllegalArgumentException("serial | persistent | parallel");
            }
            System.out.printf("%-10s run %d: %d objects, %d body bytes, %.1f ms%n",
                    mode, run, objects.size() + 1, total[0], (System.nanoTime() - start) / 1e6);
            Thread.sleep(500);                                  // بگذار صف‌ها خالی و اتصال‌ها بسته شوند
        }
    }

    /** یک اتصال تازه، یک درخواست با Connection: close. */
    static byte[] fetchOne(String host, int port, String path, int[] total) throws IOException {
        try (Socket s = new Socket(host, port)) {
            return get(s, host, path, false, total);
        }
    }

    /** یک GET روی اتصال باز می‌فرستد و بدنه را به اندازهٔ Content-Length می‌خواند. */
    static byte[] get(Socket s, String host, String path, boolean keep, int[] total) throws IOException {
        String request = "GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nUser-Agent: PageLoad\r\n"
                + "Connection: " + (keep ? "keep-alive" : "close") + "\r\n\r\n";
        s.getOutputStream().write(request.getBytes(StandardCharsets.ISO_8859_1));
        InputStream in = s.getInputStream();
        int length = 0;
        for (String line; !(line = readLine(in)).isEmpty(); )
            if (line.toLowerCase().startsWith("content-length:")) length = Integer.parseInt(line.substring(15).trim());
        byte[] body = in.readNBytes(length);
        if (body.length != length) throw new EOFException(path);
        synchronized (total) { total[0] += length; }
        return body;
    }

    static String readLine(InputStream in) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int c; (c = in.read()) != -1 && c != '\n'; ) if (c != '\r') line.append((char) c);
        return line.toString();
    }

    /** نشانی شیءهای صفحه: هر چه در src="…" آمده است. */
    static List<String> objectsOf(byte[] html) {
        List<String> paths = new ArrayList<>();
        Matcher m = Pattern.compile("src=\"([^\"]+)\"").matcher(new String(html, StandardCharsets.UTF_8));
        while (m.find()) paths.add("/" + m.group(1));
        return paths;
    }
}
