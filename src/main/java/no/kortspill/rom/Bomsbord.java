package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.function.Supplier;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.boms.Boms;
import no.kortspill.spill.boms.Bomsregler;
import no.kortspill.spill.boms.Bomstrekk;
import no.kortspill.spill.boms.Bomsvisning;
import no.kortspill.spill.boms.EnkelBomsstrategi;

/** Boms beholder plasser og regelvalg mellom rundene i et parti. */
final class Bomsbord implements Romspill {
    private static final Spillregister.Beskrivelse INFO = new Spillregister.Beskrivelse(
            "boms", "Boms", Boms.MINST, Boms.MAKS, true, Bomsregler.STANDARD);
    private static final EnkelBomsstrategi STRATEGI = new EnkelBomsstrategi();
    record SisteTrekk(PlassId plass, String type) {}

    private Bomsregler regler = Bomsregler.STANDARD;
    private Boms parti;
    private SisteTrekk sisteTrekk;

    public Spillregister.Beskrivelse beskrivelse() { return INFO; }
    public Bomsregler regler() { return regler; }
    public SisteTrekk sisteTrekk() { return sisteTrekk; }
    public Bomsvisning visningFor(PlassId plass) { return parti == null ? null : parti.visningFor(plass); }

    public Status status() {
        if (parti == null) return Status.VENTER;
        return parti.fase() == Bomsvisning.Fase.RUNDE_FERDIG ? Status.RUNDE_FERDIG : Status.SPILLER;
    }

    public void velgRegler(JsonNode valg) {
        if (valg == null || !valg.isObject() || valg.size() != 3 || !valg.path("jokere").isInt()
                || !valg.path("trettenKort").isBoolean() || !valg.path("treTreere").isBoolean()) {
            throw new IllegalArgumentException("Velg antall jokere og begge husreglene for Boms.");
        }
        regler = new Bomsregler(valg.get("jokere").intValue(), valg.get("trettenKort").booleanValue(),
                valg.get("treTreere").booleanValue());
    }

    public Bomsbord nyttBordMedSammeRegler() {
        var nytt = new Bomsbord();
        nytt.regler = regler;
        return nytt;
    }

    public void start(List<PlassId> plasser) {
        parti = Boms.start(plasser, regler);
        sisteTrekk = null;
    }

    public void nesteRunde() {
        parti.nesteRunde();
        sisteTrekk = null;
    }

    public void avslutt() {
        parti = null;
        sisteTrekk = null;
    }

    public void fjernPlass(PlassId plass, PlassId forrige) {
        // Nytt parti trekker alltid en ny giver blant de gjenværende plassene.
    }

    public Supplier<Trekk> maskinvalg(PlassId plass) {
        var min = parti.visningFor(plass);
        if (min.bytte() == null && !plass.equals(min.påTur())) return null;
        return () -> switch (STRATEGI.velg(min)) {
            case Bomstrekk.Bytt b -> new Trekk("BYTT", b.kort(), 0);
            case Bomstrekk.Spill s -> new Trekk("SPILL", s.kort(), 0, s.jokerverdi());
            case Bomstrekk.Pass p -> new Trekk("PASS", List.of(), 0);
        };
    }

    public NyeSteg utfør(PlassId plass, Trekk trekk) {
        if (trekk.kort().size() > 4 || trekk.posisjon() != 0
                || trekk.jokerverdi() != null && !"SPILL".equals(trekk.type())) {
            throw new IllegalArgumentException("Ugyldig trekk i Boms.");
        }
        var valg = switch (trekk.type()) {
            case "BYTT" -> new Bomstrekk.Bytt(trekk.kort());
            case "SPILL" -> new Bomstrekk.Spill(trekk.kort(), trekk.jokerverdi());
            case "PASS" -> {
                if (!trekk.kort().isEmpty()) throw new IllegalArgumentException("Pass uten å legge kort.");
                yield new Bomstrekk.Pass();
            }
            default -> throw new IllegalArgumentException("Ukjent trekk i Boms.");
        };
        parti.utfør(plass, valg);
        if (!(valg instanceof Bomstrekk.Bytt)) sisteTrekk = new SisteTrekk(plass, trekk.type());
        return parti.fase() == Bomsvisning.Fase.KORTBYTTE ? NyeSteg.EGEN_PLASS : NyeSteg.ALLE;
    }
}
