package no.kortspill.spill.idiot;

import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Kortstokk;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.idiot.Idiotvisning.Fase;
import no.kortspill.spill.idiot.Idiotvisning.Valg;

/** Ett parti. Rommet behandler én handling om gangen og sender bare personlige visninger. */
public final class Idiot {
    public static final int MINST = 2;
    public static final int MAKS = 5;

    public boolean ferdig() { return fase == Fase.FERDIG; }
    public PlassId giver() { return giver; }

    private final List<PlassId> plasser;
    private final PlassId giver;
    private final Idiotregler regler;
    private final Map<PlassId, Idiotspiller> spillere = new LinkedHashMap<>();
    private final Deque<Kort> trekkbunke;
    private final List<Kort> kastebunke = new ArrayList<>();
    private final List<Kort> uteAvSpill = new ArrayList<>();
    private final List<PlassId> plasseringer = new ArrayList<>();
    private Fase fase;
    private PlassId påTur;
    private boolean måSpilleVidere;

    /** Oppgi plassene i rekkefølge med klokken. */
    public static Idiot start(List<PlassId> plasser, Idiotregler regler) {
        kontrollerPlasser(plasser);
        var giver = plasser.get(new SecureRandom().nextInt(plasser.size()));
        return new Idiot(plasser, giver, regler, stokketKortstokk());
    }

    public Idiot nyttParti(Idiotregler nyeRegler) {
        return nyttParti(plasser, nyeRegler);
    }

    public Idiot nyttParti(List<PlassId> nyePlasser, Idiotregler nyeRegler) {
        if (fase != Fase.FERDIG) {
            throw new IllegalStateException("Partiet er ikke ferdig");
        }
        kontrollerPlasser(nyePlasser);
        if (nyePlasser.size() < plasser.size() || !nyePlasser.subList(0, plasser.size()).equals(plasser)) {
            throw new IllegalArgumentException("Nye plasser legges til etter de eksisterende.");
        }
        return startEtter(nyePlasser, giver, nyeRegler);
    }

    public static Idiot startEtter(List<PlassId> plasser, PlassId forrigeGiver, Idiotregler regler) {
        kontrollerPlasser(plasser);
        int indeks = plasser.indexOf(forrigeGiver);
        if (indeks < 0) throw new IllegalArgumentException("Forrige giver mangler ved bordet.");
        return new Idiot(plasser, plasser.get((indeks + 1) % plasser.size()), regler, stokketKortstokk());
    }

    private static List<Kort> stokketKortstokk() {
        var stokk = new Kortstokk();
        stokk.stokk();
        return stokk.delUt(52);
    }

    private static void kontrollerPlasser(List<PlassId> plasser) {
        if (plasser.size() < MINST || plasser.size() > MAKS || new HashSet<>(plasser).size() != plasser.size()) {
            throw new IllegalArgumentException("Idiot krever 2–5 forskjellige plasser");
        }
    }

    // Testene kan gi en fast utdeling uten å endre tilfeldigheten i vanlige partier.
    Idiot(List<PlassId> plasser, PlassId giver, Idiotregler regler, List<Kort> kort) {
        kontrollerPlasser(plasser);
        this.plasser = List.copyOf(plasser);
        this.giver = Objects.requireNonNull(giver, "Velg en giver");
        this.regler = Objects.requireNonNull(regler, "Velg regler for partiet");
        if (!plasser.contains(giver)) {
            throw new IllegalArgumentException("Giveren må ha en plass ved bordet");
        }
        trekkbunke = new ArrayDeque<>(kort);
        for (var plass : plasser) {
            spillere.put(plass, new Idiotspiller());
        }
        var mottaker = neste(giver);
        for (int omgang = 1; omgang <= 9; omgang++) {
            for (int i = 0; i < plasser.size(); i++) {
                spillere.get(mottaker).motta(omgang, trekkbunke.removeFirst());
                mottaker = neste(mottaker);
            }
        }
        fase = Fase.KORTBYTTE;
        if (!regler.kortbytte()) {
            spillere.values().forEach(spiller -> spiller.klar = true);
            begynnSpillet();
        }
    }

    private PlassId neste(PlassId plass) {
        return plasser.get((plasser.indexOf(plass) + 1) % plasser.size());
    }

    private Idiotspiller spiller(PlassId plass) {
        var spiller = spillere.get(plass);
        if (spiller == null) {
            throw new IllegalArgumentException("Plassen er ikke med i partiet");
        }
        return spiller;
    }

    public Idiotvisning visningFor(PlassId plass) {
        var spiller = spiller(plass);
        var bord = plasser.stream().map(id -> spillere.get(id).visning(id)).toList();
        return new Idiotvisning(plass, giver, fase, påTur, Idiotregler.VERSJON, regler, bord,
                spiller.hånd(), trekkbunke.size(), kastebunke.size(),
                kastebunke.isEmpty() ? null : kastebunke.getLast(), likePåRad(),
                List.copyOf(plasseringer), valgFor(plass));
    }

