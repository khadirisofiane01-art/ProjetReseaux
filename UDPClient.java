import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class UDPClient {

    private static final String IP_ADRESS_RECEIVER = "91.182.225.253";

    public static void main(String[] args) throws Exception {
        DatagramSocket socket = new DatagramSocket();

        String message = "Hello Sofiane!";
        byte[] buffer = message.getBytes();

        // InetAddress address = InetAddress.getByName("127.0.0.1");
        InetAddress address = InetAddress.getByName("localhost");
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length, address, 9876);

        socket.send(packet);
        System.out.println("Message sent!");

        socket.close();
    }
}
