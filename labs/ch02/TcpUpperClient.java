import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/** کارخواه TCP: وصل می‌شود، یک خط می‌فرستد و جواب را چاپ می‌کند (معادل TCPClient.py کوروس).
 *  java TcpUpperClient.java 203.0.113.10 [port] */
public class TcpUpperClient {
    public static void main(String[] a) throws IOException {
        String serverName = a.length > 0 ? a[0] : "localhost";
        int serverPort = a.length > 1 ? Integer.parseInt(a[1]) : 12000;
        // سازندهٔ Socket همان connect است: دست‌دهی سه‌مرحله‌ای همین‌جا انجام می‌شود
        try (Socket clientSocket = new Socket(serverName, serverPort)) {
            System.out.print("Input lowercase sentence: ");
            String sentence = new Scanner(System.in).nextLine();
            OutputStream out = clientSocket.getOutputStream();
            out.write((sentence + "\n").getBytes(StandardCharsets.UTF_8)); // TCP مرز پیام ندارد؛ پایان خط مرز ماست
            out.flush();
            BufferedReader in = new BufferedReader(new InputStreamReader(
                    clientSocket.getInputStream(), StandardCharsets.UTF_8));
            System.out.println("From Server: " + in.readLine());
        }
    }
}
