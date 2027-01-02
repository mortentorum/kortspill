package no.kortspill.spill.selbuvist;

import java.util.Comparator;
import java.util.UUID;
import no.kortspill.kort.Kort;

import static no.kortspill.spill.selbuvist.Selbuvistregler.styrke;

/** Strategien får bare den samme visningen som en spiller på plassen. */
public final class EnkelSelbuviststrategi {
    public int meld(Selbuvistvisning min) {
        if (!min.kanMelde()) throw new IllegalArgumentException("Kan ikke melde nå.");
        var trumf = min.trumfkort().sort();
        if (min.påPanna()) {
            // Sats på ett stikk hvis motspilleren har et svakt kort.
            return min.plasser().size() == 2 && min.plasser().stream().anyMatch(p ->
                    p.pannekort() != null && p.pannekort().sort() != trumf
                            && p.pannekort().verdi().ordinal() < 5) ? 1 : 0;
        }
        double anslag = 0;
        for (var kort : min.hånd()) {
            double høyde = kort.verdi().ordinal() / 12.0;
            anslag += kort.sort() == trumf ? 0.45 + 0.55 * høyde
                    : Math.pow(høyde, min.plasser().size()) * 0.8;
        }
        return (int) Math.round(anslag);
    }

    public UUID spill(Selbuvistvisning min) {
        var trumf = min.trumfkort().sort();
        var lovlige = min.hånd().stream().filter(k -> min.spillbareKort().contains(k.id())).toList();
        boolean vilVinne = min.meg().tatt() < min.meg().meldt();
        var etterVerdi = Comparator.comparingInt((Kort k) -> styrke(k, k.sort(), trumf));
        if (!min.stikk().isEmpty()) {
            var sort = min.stikk().getFirst().kort().sort();
            int best = min.stikk().stream().mapToInt(u -> styrke(u.kort(), sort, trumf)).max().orElseThrow();
            var ønsket = lovlige.stream().filter(k -> (styrke(k, sort, trumf) > best) == vilVinne).toList();
            if (!ønsket.isEmpty()) {
                // Ta stikket billigst mulig, eller bli kvitt et høyt kort.
                return ønsket.stream().min(vilVinne ? etterVerdi : etterVerdi.reversed()).orElseThrow().id();
            }
        }
        return lovlige.stream().min(vilVinne && min.stikk().isEmpty()
                ? etterVerdi.reversed() : etterVerdi).orElseThrow().id();
    }
}
