package no.kortspill.spill.boms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Sort;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.boms.Bomsvisning.Utspill;
import no.kortspill.spill.boms.Bomsvisning.Valg;

import static no.kortspill.kort.Verdi.*;

public record Bomsregler(int jokere, boolean trettenKort, boolean treTreere) {
    public static final int VERSJON = 1;
    public static final Bomsregler STANDARD = new Bomsregler(0, true, false);
    private static final List<Verdi> RANG = List.of(TRE, FIRE, FEM, SEKS, SJU, ÅTTE, NI, TI, KNEKT, DAME, KONGE, ESS, TO);

    public Bomsregler {
        if (jokere < 0 || jokere > 3) throw new IllegalArgumentException("Velg fra 0 til 3 jokere.");
    }

    static boolean kløverTre(Kort kort) {
        return kort.verdi() == TRE && kort.sort() == Sort.KLØVER;
    }

    static int styrke(Kort kort) {
        if (kløverTre(kort)) return RANG.size() + 1;
        return kort.verdi() == JOKER ? RANG.size() : RANG.indexOf(kort.verdi());
    }

    static List<Verdi> høyesteVanlige(List<Kort> hånd, int antall) {
        return hånd.stream().filter(k -> k.verdi() != JOKER && !kløverTre(k))
                .sorted(Comparator.comparingInt(Bomsregler::styrke).reversed())
                .limit(antall).map(Kort::verdi).toList();
    }

    boolean utslag(Verdi verdi, int likePåRad) {
        return likePåRad >= 4 || treTreere && verdi == TRE && likePåRad >= 3;
    }

    /** Én mulighet per verdi og antall, uavhengig av sort og hvilke jokere som brukes. */
    static List<Valg> utspill(List<Kort> hånd, Utspill topp) {
        var valg = new ArrayList<Valg>();
        int jokere = 0;
        int[] antall = new int[RANG.size()];
        for (var kort : hånd) {
            if (kløverTre(kort)) valg.add(new Valg(null, 1));
            else if (kort.verdi() == JOKER) jokere++;
            else antall[styrke(kort)]++;
        }
        int minste = topp == null ? 0 : RANG.indexOf(topp.verdi());
        for (int i = minste; i < RANG.size(); i++) {
            int maks = Math.min(4, antall[i] + jokere);
            if (topp == null) {
                for (int n = 1; n <= maks; n++) valg.add(new Valg(RANG.get(i), n));
            } else if (maks >= topp.kort().size()) {
                valg.add(new Valg(RANG.get(i), topp.kort().size()));
            }
        }
        return List.copyOf(valg);
    }

    static Verdi verdi(List<Kort> kort, Verdi jokerverdi) {
        if (kort.stream().anyMatch(Bomsregler::kløverTre)) {
            if (kort.size() != 1 || jokerverdi != null) throw new IllegalArgumentException("Legg kløver 3 alene.");
            return null;
        }
        var verdi = kort.stream().map(Kort::verdi).filter(v -> v != JOKER).findFirst().orElse(jokerverdi);
        if (verdi == null || verdi == JOKER) throw new IllegalArgumentException("Velg verdien på jokeren.");
        if (kort.stream().anyMatch(k -> k.verdi() != JOKER && k.verdi() != verdi)
                || jokerverdi != null && jokerverdi != verdi) {
            throw new IllegalArgumentException("Alle kortene må ha samme verdi.");
        }
        return verdi;
    }
}
