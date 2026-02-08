package Emetteur_Recepteur;

public class Emetteur_Recepteur {

	// ------------Main------------------
	public static void main(String[] args) throws Exception {

		Emetteur e = null;
		try {
			TCPReceiver rcp = new TCPReceiver(9876);
			rcp.start();

			// ,192.168.56.1:8080
			e = new Emetteur("127.0.0.1", 9876);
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
	}
}
