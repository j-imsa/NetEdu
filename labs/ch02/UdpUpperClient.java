import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** کارخواه UDP: یک خط می‌گیرد، می‌فرستد و جواب را چاپ می‌کند (معادل UDPClient.py کوروس).
 *  java UdpUpperClient.java 203.0.113.10 [port] */
public class UdpUpperClient {
    public static void main(String[] a) throws Exception {
        InetAddress serverName = InetAddress.getByName(a.length > 0 ? a[0] : "localhost");
        int serverPort = a.length > 1 ? Integer.parseInt(a[1]) : 12000;
        try (DatagramSocket clientSocket = new DatagramSocket()) { // درگاه کارخواه را سیستم‌عامل می‌دهد
            System.out.print("Input lowercase sentence: ");
            byte[] message = new Scanner(System.in).nextLine().getBytes(StandardCharsets.UTF_8);
            // اتصالی در کار نیست: نشانی مقصد روی تک‌تک دیتاگرام‌ها نوشته می‌شود
            clientSocket.send(new DatagramPacket(message, message.length, serverName, serverPort));
            DatagramPacket reply = new DatagramPacket(new byte[2048], 2048);
            clientSocket.receive(reply);                           // اگر جوابی نیاید، همین‌جا می‌ماند
            System.out.println(new String(reply.getData(), 0, reply.getLength(), StandardCharsets.UTF_8));
        }
    }
}
