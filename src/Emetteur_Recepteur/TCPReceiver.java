package Emetteur_Recepteur;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class TCPReceiver {
    private final int port;
    private volatile TCPState state;
    private DatagramSocket socket;
    private InetAddress senderAddress;
    private int senderPort;

    private int expectedSequenceNumber;
    private final Map<Integer, Packet> receivedPackets;
    private final Random random = new Random();

    private final ExecutorService executor;
    private volatile boolean running;
    private final Object stateLock = new Object();

    private static final int BUFFER_SIZE = 8192;

    public TCPReceiver(int port) {
        this.port = port;
        this.state = TCPState.CLOSED;
        this.expectedSequenceNumber = 0;
        this.receivedPackets = new ConcurrentHashMap<>();
        this.executor = Executors.newFixedThreadPool(2);
    }

    public void start() {
        try {
            InetAddress address = InetAddress.getByName("127.0.0.1");
            socket = new DatagramSocket(port, address);
            state = TCPState.LISTEN;
            running = true;

            System.out.println("Récepteur démarré sur le port " + port);

            executor.submit(this::receivePackets);

        } catch (IOException e) {
            System.err.println("Erreur lors du démarrage du récepteur: " + e.getMessage());
        }
    }

    public void stop() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        state = TCPState.CLOSED;
        System.out.println("Récepteur arrêté");
    }

    private void receivePackets() {
        byte[] buffer = new byte[BUFFER_SIZE];

        while (running && !socket.isClosed()) {
            try {
                DatagramPacket udpPacket = new DatagramPacket(buffer, buffer.length);
                socket.receive(udpPacket);

                byte[] received = Arrays.copyOf(udpPacket.getData(), udpPacket.getLength());
                Packet packet = Packet.fromBytes(received);

                if (packet != null) {
                    processPacket(packet, udpPacket.getAddress(), udpPacket.getPort());
                }

            } catch (IOException e) {
                if (running) {
                    System.err.println("Erreur de réception: " + e.getMessage());
                }
            }
        }
    }

    private void processPacket(Packet packet, InetAddress address, int port) {
        synchronized (stateLock) {
            switch (state) {
                case LISTEN:
                    handleListenState(packet, address, port);
                    break;
                case SYN_RECEIVED:
                    handleSynReceivedState(packet);
                    break;
                case ESTABLISHED:
                    handleEstablishedState(packet);
                    break;
                default:
                    System.out.println("Paquet reçu dans l'état " + state + ", ignoré");
            }
        }
    }

    private void handleListenState(Packet packet, InetAddress address, int port) {
        if (packet.isSYN()) {
            System.out.println("<- SYN reçu (seq=" + packet.seq() + ")");

            this.senderAddress = address;
            this.senderPort = port;
            this.expectedSequenceNumber = (packet.seq() + 1) & 0xFFFF;

            // Envoyer SYN+ACK
            Packet synAck = Packet.synAck(random.nextInt(65535));
            sendPacket(synAck);
            System.out.println("-> SYN+ACK envoyé (seq=" + synAck.seq() + ")");

            state = TCPState.SYN_RECEIVED;
        } else if (packet.isRST()) {
            System.out.println("<- RST reçu, réinitialisation");
            resetConnection();
        }
    }

    private void handleSynReceivedState(Packet packet) {
        if (packet.isACK()) {
            System.out.println("<- ACK reçu, connexion établie!");
            state = TCPState.ESTABLISHED;
        } else if (packet.isRST()) {
            System.out.println("<- RST reçu, réinitialisation");
            resetConnection();
        }
    }

    private void handleEstablishedState(Packet packet) {
        if (packet.isRST()) {
            System.out.println("<- RST reçu, réinitialisation");
            resetConnection();
            return;
        }

        if (packet.isFIN()) {
            System.out.println("<- FIN reçu, fermeture de la connexion");
            handleFin(packet);
            return;
        }

        if (packet.hasData()) {
            handleDataPacket(packet);
        }
    }

    private void handleDataPacket(Packet packet) {
        int seqNum = packet.seq();
        receivedPackets.put(seqNum, packet);
        System.out.println("<- Données reçues: seq=" + seqNum + ", taille=" + packet.payloadLength());

        // Envoyer ACK
        Packet ack = Packet.ack(seqNum);
        sendPacket(ack);
        System.out.println("-> ACK envoyé (seq=" + seqNum + ")");
    }

    private void handleFin(Packet packet) {
        // Envoyer ACK pour FIN
        Packet ack = Packet.ack(packet.seq());
        sendPacket(ack);
        System.out.println("-> ACK envoyé pour FIN");

        state = TCPState.CLOSING;
        new Thread(() -> {
            try {
                Thread.sleep(1000);
                resetConnection();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }

    private void sendPacket(Packet packet) {
        if (senderAddress == null || socket.isClosed()) return;

        try {
            byte[] data = packet.toBytes();
            DatagramPacket udpPacket = new DatagramPacket(
                    data, data.length, senderAddress, senderPort);
            socket.send(udpPacket);
        } catch (IOException e) {
            System.err.println("Erreur d'envoi: " + e.getMessage());
        }
    }

    private void resetConnection() {
        System.out.println("Réinitialisation de la connexion");
        receivedPackets.clear();
        expectedSequenceNumber = 0;
        senderAddress = null;
        senderPort = -1;
        state = TCPState.LISTEN;
    }

    public static void main(String[] args) {
        TCPReceiver receiver = new TCPReceiver(8080);
        receiver.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nArrêt du récepteur...");
            receiver.stop();
        }));

        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
