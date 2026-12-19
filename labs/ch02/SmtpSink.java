import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** کارساز SMTP آزمایشی: یک نامه را می‌پذیرد، روی صفحه چاپ می‌کند و تمام می‌شود.
 *  نامه را به هیچ‌جا نمی‌فرستد. گفت‌وگو و کدهای پاسخ از RFC 5321 (بخش 4.1.1، 4.3.2 و 4.5.2).
 *  java SmtpSink.java [port] */
public class SmtpSink {
    public static void main(String[] a) throws IOException {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 2525;
        try (ServerSocket listener = new ServerSocket(port); Socket s = listener.accept()) {
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
            Writer out = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII);
            String from = null, to = null;
            reply(out, "220 mail.example.com Simple Mail Transfer Service Ready");
            for (String line; (line = in.readLine()) != null; ) {
                String command = line.toUpperCase();
                if (command.startsWith("HELO ") || command.startsWith("EHLO ")) {
                    reply(out, "250 mail.example.com greets " + line.substring(5).trim());
                } else if (command.startsWith("MAIL FROM:")) {
                    from = line.substring(10).trim();
                    reply(out, "250 OK");
                } else if (command.startsWith("RCPT TO:")) {
                    if (from == null) { reply(out, "503 Bad sequence of commands"); continue; }
                    to = line.substring(8).trim();
                    reply(out, "250 OK");
                } else if (command.equals("DATA")) {
                    if (to == null) { reply(out, "503 Bad sequence of commands"); continue; }
                    reply(out, "354 Start mail input; end with <CRLF>.<CRLF>");
                    System.out.println("---- envelope: from " + from + " to " + to);
                    for (String text; (text = in.readLine()) != null && !text.equals("."); )
                        System.out.println(text.startsWith(".") ? text.substring(1) : text);  // نقطهٔ اضافهٔ اول خط برداشته می‌شود
                    System.out.println("---- end of message");
                    reply(out, "250 OK");
                    from = to = null;
                } else if (command.equals("QUIT")) {
                    reply(out, "221 mail.example.com Service closing transmission channel");
                    return;
                } else {
                    reply(out, "500 Syntax error, command unrecognized");
                }
            }
        }
    }

    static void reply(Writer out, String line) throws IOException {
        out.write(line + "\r\n");
        out.flush();
    }
}
