package Emetteur_Recepteur;

import java.util.EnumSet;
import java.util.Set;

public enum Flag {
	SYN(0b1000),
	ACK(0b0100),
	FIN(0b0010),
	RST(0b0001);

	private final int bit;

	Flag(int bit) {
		this.bit = bit;
	}

	public int getBit() {
		return bit;
	}

	public static int toMask(Set<Flag> flags) {
		int mask = 0;
		for (Flag f : flags) {
			mask |= f.bit;
		}
		return mask;
	}

	public static Set<Flag> fromMask(int mask) {
		Set<Flag> flags = EnumSet.noneOf(Flag.class);
		for (Flag f : values()) {
			if ((mask & f.bit) != 0) {
				flags.add(f);
			}
		}
		return flags;
	}
}
