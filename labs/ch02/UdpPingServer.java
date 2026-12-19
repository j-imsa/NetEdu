import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/** کارساز پینگ UDP (تمرین برنامه‌نویسی ۲ کوروس): پیام را با حروف بزرگ پس می‌دهد
 *  و برای شبیه‌سازی گم شدن بسته، بخشی از پیام‌ها را بی‌جواب می‌گذارد.
 *  java UdpPingServer.java [port] [lossPercent] */
public class UdpPingServer {
    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 12000;
        int lossPercent = a.length > 1 ? Integer.parseInt(a[1]) : 30;
        Random random = new Random();
        try (DatagramSocket socket = new DatagramSocket(port)) {
            byte[] buf = new byte[1024];
            while (true) {
                DatagramPacket ping = new DatagramPacket(buf, buf.length);
                socket.receive(ping);
                if (random.nextInt(100) < lossPercent) continue;   // این بسته «گم شد»
                byte[] pong = new String(ping.getData(), 0, ping.getLength(), StandardCharsets.US_ASCII)
                        .toUpperCase().getBytes(StandardCharsets.US_ASCII);
                socket.send(new DatagramPacket(pong, pong.length, ping.getAddress(), ping.getPort()));
            }
        }
    }
}
