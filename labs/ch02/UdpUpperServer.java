import java.net.*;
import java.nio.charset.StandardCharsets;

/** کارساز UDP که هر پیام را با حروف بزرگ برمی‌گرداند (معادل UDPServer.py کوروس).
 *  java UdpUpperServer.java [port] */
public class UdpUpperServer {
    public static void main(String[] a) throws Exception {
        int serverPort = a.length > 0 ? Integer.parseInt(a[0]) : 12000;
        try (DatagramSocket serverSocket = new DatagramSocket(serverPort)) {
            System.out.println("The server is ready to receive");
            byte[] buf = new byte[2048];
            while (true) {
                DatagramPacket request = new DatagramPacket(buf, buf.length);
                serverSocket.receive(request);                      // تا رسیدن یک دیتاگرام می‌ماند
                String message = new String(request.getData(), 0, request.getLength(), StandardCharsets.UTF_8);
                byte[] modified = message.toUpperCase().getBytes(StandardCharsets.UTF_8);
                // نشانی و درگاه کارخواه از خود دیتاگرام رسیده برداشته می‌شود
                serverSocket.send(new DatagramPacket(modified, modified.length,
                        request.getAddress(), request.getPort()));
            }
        }
    }
}
