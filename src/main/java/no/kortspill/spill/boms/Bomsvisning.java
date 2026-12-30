package no.kortspill.spill.boms;

import java.util.List;
import java.util.Map;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;

public record Bomsvisning(
        PlassId minPlass, PlassId giver, PlassId påTur, Fase fase, int runde,
        int regelversjon, Bomsregler regler, List<Plass> plasser, List<Kort> hånd,
        Utspill topp, Utspill sisteUtspill, PlassId automatiskBoms, Bytte bytte, List<Valg> utspill) {

    public enum Fase { KORTBYTTE, SPILL, RUNDE_FERDIG }

    /** Rollen fra forrige runde gjelder frem til denne runden er avgjort. */
    public record Plass(PlassId plassId, int antallPåHånden, boolean passet, boolean venterPåBytte,
                        Integer plassering, Bomsrolle rolle, Map<Bomsrolle, Integer> resultat) {}

    /** Kløver 3 spilles alene og har ingen vanlig verdi. */
    public record Utspill(PlassId plass, List<Kort> kort, Verdi verdi, int likePåRad) {}

    /** Tom liste over pålagte verdier betyr at spilleren velger fritt. */
    public record Bytte(PlassId mottaker, int antall, List<Verdi> pålagt) {}

    public record Valg(Verdi verdi, int antall) {}

    public boolean kanPasse() {
        return fase == Fase.SPILL && minPlass.equals(påTur) && topp != null;
    }
}
