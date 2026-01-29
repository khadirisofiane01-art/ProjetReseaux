package Emetteur_Recepteur;

import java.net.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

// État de la connexion TCP
enum TCPState {
    CLOSED, LISTEN, SYN_RECEIVED, ESTABLISHED, FIN_WAIT, CLOSING
}

// Types de flags TCP
enum TCPFlag {
    SYN, ACK, FIN, RST, DATA
}

// Représentation d'un paquet TCP
class TCPPacket {
    private final int sequenceNumber;
    private final int acknowledgmentNumber;
    private final Set<TCPFlag> flags;
    private final byte[] data;
    private final int windowSize;

    public TCPPacket(int seqNum, int ackNum, Set<TCPFlag> flags, byte[] data, int windowSize) {
        this.sequenceNumber = seqNum;
        this.acknowledgmentNumber = ackNum;
        this.flags = EnumSet.copyOf(flags);
        this.data = data != null ? data.clone() : new byte[0];
        this.windowSize = windowSize;
    }

    // Getters
    public int getSequenceNumber() { return sequenceNumber; }
    public int getAcknowledgmentNumber() { return acknowledgmentNumber; }
    public Set<TCPFlag> getFlags() { return Collections.unmodifiableSet(flags); }
    public byte[] getData() { return data.clone(); }
    public int getWindowSize() { return windowSize; }
    public boolean hasFlag(TCPFlag flag) { return flags.contains(flag); }

    @Override
    public String toString() {
        return String.format("TCPPacket[seq=%d, ack=%d, flags=%s, dataLen=%d]", 
            sequenceNumber, acknowledgmentNumber, flags, data.length);
    }
}