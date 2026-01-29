package Emetteur_Recepteur;
import java.io.File;
import java.io.IOException;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

/**
 * Emetteur UDP fiable (implémentation minimale corrigée) 
 * 
 * Usage :
 *   java Emetteur <ip_recepteur> <ip_recepteur> <fichier_a_envoyer>
 */

public class Emetteur {
	private static final int MAX_DATA_SIZE = 1024;
	private static final int TIME_MS = 1000;
	private static final int MAX_RETRY = 3;
	
	private InetAddress receiverAddress;
	private int receiverPort;
	public DatagramSocket socket;
	
	private int sequenceNumber;
	private Random random = new Random();
	
    public Emetteur(String ip, int port) throws Exception {
    	this.receiverAddress = InetAddress.getByName(ip);
    	this.receiverPort = port;
    	this.socket = new DatagramSocket();
    	this.socket.setSoTimeout(TIME_MS);
    	this.sequenceNumber = random.nextInt(65535);
    }
    
    
    
    //------------Envoi et Réception------------------
    private void sendPacket(Packet p) throws IOException{
    	byte[] Bytes = p.toBytes();
    	DatagramPacket datagramm = new DatagramPacket(Bytes, Bytes.length, receiverAddress, receiverPort);
    	socket.send(datagramm);
    }
    
    private Packet receivePacket() throws IOException{
    	byte[] buffer = new byte[1024];
    	DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
    	socket.receive(datagram);
    	return Packet.fromBytes(datagram.getData());
    }
     
    //incrément modulo 65536µ
    private int nextSeq() {
    	sequenceNumber = (sequenceNumber+1) & 0xFFFF;
    	return sequenceNumber;
    }
    
    //------------Handshake----------------
    public void handshake() throws IOException{
    	Packet syn = Packet.syn(sequenceNumber);
    	System.out.println("-> SYN envoyé (seq=" + syn.seq()+")");
    	sendPacket(syn);
    	
    	for(int retry = 0; retry < MAX_RETRY; retry++) {
    		try {
    			Packet response = receivePacket();
    			if (response.isSynAck()) {
					System.out.println("-> SYN envoyé (seq="+ response.seq() +")");
					Packet ack = Packet.ack(nextSeq());
					sendPacket(ack);
					System.out.println("-> ACK envoyé, connexion établie!");
					return;
				}else {
					System.out.println("<- packet inattendu pendant handshake :"+ response);
				}
    		}catch (SocketTimeoutException e){
    			System.err.println("Aucune réponse, tentative"+(retry+1));
    			sendPacket(syn);
    		}
    	}
    	throw new IOException("Echec de connexion : aucune réponse du récepteur après "+MAX_RETRY+" tentatives.");
    }
    
    //------------Envoi du fichier----------------
//    public void sendFile(String filePath) throws Exception{
//    	byte[] fileBytes = Files.readAllBytes(new File(filePath).toPath());
//    	int offset = 0;
//    	
//    	while(offset<fileBytes.length) {
//    		int len = Math.min(MAX_DATA_SIZE, fileBytes.length-offset);
//    		byte[] chunk = Arrays.copyOfRange(fileBytes, offset, offset + len);
//    		
//    		Packet dataPacket = new Packet();
//    		dataPacket.setSeqNumber(nextSeq());
//    		dataPacket.setData(chunk);
//    		
//    		sendPacket(dataPacket);
//    		System.out.println("-> Données envoyées (seq="+ dataPacket.getSequenceNumber()+", "+len+")");
//    		
//    		//Attendre ACK qui contient normalement deux octets : le numéro de dernier paquet contigu reçu
//    		boolean ackReceived = false;
//    		for (int retry = 0; retry < MAX_RETRY && !ackReceived; retry++) {
//				try {
//					Packet ack = receivePacket();
//					if (ack.ACK()) {
//						int ackNum = -1;						
//						ackNum = ack.getSequenceNumber();						
//						System.out.println("<- ACK reçu (ackNum="+ ackNum+")");
//						// si ackNum >= seq du paquet envoyé (ou égal), on considètre ce paquet acquitté
//						if (seqLeq(dataPacket.getSequenceNumber(), ackNum)) {
//							ackReceived =  true;
//						} else {
//							System.out.println("ACK insuffisant (ackNum="+ ackNum+") => attendre/retransmettre");
//						}
//					}else {
//						System.out.println("<- Paquet non ACK reçu pendant envoi: "+ ack);
//					}
//				}catch (SocketTimeoutException e) {
//					System.err.println("Timeout -> retransmission du paquet "+dataPacket.getSequenceNumber()+
//							" (tentative"+(retry+1)+")");
//					sendPacket(dataPacket);
//				}
//				
//			}
//    		
//    		if (!ackReceived) {
//				throw new IOException("ACK non reçu après "+MAX_RETRY+" tentatives pour le paquet seq="+dataPacket.getSequenceNumber());
//			}
//    		
//    		offset += len;
//    	}
//    }
    
    // comparaison circulaire de séquence (0..65535)
//    private boolean seqLeq(int sentSeq, int ackSeq) {
//    	// return true si ackSeq >= sentSeq dans l'espace circulaire
//    	int diff = (ackSeq-sentSeq) & 0xFFFF;
//    	return diff == 0 || (diff<0x8000); // si ack est dans la moitié positive
//    }
    
    //-------------------Fermeture---------------------
//    public void closeConnection() throws Exception{
//    	Packet fin = new Packet();
//    	fin.setFIN(true);
//    	fin.setSeqNumber(sequenceNumber);
//    	sendPacket(fin);
//    	System.out.println("-> FIN envoyé (seq="+ fin.getSequenceNumber()+")");
//    	
//    	for (int retry = 0; retry < MAX_RETRY; retry++) {
//			try {
//				Packet resp = receivePacket();
//					if (resp.FIN() && resp.ACK()) {
//						System.out.println("<- FIN+ACK reçu (seq="+resp.getSequenceNumber()+")");
//						Packet ack = new Packet();
//						ack.setACK(true);
//						ack.setSeqNumber(nextSeq());;
//						sendPacket(ack);
//						System.out.println("ACK final envoyé, connexion terminée !");
//						return;
//					}else {
//						System.out.println("Paquet inattendu pendant fermeture: "+resp);
//					}
//			}catch (SocketTimeoutException e) {
//				System.err.println("Timeout attente FIN+ACK -> renvoi FIN (tentative  "+(retry+1)+")");
//    			sendPacket(fin);
//			}
//			
//		}
//    	
//    	throw new IOException("Echec de fermeture : pas de FIN+ACK après "+MAX_RETRY+" tentatives.");
//    }
}
