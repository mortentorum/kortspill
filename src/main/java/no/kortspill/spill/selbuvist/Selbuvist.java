package no.kortspill.spill.selbuvist;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Kortstokk;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.selbuvist.Selbuvistvisning.*;

import static no.kortspill.spill.selbuvist.Selbuvistvisning.Fase.*;

public final class Selbuvist {
    public static final int MINST = 2;
    public static final int MAKS = 5;

    private static final class Spiller {
        final List<Kort> hånd = new ArrayList<>();
        final List<Resultat> resultater = new ArrayList<>();
        Integer bud;
        int tatt;
        int sum;
    }

    private final List<PlassId> plasser;
    private final Map<PlassId, Spiller> spillere = new HashMap<>();
    private final Selbuvistregler regler;
    private final Kortstokk stokk;
    private final List<Utspill> stikk = new ArrayList<>();
    private List<Utspill> sisteStikk;
    private PlassId sisteVinner;
    private List<PlassId> vinnere = List.of();
    private int giver;
    private int runde;
    private Kort trumfkort;
    private PlassId påTur;
    private Fase fase;

    public static Selbuvist start(List<PlassId> plasser, Selbuvistregler regler) {
        return new Selbuvist(plasser, regler, new SecureRandom().nextInt(Math.max(1, plasser.size())), new Kortstokk());
    }

    Selbuvist(List<PlassId> plasser, Selbuvistregler regler, int giver, Kortstokk stokk) {
        if (plasser.size() < MINST || plasser.size() > MAKS || new HashSet<>(plasser).size() != plasser.size()) {
            throw new IllegalArgumentException("Selbuvist krever 2–5 forskjellige plasser.");
        }
        this.plasser = List.copyOf(plasser);
        this.regler = regler;
        this.giver = giver;
        this.stokk = stokk;
        plasser.forEach(id -> spillere.put(id, new Spiller()));
        delUt();
    }

    public Fase fase() { return fase; }

    public void nesteRunde() {
        if (fase != RUNDE_FERDIG) throw new IllegalArgumentException("Kan ikke starte neste runde nå.");
        giver = (giver + 1) % plasser.size();
        delUt();
    }

    private PlassId etterGiver(int nummer) {
        return plasser.get((giver + nummer) % plasser.size());
    }

    private void delUt() {
        runde++;
        fase = MELDING;
        sisteStikk = List.of();
        sisteVinner = null;
        stokk.stokk();
        for (var spiller : spillere.values()) {
            spiller.bud = null;
            spiller.tatt = 0;
        }
        for (int i = 0; i < regler.kortPerSpiller(runde); i++) {
            for (int n = 1; n <= plasser.size(); n++) {
                spillere.get(etterGiver(n)).hånd.add(stokk.delUt());
            }
        }
        trumfkort = stokk.delUt();
        spillere.values().forEach(s -> s.hånd.sort(Comparator.comparing(Kort::sort).thenComparing(Kort::verdi)));
    }

    public void meld(PlassId plass, int bud) {
        var spiller = spiller(plass);
        if (fase != MELDING || spiller.bud != null) throw new IllegalArgumentException("Du kan ikke melde nå.");
        if (bud < 0 || bud > spiller.hånd.size()) {
            throw new IllegalArgumentException("Meld mellom 0 og " + spiller.hånd.size() + " stikk.");
        }
        spiller.bud = bud;
        if (spillere.values().stream().anyMatch(s -> s.bud == null)) return;

        fase = SPILL;
        påTur = etterGiver(1);
        if (regler.høyesteBudStarter()) {
            // Bare et høyere bud slår den som fikk kort først.
            for (int n = 2; n <= plasser.size(); n++) {
                var neste = etterGiver(n);
                if (spillere.get(neste).bud > spillere.get(påTur).bud) påTur = neste;
            }
        }
    }

    private List<Kort> lovligeKort(PlassId plass) {
        if (!plass.equals(påTur)) return List.of();
        var hånd = spillere.get(plass).hånd;
        if (stikk.isEmpty()) return hånd;
        var sort = stikk.getFirst().kort().sort();
        var sammeSort = hånd.stream().filter(k -> k.sort() == sort).toList();
        return sammeSort.isEmpty() ? hånd : sammeSort;
    }

    public void spill(PlassId plass, UUID kortId) {
        if (!plass.equals(påTur)) throw new IllegalArgumentException("Det er ikke din tur.");
        var kort = lovligeKort(plass).stream().filter(k -> k.id().equals(kortId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Velg et kort på hånden og følg sort hvis du kan."));
        spillere.get(plass).hånd.remove(kort);
        stikk.add(new Utspill(plass, kort));
        if (stikk.size() < plasser.size()) {
            påTur = plasser.get((plasser.indexOf(plass) + 1) % plasser.size());
            return;
        }

        var sort = stikk.getFirst().kort().sort();
        sisteVinner = stikk.stream().max(Comparator.comparingInt(
                u -> Selbuvistregler.styrke(u.kort(), sort, trumfkort.sort()))).orElseThrow().plass();
        spillere.get(sisteVinner).tatt++;
        sisteStikk = List.copyOf(stikk);
        stikk.clear();
        påTur = sisteVinner;
        if (spillere.get(plass).hånd.isEmpty()) avsluttRunde();
    }

    private void avsluttRunde() {
        påTur = null;
        for (var s : spillere.values()) {
            int poeng = s.bud == s.tatt ? 10 + s.tatt : 0;
            s.resultater.add(new Resultat(s.bud, s.tatt, poeng));
            s.sum += poeng;
        }
        fase = runde == regler.runder() ? FERDIG : RUNDE_FERDIG;
        if (fase == FERDIG) {
            int best = spillere.values().stream().mapToInt(s -> s.sum).max().orElseThrow();
            vinnere = plasser.stream().filter(id -> spillere.get(id).sum == best).toList();
        }
    }

    private Spiller spiller(PlassId plass) {
        var spiller = spillere.get(plass);
        if (spiller == null) throw new IllegalArgumentException("Ukjent plass.");
        return spiller;
    }

    public Selbuvistvisning visningFor(PlassId plass) {
        var meg = spiller(plass);
        boolean påPanna = fase == MELDING && regler.påPanna(runde);
        var synlige = plasser.stream().map(id -> {
            var s = spillere.get(id);
            boolean egen = id.equals(plass);
            return new Plass(id, egen || fase != MELDING ? s.bud : null, s.tatt,
                    påPanna && !egen ? s.hånd.getFirst() : null, List.copyOf(s.resultater), s.sum);
        }).toList();
        return new Selbuvistvisning(plass, plasser.get(giver), påTur, fase, runde, regler.kortPerSpiller(runde),
                Selbuvistregler.VERSJON, regler, trumfkort, påPanna, synlige,
                påPanna ? List.of() : List.copyOf(meg.hånd), lovligeKort(plass).stream().map(Kort::id).toList(),
                List.copyOf(stikk), sisteStikk, sisteVinner, vinnere);
    }
}
