package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.function.Supplier;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.selbuvist.EnkelSelbuviststrategi;
import no.kortspill.spill.selbuvist.Selbuvist;
import no.kortspill.spill.selbuvist.Selbuvistregler;
import no.kortspill.spill.selbuvist.Selbuvistvisning;

final class Selbuvistbord implements Romspill {
    private static final Spillregister.Beskrivelse INFO = new Spillregister.Beskrivelse(
            "selbuvist", "Selbuvist", Selbuvist.MINST, Selbuvist.MAKS, true, Selbuvistregler.STANDARD);
    private static final EnkelSelbuviststrategi STRATEGI = new EnkelSelbuviststrategi();
    private Selbuvistregler regler = Selbuvistregler.STANDARD;
    private Selbuvist parti;

    public Spillregister.Beskrivelse beskrivelse() { return INFO; }
    public Selbuvistregler regler() { return regler; }
    public Record sisteTrekk() { return null; }
    public Selbuvistvisning visningFor(PlassId plass) { return parti == null ? null : parti.visningFor(plass); }

    public Status status() {
        if (parti == null) return Status.VENTER;
        return switch (parti.fase()) {
            case MELDING, SPILL -> Status.SPILLER;
            case RUNDE_FERDIG -> Status.RUNDE_FERDIG;
            case FERDIG -> Status.FERDIG;
        };
    }

    public void velgRegler(JsonNode valg) {
        if (valg == null || !valg.isObject() || valg.size() != 3 || !valg.path("runder").isInt()
                || !valg.path("kortPåPanna").isBoolean() || !valg.path("høyesteBudStarter").isBoolean()) {
            throw new IllegalArgumentException("Velg lengde og begge husreglene for Selbuvist.");
        }
        regler = new Selbuvistregler(valg.get("runder").intValue(), valg.get("kortPåPanna").booleanValue(),
                valg.get("høyesteBudStarter").booleanValue());
    }

    public Selbuvistbord nyttBordMedSammeRegler() {
        var nytt = new Selbuvistbord();
        nytt.regler = regler;
        return nytt;
    }

    public void start(List<PlassId> plasser) { parti = Selbuvist.start(plasser, regler); }
    public void nesteRunde() { parti.nesteRunde(); }
    public void avslutt() { parti = null; }
    public void fjernPlass(PlassId plass, PlassId forrige) {
        // Første giver trekkes på nytt for hvert parti.
    }

    public Supplier<Trekk> maskinvalg(PlassId plass) {
        var min = parti.visningFor(plass);
        if (min.kanMelde()) return () -> new Trekk("MELD", List.of(), 0, null, STRATEGI.meld(min));
        if (!min.spillbareKort().isEmpty()) return () -> new Trekk("SPILL", List.of(STRATEGI.spill(min)), 0);
        return null;
    }

    public NyeSteg utfør(PlassId plass, Trekk trekk) {
        if (trekk.posisjon() != 0 || trekk.jokerverdi() != null) {
            throw new IllegalArgumentException("Ugyldig trekk i Selbuvist.");
        }
        if ("MELD".equals(trekk.type()) && trekk.bud() != null && trekk.kort().isEmpty()) {
            parti.meld(plass, trekk.bud());
            return parti.fase() == Selbuvistvisning.Fase.MELDING ? NyeSteg.EGEN_PLASS : NyeSteg.ALLE;
        }
        if ("SPILL".equals(trekk.type()) && trekk.kort().size() == 1 && trekk.bud() == null) {
            parti.spill(plass, trekk.kort().getFirst());
            return NyeSteg.ALLE;
        }
        throw new IllegalArgumentException("Meld antall stikk eller spill ett kort.");
    }
}
