import java.net.*;
import java.nio.charset.StandardCharsets;

/** کارخواه پینگ UDP (تمرین برنامه‌نویسی ۲ کوروس): ده پیام می‌فرستد، برای هرکدام
 *  تا یک ثانیه منتظر جواب می‌ماند و در پایان کمینه، میانگین و بیشینهٔ RTT و درصد گم‌شده را می‌گوید.
 *  java UdpPinger.java 203.0.113.10 [port] */
public class UdpPinger {
    public static void main(String[] a) throws Exception {
        InetAddress server = InetAddress.getByName(a.length > 0 ? a[0] : "localhost");
        int port = a.length > 1 ? Integer.parseInt(a[1]) : 12000;
        int count = 10, received = 0;
        double min = Double.MAX_VALUE, max = 0, sum = 0;
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(1000);                              // UDP خودش خبر نمی‌دهد که بسته گم شده
            for (int seq = 1; seq <= count; seq++) {
                String text = "ping " + seq + " " + System.currentTimeMillis();
                byte[] ping = text.getBytes(StandardCharsets.US_ASCII);
                long sent = System.nanoTime();
                socket.send(new DatagramPacket(ping, ping.length, server, port));
                try {
                    String reply;
                    do {                                            // جواب دیررسیدهٔ پینگ‌های قبلی را رد کن
                        DatagramPacket pong = new DatagramPacket(new byte[1024], 1024);
                        socket.receive(pong);
                        reply = new String(pong.getData(), 0, pong.getLength(), StandardCharsets.US_ASCII);
                    } while (!reply.equals(text.toUpperCase()));
                    double rtt = (System.nanoTime() - sent) / 1e6;
                    System.out.printf("seq=%d  rtt=%.2f ms%n", seq, rtt);
                    received++; sum += rtt; min = Math.min(min, rtt); max = Math.max(max, rtt);
                } catch (SocketTimeoutException e) {
                    System.out.printf("seq=%d  Request timed out%n", seq);
                }
            }
        }
        System.out.printf("%d sent, %d received, %d%% loss%n", count, received, 100 * (count - received) / count);
        if (received > 0)
            System.out.printf("rtt min/avg/max = %.2f/%.2f/%.2f ms%n", min, sum / received, max);
    }
}
