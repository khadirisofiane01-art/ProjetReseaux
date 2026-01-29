package Emetteur_Recepteur;

// Classe de test pour vérifier le fonctionnement
class TCPReceiverTest {
    public static void main(String[] args) {
        TCPReceiver receiver = new TCPReceiver(8080);
        
        Thread receiverThread = new Thread(() -> {
            receiver.start();
        });
        
        receiverThread.start();
        
        // Laisser le récepteur tourner pendant un moment
        try {
            Thread.sleep(30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        receiver.stop();
    }
}