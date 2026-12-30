package no.kortspill.spill.boms;

import java.util.Comparator;
import java.util.List;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.boms.Bomsvisning.Valg;

import static no.kortspill.kort.Verdi.JOKER;
import static no.kortspill.spill.boms.Bomsregler.kløverTre;

/** Spill lave grupper først og spar jokere til de trengs. */
public final class EnkelBomsstrategi implements Bomsstrategi {
    @Override
    public Bomstrekk velg(Bomsvisning min) {
        if (min.bytte() != null) return bytt(min);
        if (!min.minPlass().equals(min.påTur())) throw new IllegalArgumentException("Vent på tur.");

        var kløver = min.hånd().stream().filter(Bomsregler::kløverTre).findFirst();
        var vanlige = min.utspill().stream().filter(v -> v.verdi() != null).toList();
        if (kløver.isPresent() && (min.hånd().size() <= 4 || vanlige.isEmpty()
                || vanlige.stream().anyMatch(v -> v.antall() == min.hånd().size() - 1))) {
            if (min.hånd().size() == 1 && min.kanPasse()) return new Bomstrekk.Pass();
            return new Bomstrekk.Spill(List.of(kløver.get().id()));
        }
        var beste = vanlige.stream()
                .min(Comparator.comparingInt((Valg v) -> v.antall() == min.hånd().size() ? 0 : 1)
                        .thenComparingInt(v -> jokereSomTrengs(min.hånd(), v))
                        .thenComparing(Comparator.comparingInt(Valg::antall).reversed()));
        if (beste.isEmpty()) return new Bomstrekk.Pass();
        var valg = beste.get();
        var kort = min.hånd().stream().filter(k -> passer(k, valg.verdi()) || k.verdi() == JOKER)
                .sorted(Comparator.comparing(k -> k.verdi() == JOKER))
                .limit(valg.antall()).map(Kort::id).toList();
        return new Bomstrekk.Spill(kort, jokereSomTrengs(min.hånd(), valg) == valg.antall() ? valg.verdi() : null);
    }

    private static boolean passer(Kort kort, Verdi verdi) {
        return !kløverTre(kort) && kort.verdi() == verdi;
    }

    private static int jokereSomTrengs(List<Kort> hånd, Valg valg) {
        int vanlige = (int) hånd.stream().filter(k -> passer(k, valg.verdi())).count();
        return Math.max(0, valg.antall() - vanlige);
    }

    private static Bomstrekk.Bytt bytt(Bomsvisning min) {
        boolean pålagt = !min.bytte().pålagt().isEmpty();
        var rekkefølge = Comparator.comparingInt(Bomsregler::styrke);
        var kort = min.hånd().stream()
                .filter(k -> !pålagt || !kløverTre(k) && k.verdi() != JOKER)
                .sorted(pålagt ? rekkefølge.reversed() : rekkefølge)
                .limit(min.bytte().antall()).map(Kort::id).toList();
        return new Bomstrekk.Bytt(kort);
    }
}
