package no.kortspill.spill.idiot;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Verdi;

import static no.kortspill.kort.Verdi.*;
import static no.kortspill.spill.idiot.Idiotstrategi.Type.*;

public final class EnkelIdiotstrategi implements Idiotstrategi {
    private static final List<Verdi> PRIORITET = List.of(TRE, FIRE, FEM, SEKS, SJU, ÅTTE, NI,
            KNEKT, DAME, KONGE, ESS, TO, TI);
    private static final Comparator<Kort> STYRKE = Comparator.comparingInt(k -> PRIORITET.indexOf(k.verdi()));

    @Override
    public Trekk velg(Idiotvisning min) {
        var valg = min.valg();
        var egne = min.plasser().stream().filter(p -> p.plassId().equals(min.minPlass())).findFirst().orElseThrow();
        if (valg.kanBytte()) {
            // Hvert bytte gjør bordet strengt bedre. Ved lik verdi beholder vi kortene.
            var best = min.hånd().stream().max(STYRKE).orElseThrow();
            var svakest = egne.åpne().entrySet().stream()
                    .min(Map.Entry.<Integer, Kort>comparingByValue(STYRKE).thenComparing(Map.Entry.comparingByKey()))
                    .orElseThrow();
            if (STYRKE.compare(best, svakest.getValue()) > 0) {
                return new Trekk(BYTT, List.of(best.id()), svakest.getKey());
            }
        }
        if (valg.kanMeldeKlar()) return new Trekk(KLAR);
        if (!valg.spillbareKort().isEmpty()) {
            var kilde = min.hånd().isEmpty() ? egne.åpne().values() : min.hånd();
            var lavest = kilde.stream().filter(k -> valg.spillbareKort().contains(k.id()))
                    .min(STYRKE).orElseThrow();
            var like = kilde.stream().filter(k -> k.verdi() == lavest.verdi()).map(Kort::id).toList();
            return new Trekk(SPILL, like, 0);
        }
        if (!valg.kanSnu().isEmpty()) return new Trekk(SNU, List.of(), valg.kanSnu().getFirst());
        if (valg.kanSjanse()) return new Trekk(SJANSE);
        if (valg.kanTaInn()) return new Trekk(TA_INN);
        throw new IllegalArgumentException("Plassen kan ikke gjøre et trekk nå.");
    }
}