    private Valg valgFor(PlassId plass) {
        var spiller = spiller(plass);
        if (fase == Fase.KORTBYTTE && !spiller.klar) {
            return Valg.KORTBYTTE;
        }
        if (!plass.equals(påTur)) {
            return Valg.INGEN;
        }
        var synlige = spiller.synligeUtspillskort(trekkbunke.isEmpty());
        var spillbare = synlige.stream().filter(this::passer).map(Kort::id).toList();
        List<Integer> kanSnu = synlige.isEmpty() ? spiller.skjultePosisjoner() : List.of();
        boolean ingenUtspill = spillbare.isEmpty() && kanSnu.isEmpty();
        boolean kanTaInn = !måSpilleVidere && !kastebunke.isEmpty()
                && (regler.frivilligOpptak() || ingenUtspill);
        List<UUID> bordkortTilOpptak = kanTaInn && trekkbunke.isEmpty() && spiller.hånd().isEmpty()
                ? synlige.stream().filter(k -> !passer(k)).map(Kort::id).toList() : List.of();
        return new Valg(false, false, spillbare, bordkortTilOpptak, kanSnu,
                !måSpilleVidere && regler.sjanse() && !trekkbunke.isEmpty(), kanTaInn, måSpilleVidere);
    }

    public void bytt(PlassId plass, UUID håndkort, int åpenPosisjon) {
        if (!valgFor(plass).kanBytte()) {
            throw new IllegalArgumentException("Du kan ikke bytte kort nå");
        }
        spiller(plass).bytt(håndkort, åpenPosisjon);
    }

    public void flyttBordkort(PlassId plass, UUID kort, int til) {
        if (!valgFor(plass).kanBytte()) {
            throw new IllegalArgumentException("Du kan ikke flytte bordkort nå");
        }
        spiller(plass).flyttBordkort(kort, til);
    }

    public void meldKlar(PlassId plass) {
        if (!valgFor(plass).kanMeldeKlar()) {
            throw new IllegalArgumentException("Du kan ikke melde deg klar nå");
        }
        spiller(plass).klar = true;
        if (spillere.values().stream().allMatch(spiller -> spiller.klar)) {
            begynnSpillet();
        }
    }

    private void begynnSpillet() {
        fase = Fase.SPILL;
        påTur = neste(giver);
    }

    public void spill(PlassId plass, List<UUID> valgteKort) {
        var valg = valgFor(plass);
        if (valgteKort.isEmpty() || new HashSet<>(valgteKort).size() != valgteKort.size()
                || !(valg.spillbareKort().containsAll(valgteKort) || valg.bordkortTilOpptak().containsAll(valgteKort))) {
            throw new IllegalArgumentException("Velg ett eller flere spillbare kort uten gjentakelser");
        }
        var spiller = spiller(plass);
        var kort = spiller.synligeUtspillskort(trekkbunke.isEmpty()).stream()
                .filter(k -> valgteKort.contains(k.id())).toList();
        if (kort.stream().anyMatch(k -> k.verdi() != kort.getFirst().verdi())) {
            throw new IllegalArgumentException("Kortene må ha samme verdi");
        }
        spiller.leggUt(kort);
        leggPåBunken(kort);
    }

    public Kort taSjansen(PlassId plass) {
        if (!valgFor(plass).kanSjanse()) {
            throw new IllegalArgumentException("Du kan ikke sjanse nå");
        }
        return spillUsett(trekkbunke.removeFirst());
    }

    public Kort snu(PlassId plass, int posisjon) {
        if (!valgFor(plass).kanSnu().contains(posisjon)) {
            throw new IllegalArgumentException("Du kan ikke snu det kortet nå");
        }
        return spillUsett(spiller(plass).snu(posisjon));
    }

    private Kort spillUsett(Kort kort) {
        leggPåBunken(List.of(kort));
        return kort;
    }

    private boolean passer(Kort kort) {
        return regler.passer(kort.verdi(), kastebunke.isEmpty() ? null : kastebunke.getLast().verdi());
    }

    public void taInn(PlassId plass) {
        if (!valgFor(plass).kanTaInn()) {
            throw new IllegalArgumentException("Du kan ikke ta inn bunken nå");
        }
        taInnBunken();
    }

    private void taInnBunken() {
        spiller(påTur).taInn(kastebunke);
        kastebunke.clear();
        giTurenVidere();
    }

    private void leggPåBunken(List<Kort> kort) {
        boolean passer = passer(kort.getFirst());
        kastebunke.addAll(kort);
        if (!passer) {
            taInnBunken();
            return;
        }
        var spiller = spiller(påTur);
        var verdi = kort.getLast().verdi();
        boolean fjernet = verdi == Verdi.TI || (regler.fireLike() && likePåRad() == 4);
        if (fjernet) {
            uteAvSpill.addAll(kastebunke);
            kastebunke.clear();
        }
        måSpilleVidere = !fjernet && verdi == Verdi.TO && regler.spillViderePåToer()
                && !spiller.hånd().isEmpty();
        if (måSpilleVidere) return;

        spiller.fyllOppFra(trekkbunke);
        if (spiller.ferdig()) {
            plasseringer.add(påTur);
        }
        if (!fjernet || spiller.ferdig()) {
            giTurenVidere();
        }
    }

    private int likePåRad() {
        int antall = 0;
        for (var kort : kastebunke.reversed()) {
            if (kort.verdi() != kastebunke.getLast().verdi()) {
                break;
            }
            antall++;
        }
        return antall;
    }

    private void giTurenVidere() {
        do {
            påTur = neste(påTur);
        } while (spiller(påTur).ferdig());
        if (plasseringer.size() == plasser.size() - 1) {
            plasseringer.add(påTur);
            påTur = null;
            fase = Fase.FERDIG;
        }
    }

    // Intern kontroll av kortfordelingen. Må aldri sendes til en spiller.
    List<Kort> alleKort() {
        var alle = new ArrayList<>(trekkbunke);
        alle.addAll(kastebunke);
        alle.addAll(uteAvSpill);
        spillere.values().forEach(spiller -> spiller.samleInn(alle));
        return List.copyOf(alle);
    }
}
