package no.kortspill.spill.boms;

import java.util.List;
import java.util.UUID;
import no.kortspill.kort.Verdi;

public sealed interface Bomstrekk {
    record Bytt(List<UUID> kort) implements Bomstrekk {
        public Bytt { kort = List.copyOf(kort); }
    }

    /** Oppgi jokerverdi når utspillet bare består av jokere. */
    record Spill(List<UUID> kort, Verdi jokerverdi) implements Bomstrekk {
        public Spill { kort = List.copyOf(kort); }
        public Spill(List<UUID> kort) { this(kort, null); }
    }

    record Pass() implements Bomstrekk {}
}
