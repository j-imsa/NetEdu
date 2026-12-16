import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** تخمین نرخ گلوگاه با جفت بسته (تمرین P23 کوروس).
 *  java PacketPair.java receive 9000
 *  java PacketPair.java send 203.0.113.10 9000 */
public class PacketPair {
    static final int PAIRS = 21, PAYLOAD = 1200, HEADERS = 14 + 20 + 8;  // Ethernet + IPv4 + UDP

    public static void main(String[] a) throws Exception {
        if (a[0].equals("receive")) receive(Integer.parseInt(a[1]));
        else send(InetAddress.getByName(a[1]), Integer.parseInt(a[2]));
    }

    static void send(InetAddress to, int port) throws Exception {
        try (DatagramSocket s = new DatagramSocket()) {
            for (int pair = 0; pair < PAIRS; pair++) {
                for (int k = 0; k < 2; k++) {
                    byte[] data = ByteBuffer.allocate(PAYLOAD).putInt(pair).putInt(k).array();
                    s.send(new DatagramPacket(data, data.length, to, port));
                }
                Thread.sleep(100);   // صف جفت قبلی خالی شود
            }
        }
    }

    static void receive(int port) throws IOException {
        double[] mbps = new double[PAIRS];
        int n = 0, lastPair = -1;
        long last = 0;
        DatagramPacket p = new DatagramPacket(new byte[2000], 2000);
        try (DatagramSocket s = new DatagramSocket(port)) {
            s.setSoTimeout(15_000);
            while (true) {
                try { s.receive(p); } catch (SocketTimeoutException e) { break; }
                long now = System.nanoTime();
                ByteBuffer b = ByteBuffer.wrap(p.getData());
                int pair = b.getInt(), k = b.getInt();
                if (k == 1 && pair == lastPair) mbps[n++] = (PAYLOAD + HEADERS) * 8 / ((now - last) / 1e3);
                if (k == 1 && pair == PAIRS - 1) break;
                last = now;
                lastPair = k == 0 ? pair : -1;
            }
        }
        if (n == 0) { System.out.println("no pair received"); return; }
        double[] ok = Arrays.copyOf(mbps, n);
        Arrays.sort(ok);
        System.out.printf("pairs=%d  min=%.3f  median=%.3f  max=%.3f Mbps%n", n, ok[0], ok[n / 2], ok[n - 1]);
    }
}
