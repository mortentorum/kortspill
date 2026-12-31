package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.function.Supplier;
import no.kortspill.kort.Kort;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.idiot.EnkelIdiotstrategi;
import no.kortspill.spill.idiot.Idiot;
import no.kortspill.spill.idiot.Idiotregler;
import no.kortspill.spill.idiot.Idiotvisning;

import static no.kortspill.spill.idiot.Idiotvisning.Fase.*;

/** Oversetter mellom rommet og spillmotoren for Idiot. */
final class Idiotbord implements Romspill {
    private static final Spillregister.Beskrivelse INFO = new Spillregister.Beskrivelse(
            "idiot", "Idiot", Idiot.MINST, Idiot.MAKS, true, Idiotregler.STANDARD);
    record SisteTrekk(PlassId plass, String type, List<String> kort, boolean tokInn, boolean fjernet) {}

    private static final EnkelIdiotstrategi STRATEGI = new EnkelIdiotstrategi();
    private Idiotregler regler = Idiotregler.STANDARD;
    private Idiot parti;
    private PlassId forrigeGiver;
    private SisteTrekk sisteTrekk;

    public Spillregister.Beskrivelse beskrivelse() { return INFO; }
    public Idiotregler regler() { return regler; }
    public SisteTrekk sisteTrekk() { return sisteTrekk; }
    public Idiotvisning visningFor(PlassId plass) { return parti == null ? null : parti.visningFor(plass); }

    public Status status() {
        if (parti == null) return Status.VENTER;
        return parti.ferdig() ? Status.FERDIG : Status.SPILLER;
    }

    public void velgRegler(JsonNode valg) {
        regler = regler(valg);
    }

    public Idiotbord nyttBordMedSammeRegler() {
        var nytt = new Idiotbord();
        nytt.regler = regler;
        return nytt;
    }

    static Idiotregler regler(JsonNode valg) {
        if (valg == null || !valg.isObject() || valg.size() != 5 || !valg.path("kortbytte").isBoolean()
                || !valg.path("sjanse").isBoolean() || !valg.path("frivilligOpptak").isBoolean()
                || !valg.path("fireLike").isBoolean() || !valg.path("spillViderePåToer").isBoolean()) {
            throw new IllegalArgumentException("Velg av eller på for alle husreglene.");
        }
        return new Idiotregler(valg.get("kortbytte").asBoolean(), valg.get("sjanse").asBoolean(),
                valg.get("frivilligOpptak").asBoolean(), valg.get("fireLike").asBoolean(),
                valg.get("spillViderePåToer").asBoolean());
    }

    public void start(List<PlassId> plasser) {
        if (forrigeGiver != null) parti = Idiot.startEtter(plasser, forrigeGiver, regler);
        else parti = parti == null ? Idiot.start(plasser, regler) : parti.nyttParti(plasser, regler);
        forrigeGiver = null;
        sisteTrekk = null;
    }

    public void avslutt() {
        forrigeGiver = parti.giver();
        parti = null;
        sisteTrekk = null;
    }

    public void fjernPlass(PlassId plass, PlassId forrige) {
        if (plass.equals(forrigeGiver)) forrigeGiver = forrige;
    }

    public Supplier<Trekk> maskinvalg(PlassId plass) {
        var min = parti.visningFor(plass);
        if (!min.valg().kanMeldeKlar() && !plass.equals(min.påTur())) return null;
        return () -> {
            var trekk = STRATEGI.velg(min);
            return new Trekk(trekk.type().name(), trekk.kort(), trekk.posisjon());
        };
    }

    public NyeSteg utfør(PlassId plass, Trekk trekk) {
        var før = parti.visningFor(plass);
        var kort = trekk.kort();
        if (kort.size() > 4) throw new IllegalArgumentException("Velg høyst fire kort.");
        int posisjon = trekk.posisjon();
        List<String> vist = List.of();
        switch (trekk.type()) {
            case "BYTT" -> {
                if (kort.size() != 1) throw new IllegalArgumentException("Velg ett håndkort.");
                parti.bytt(plass, kort.getFirst(), posisjon);
            }
            case "FLYTT_BORDKORT" -> {
                if (kort.size() != 1) throw new IllegalArgumentException("Velg ett bordkort.");
                parti.flyttBordkort(plass, kort.getFirst(), posisjon);
            }
            case "KLAR" -> parti.meldKlar(plass);
            case "SPILL" -> {
                parti.spill(plass, kort);
                vist = før.egneSynligeKort().stream().filter(k -> kort.contains(k.id()))
                        .map(Kort::toString).toList();
            }
            case "SNU" -> vist = List.of(parti.snu(plass, posisjon).toString());
            case "SJANSE" -> vist = List.of(parti.taSjansen(plass).toString());
            case "TA_INN" -> parti.taInn(plass);
            default -> throw new IllegalArgumentException("Ukjent trekk.");
        }
        var etter = parti.visningFor(plass);
        // Samtidig kortbytte er uavhengig. Et nytt utspill, også en ekstratur, får nye nøkler.
        if (før.fase() == SPILL) {
            // Etter en toer kan vanlig påfyll også gi flere håndkort enn før trekket.
            boolean tokInn = !før.valg().måSpilleVidere() && etter.hånd().size() > før.hånd().size();
            sisteTrekk = new SisteTrekk(plass, trekk.type(), vist, tokInn,
                    !tokInn && etter.antallIKastebunken() == 0);
        }
        return etter.fase() == KORTBYTTE ? NyeSteg.EGEN_PLASS : NyeSteg.ALLE;
    }
}
