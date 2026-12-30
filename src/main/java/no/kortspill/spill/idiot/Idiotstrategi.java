package no.kortspill.spill.idiot;

import java.util.List;
import java.util.UUID;

/** Velger ett trekk når plassen kan handle, bare ut fra spillerens egen visning. */
@FunctionalInterface
public interface Idiotstrategi {
    enum Type { BYTT, KLAR, SPILL, SNU, SJANSE, TA_INN }

    record Trekk(Type type, List<UUID> kort, int posisjon) {
        public Trekk(Type type) {
            this(type, List.of(), 0);
        }
    }

    Trekk velg(Idiotvisning visning);
}
