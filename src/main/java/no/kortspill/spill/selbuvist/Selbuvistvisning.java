package no.kortspill.spill.selbuvist;

import java.util.List;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.spill.PlassId;

public record Selbuvistvisning(
        PlassId minPlass, PlassId giver, PlassId påTur, Fase fase, int runde, int kortPerSpiller,
        int regelversjon, Selbuvistregler regler, Kort trumfkort, boolean påPanna,
        List<Plass> plasser, List<Kort> hånd, List<UUID> spillbareKort,
        List<Utspill> stikk, List<Utspill> sisteStikk, PlassId sisteVinner, List<PlassId> vinnere) {

    public enum Fase { MELDING, SPILL, RUNDE_FERDIG, FERDIG }

    public record Utspill(PlassId plass, Kort kort) {}
    public record Resultat(int meldt, int tatt, int poeng) {}
    public record Plass(PlassId plassId, Integer meldt, int tatt, Kort pannekort,
                        List<Resultat> resultater, int sum) {}

    public Plass meg() {
        return plasser.stream().filter(p -> p.plassId().equals(minPlass)).findFirst().orElseThrow();
    }

    public boolean kanMelde() {
        return fase == Fase.MELDING && meg().meldt() == null;
    }
}
