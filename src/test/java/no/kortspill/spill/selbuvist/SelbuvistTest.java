package no.kortspill.spill.selbuvist;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Testkort;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.selbuvist.Selbuvistvisning.Plass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static no.kortspill.spill.selbuvist.Selbuvistvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class SelbuvistTest {
    private final List<PlassId> alle = IntStream.rangeClosed(1, 5)
            .mapToObj(i -> new PlassId(new UUID(0, i))).toList();
    private final PlassId kari = alle.get(0);
    private final PlassId ola = alle.get(1);
    private final PlassId per = alle.get(2);
    private final EnkelSelbuviststrategi maskin = new EnkelSelbuviststrategi();

    private Selbuvist nytt() {
        return new Selbuvist(alle.subList(0, 3), Selbuvistregler.STANDARD, 0, Testkort.stokk(42));
    }

    @Test
    void maskinenSomMelderSistSerIngentingAvDeAndreBudene() {
        var a = nytt();
        var b = nytt();
        a.meld(ola, 0);
        a.meld(kari, 1);
        b.meld(kari, 0);
        b.meld(ola, 1);
        var før = a.visningFor(per);
        assertThat(før).isEqualTo(b.visningFor(per));
        assertThat(før.plasser()).extracting(Plass::meldt).containsExactly(null, null, null);
        assertThat(a.visningFor(kari).plasser()).extracting(Plass::meldt).containsExactly(1, null, null);
        int bud = maskin.meld(før);
        a.meld(per, bud);
        assertThat(a.visningFor(per).plasser()).extracting(Plass::meldt).containsExactly(1, 0, bud);
        assertThat(før.kanMelde()).isTrue();
    }

    @Test
    void bareGyldigeBudTellerOgUtdelingsrekkefølgenAvgjørVedLikhet() {
        var parti = nytt();
        assertThatThrownBy(() -> parti.meld(ola, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> parti.meld(ola, 2)).isInstanceOf(IllegalArgumentException.class);
        parti.meld(kari, 1);
        assertThatThrownBy(() -> parti.meld(kari, 0)).isInstanceOf(IllegalArgumentException.class);
        parti.meld(ola, 0);
        assertThat(parti.fase()).isEqualTo(MELDING);
        parti.meld(per, 1);
        assertThat(parti.visningFor(kari).påTur()).isEqualTo(per);
        assertThatThrownBy(() -> parti.spill(kari, parti.visningFor(kari).hånd().getFirst().id()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(parti::nesteRunde).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void alleKanMeldeNullOgSummenKanGåOpp() {
        for (int i = 0; i <= 1; i++) {
            var parti = nytt();
            parti.meld(kari, i);
            parti.meld(per, 0);
            parti.meld(ola, 0);
            assertThat(parti.visningFor(kari).påTur()).isEqualTo(i == 0 ? ola : kari);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    void helePartierMedAlleHusregler(int antall) {
        for (int runder : List.of(10, 19, 20)) {
            for (boolean panna : List.of(true, false)) {
                for (boolean høyest : List.of(true, false)) {
                    spillParti(alle.subList(0, antall), new Selbuvistregler(runder, panna, høyest));
                }
            }
        }
    }

    private void spillParti(List<PlassId> plasser, Selbuvistregler regler) {
        var parti = new Selbuvist(plasser, regler, 0, Testkort.stokk(713));
        int totalt = 0;
        boolean prøvdFeilSort = false;
        for (int runde = 1; runde <= regler.runder(); runde++) {
            if (runde > 1) parti.nesteRunde();
            var før = parti.visningFor(kari);
            assertThat(før.giver()).isEqualTo(plasser.get((runde - 1) % plasser.size()));
            boolean panna = regler.kortPåPanna() && runde > 10 && runde == regler.runder();
            var utdelt = new HashSet<Kort>();
            for (var id : plasser) {
                var min = parti.visningFor(id);
                assertThat(min.påPanna()).isEqualTo(panna);
                if (panna) {
                    assertThat(min.hånd()).isEmpty();
                    assertThat(min.spillbareKort()).isEmpty();
                    assertThat(min.meg().pannekort()).isNull();
                    assertThat(min.plasser().stream().filter(p -> p.pannekort() != null).count())
                            .isEqualTo(plasser.size() - 1);
                } else assertThat(min.hånd()).hasSize(før.kortPerSpiller());
                parti.meld(id, maskin.meld(min));
            }
            for (var id : plasser) {
                var hånd = parti.visningFor(id).hånd();
                utdelt.addAll(hånd);
                if (panna && !id.equals(kari)) {
                    assertThat(før.plasser().get(plasser.indexOf(id)).pannekort()).isEqualTo(hånd.getFirst());
                }
            }
            assertThat(utdelt).hasSize(plasser.size() * før.kortPerSpiller()).doesNotContain(før.trumfkort());
            if (!regler.høyesteBudStarter()) {
                assertThat(parti.visningFor(kari).påTur()).isEqualTo(plasser.get(runde % plasser.size()));
            }
            while (parti.fase() == SPILL) {
                var id = parti.visningFor(kari).påTur();
                var min = parti.visningFor(id);
                if (!min.stikk().isEmpty()) {
                    var sort = min.stikk().getFirst().kort().sort();
                    var følger = min.hånd().stream().filter(k -> k.sort() == sort).toList();
                    assertThat(min.spillbareKort()).containsExactlyElementsOf(
                            (følger.isEmpty() ? min.hånd() : følger).stream().map(Kort::id).toList());
                    if (!prøvdFeilSort && min.spillbareKort().size() < min.hånd().size()) {
                        var feil = min.hånd().stream().filter(k -> k.sort() != sort).findFirst().orElseThrow();
                        assertThatThrownBy(() -> parti.spill(id, feil.id())).isInstanceOf(IllegalArgumentException.class);
                        assertThat(parti.visningFor(id)).isEqualTo(min);
                        prøvdFeilSort = true;
                    }
                }
                var kort = maskin.spill(min);
                assertThat(utdelt.remove(min.hånd().stream().filter(k -> k.id().equals(kort)).findFirst().orElseThrow())).isTrue();
                parti.spill(id, kort);
                var etter = parti.visningFor(id);
                if (etter.stikk().isEmpty()) {
                    var stikk = etter.sisteStikk();
                    var sort = stikk.getFirst().kort().sort();
                    var beste = stikk.getFirst();
                    for (var lagt : stikk) {
                        var k = lagt.kort();
                        if (k.sort() == beste.kort().sort() && k.verdi().compareTo(beste.kort().verdi()) > 0
                                || k.sort() == før.trumfkort().sort() && beste.kort().sort() == sort && sort != k.sort()) {
                            beste = lagt;
                        }
                    }
                    assertThat(etter.sisteVinner()).isEqualTo(beste.plass());
                    if (parti.fase() == SPILL) assertThat(etter.påTur()).isEqualTo(beste.plass());
                }
            }
            assertThat(utdelt).isEmpty();
            var slutt = parti.visningFor(kari);
            totalt += slutt.plasser().stream().mapToInt(Plass::tatt).sum();
            for (var p : slutt.plasser()) {
                assertThat(p.resultater()).hasSize(runde);
                assertThat(p.resultater().getLast().poeng()).isEqualTo(p.tatt() == p.meldt() ? 10 + p.tatt() : 0);
                assertThat(p.sum()).isEqualTo(p.resultater().stream().mapToInt(Selbuvistvisning.Resultat::poeng).sum());
            }
        }
        assertThat(prøvdFeilSort).isTrue();
        assertThat(totalt).isEqualTo(regler.runder() == 20 ? 110 : regler.runder() == 19 ? 100 : 55);
        assertThat(parti.fase()).isEqualTo(FERDIG);
        var slutt = parti.visningFor(kari);
        int best = slutt.plasser().stream().mapToInt(Plass::sum).max().orElseThrow();
        assertThat(slutt.vinnere()).containsExactlyElementsOf(slutt.plasser().stream()
                .filter(p -> p.sum() == best).map(Plass::plassId).toList());
        assertThatThrownBy(parti::nesteRunde).isInstanceOf(IllegalArgumentException.class);
    }
}
