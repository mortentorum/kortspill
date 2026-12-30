package no.kortspill.spill.boms;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Kortstokk;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.boms.Bomsvisning.*;

import static no.kortspill.spill.boms.Bomsrolle.*;
import static no.kortspill.spill.boms.Bomsvisning.Fase.*;

/** Ett parti med faste plasser i rekkefølge med klokken. */
public final class Boms {
    public static final int MINST = 2;
    public static final int MAKS = 5;

    private final List<PlassId> plasser;
    private final Bomsregler regler;
    private final Map<PlassId, Map<Bomsrolle, Integer>> resultat = new HashMap<>();
    private final Map<PlassId, Bomsrolle> roller = new HashMap<>();
    private final Map<PlassId, List<Kort>> hender = new LinkedHashMap<>();
    private record ValgtBytte(PlassId mottaker, List<Kort> kort) {}
    private final Map<PlassId, ValgtBytte> valgteBytter = new HashMap<>();
    private final Map<PlassId, Integer> plasseringer = new HashMap<>();
    private final Set<PlassId> passet = new HashSet<>();
    private final List<Kort> lagtTilSide = new ArrayList<>();
    private final List<Kort> bunke = new ArrayList<>();
    private int runde;
    private Fase fase;
    private PlassId giver;
    private PlassId påTur;
    private PlassId automatiskBoms;
    private Utspill sisteUtspill;

    public static Boms start(List<PlassId> plasser, Bomsregler regler) {
        kontrollerPlasser(plasser);
        var giver = plasser.get(new SecureRandom().nextInt(plasser.size()));
        return new Boms(plasser, giver, regler, stokket(regler));
    }

    private static List<Kort> stokket(Bomsregler regler) {
        var stokk = new Kortstokk(1, regler.jokere());
        stokk.stokk();
        return stokk.delUt(stokk.antallIgjen());
    }

    private static void kontrollerPlasser(List<PlassId> plasser) {
        if (plasser.size() < MINST || plasser.size() > MAKS || new HashSet<>(plasser).size() != plasser.size()) {
            throw new IllegalArgumentException("Boms krever 2–5 forskjellige plasser.");
        }
    }

    // Faste utdelinger i tester, tilfeldig giver og stokk ved vanlig spill.
    Boms(List<PlassId> plasser, PlassId giver, Bomsregler regler, List<Kort> kort) {
        kontrollerPlasser(plasser);
        this.plasser = List.copyOf(plasser);
        this.regler = Objects.requireNonNull(regler);
        if (!plasser.contains(giver)) throw new IllegalArgumentException("Giveren må ha en plass ved bordet.");
        for (var plass : plasser) {
            resultat.put(plass, new EnumMap<>(Bomsrolle.class));
            hender.put(plass, new ArrayList<>());
        }
        delUt(giver, kort);
    }

    public Fase fase() { return fase; }

    public void nesteRunde() {
        nesteRunde(stokket(regler));
    }

    void nesteRunde(List<Kort> kort) {
        if (fase != RUNDE_FERDIG) throw new IllegalStateException("Spill ferdig runden først.");
        delUt(plassMedRolle(BOMS), kort);
    }

    private void delUt(PlassId nyGiver, List<Kort> kort) {
        if (kort.size() != 52 + regler.jokere() || kort.stream().map(Kort::id).distinct().count() != kort.size()) {
            throw new IllegalArgumentException("Utdelingen krever én fullstendig kortstokk med valgt antall jokere.");
        }
        runde++;
        giver = nyGiver;
        hender.values().forEach(List::clear);
        passet.clear();
        plasseringer.clear();
        bunke.clear();
        lagtTilSide.clear();
        automatiskBoms = null;
        sisteUtspill = null;
        int antall = regler.trettenKort() && plasser.size() <= 3 ? 13 * plasser.size() : kort.size();
        int første = plasser.indexOf(giver) + 1;
        for (int i = 0; i < antall; i++) {
            hender.get(plasser.get((første + i) % plasser.size())).add(kort.get(i));
        }
        lagtTilSide.addAll(kort.subList(antall, kort.size()));
        fase = runde == 1 ? SPILL : KORTBYTTE;
        påTur = runde == 1 ? plasser.get(første % plasser.size()) : null;
    }

