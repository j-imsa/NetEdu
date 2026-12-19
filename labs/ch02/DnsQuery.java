import java.io.ByteArrayOutputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** یک dig کوچک: پرسش DNS را بایت‌به‌بایت می‌سازد، با UDP می‌فرستد و پاسخ را باز می‌کند.
 *  قالب پیام از RFC 1035 بخش 4.1 (سرآیند 4.1.1، پرسش 4.1.2، رکورد 4.1.3، فشرده‌سازی 4.1.4).
 *  java DnsQuery.java 203.0.113.10 53 www.example.com A        (با -x در آخر، بایت‌های پاسخ هم چاپ می‌شود) */
public class DnsQuery {
    static final Map<String, Integer> TYPES = Map.of("A", 1, "NS", 2, "CNAME", 5, "SOA", 6, "MX", 15, "AAAA", 28, "ANY", 255);
    static final String[] RCODES = {"NOERROR", "FORMERR", "SERVFAIL", "NXDOMAIN", "NOTIMP", "REFUSED"};

    public static void main(String[] a) throws Exception {
        if (a.length < 3) { System.err.println("server port name [type] [-x]"); return; }
        InetAddress server = InetAddress.getByName(a[0]);
        int port = Integer.parseInt(a[1]);
        String name = a[2];
        int qtype = TYPES.get(a.length > 3 && !a[3].equals("-x") ? a[3].toUpperCase() : "A");
        boolean hex = a[a.length - 1].equals("-x");

        // ---- ساختن پرسش ----
        int id = new Random().nextInt(0x10000);
        ByteArrayOutputStream q = new ByteArrayOutputStream();
        q.write(id >> 8); q.write(id);          // ID: شانزده بیت، تا پاسخ را با پرسش جفت کنیم
        q.write(0x01); q.write(0x00);           // QR=0 Opcode=0000 AA=0 TC=0 RD=1 | RA=0 Z=000 RCODE=0000
        q.write(0); q.write(1);                 // QDCOUNT = 1
        q.write(0); q.write(0);                 // ANCOUNT = 0
        q.write(0); q.write(0);                 // NSCOUNT = 0
        q.write(0); q.write(0);                 // ARCOUNT = 0
        for (String label : name.split("\\.")) {                // QNAME: هر برچسب با یک بایت طول
            q.write(label.length());
            q.writeBytes(label.getBytes(StandardCharsets.US_ASCII));
        }
        q.write(0);                             // برچسب ریشه با طول صفر
        q.write(qtype >> 8); q.write(qtype);    // QTYPE
        q.write(0); q.write(1);                 // QCLASS = 1 (IN)
        byte[] query = q.toByteArray();

        System.out.println(";; query " + query.length + " bytes -> " + server.getHostAddress() + ":" + port);
        dump(query);

        // ---- فرستادن و گرفتن ----
        byte[] r;
        long start;
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(2000);
            start = System.nanoTime();
            socket.send(new DatagramPacket(query, query.length, server, port));
            DatagramPacket reply = new DatagramPacket(new byte[512], 512);
            do socket.receive(reply);                           // پاسخی که ID دیگری دارد مال ما نیست
            while (reply.getLength() < 12 || u16(reply.getData(), 0) != id);
            r = Arrays.copyOf(reply.getData(), reply.getLength());
        } catch (SocketTimeoutException e) {
            System.out.println(";; no reply in 2 s");
            return;
        }
        System.out.printf(";; response %d bytes in %.1f ms%n", r.length, (System.nanoTime() - start) / 1e6);
        if (hex) dump(r);

        // ---- سرآیند ----
        int flags = u16(r, 2), rcode = flags & 0x0F;
        System.out.printf(";; id=0x%04x qr=%d opcode=%d aa=%d tc=%d rd=%d ra=%d rcode=%d (%s)%n", u16(r, 0),
                flags >> 15, flags >> 11 & 0x0F, flags >> 10 & 1, flags >> 9 & 1, flags >> 8 & 1, flags >> 7 & 1,
                rcode, rcode < RCODES.length ? RCODES[rcode] : "?");
        int[] count = {u16(r, 4), u16(r, 6), u16(r, 8), u16(r, 10)};
        System.out.printf(";; QUESTION %d, ANSWER %d, AUTHORITY %d, ADDITIONAL %d%n", count[0], count[1], count[2], count[3]);

