package no.kortspill.spill.idiot;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.spill.PlassId;

/** Øyeblikksbilde for én plass. Bare mottakerens hånd er med. */
public record Idiotvisning(
        PlassId minPlass, PlassId giver, Fase fase, PlassId påTur,
        int regelversjon, Idiotregler regler, List<Plass> plasser, List<Kort> hånd,
        int antallITrekkbunken, int antallIKastebunken, Kort øversteKort, int likePåRad,
        List<PlassId> plasseringer, Valg valg) {

    public List<Kort> egneSynligeKort() {
        var egne = plasser.stream().filter(p -> p.plassId().equals(minPlass)).findFirst().orElseThrow();
        var kort = new java.util.ArrayList<>(hånd);
        kort.addAll(egne.åpne().values());
        return List.copyOf(kort);
    }

    public enum Fase { KORTBYTTE, SPILL, FERDIG }

    /** Posisjonene 1–3 beholdes også når nabokort spilles ut. */
    public record Plass(PlassId plassId, boolean klar, int antallPåHånden,
                        Map<Integer, Kort> åpne, List<Integer> skjultePosisjoner) {}

    /** Åpne bordkort som er for lave, kan bare legges sammen med et opptak. */
    public record Valg(boolean kanBytte, boolean kanMeldeKlar, List<UUID> spillbareKort,
                       List<UUID> bordkortTilOpptak, List<Integer> kanSnu, boolean kanSjanse, boolean kanTaInn,
                       boolean måSpilleVidere) {
        static final Valg INGEN = new Valg(false, false, List.of(), List.of(), List.of(), false, false, false);
        static final Valg KORTBYTTE = new Valg(true, true, List.of(), List.of(), List.of(), false, false, false);
    }
}
