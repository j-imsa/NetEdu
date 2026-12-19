import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** کارساز TCP که یک خط می‌گیرد و با حروف بزرگ برمی‌گرداند (معادل TCPServer.py کوروس).
 *  java TcpUpperServer.java [port] */
public class TcpUpperServer {
    public static void main(String[] a) throws IOException {
        int serverPort = a.length > 0 ? Integer.parseInt(a[0]) : 12000;
        try (ServerSocket serverSocket = new ServerSocket(serverPort)) {   // سوکت خوشامدگو
            System.out.println("The server is ready to receive");
            while (true) {
                // accept برای هر کارخواه یک سوکت تازه می‌دهد؛ سوکت خوشامدگو باز می‌ماند
                try (Socket connectionSocket = serverSocket.accept()) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(
                            connectionSocket.getInputStream(), StandardCharsets.UTF_8));
                    String sentence = in.readLine();
                    if (sentence == null) continue;
                    OutputStream out = connectionSocket.getOutputStream();
                    out.write((sentence.toUpperCase() + "\n").getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }                                                          // بستن سوکت اتصال
            }
        }
    }
}
