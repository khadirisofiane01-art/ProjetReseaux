package Emetteur_Recepteur;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    
    // Gestion de la séquence
    private int expectedSequenceNumber;
    private int lastAcknowledgedNumber;
    private final Map<Integer, TCPPacket> receivedPackets;
    private final Set<Integer> acknowledgedPackets;
    
    // Threads et synchronisation
    private final ExecutorService executor;
    private volatile boolean running;
    private final Object stateLock = new Object();
    
    // Configuration
    private static final int BUFFER_SIZE = 8192;
    private static final int WINDOW_SIZE = 1024;
    private static final int ACK_DELAY_MS = 10;

    public TCPReceiver(int port) {
        this.port = port;
        this.state = TCPState.CLOSED;
        this.expectedSequenceNumber = 0;
        this.lastAcknowledgedNumber = -1;
        this.receivedPackets = new ConcurrentHashMap<>();
        this.acknowledgedPackets = ConcurrentHashMap.newKeySet();
        this.executor = Executors.newFixedThreadPool(3);
    }

    public void start() {
        try {
            socket = new DatagramSocket(port);
            state = TCPState.LISTEN;
            running = true;
            
            System.out.println("Récepteur TCP démarré sur le port " + port);
            
            // Démarrer les threads de traitement
            executor.submit(this::receivePackets);
            executor.submit(this::sendAcknowledgment);
            executor.submit(this::processOrderedData);
            
        } catch (SocketException e) {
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
        System.out.println("Récepteur TCP arrêté");
    }

    private void receivePackets() {
        byte[] buffer = new byte[BUFFER_SIZE];
        
        while (running && !socket.isClosed()) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                
                // Désérialiser le paquet
                TCPPacket tcpPacket = deserializePacket(packet.getData(), packet.getLength());
                
                if (tcpPacket != null) {
                    processPacket(tcpPacket, packet.getAddress(), packet.getPort());
                }
                
            } catch (IOException e) {
                if (running) {
                    System.err.println("Erreur de réception: " + e.getMessage());
                }
            }
        }
    }

    private void processPacket(TCPPacket packet, InetAddress address, int port) {
        synchronized (stateLock) {
            switch (state) {
                case LISTEN:
                    handleListenState(packet, address, port);
                    break;
                case SYN_RECEIVED:
                case ESTABLISHED:
                case FIN_WAIT:
                    handleEstablishedState(packet);
                    break;
                default:
                    System.out.println("Paquet reçu dans l'état " + state + ", ignoré");
            }
        }
    }

    private void handleListenState(TCPPacket packet, InetAddress address, int port) {
        if (packet.hasFlag(TCPFlag.SYN) && !packet.hasFlag(TCPFlag.ACK)) {
            System.out.println("SYN reçu, établissement de la connexion...");
            
            this.senderAddress = address;
            this.senderPort = port;
            this.expectedSequenceNumber = packet.getSequenceNumber() + 1;
            
            // Envoyer SYN+ACK
            sendSYNACK();
            state = TCPState.SYN_RECEIVED;
        } else if (packet.hasFlag(TCPFlag.RST)) {
            System.out.println("RST reçu, réinitialisation de la connexion");
            resetConnection();
        }
    }

    private void handleEstablishedState(TCPPacket packet) {
        if (packet.hasFlag(TCPFlag.RST)) {
            System.out.println("RST reçu, réinitialisation de la connexion");
            resetConnection();
            return;
        }

        if (packet.hasFlag(TCPFlag.FIN) && packet.hasFlag(TCPFlag.ACK)) {
            System.out.println("FIN+ACK reçu, fermeture de la connexion");
            handleFinAck(packet);
            return;
        }

        if (packet.hasFlag(TCPFlag.ACK) && state == TCPState.SYN_RECEIVED) {
            System.out.println("ACK de SYN+ACK reçu, connexion établie");
            state = TCPState.ESTABLISHED;
            return;
        }

        // Traitement des paquets de données
        if (!packet.getFlags().isEmpty() && packet.getData().length > 0) {
            handleDataPacket(packet);
        }
    }

    private void handleDataPacket(TCPPacket packet) {
        int seqNum = packet.getSequenceNumber();
        
        // Vérifier si le paquet est dans la fenêtre de réception
        if (seqNum >= expectedSequenceNumber && 
            seqNum < expectedSequenceNumber + WINDOW_SIZE) {
            
            receivedPackets.put(seqNum, packet);
            System.out.println("Paquet reçu: seq=" + seqNum + ", taille=" + packet.getData().length);
            
        } else {
            System.out.println("Paquet hors fenêtre ignoré: seq=" + seqNum);
        }
    }

    private void handleFinAck(TCPPacket packet) {
        // Envoyer ACK pour FIN
        sendAck(packet.getSequenceNumber() + 1);
        state = TCPState.CLOSING;
        
        // Attendre un moment puis fermer
        new Thread(() -> {
            try {
                Thread.sleep(1000);
                resetConnection();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }

    private void processOrderedData() {
        while (running) {
            synchronized (stateLock) {
                if (state == TCPState.ESTABLISHED || state == TCPState.FIN_WAIT) {
                    // Vérifier les paquets dans l'ordre
                    TCPPacket nextPacket = receivedPackets.get(expectedSequenceNumber);
                    if (nextPacket != null) {
                        // Traiter les données dans l'ordre
                        processData(nextPacket.getData());
                        acknowledgedPackets.add(expectedSequenceNumber);
                        receivedPackets.remove(expectedSequenceNumber);
                        expectedSequenceNumber++;
                    }
                    
                    // Détection des paquets manquants
                    detectMissingPackets();
                }
            }
            
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void detectMissingPackets() {
        if (receivedPackets.isEmpty()) return;
        
        int lowestSeq = receivedPackets.keySet().stream()
                .min(Integer::compareTo)
                .orElse(expectedSequenceNumber);
        
        if (lowestSeq > expectedSequenceNumber) {
            System.out.println("Paquet manquant détecté: attendu=" + 
                             expectedSequenceNumber + ", reçu=" + lowestSeq);
        }
        
        // Vérifier les trous dans la séquence
        for (int i = expectedSequenceNumber; i < lowestSeq; i++) {
            if (!receivedPackets.containsKey(i) && !acknowledgedPackets.contains(i)) {
                System.out.println("Trou dans la séquence détecté: seq=" + i);
            }
        }
    }

    private void sendAcknowledgment() {
        while (running) {
            synchronized (stateLock) {
                if ((state == TCPState.ESTABLISHED || state == TCPState.FIN_WAIT) && 
                    !acknowledgedPackets.isEmpty()) {
                    
                    // Envoyer ACK pour le dernier paquet reçu en ordre
                    int lastInOrder = findLastInOrderPacket();
                    if (lastInOrder > lastAcknowledgedNumber) {
                        sendAck(lastInOrder + 1); // ACK pour le prochain attendu
                        lastAcknowledgedNumber = lastInOrder;
                    }
                }
            }
            
            try {
                Thread.sleep(ACK_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private int findLastInOrderPacket() {
        int lastInOrder = expectedSequenceNumber - 1;
        
        // Trouver la plus longue séquence ininterrompue
        for (int i = expectedSequenceNumber; receivedPackets.containsKey(i); i++) {
            lastInOrder = i;
        }
        
        return lastInOrder;
    }

    private void sendSYNACK() {
        Set<TCPFlag> flags = EnumSet.of(TCPFlag.SYN, TCPFlag.ACK);
        TCPPacket synAckPacket = new TCPPacket(
            generateInitialSequenceNumber(),
            expectedSequenceNumber,
            flags,
            null,
            WINDOW_SIZE
        );
        
        sendPacket(synAckPacket);
        System.out.println("SYN+ACK envoyé");
    }

    private void sendAck(int ackNumber) {
        Set<TCPFlag> flags = EnumSet.of(TCPFlag.ACK);
        TCPPacket ackPacket = new TCPPacket(
            generateInitialSequenceNumber(),
            ackNumber,
            flags,
            null,
            WINDOW_SIZE
        );
        
        sendPacket(ackPacket);
        System.out.println("ACK envoyé: ack=" + ackNumber);
    }

    private void sendPacket(TCPPacket packet) {
        if (senderAddress == null || socket.isClosed()) return;
        
        try {
            byte[] data = serializePacket(packet);
            DatagramPacket udpPacket = new DatagramPacket(
                data, data.length, senderAddress, senderPort
            );
            socket.send(udpPacket);
        } catch (IOException e) {
            System.err.println("Erreur d'envoi de paquet: " + e.getMessage());
        }
    }

    private void resetConnection() {
        System.out.println("Réinitialisation de la connexion");
        receivedPackets.clear();
        acknowledgedPackets.clear();
        expectedSequenceNumber = 0;
        lastAcknowledgedNumber = -1;
        senderAddress = null;
        senderPort = -1;
        state = TCPState.LISTEN;
    }

    private void processData(byte[] data) {
        // Implémentation du traitement des données
        String message = new String(data).trim();
        if (!message.isEmpty()) {
            System.out.println("Données traitées: " + message);
        }
    }

    // Méthodes de sérialisation/désérialisation
    private TCPPacket deserializePacket(byte[] data, int length) {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(data, 0, length);
             DataInputStream dis = new DataInputStream(bis)) {
            
            int seqNum = dis.readInt();
            int ackNum = dis.readInt();
            int flagsValue = dis.readInt();
            int windowSize = dis.readInt();
            int dataLength = dis.readInt();
            
            Set<TCPFlag> flags = new HashSet<>();
            for (TCPFlag flag : TCPFlag.values()) {
                if ((flagsValue & (1 << flag.ordinal())) != 0) {
                    flags.add(flag);
                }
            }
            
            byte[] packetData = new byte[dataLength];
            dis.readFully(packetData);
            
            return new TCPPacket(seqNum, ackNum, flags, packetData, windowSize);
            
        } catch (IOException e) {
            System.err.println("Erreur de désérialisation: " + e.getMessage());
            return null;
        }
    }

    private byte[] serializePacket(TCPPacket packet) {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             DataOutputStream dos = new DataOutputStream(bos)) {
            
            int flagsValue = 0;
            for (TCPFlag flag : packet.getFlags()) {
                flagsValue |= (1 << flag.ordinal());
            }
            
            dos.writeInt(packet.getSequenceNumber());
            dos.writeInt(packet.getAcknowledgmentNumber());
            dos.writeInt(flagsValue);
            dos.writeInt(packet.getWindowSize());
            dos.writeInt(packet.getData().length);
            dos.write(packet.getData());
            
            return bos.toByteArray();
            
        } catch (IOException e) {
            System.err.println("Erreur de sérialisation: " + e.getMessage());
            return new byte[0];
        }
    }

    private int generateInitialSequenceNumber() {
        return (int) (System.currentTimeMillis() % Integer.MAX_VALUE);
    }

    // Méthode main pour tester
    public static void main(String[] args) {
        TCPReceiver receiver = new TCPReceiver(8080);
        receiver.start();
        
        // Arrêt propre à la fermeture de l'application
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nArrêt du récepteur...");
            receiver.stop();
        }));
        
        // Garder le programme actif
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}