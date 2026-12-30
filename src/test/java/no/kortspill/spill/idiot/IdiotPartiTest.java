package no.kortspill.spill.idiot;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Testkort;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static no.kortspill.kort.Verdi.*;
import static no.kortspill.spill.idiot.Idiotvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class IdiotPartiTest {
    private static final Idiotstrategi STRATEGI = new EnkelIdiotstrategi();

    @Test
    void maskinenSparerSpesialkortPåBordetOgSpillerLaveParFørst() {
        var plasser = plasser(2);
        var kort = Testkort.stokket(41);
        var utdeling = List.of(FIRE, FEM, TRE, TO, TI, TRE);
        for (int i = 0; i < utdeling.size(); i++) {
            var verdi = utdeling.get(i);
            int posisjon = 6 + 2 * i;
            var valgt = kort.stream().skip(posisjon).filter(k -> k.verdi() == verdi).findFirst().orElseThrow();
            java.util.Collections.swap(kort, posisjon, kort.indexOf(valgt));
        }
        var første = plasser.getFirst();
        var parti = new Idiot(plasser, plasser.getLast(), Idiotregler.STANDARD, kort);
        parti.meldKlar(plasser.getLast());
        for (int i = 0; i < 3; i++) spillTrekk(parti, parti.visningFor(første));
        var min = parti.visningFor(første);
        assertThat(min.plasser().getFirst().åpne().values()).extracting(Kort::verdi)
                .containsExactlyInAnyOrder(TO, TI, FEM);
        assertThat(STRATEGI.velg(min).kort()).containsExactlyInAnyOrderElementsOf(
                min.hånd().stream().filter(k -> k.verdi() == TRE).map(Kort::id).toList());
    }

    @Test
    void sisteSkjulteKortPåTomBunkeAvslutterPartietForBegge() {
        var plasser = plasser(2);
        var kari = plasser.getFirst();
        var ola = plasser.getLast();
        var parti = new Idiot(plasser, ola, Idiotregler.STANDARD, Testkort.stokket(40));
        plasser.forEach(parti::meldKlar);
        // Ola tar inn hver gang, slik at Kari alltid spiller på tom bunke.
        while (!parti.visningFor(kari).valg().kanSnu().equals(List.of(2, 3))) {
            spillTrekk(parti, parti.visningFor(kari));
            if (parti.visningFor(ola).valg().kanTaInn()) parti.taInn(ola);
        }
        assertThat(parti.snu(kari, 2).verdi()).isEqualTo(SJU);
        parti.taInn(ola);
        assertThat(parti.visningFor(kari).antallIKastebunken()).isZero();
        assertThat(parti.visningFor(kari).valg().kanSnu()).containsExactly(3);

        parti.snu(kari, 3);

        for (var plass : plasser) {
            var resultat = parti.visningFor(plass);
            assertThat(resultat.fase()).isEqualTo(FERDIG);
            assertThat(resultat.påTur()).isNull();
            assertThat(resultat.valg()).isEqualTo(Idiotvisning.Valg.INGEN);
            assertThat(resultat.plasseringer()).containsExactly(kari, ola);
        }
    }

    @ParameterizedTest(name = "{0} spillere med alle kombinasjoner av husregler")
    @ValueSource(ints = {2, 3, 4, 5})
    void helePartierBevarerAlleKortOgGirHverPlassÉnPlassering(int antall) {
        var plasser = plasser(antall);
        for (int valg = 0; valg < 32; valg++) {
            var regler = new Idiotregler((valg & 1) != 0, (valg & 2) != 0, (valg & 4) != 0,
                    (valg & 8) != 0, (valg & 16) != 0);
            var giver = plasser.get(valg % antall);
            var kort = Testkort.stokket(100 * antall + valg);
            var parti = new Idiot(plasser, giver, regler, kort);
            var alle = Set.copyOf(kort);
            if (regler.kortbytte()) {
                for (var plass : plasser) {
                    for (int i = 0; parti.visningFor(plass).valg().kanBytte(); i++) {
                        assertThat(i).isLessThan(4);
                        spillTrekk(parti, parti.visningFor(plass));
                        kontrollerKort(parti, alle);
                    }
                }
            }
            var bord = parti.visningFor(giver);
            assertThat(bord.påTur()).isEqualTo(plasser.get((valg + 1) % antall));
            for (int trekk = 0; bord.fase() == SPILL; trekk++) {
                assertThat(trekk).as("Parti med %s", regler).isLessThan(1000);
                assertThat(bord.plasseringer()).doesNotContain(bord.påTur());
                var min = parti.visningFor(bord.påTur());
                spillTrekk(parti, min);
                kontrollerKort(parti, alle);
                bord = parti.visningFor(giver);
                var medKort = bord.plasser().stream()
                        .filter(p -> p.antallPåHånden() > 0 || !p.åpne().isEmpty() || !p.skjultePosisjoner().isEmpty())
                        .count();
                assertThat(bord.fase()).as("Spillere med kort igjen: %d", medKort)
                        .isEqualTo(medKort == 1 ? FERDIG : SPILL);
            }
            assertThat(bord.fase()).isEqualTo(FERDIG);
            assertThat(bord.påTur()).isNull();
            assertThat(bord.plasseringer()).containsExactlyInAnyOrderElementsOf(plasser);
            var idiot = bord.plasseringer().getLast();
            for (var plass : bord.plasser()) {
                int igjen = plass.antallPåHånden() + plass.åpne().size() + plass.skjultePosisjoner().size();
                assertThat(igjen > 0).isEqualTo(plass.plassId().equals(idiot));
                assertThat(parti.visningFor(plass.plassId()).valg()).isEqualTo(Idiotvisning.Valg.INGEN);
            }
            assertThatIllegalArgumentException().isThrownBy(() -> parti.taInn(idiot));
            var nytt = parti.nyttParti(Idiotregler.STANDARD).visningFor(giver);
            assertThat(nytt.giver()).isEqualTo(plasser.get((valg + 1) % antall));
            if (antall < 5) {
                var utvidet = plasser(antall + 1);
                var medNy = parti.nyttParti(utvidet, Idiotregler.STANDARD).visningFor(utvidet.getLast());
                assertThat(medNy.giver()).isEqualTo(utvidet.get(utvidet.indexOf(giver) + 1));
                assertThat(medNy.hånd()).hasSize(3);
            }
            assertThat(nytt.plasseringer()).isEmpty();
            assertThat(nytt.regler()).isEqualTo(Idiotregler.STANDARD);
            assertThat(parti.visningFor(giver)).isEqualTo(bord);
        }
    }

    @Test
    void tilfeldigFørsteGiverBestemmerHvemSomBegynner() {
        var plasser = plasser(5);
        var parti = Idiot.start(plasser, Idiotregler.STANDARD);
        plasser.forEach(parti::meldKlar);
        var bord = parti.visningFor(plasser.getFirst());
        assertThat(bord.giver()).isIn(plasser);
        assertThat(bord.påTur()).isEqualTo(plasser.get((plasser.indexOf(bord.giver()) + 1) % plasser.size()));
        assertThat(parti.alleKort()).hasSize(52).extracting(Kort::id).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "Gå ut på {0}")
    @EnumSource(value = Verdi.class, names = {"TO", "TI"})
    void sisteSpesialkortGirTurenVidereSelvNårBunkenFjernes(Verdi verdi) {
        var plasser = plasser(3);
        var kort = Testkort.stokket(53);
        // Alle tre får samme spesialverdi i den siste skjulte posisjonen.
        var siste = kort.stream().filter(k -> k.verdi() == verdi).limit(3).toList();
        kort.removeAll(siste);
        kort.addAll(6, siste);
        var parti = new Idiot(plasser, plasser.getLast(), new Idiotregler(false, true, true, true, true), kort);
        for (int i = 0; i < 500; i++) {
            var tur = parti.visningFor(plasser.getFirst()).påTur();
            var før = parti.visningFor(tur);
            if (!før.valg().kanSnu().equals(List.of(3))) {
                spillTrekk(parti, før);
                continue;
            }
            assertThat(parti.snu(tur, 3).verdi()).isEqualTo(verdi);
            var etter = parti.visningFor(tur);
            assertThat(etter.plasseringer()).containsExactly(tur);
            assertThat(etter.påTur()).isEqualTo(plasser.get((plasser.indexOf(tur) + 1) % 3));
            assertThat(etter.antallIKastebunken()).isEqualTo(verdi == TI ? 0 : før.antallIKastebunken() + 1);
            return;
        }
        fail("Ingen kom til sitt siste skjulte kort");
    }

    @Test
    void skjultePosisjonerErFasteOgEtMislykketKortMåSpillesFraHåndenSenere() {
        var plasser = plasser(3);
        var regler = new Idiotregler(false, true, false, true, false);
        var kort = Testkort.stokket(42);
        var parti = new Idiot(plasser, plasser.getLast(), regler, kort);
        for (int i = 0; i < 500; i++) {
            var tur = parti.visningFor(plasser.getFirst()).påTur();
            if (tur == null) {
                break;
            }
            var før = parti.visningFor(tur);
            var valg = før.valg();
            if (!valg.kanSnu().contains(2)) {
                spillTrekk(parti, før);
                continue;
            }
            assertThat(før.antallITrekkbunken()).isZero();
            assertThat(før.hånd()).isEmpty();
            assertThat(valg.kanTaInn()).isFalse();
            assertThatIllegalArgumentException().isThrownBy(() -> parti.snu(tur, 4));
            var snudd = parti.snu(tur, 2);
            assertThat(snudd).isEqualTo(kort.get(3 + plasser.indexOf(tur)));
            var etter = parti.visningFor(tur);
            assertThat(etter.plasser().get(plasser.indexOf(tur)).skjultePosisjoner()).containsExactly(1, 3);
            if (!etter.hånd().isEmpty()) {
                assertThat(etter.hånd()).hasSize(før.antallIKastebunken() + 1).contains(snudd, før.øversteKort());
                assertThat(etter.antallIKastebunken()).isZero();
                assertThat(etter.påTur()).isNotEqualTo(tur);
                while (!tur.equals(etter.påTur()) && etter.fase() == SPILL) {
                    spillTrekk(parti, parti.visningFor(etter.påTur()));
                    etter = parti.visningFor(tur);
                }
                assertThat(etter.påTur()).isEqualTo(tur);
                assertThat(etter.valg().kanSnu()).isEmpty();
                assertThatIllegalArgumentException().isThrownBy(() -> parti.snu(tur, 1));
                return;
            }
        }
        fail("Forventet et skjult kort som ikke passet");
    }

    private static void spillTrekk(Idiot parti, Idiotvisning min) {
        var plass = min.minPlass();
        var trekk = STRATEGI.velg(min);
        switch (trekk.type()) {
            case BYTT -> parti.bytt(plass, trekk.kort().getFirst(), trekk.posisjon());
            case KLAR -> parti.meldKlar(plass);
            case SPILL -> parti.spill(plass, trekk.kort());
            case SNU -> parti.snu(plass, trekk.posisjon());
            case SJANSE -> parti.taSjansen(plass);
            case TA_INN -> parti.taInn(plass);
        }
    }

    private static void kontrollerKort(Idiot parti, Set<Kort> forventet) {
        var alle = parti.alleKort();
        assertThat(alle).hasSize(52);
        assertThat(new HashSet<>(alle)).isEqualTo(forventet);
    }

    private static List<PlassId> plasser(int antall) {
        return IntStream.range(0, antall).mapToObj(i -> new PlassId(new UUID(0, i))).toList();
    }
}
