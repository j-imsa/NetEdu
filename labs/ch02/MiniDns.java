import java.io.ByteArrayOutputStream;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** کارساز نام معتبر (Authoritative) برای یک ناحیهٔ کوچک example.com روی UDP.
 *  قالب پیام از RFC 1035 بخش 4.1، فشرده‌سازی نام از 4.1.4، رکورد AAAA از RFC 3596،
 *  و SOA در پاسخ منفی از RFC 2308. بازگشتی نیست و فقط کلاس IN را می‌شناسد.
 *  java MiniDns.java [port]        آزمایش:  dig @127.0.0.1 -p 5353 www.example.com */
public class MiniDns {
    static final int A = 1, NS = 2, CNAME = 5, SOA = 6, MX = 15, AAAA = 28, ANY = 255;
    static final int NOERROR = 0, FORMERR = 1, NXDOMAIN = 3, NOTIMP = 4, REFUSED = 5;
    static final String ZONE = "example.com";

    /** یک رکورد منبع. data بسته به نوع: نشانی، نام، یا «اولویت نام» برای MX. */
    record RR(String name, int type, int ttl, String data) { }

    static final List<RR> zone = List.of(
        new RR("example.com", SOA, 3600, "ns1.example.com hostmaster.example.com 2026121901 7200 900 1209600 300"),
        new RR("example.com", NS, 3600, "ns1.example.com"),
        new RR("example.com", MX, 1800, "10 mail.example.com"),
        new RR("example.com", A, 300, "203.0.113.10"),
        new RR("ns1.example.com", A, 3600, "203.0.113.10"),
        new RR("mail.example.com", A, 1800, "203.0.113.10"),
        new RR("web.example.com", A, 60, "203.0.113.10"),
        new RR("web.example.com", AAAA, 60, "2001:db8::10"),
        new RR("www.example.com", CNAME, 300, "web.example.com"));

    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 5353;
        try (DatagramSocket socket = new DatagramSocket(port)) {
            System.out.println("authoritative for " + ZONE + " on UDP port " + port);
            byte[] buf = new byte[512];                         // سقف پیام DNS روی UDP در RFC 1035
            while (true) {
                DatagramPacket query = new DatagramPacket(buf, buf.length);
                socket.receive(query);
                byte[] reply = answer(Arrays.copyOf(buf, query.getLength()));
                if (reply != null)
                    socket.send(new DatagramPacket(reply, reply.length, query.getSocketAddress()));
            }
        }
    }

    /** پاسخ یک پرسش را می‌سازد. برای پیام خیلی کوتاه یا پیامی که خودش پاسخ است، هیچ. */
    static byte[] answer(byte[] q) {
        if (q.length < 12 || (q[2] & 0x80) != 0) return null;
        int id = u16(q, 0), opcode = (q[2] >> 3) & 0x0F, rd = q[2] & 0x01, qdcount = u16(q, 4);
        if (opcode != 0) return new Message(id, opcode, rd).finish(NOTIMP, false);
        if (qdcount != 1) return new Message(id, opcode, rd).finish(FORMERR, false);

        // بخش پرسش: QNAME به شکل برچسب‌های طول‌دار، بعد QTYPE و QCLASS
        StringBuilder qname = new StringBuilder();
        int p = 12;
        while (p < q.length && q[p] != 0) {
            int len = q[p] & 0xFF;
            if (len > 63 || p + 1 + len >= q.length) return new Message(id, opcode, rd).finish(FORMERR, false);
            if (qname.length() > 0) qname.append('.');
            qname.append(new String(q, p + 1, len, StandardCharsets.US_ASCII));
            p += 1 + len;
        }
        if (p + 5 > q.length) return new Message(id, opcode, rd).finish(FORMERR, false);
        int qtype = u16(q, p + 1), qclass = u16(q, p + 3);
        String name = qname.toString().toLowerCase();           // نام‌ها به بزرگی و کوچکی حروف حساس نیستند

        Message m = new Message(id, opcode, rd);
        m.question(qname.toString(), qtype, qclass);
        if (qclass != 1 || !(name.equals(ZONE) || name.endsWith("." + ZONE)))
            return m.finish(REFUSED, false);                    // بیرون از ناحیهٔ ما: جواب نمی‌دهیم

        List<RR> answers = new ArrayList<>(), extra = new ArrayList<>();
        boolean exists = false;
        for (int hop = 0; hop < 8; hop++) {                     // دنبال کردن CNAME، با سقف
            String owner = name;
            List<RR> here = zone.stream().filter(r -> r.name.equals(owner)).toList();
            exists |= !here.isEmpty();
            RR alias = here.stream().filter(r -> r.type == CNAME).findFirst().orElse(null);
            if (alias != null && qtype != CNAME && qtype != ANY) {
                answers.add(alias);
                name = alias.data;
                continue;
            }
            for (RR r : here) if (qtype == ANY || r.type == qtype) answers.add(r);
            break;
        }
        for (RR r : answers) m.record(r);
        m.ancount = answers.size();
        if (answers.isEmpty()) {                                // نام نیست (NXDOMAIN) یا این نوع را ندارد (NODATA)
            m.record(zone.get(0));
            m.nscount = 1;
            return m.finish(exists ? NOERROR : NXDOMAIN, true);
        }
        for (RR r : answers) {                                  // نشانیِ نام‌هایی که در جواب آمده‌اند، در بخش اضافی
            String target = r.type == NS ? r.data : r.type == MX ? r.data.split(" ")[1] : null;
            if (target != null) zone.stream().filter(x -> x.name.equals(target) && x.type == A).forEach(extra::add);
        }
        for (RR r : extra) m.record(r);
        m.arcount = extra.size();
        return m.finish(NOERROR, true);
    }

    static int u16(byte[] b, int at) { return (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF); }

    /** سازندهٔ پیام پاسخ. جای هر نامِ نوشته‌شده را نگه می‌دارد تا بار بعد به آن اشاره کند. */
    static class Message {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final Map<String, Integer> seen = new HashMap<>();
        final int id, opcode, rd;
        int qdcount, ancount, nscount, arcount;

        Message(int id, int opcode, int rd) {
            this.id = id; this.opcode = opcode; this.rd = rd;
            out.write(new byte[12], 0, 12);                     // جای سرآیند؛ آخر کار پر می‌شود
        }

        void u16(int v) { out.write(v >> 8); out.write(v); }
        void u32(long v) { u16((int) (v >> 16)); u16((int) (v & 0xFFFF)); }

        /** نام را برچسب‌به‌برچسب می‌نویسد؛ اگر دنباله‌اش قبلاً آمده، اشاره‌گر دوبایتی 11xxxxxx می‌گذارد. */
        void name(String name) {
            String rest = name;
            while (!rest.isEmpty()) {
                Integer at = seen.get(rest.toLowerCase());
                if (at != null) { u16(0xC000 | at); return; }
                if (out.size() < 0x4000) seen.put(rest.toLowerCase(), out.size());
                int dot = rest.indexOf('.');
                String label = dot < 0 ? rest : rest.substring(0, dot);
                out.write(label.length());
                out.writeBytes(label.getBytes(StandardCharsets.US_ASCII));
                rest = dot < 0 ? "" : rest.substring(dot + 1);
            }
            out.write(0);                                       // برچسب ریشه
        }

        void question(String name, int qtype, int qclass) {
            name(name); u16(qtype); u16(qclass);
            qdcount = 1;
        }

        /** یک رکورد: NAME، TYPE، CLASS، TTL، RDLENGTH، RDATA. */
        void record(RR r) {
            name(r.name); u16(r.type); u16(1); u32(r.ttl);
            int lengthAt = out.size();
            u16(0);                                             // RDLENGTH را بعد از نوشتن RDATA می‌دانیم
            try {
                switch (r.type) {
                    case A, AAAA -> out.writeBytes(InetAddress.getByName(r.data).getAddress());
                    case NS, CNAME -> name(r.data);
                    case MX -> { String[] f = r.data.split(" "); u16(Integer.parseInt(f[0])); name(f[1]); }
                    case SOA -> {
                        String[] f = r.data.split(" ");
                        name(f[0]); name(f[1]);
                        for (int i = 2; i < 7; i++) u32(Long.parseLong(f[i]));
                    }
                    default -> throw new IllegalStateException("type " + r.type);
                }
            } catch (UnknownHostException e) {
                throw new IllegalStateException(e);
            }
            int rdlength = out.size() - lengthAt - 2;
            byte[] all = out.toByteArray();                     // برگرد و RDLENGTH را بنویس
            all[lengthAt] = (byte) (rdlength >> 8); all[lengthAt + 1] = (byte) rdlength;
            out.reset(); out.writeBytes(all);
        }

        /** سرآیند دوازده‌بایتی را پر می‌کند: ID، پرچم‌ها و چهار شمارنده. */
        byte[] finish(int rcode, boolean authoritative) {
            byte[] b = out.toByteArray();
            b[0] = (byte) (id >> 8); b[1] = (byte) id;
            b[2] = (byte) (0x80 | opcode << 3 | (authoritative ? 0x04 : 0) | rd);   // QR=1، Opcode، AA، TC=0، RD
            b[3] = (byte) rcode;                                                    // RA=0، Z=0، RCODE
            int[] counts = {qdcount, ancount, nscount, arcount};
            for (int i = 0; i < 4; i++) { b[4 + 2 * i] = (byte) (counts[i] >> 8); b[5 + 2 * i] = (byte) counts[i]; }
            return b;
        }
    }
}
