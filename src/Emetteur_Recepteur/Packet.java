package Emetteur_Recepteur;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumSet;
import java.util.Set;

/**
 * Repr&eacute;sentation d'un paquet du protocole.
 * Encodage en Big-Endian
 *
 * Format (en octets):
 * 0-1 : data length (uint16)
 * 2-3 : sequence number (uint16)
 * 4 : flags (bits: SYN=0b1000, ACK=0b0100, FIN=0b0010, RST=0b0001)
 * 5-...: data (data length octets)
 */

public final class Packet {

	private int sequenceNumber;
	private Set<Flag> flags;
	private byte[] data;
	private int dataLength;

	public Packet() {
		this.sequenceNumber = 0;
		this.flags = EnumSet.noneOf(Flag.class);
		this.data = new byte[0];
		this.dataLength = 0;
	}

	public Packet(int sequenceNumber, Set<Flag> flags, byte[] data) {
		this.sequenceNumber = sequenceNumber;
		this.flags = (flags == null) ? EnumSet.noneOf(Flag.class) : EnumSet.copyOf(flags);
		this.data = (data == null) ? new byte[0] : data;
		this.dataLength = this.data.length;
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
		return flags.contains(Flag.SYN) && !flags.contains(Flag.ACK);
	}

	public boolean isFIN() {
		return flags.contains(Flag.FIN);
	}

	public boolean isRST() {
		return flags.contains(Flag.RST);
	}

	public boolean isACK() {
		return flags.contains(Flag.ACK) && !flags.contains(Flag.SYN);
	}

	public boolean isSynAck() {
		return flags.contains(Flag.SYN) && flags.contains(Flag.ACK);
	}

	public static Packet syn(int seq) {
		return new Packet(seq, EnumSet.of(Flag.SYN), null);
	}

	public static Packet synAck(int seq) {
		return new Packet(seq, EnumSet.of(Flag.SYN, Flag.ACK), null);
	}

	public static Packet ack(int seq) {
		return new Packet(seq, EnumSet.of(Flag.ACK), null);
	}

	public static Packet rst(int seq) {
		return new Packet(seq, EnumSet.of(Flag.RST), null);
	}

	public static Packet fin(int seq) {
		return new Packet(seq, EnumSet.of(Flag.FIN), null);
	}

	public byte[] toBytes() {
		int len = (data == null ? 0 : data.length);
		ByteBuffer buffer = ByteBuffer.allocate(2 + 2 + 1 + len);
		buffer.order(ByteOrder.BIG_ENDIAN);

		buffer.putShort((short) len);
		buffer.putShort((short) sequenceNumber);
		buffer.put((byte) Flag.toMask(flags));

		if (len > 0) buffer.put(data);

		return buffer.array();
	}

	public static Packet fromBytes(byte[] bytes) {
		ByteBuffer buffer = ByteBuffer.wrap(bytes);
		buffer.order(ByteOrder.BIG_ENDIAN);

		int dataLength = Short.toUnsignedInt(buffer.getShort());
		int sequenceNumber = Short.toUnsignedInt(buffer.getShort());
		int flagMask = Byte.toUnsignedInt(buffer.get());
		Set<Flag> flags = Flag.fromMask(flagMask);

		byte[] data = new byte[dataLength];
		if (dataLength > 0) {
			buffer.get(data);
		}

		return new Packet(sequenceNumber, flags, data);
	}

	public boolean isValid() {
		return dataLength <= 65535
				&& sequenceNumber >= 0
				&& sequenceNumber <= 65535;
	}

	public byte read(int index) {
		return data[index];
	}

	public byte[] copyData() {
		return data.clone();
	}

	public boolean isNextOf(Packet other) {
		return (this.sequenceNumber == (other.sequenceNumber + 1) % 65535);
	}

	@Override
	public String toString() {
		return String.format("Packet[seq=%d, flags=%s, dataLen=%d]",
				sequenceNumber, flags, dataLength);
	}
}
