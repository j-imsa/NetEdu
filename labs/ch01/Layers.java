// اجرا: java Layers.java "سلام شبکه"
// هر لایه سرآیند خودش را جلوی پیام می‌گذارد و نتیجه را به لایهٔ پایین می‌دهد.
public class Layers {

    static final int MAX_HEADER = 64;

    static void application(String message, int size)  { pass("AH", message, size, Layers::presentation); }
    static void presentation(String message, int size) { pass("PH", message, size, Layers::session); }
    static void session(String message, int size)      { pass("SH", message, size, Layers::transport); }
    static void transport(String message, int size)    { pass("TH", message, size, Layers::network); }
    static void network(String message, int size)      { pass("NH", message, size, Layers::dataLink); }
    static void dataLink(String message, int size)     { pass("DH", message, size, Layers::physical); }
    static void physical(String message, int size)     { System.out.println("on the wire: " + size + " chars"); }

    interface LowerLayer { void send(String message, int size); }

    static void pass(String name, String message, int size, LowerLayer below) {
        String header = "[" + name + " len=" + size + "]";
        if (header.length() > MAX_HEADER) throw new IllegalStateException("header too long");
        String pdu = header + message;
        System.out.println(pdu);
        below.send(pdu, pdu.length());
    }

    public static void main(String[] args) {
        String message = args.length > 0 ? args[0] : "Hello";
        application(message, message.length());
    }
}
