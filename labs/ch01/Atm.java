import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** پروتکل خودپرداز (تمرین P1 کوروس) روی TCP. هر پیام یک خط متن است.
 *  java Atm.java server 7000
 *  java Atm.java client 203.0.113.10 7000 */
public class Atm {
    public static void main(String[] a) throws IOException {
        if (a.length == 2 && a[0].equals("server")) serve(Integer.parseInt(a[1]));
        else if (a.length == 3 && a[0].equals("client")) demo(a[1], Integer.parseInt(a[2]));
        else System.err.println("server <port> | client <host> <port>");
    }

    // ---------- بانک ----------
    static final String PIN = "4321";
    static int balance = 300;
    static final Set<String> paid = new HashSet<>();   // شمارهٔ تراکنش‌هایی که از حساب کم شده‌اند

    static void serve(int port) throws IOException {
        try (ServerSocket listener = new ServerSocket(port)) {
            while (true) {
                try (Socket s = listener.accept()) {
                    s.setSoTimeout(30_000);            // مشتری ساکت، بانک را قفل نکند
                    session(s);
                } catch (IOException e) {
                    System.err.println("session ended: " + e.getMessage());
                }
            }
        }
    }

    static void session(Socket s) throws IOException {
        BufferedReader in = reader(s);
        Writer out = writer(s);
        boolean card = false, open = false;
        int wrong = 0;
        for (String line; (line = in.readLine()) != null; ) {
            String[] w = line.trim().split(" ");
            String reply;
            if (w[0].equals("BYE")) return;
            if (w[0].equals("HELLO") && w.length == 2) { card = true; reply = "ASKPIN"; }
            else if (w[0].equals("PIN") && w.length == 2 && card && wrong < 3) {
                open = w[1].equals(PIN);
                if (!open) wrong++;
                reply = open ? "OK" : "ERR pin";
            }
            else if (!open) reply = "ERR order";       // ترتیب پیام‌ها هم جزو پروتکل است
            else if (w[0].equals("BALANCE")) reply = "AMOUNT " + balance;
            else if (w[0].equals("WITHDRAW") && w.length == 3) reply = withdraw(w[1], w[2]);
            else if (w[0].equals("DONE")) continue;    // فقط خبر است و جواب ندارد
            else reply = "ERR syntax";
            send(out, reply);
        }
    }

    static String withdraw(String id, String text) {
        if (paid.contains(id)) return "OK";            // درخواست تکراری: دوباره کم نکن
        int amount;
        try { amount = Integer.parseInt(text); } catch (NumberFormatException e) { return "ERR syntax"; }
        if (amount <= 0) return "ERR syntax";
        if (amount > balance) return "ERR funds";
        balance -= amount;
        paid.add(id);
        return "OK";
    }

    // ---------- خودپرداز ----------
    static void demo(String host, int port) throws IOException {
        try (Socket s = new Socket(host, port)) {
            BufferedReader in = reader(s);
            Writer out = writer(s);
            for (String m : List.of("HELLO 1001", "PIN 0000", "PIN 4321", "BALANCE",
                    "WITHDRAW 17 100", "WITHDRAW 17 100", "BALANCE", "WITHDRAW 18 500")) {
                send(out, m);
                System.out.printf("%-18s -> %s%n", m, in.readLine());
            }
            send(out, "DONE 17");
            send(out, "BYE");
        }
    }

    static BufferedReader reader(Socket s) throws IOException {
        return new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
    }
    static Writer writer(Socket s) throws IOException {
        return new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII);
    }
    static void send(Writer out, String line) throws IOException {
        out.write(line + "\n");
        out.flush();
    }
}
