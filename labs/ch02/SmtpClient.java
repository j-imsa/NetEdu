import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** کارخواه ایمیل (تمرین برنامه‌نویسی ۳ کوروس): بدون کتابخانهٔ ایمیل، خودش روی سوکت SMTP حرف می‌زند.
 *  ترتیب فرمان‌ها از RFC 5321: HELO، MAIL FROM، RCPT TO، DATA، متن و یک نقطهٔ تنها، QUIT.
 *  فقط با کارساز خودتان (SmtpSink.java) امتحان کنید.
 *  java SmtpClient.java mail.example.com [port] */
public class SmtpClient {
    static BufferedReader in;
    static Writer out;

    public static void main(String[] a) throws IOException {
        String server = a.length > 0 ? a[0] : "localhost";
        int port = a.length > 1 ? Integer.parseInt(a[1]) : 2525;
        String[] message = {
            "From: Alice <alice@example.com>",
            "To: Bob <bob@example.net>",
            "Subject: Lab 2",
            "",
            "Do you like ketchup?",
            ".How about pickles?",            // خطی که با نقطه شروع می‌شود: آزمون نقطه‌گذاری
        };
        try (Socket s = new Socket(server, port)) {
            in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
            out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII);
            expect("220");                                      // خوشامد کارساز
            command("HELO client.example.com", "250");
            command("MAIL FROM:<alice@example.com>", "250");    // پاکت نامه، جدا از سرآیند From
            command("RCPT TO:<bob@example.net>", "250");
            command("DATA", "354");
            for (String line : message)                         // RFC 5321 بخش 4.5.2: نقطهٔ اول خط دوتا می‌شود
                send(line.startsWith(".") ? "." + line : line);
            command(".", "250");                                // پایان متن نامه
            command("QUIT", "221");
        }
    }

    static void command(String line, String code) throws IOException {
        send(line);
        expect(code);
    }

    static void send(String line) throws IOException {
        System.out.println("C: " + line);
        out.write(line + "\r\n");
        out.flush();
    }

    /** یک پاسخ (شاید چندخطی) می‌خواند و اگر کدش چیز دیگری بود، کار را متوقف می‌کند. */
    static void expect(String code) throws IOException {
        String line;
        do {
            line = in.readLine();
            if (line == null) throw new EOFException("server closed the connection");
            System.out.println("S: " + line);
        } while (line.length() > 3 && line.charAt(3) == '-');   // «250-» یعنی خط بعدی هم هست
        if (!line.startsWith(code)) throw new IOException("expected " + code + ", got: " + line);
    }
}
