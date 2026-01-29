package Emetteur_Recepteur;

public enum Flag {
	SYN(0),
	ACK(1),
	FIN(2),
	RST(3);
	
	private final int code;

    Flag(int code) {
        this.code = code;
    }
    
    public static Flag getFlag(int code) {
    	switch(code) {
	    	case 0: return Flag.SYN;
	    	case 1: return Flag.ACK;
	    	case 2: return Flag.FIN;
	    	case 3: return Flag.RST;
	    	default: return Flag.SYN; 
    	}
    }

    public int getCode() {
        return code;
    }
}
