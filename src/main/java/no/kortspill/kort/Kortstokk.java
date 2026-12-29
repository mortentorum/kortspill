package no.kortspill.kort;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Én eller flere kortstokker med et samlet antall jokere. */
public final class Kortstokk {
    private final List<Kort> kort = new ArrayList<>();
    private final Random tilfeldig;
    private int neste;

    public Kortstokk() {
        this(1, 0);
    }

    public Kortstokk(int antallStokker, int antallJokere) {
        this(antallStokker, antallJokere, new SecureRandom());
    }

    // Fast startverdi gjør både kort-ID-er og stokking reproduserbare i tester.
    Kortstokk(int antallStokker, int antallJokere, Random tilfeldig) {
        if (antallStokker < 1 || antallJokere < 0) {
            throw new IllegalArgumentException("Velg minst én kortstokk og et ikke-negativt antall jokere");
        }
        this.tilfeldig = tilfeldig;
        for (int i = 0; i < antallStokker; i++) {
            for (Sort sort : Sort.values()) {
                for (Verdi verdi : Verdi.values()) {
                    if (verdi != Verdi.JOKER) {
                        kort.add(new Kort(nyId(), verdi, sort));
                    }
                }
            }
        }
        for (int i = 0; i < antallJokere; i++) {
            kort.add(new Kort(nyId(), Verdi.JOKER, null));
        }
    }

    private UUID nyId() {
        return new UUID(tilfeldig.nextLong(), tilfeldig.nextLong());
    }

    /** Samle inn og stokk alle kortene før ny utdeling. */
    public void stokk() {
        Collections.shuffle(kort, tilfeldig);
        neste = 0;
    }

    public int antallIgjen() {
        return kort.size() - neste;
    }

    public Kort delUt() {
        if (antallIgjen() == 0) {
            throw new IllegalStateException("Kortstokken er tom");
        }
        return kort.get(neste++);
    }

    public List<Kort> delUt(int antall) {
        if (antall < 0 || antall > antallIgjen()) {
            throw new IllegalArgumentException("Kan ikke dele ut " + antall + " kort");
        }
        var utdelt = List.copyOf(kort.subList(neste, neste + antall));
        neste += antall;
        return utdelt;
    }
}
