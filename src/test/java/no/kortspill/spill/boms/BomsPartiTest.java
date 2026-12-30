package no.kortspill.spill.boms;

import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Testkort;
import no.kortspill.spill.PlassId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static no.kortspill.kort.Verdi.*;
import static no.kortspill.spill.boms.Bomsrolle.*;
import static no.kortspill.spill.boms.Bomsvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class BomsPartiTest {
    private final Bomsstrategi strategi = new EnkelBomsstrategi();

    private final PlassId kari = new PlassId(new UUID(0, 1));
    private final PlassId ola = new PlassId(new UUID(0, 2));

    @Test
    void maskinenVelgerJokerverdiEllerPassPåEnToer() {
        for (int jokere = 0; jokere <= 1; jokere++) {
            var stokk = BomsTest.stokk(jokere, "2", "4 4 4 4 5 5 5 5 6 6 6 6 " + (jokere == 0 ? "7" : "Joker"));
            var parti = new Boms(List.of(kari, ola), ola, new Bomsregler(jokere, true, false), stokk);
            parti.utfør(kari, new Bomstrekk.Spill(List.of(stokk.getFirst().id())));
            var valg = strategi.velg(parti.visningFor(ola));
            if (jokere == 0) assertThat(valg).isInstanceOf(Bomstrekk.Pass.class);
            else assertThat(valg).isEqualTo(new Bomstrekk.Spill(List.of(stokk.get(25).id()), TO));
            parti.utfør(ola, valg);
        }
    }

    @Test
    void maskinenBrukerKløverTreFørDenGårUt() {
        var stokk = BomsTest.stokk(0, "7 7 7 7 8 8 8 8 9 9 9 5 3♣", "4 10 10 10");
        var parti = new Boms(List.of(kari, ola), ola, Bomsregler.STANDARD, stokk);
        for (int i = 0; i < 3; i++) parti.utfør(kari, strategi.velg(parti.visningFor(kari)));
        var hånd = parti.visningFor(ola).hånd();
        var tiere = hånd.stream().filter(k -> k.verdi() == TI).limit(3).map(Kort::id).toList();
        parti.utfør(ola, new Bomstrekk.Spill(tiere));
        parti.utfør(kari, strategi.velg(parti.visningFor(kari)));
        assertThat(parti.visningFor(kari).sisteUtspill().kort()).singleElement().matches(Bomsregler::kløverTre);
        parti.utfør(kari, strategi.velg(parti.visningFor(kari)));
        assertThat(parti.visningFor(kari).fase()).isEqualTo(RUNDE_FERDIG);
        assertThat(parti.visningFor(kari).plasser().getFirst().rolle()).isEqualTo(PRESIDENT);
    }

    @ParameterizedTest(name = "{0} maskiner spiller to runder med alle kombinasjoner av husregler")
    @ValueSource(ints = {2, 3, 4, 5})
    void maskinerSpillerHelePartier(int antall) {
        var plasser = IntStream.range(0, antall).mapToObj(i -> new PlassId(new UUID(0, i))).toList();
        for (int valg = 0; valg < 16; valg++) {
            var regler = new Bomsregler(valg % 4, (valg & 4) != 0, (valg & 8) != 0);
            int startverdi = antall * 100 + 2 * valg;
            var giver = plasser.get(valg % antall);
            var kort = Testkort.stokket(startverdi, regler.jokere());
            var parti = new Boms(plasser, giver, regler, kort);
            assertThat(parti.visningFor(giver).påTur()).isEqualTo(plasser.get((valg + 1) % antall));
            var første = spillRunde(parti, kort, giver, 1);
            var boms = første.plasser().stream().filter(p -> p.rolle() == BOMS).findFirst().orElseThrow().plassId();

            var nyStokk = Testkort.stokket(startverdi + 1, regler.jokere());
            parti.nesteRunde(nyStokk);
            var før = parti.visningFor(boms);
            assertThat(før.giver()).isEqualTo(boms);
            assertThat(før.fase()).isEqualTo(KORTBYTTE);
            assertThat(før.påTur()).isNull();
            kontrollerBytte(parti, før, nyStokk);
            assertThat(parti.visningFor(boms).påTur()).isEqualTo(boms);
            var andre = spillRunde(parti, nyStokk, boms, 2);

            for (int i = 0; i < antall; i++) {
                var forventet = new EnumMap<Bomsrolle, Integer>(Bomsrolle.class);
                for (var runde : List.of(første, andre)) {
                    var rolle = runde.plasser().get(i).rolle();
                    if (rolle != NØYTRAL) forventet.merge(rolle, 1, Integer::sum);
                }
                assertThat(andre.plasser().get(i).resultat()).isEqualTo(forventet);
            }
        }
    }

    private void kontrollerBytte(Boms parti, Bomsvisning før, List<Kort> stokk) {
        var opprinnelig = før.plasser().stream().map(p -> parti.visningFor(p.plassId())).toList();
        int bytter = 0;
        for (var min : opprinnelig) {
            if (min.bytte() == null) continue;
            bytter++;
            assertThat(parti.visningFor(min.minPlass()).hånd()).isEqualTo(min.hånd());
            parti.utfør(min.minPlass(), strategi.velg(min));
            assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(stokk);
        }
        assertThat(bytter).isEqualTo(før.plasser().size() < 4 ? 2 : 4);
        for (var min : opprinnelig) {
            var etter = parti.visningFor(min.minPlass()).hånd();
            assertThat(etter).hasSameSizeAs(min.hånd());
            if (min.bytte() == null) {
                assertThat(etter).isEqualTo(min.hånd());
                continue;
            }
            var gitt = min.hånd().stream().filter(k -> !etter.contains(k)).toList();
            assertThat(gitt).hasSize(min.bytte().antall());
            assertThat(parti.visningFor(min.bytte().mottaker()).hånd()).containsAll(gitt);
        }
    }

    private Bomsvisning spillRunde(Boms parti, List<Kort> stokk, PlassId giver, int nummer) {
        var bord = parti.visningFor(giver);
        assertThat(bord.runde()).isEqualTo(nummer);
        int antall = bord.plasser().size();
        int utdelt = bord.regler().trettenKort() && antall <= 3 ? 13 * antall : stokk.size();
        assertThat(bord.plasser().stream().mapToInt(Bomsvisning.Plass::antallPåHånden).sum()).isEqualTo(utdelt);
        // Mellom to utspill kan hver annen spiller passe høyst én gang.
        for (int steg = 0; bord.fase() != RUNDE_FERDIG; steg++) {
            assertThat(steg).isLessThan(utdelt * antall);
            assertThat(bord.fase()).isEqualTo(SPILL);
            assertThat(bord.påTur()).isNotNull();
            var min = parti.visningFor(bord.påTur());
            parti.utfør(min.minPlass(), strategi.velg(min));
            assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(stokk);
            bord = parti.visningFor(giver);
        }
        assertThat(bord.påTur()).isNull();
        assertThat(bord.plasser()).extracting(Bomsvisning.Plass::plassering)
                .containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, antall).boxed().toList());
        assertThat(bord.plasser()).extracting(Bomsvisning.Plass::rolle).doesNotHaveDuplicates();
        for (var rolle : List.of(PRESIDENT, VISEPRESIDENT, VISEBOMS, BOMS)) {
            int antallRoller = bord.plasser().stream().mapToInt(p -> p.resultat().getOrDefault(rolle, 0)).sum();
            boolean viser = antall >= 4 || rolle == PRESIDENT || rolle == BOMS;
            assertThat(antallRoller).isEqualTo(viser ? nummer : 0);
        }
        return bord;
    }
}
