package Emetteur_Recepteur;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Représentation d'un paquet du protocole.
 * Encodage en Big-Endian
 * 
 * Format (en octets): 
 * 0-1 : data length (uint16)
 * 2-3 : squence number (uint16)
 * 4 : flags (bits: SYN=0b1000, ACK=0b0100, FIN=0b0010, RST=0b0001)
 * 5 : padding (0)
 * 6-...:data (data length octets) 
 */

public final class Packet{
	
	 private int sequenceNumber;
	 private Flag flag;
	 private final byte[] data;
	 private int dataLength;
     
     //Constructeurs
     public Packet() {
    	 this.sequenceNumber = 0;
		 this.flag = null;
		 this.data = new byte[0];
		 this.dataLength = 0;
     }
     
     public Packet(int sequenceNumber, Flag flag, byte[] data) {
    	 this.sequenceNumber = sequenceNumber;
    	 this.data = (data == null) ? new byte[0] : data;
    	 this.dataLength = this.data.length;
    	 this.flag = flag;
     }
     
     public int seq() {
    	 return sequenceNumber;
     }
     
     public int payloadLength() {
    	 return dataLength;
     }
     
     public boolean hasData() {
    	 return dataLength > 0;
     }
     
     public boolean isSYN() {
    	 return flag == Flag.SYN;
     }
     
     public boolean isFIN() {
    	 return flag == Flag.FIN;
     }
     
     public boolean isRST() {
    	 return flag == Flag.RST;
     }
     
     public boolean isACK() {
    	 return flag == Flag.ACK;
     }
     
     public boolean isSynAck() {
    	 return flag == Flag.SYN && flag == Flag.ACK;
     }
     
     public static Packet syn(int seq) {
    	 return new Packet(seq, Flag.SYN, null);
     }
     
     public static Packet ack(int seq) {
    	 return new Packet(seq, Flag.ACK, null);
     }
     
     public static Packet rst(int seq) {
    	 return new Packet(seq, Flag.RST, null);
     }
     
     public static Packet fin(int seq) {
    	 return new Packet(seq, Flag.FIN, null);
     }
     
     //Encodage en tableau d'octets
     public byte[] toBytes() {
    	 int len = (data == null ? 0 : data.length);
    	 
    	 // Le format est 2 bytes pour la taille des donées, 2 bytes pour le numéro de séquence et 1 byte pour la taille des données 
    	 ByteBuffer buffer = ByteBuffer.allocate(2 + 2 + 1 + len);
    	 buffer.order(ByteOrder.BIG_ENDIAN);
    	 
    	 //Taille des données
    	 buffer.putShort((short) len);
    	 
    	 //Numéro de séquence
    	 buffer.putShort((short) sequenceNumber);
    	 
    	//Encodage des flags sur un octet
    	byte flagBytes = 0;
    	if (this.flag.equals(0)) flagBytes |= 0b1000;
    	if (this.flag.equals(1)) flagBytes |= 0b0100;
    	if (this.flag.equals(2)) flagBytes |= 0b0010;
    	if (this.flag.equals(3)) flagBytes |= 0b0001;
    	
        buffer.put(flagBytes);
        
        
        //--------Données------
        if (len > 0) buffer.put(data);
        
        return buffer.array();
     }
     
     //Decodage depuis tableau d'octets
     public static Packet fromBytes(byte[] bytes) {
    	 ByteBuffer buffer = ByteBuffer.wrap(bytes);
    	 buffer.order(ByteOrder.BIG_ENDIAN);
    	 
    	 Packet p = new Packet();
    	 
    	 //-----Lecture taille des données------------
    	 p.dataLength = Short.toUnsignedInt(buffer.getShort());
    	 
    	//-----Lecture numéro de séquence------------
    	 p.sequenceNumber = Short.toUnsignedInt(buffer.getShort());

    	//-----Lecture flags------------
    	 int number = Byte.toUnsignedInt(buffer.get());
    	 p.flag = Flag.getFlag(number);
    	 
    	//-----Lecture des données------------
    	byte[] reste = new byte[buffer.remaining()];
    	buffer.get(reste);
    	 
    	return p;
     }
     
     public boolean isValid() {
    	 return dataLength <= 65535
    			 && sequenceNumber >= 0
    			 && sequenceNumber <= 65535;
     }
     
     public byte read(int index) {
    	 return data[index];
     }
     
     public byte[] copyDaya() {
    	 return data.clone();
     }
     
     public boolean isNextOf(Packet other) {
    	 return (this.sequenceNumber == (other.sequenceNumber + 1) % 65535);
     }
     
     
     
     
     
}
