package Emetteur_Recepteur;

import java.util.Scanner;

// Classe de test pour vérifier le fonctionnement
class TCPReceiverTest {
    public static void main(String[] args) {
        TCPReceiver receiver = new TCPReceiver(8080);
        // receiver.start();

        Thread receiverThread = new Thread(() -> {
            receiver.start();
        });

        receiverThread.start();

        Scanner scanner = new Scanner(System.in);

        // Laisser le récepteur tourner pendant un moment
        while (true) {
            System.out.println("Enter input (number to continue, letter to stop): ");
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            char firstChar = input.charAt(0);

            if (Character.isDigit(firstChar)) {
                System.out.println("You entered a number, continuing...");
            } else if (Character.isLetter(firstChar)) {
                System.out.println("You entered a letter, stopping receiver...");
                break;
            }
        }

        scanner.close();
        // try {
        // Thread.sleep(30000);
        // } catch (InterruptedException e) {
        // Thread.currentThread().interrupt();
        // }

        receiver.stop();
    }
}