    private PlassId plassMedRolle(Bomsrolle rolle) {
        return plasser.stream().filter(p -> roller.get(p) == rolle).findFirst().orElseThrow();
    }

    private boolean venterPåBytte(PlassId plass) {
        return fase == KORTBYTTE && roller.get(plass) != NØYTRAL && !valgteBytter.containsKey(plass);
    }

    private Bytte bytteFor(PlassId plass) {
        if (!venterPåBytte(plass)) return null;
        var rolle = roller.get(plass);
        var motpart = switch (rolle) {
            case PRESIDENT -> BOMS;
            case BOMS -> PRESIDENT;
            case VISEPRESIDENT -> VISEBOMS;
            case VISEBOMS -> VISEPRESIDENT;
            case NØYTRAL -> throw new IllegalStateException("Nøytral bytter ingen kort.");
        };
        int antall = rolle.antallÅBytte();
        return new Bytte(plassMedRolle(motpart), antall, rolle == BOMS || rolle == VISEBOMS
                ? Bomsregler.høyesteVanlige(hender.get(plass), antall) : List.of());
    }

    public void utfør(PlassId plass, Bomstrekk trekk) {
        if (!hender.containsKey(plass)) throw new IllegalArgumentException("Ukjent plass.");
        if (trekk instanceof Bomstrekk.Bytt bytte) {
            bytt(plass, bytte.kort());
            return;
        }
        if (fase != SPILL || !plass.equals(påTur)) throw new IllegalArgumentException("Vent på tur.");
        if (trekk instanceof Bomstrekk.Spill spill) {
            spill(plass, spill);
        } else if (trekk instanceof Bomstrekk.Pass) {
            if (bunke.isEmpty()) throw new IllegalArgumentException("Du kan ikke passe på tomt bord.");
            passet.add(plass);
            gåVidere(plass, false);
        } else throw new IllegalArgumentException("Velg et trekk.");
    }

    private List<Kort> finnKort(PlassId plass, List<UUID> valg) {
        var kort = hender.get(plass).stream().filter(k -> valg.contains(k.id())).toList();
        if (kort.isEmpty() || kort.size() != valg.size()) {
            throw new IllegalArgumentException("Velg forskjellige kort fra egen hånd.");
        }
        return kort;
    }

    private void bytt(PlassId plass, List<UUID> valg) {
        var bytte = bytteFor(plass);
        if (bytte == null) throw new IllegalArgumentException("Du skal ikke bytte flere kort.");
        if (valg.size() != bytte.antall()) throw new IllegalArgumentException("Feil antall kort til bytte.");
        var kort = finnKort(plass, valg);
        if (!bytte.pålagt().isEmpty() && !Bomsregler.høyesteVanlige(kort, kort.size()).equals(bytte.pålagt())) {
            throw new IllegalArgumentException("Gi fra deg de høyeste vanlige kortene.");
        }
        // Lagre valget uten å endre noen hånd før begge sider av alle bytter er klare.
        valgteBytter.put(plass, new ValgtBytte(bytte.mottaker(), kort));
        if (plasser.stream().anyMatch(this::venterPåBytte)) return;
        valgteBytter.forEach((fra, valgt) -> hender.get(fra).removeAll(valgt.kort()));
        valgteBytter.values().forEach(valgt -> hender.get(valgt.mottaker()).addAll(valgt.kort()));
        valgteBytter.clear();
        fase = SPILL;
        påTur = giver;
    }

    private Utspill topp() { return bunke.isEmpty() ? null : sisteUtspill; }

