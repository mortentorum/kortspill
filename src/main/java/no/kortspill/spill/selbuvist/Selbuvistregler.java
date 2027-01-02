package no.kortspill.spill.selbuvist;

import no.kortspill.kort.Kort;
import no.kortspill.kort.Sort;

public record Selbuvistregler(int runder, boolean kortPåPanna, boolean høyesteBudStarter) {
    public static final int VERSJON = 1;
    public static final Selbuvistregler STANDARD = new Selbuvistregler(20, true, true);

    public Selbuvistregler {
        if (runder != 10 && runder != 19 && runder != 20) {
            throw new IllegalArgumentException("Velg 10, 19 eller 20 runder.");
        }
    }

    int kortPerSpiller(int runde) {
        return runde <= 10 ? runde : runder - runde + 1;
    }

    boolean påPanna(int runde) {
        return kortPåPanna && runder > 10 && runde == runder;
    }

    static int styrke(Kort kort, Sort utspill, Sort trumf) {
        if (kort.sort() == trumf) return 13 + kort.verdi().ordinal();
        return kort.sort() == utspill ? kort.verdi().ordinal() : -1;
    }
}