        // ---- بخش‌ها ----
        int[] pos = {12};                                       // جای خواندن؛ readName جلو می‌بردش
        for (int i = 0; i < count[0]; i++) {
            String qname = readName(r, pos);
            System.out.printf(";; QUESTION: %s type %s class %d%n", qname, typeName(u16(r, pos[0])), u16(r, pos[0] + 2));
            pos[0] += 4;
        }
        String[] section = {"ANSWER", "AUTHORITY", "ADDITIONAL"};
        for (int s = 0; s < 3; s++) {
            if (count[s + 1] > 0) System.out.println(";; " + section[s]);
            for (int i = 0; i < count[s + 1]; i++) {
                String owner = readName(r, pos);
                int type = u16(r, pos[0]);
                long ttl = (long) u16(r, pos[0] + 4) << 16 | u16(r, pos[0] + 6);
                int rdlength = u16(r, pos[0] + 8);
                pos[0] += 10;
                System.out.printf("%-20s %5d  IN  %-5s  %s%n", owner, ttl, typeName(type), rdata(r, pos[0], type, rdlength));
                pos[0] += rdlength;
            }
        }
    }

    /** نام را از جای pos می‌خواند. دو بیت بالای 11 یعنی اشاره‌گر: بقیهٔ نام در جای دیگری از پیام است. */
    static String readName(byte[] m, int[] pos) {
        StringBuilder name = new StringBuilder();
        int p = pos[0];
        boolean jumped = false;
        for (int hops = 0; hops < 20; hops++) {                 // سقف، تا اشاره‌گر حلقه‌ای برنامه را گیر نیندازد
            int len = m[p] & 0xFF;
            if (len == 0) {
                if (!jumped) pos[0] = p + 1;
                return name.length() == 0 ? "." : name.toString();
            }
            if ((len & 0xC0) == 0xC0) {
                if (!jumped) pos[0] = p + 2;                    // خواندن بعد از همین دو بایت ادامه پیدا می‌کند
                jumped = true;
                p = (len & 0x3F) << 8 | (m[p + 1] & 0xFF);
            } else {
                name.append(new String(m, p + 1, len, StandardCharsets.US_ASCII)).append('.');
                p += 1 + len;
            }
        }
        throw new IllegalStateException("too many compression pointers");
    }

    static String rdata(byte[] m, int at, int type, int length) throws UnknownHostException {
        switch (type) {
            case 1: case 28: return InetAddress.getByAddress(Arrays.copyOfRange(m, at, at + length)).getHostAddress();
            case 2: case 5: return readName(m, new int[] {at});
            case 15: return u16(m, at) + " " + readName(m, new int[] {at + 2});
            case 6: {
                int[] p = {at};
                String mname = readName(m, p), rname = readName(m, p);
                StringBuilder s = new StringBuilder(mname + " " + rname);
                for (int i = 0; i < 5; i++) s.append(' ').append((long) u16(m, p[0] + 4 * i) << 16 | u16(m, p[0] + 4 * i + 2));
                return s.toString();
            }
            default: return length + " bytes";
        }
    }

    static String typeName(int type) {
        for (var e : TYPES.entrySet()) if (e.getValue() == type) return e.getKey();
        return "TYPE" + type;
    }

    static int u16(byte[] b, int at) { return (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF); }

    static void dump(byte[] b) {
        for (int i = 0; i < b.length; i += 16) {
            StringBuilder line = new StringBuilder(String.format("%04x ", i));
            for (int j = i; j < Math.min(i + 16, b.length); j++) line.append(String.format(" %02x", b[j]));
            System.out.println(line);
        }
    }
}
