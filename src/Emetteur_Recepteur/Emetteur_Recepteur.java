package Emetteur_Recepteur;

public class Emetteur_Recepteur {

	// ------------Main------------------
	public static void main(String[] args) throws Exception {
		if (args.length != 3) {
			System.err.println("Usage: java Emetteur <ipr�cepteur> <portr�cepteurr> <fichier � envoyer> ");
			return;
		}

		Emetteur e = null;
		try {
			// ,192.168.56.1:8080
			e = new Emetteur("192.168.56.1", Integer.parseInt(args[1]));
			e.handshake();
			// e.sendFile(args[2]);
			// e.closeConnection();
		} catch (Exception ex) {
			System.err.println("Erreur: " + ex.getMessage());
			ex.printStackTrace();
		} finally {
			if (e != null) {
				e.socket.close();
			}
		}

		// if (args.length != 2) {
		// System.err.println("Usage: R�cepteur <port> <fichier re�u> ");
		// return;
		// }

		// int port = Integer.parseInt(args[0]);
		// String out = args[1];
		//
		// Recepteur rcp = new Recepteur(port, out);
		// rcp.start();
	}
}