    private void spill(PlassId plass, Bomstrekk.Spill valg) {
        var kort = finnKort(plass, valg.kort());
        var verdi = Bomsregler.verdi(kort, valg.jokerverdi());
        var hånd = hender.get(plass);
        if (!Bomsregler.utspill(hånd, topp()).contains(new Valg(verdi, kort.size()))) {
            throw new IllegalArgumentException("Sjekk antall kort og verdi mot forrige utspill.");
        }
        boolean tomtBord = bunke.isEmpty();
        int like = kort.size();
        if (!tomtBord && topp().verdi() == verdi) like += topp().likePåRad();
        sisteUtspill = new Utspill(plass, kort, verdi, like);
        hånd.removeAll(kort);
        bunke.addAll(kort);

        boolean kløverTre = verdi == null;
        boolean tap = kløverTre && tomtBord || hånd.size() == 1 && Bomsregler.kløverTre(hånd.getFirst());
        if (tap) {
            automatiskBoms = plass;
            plasseringer.put(plass, plasser.size());
            lagtTilSide.addAll(hånd);
            hånd.clear();
        } else if (hånd.isEmpty()) {
            plasseringer.put(plass, nestePlassering());
        }
        if (plasseringer.size() == plasser.size() - 1) {
            avsluttRunde();
            return;
        }
        gåVidere(plass, tap || kløverTre || regler.utslag(verdi, like));
    }

    private int nestePlassering() {
        return plasseringer.size() + (automatiskBoms == null ? 1 : 0);
    }

    private PlassId nesteEtter(PlassId plass) {
        int indeks = plasser.indexOf(plass);
        for (int i = 1; i <= plasser.size(); i++) {
            var neste = plasser.get((indeks + i) % plasser.size());
            if (!plasseringer.containsKey(neste) && !passet.contains(neste)) return neste;
        }
        return null;
    }

    private void gåVidere(PlassId fra, boolean utslag) {
        var sist = sisteUtspill.plass();
        var neste = nesteEtter(fra);
        // Er siste utspiller ferdig, kan alle gjenværende spillere ha passet.
        if (!utslag && neste != null && !neste.equals(sist)) {
            påTur = neste;
            return;
        }
        fjernBunken();
        påTur = plasseringer.containsKey(sist) ? nesteEtter(sist) : sist;
    }

    private void fjernBunken() {
        lagtTilSide.addAll(bunke);
        bunke.clear();
        passet.clear();
    }

    private void avsluttRunde() {
        var siste = plasser.stream().filter(p -> !plasseringer.containsKey(p)).findFirst().orElseThrow();
        plasseringer.put(siste, nestePlassering());
        for (var plass : plasser) {
            var rolle = Bomsrolle.fraPlassering(plasseringer.get(plass), plasser.size());
            roller.put(plass, rolle);
            if (rolle != NØYTRAL) resultat.get(plass).merge(rolle, 1, Integer::sum);
        }
        fjernBunken();
        fase = RUNDE_FERDIG;
        påTur = null;
    }

    public Bomsvisning visningFor(PlassId plass) {
        if (!hender.containsKey(plass)) throw new IllegalArgumentException("Ukjent plass.");
        var rundtBordet = plasser.stream().map(p -> new Plass(p, hender.get(p).size(), passet.contains(p),
                venterPåBytte(p), plasseringer.get(p), roller.get(p), Map.copyOf(resultat.get(p)))).toList();
        var hånd = List.copyOf(hender.get(plass));
        return new Bomsvisning(plass, giver, påTur, fase, runde, Bomsregler.VERSJON, regler, rundtBordet,
                hånd, topp(), sisteUtspill, automatiskBoms, bytteFor(plass),
                plass.equals(påTur) ? Bomsregler.utspill(hånd, topp()) : List.of());
    }

    // Testene teller også kort som aldri ble delt ut. Dette er ikke en spillervisning.
    List<Kort> alleKort() {
        var kort = new ArrayList<>(lagtTilSide);
        kort.addAll(bunke);
        hender.values().forEach(kort::addAll);
        return List.copyOf(kort);
    }
}
