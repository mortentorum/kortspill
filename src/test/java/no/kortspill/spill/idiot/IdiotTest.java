package no.kortspill.spill.idiot;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Testkort;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static no.kortspill.kort.Verdi.*;
import static no.kortspill.spill.idiot.Idiotregler.STANDARD;
import static no.kortspill.spill.idiot.Idiotvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class IdiotTest {
    private static final PlassId KARI = new PlassId(new UUID(0, 1));
    private static final PlassId OLA = new PlassId(new UUID(0, 2));
    private static final PlassId PER = new PlassId(new UUID(0, 3));
    private static final List<PlassId> PLASSER = List.of(KARI, OLA);
    private final List<Kort> kort = Testkort.stokket(42);

    @Test
    void kreverToTilFemForskjelligePlasserOgEnGiverVedBordet() {
        assertThatIllegalArgumentException().isThrownBy(() -> Idiot.start(List.of(), STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> Idiot.start(List.of(KARI), STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> Idiot.start(List.of(KARI, KARI), STANDARD));
        var seks = java.util.stream.IntStream.range(0, 6).mapToObj(i -> new PlassId(new UUID(0, i))).toList();
        assertThatIllegalArgumentException().isThrownBy(() -> Idiot.start(seks, STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> new Idiot(PLASSER, PER, STANDARD, kort));
    }

    @Test
    void giverenDelerUtEttOmGangenFraPlassenTilVenstre() {
        var parti = new Idiot(List.of(KARI, OLA, PER), OLA, STANDARD, kort);
        var før = parti.visningFor(PER);
        assertThat(før.giver()).isEqualTo(OLA);
        assertThat(før.fase()).isEqualTo(KORTBYTTE);
        assertThat(før.påTur()).isNull();
        assertThat(før.antallITrekkbunken()).isEqualTo(25);
        assertThat(før.hånd()).containsExactly(kort.get(18), kort.get(21), kort.get(24));
        assertThat(før.plasser().get(2).åpne()).containsEntry(1, kort.get(9))
                .containsEntry(2, kort.get(12)).containsEntry(3, kort.get(15));
        assertThat(før.plasser()).allSatisfy(plass -> {
            assertThat(plass.antallPåHånden()).isEqualTo(3);
            assertThat(plass.skjultePosisjoner()).containsExactly(1, 2, 3);
        });
        parti.bytt(PER, kort.get(18).id(), 2);
        parti.bytt(PER, kort.get(21).id(), 1);
        assertThat(parti.visningFor(PER).hånd()).containsExactly(kort.get(12), kort.get(9), kort.get(24));
        assertThat(parti.visningFor(OLA).plasser().get(2).åpne()).containsEntry(2, kort.get(18));
        assertThat(før.hånd()).contains(kort.get(18));
        parti.meldKlar(PER);
        parti.meldKlar(OLA);
        assertThatIllegalArgumentException().isThrownBy(() -> parti.bytt(PER, kort.get(24).id(), 3));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.meldKlar(PER));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taSjansen(PER));
        assertThat(parti.visningFor(PER).påTur()).isNull();
        parti.meldKlar(KARI);
        assertThat(parti.visningFor(KARI).påTur()).isEqualTo(PER);
        assertThat(parti.visningFor(KARI).valg()).isEqualTo(Idiotvisning.Valg.INGEN);
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort);
    }

    @Test
    void flyttingBytterBareEgneÅpneKortFørKlar() {
        var parti = new Idiot(PLASSER, OLA, STANDARD, kort);
        var før = parti.visningFor(KARI);
        assertThatIllegalArgumentException().isThrownBy(() -> parti.flyttBordkort(KARI, kort.get(7).id(), 2));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.flyttBordkort(KARI, kort.get(0).id(), 2));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.flyttBordkort(KARI, kort.get(6).id(), 4));
        assertThat(parti.visningFor(KARI)).isEqualTo(før);
        parti.flyttBordkort(KARI, kort.get(6).id(), 3);
        assertThat(parti.visningFor(OLA).plasser().getFirst().åpne())
                .containsEntry(1, kort.get(10)).containsEntry(2, kort.get(8)).containsEntry(3, kort.get(6));
        assertThat(parti.visningFor(KARI).hånd()).isEqualTo(før.hånd());
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort);
        parti.meldKlar(KARI);
        assertThatIllegalArgumentException().isThrownBy(() -> parti.flyttBordkort(KARI, kort.get(6).id(), 1));
    }

    @Test
    void personligeMeldingerViserBareEgenHåndOgÅpneKort() throws Exception {
        var parti = start(STANDARD);
        var json = new ObjectMapper();
        for (var plass : PLASSER) {
            var visning = parti.visningFor(plass);
            var melding = json.readTree(json.writeValueAsBytes(visning));
            var synlige = melding.findValuesAsText("id");
            assertThat(melding.findValues("verdi")).hasSize(9);
            assertThat(melding.findValues("sort")).hasSize(9);
            assertThat(melding.findValues("skjultePosisjoner")).allSatisfy(
                    posisjoner -> assertThat(posisjoner.toString()).isEqualTo("[1,2,3]"));
            for (int i = 0; i < 52; i++) {
                String id = kort.get(i).id().toString();
                if ((i >= 6 && i < 12) || visning.hånd().contains(kort.get(i))) {
                    assertThat(synlige).contains(id);
                } else {
                    assertThat(melding.toString()).doesNotContain(id);
                }
            }
        }
        assertThatIllegalArgumentException().isThrownBy(() -> parti.visningFor(PER));
    }

    @Test
    void ugyldigeTrekkEndrerVerkenTurEllerKort() {
        leggFra(12, FEM, NI, ESS);
        var parti = start(STANDARD);
        var før = PLASSER.stream().map(parti::visningFor).toList();
        var fem = kort.get(12).id();
        assertThatIllegalArgumentException().isThrownBy(() -> parti.spill(KARI, List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.spill(KARI, List.of(fem, fem)));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.spill(KARI, List.of(fem, kort.get(14).id())));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 13));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 6));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, OLA, 13));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taInn(KARI));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.snu(KARI, 1));
        assertThatIllegalStateException().isThrownBy(() -> parti.nyttParti(STANDARD));
        assertThat(PLASSER.stream().map(parti::visningFor).toList()).isEqualTo(før);
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort);
    }

    @Test
    void toerKanLeggesPåEssOgEtterfølgesAvEnTreer() {
        leggFra(12, ESS, TO, TRE, KONGE);
        var parti = start(STANDARD);
        spill(parti, KARI, 12);
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, OLA, 15));
        spill(parti, OLA, 13);
        spill(parti, KARI, 14);
        assertThat(parti.visningFor(OLA).antallIKastebunken()).isEqualTo(3);
        assertThat(parti.visningFor(OLA).øversteKort()).isEqualTo(kort.get(14));
    }

    @Test
    void tierFjernerBunkenOgGirNyttUtspillEtterPåfyll() {
        leggFra(12, ESS, TI);
        var parti = start(STANDARD);
        spill(parti, KARI, 12);
        spill(parti, OLA, 13);
        var visning = parti.visningFor(OLA);
        assertThat(visning.påTur()).isEqualTo(OLA);
        assertThat(visning.hånd()).hasSize(3).contains(kort.get(19));
        assertThat(visning.øversteKort()).isNull();
        assertThat(visning.valg().spillbareKort()).hasSize(3);
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort);
    }

    @Test
    void toerKreverNyttUtspillUtenPåfyllMensTierGirPåfyllFørEkstraturen() {
        leggFra(12, ESS, TO, FIRE, TI, NI, TRE);
        var parti = start(new Idiotregler(false, true, true, true, true));
        spill(parti, KARI, 12);
        spill(parti, OLA, 13);
        var etterToer = parti.visningFor(OLA);
        assertThat(etterToer.påTur()).isEqualTo(OLA);
        assertThat(etterToer.antallIKastebunken()).isEqualTo(2);
        assertThat(etterToer.hånd()).hasSize(2);
        assertThat(etterToer.valg().måSpilleVidere()).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taInn(OLA));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taSjansen(OLA));
        spill(parti, OLA, 15);
        var etterTier = parti.visningFor(OLA);
        assertThat(etterTier.påTur()).isEqualTo(OLA);
        assertThat(etterTier.valg().måSpilleVidere()).isFalse();
        assertThat(etterTier.hånd()).containsExactly(kort.get(17), kort.get(19), kort.get(20));
        spill(parti, OLA, 17);
        assertThat(parti.visningFor(KARI).påTur()).isEqualTo(KARI);
    }

    @ParameterizedTest
    @ValueSource(ints = {18, 19, 52})
    void tomHåndEtterToerGirTurenVidereOgsåNårTrekkbunkenErTom(int antall) {
        leggFra(12, TO, ESS, TO, TRE, TO);
        var parti = new Idiot(PLASSER, OLA, new Idiotregler(false, true, true, true, true), kort.subList(0, antall));
        parti.spill(KARI, parti.visningFor(KARI).valg().spillbareKort());
        var etter = parti.visningFor(KARI);
        assertThat(etter.hånd()).containsExactlyElementsOf(kort.subList(18, Math.min(21, antall)));
        assertThat(etter.påTur()).isEqualTo(OLA);
        assertThat(etter.antallIKastebunken()).isEqualTo(3);
        assertThat(parti.visningFor(OLA).valg().måSpilleVidere()).isFalse();
        spill(parti, OLA, 15);
    }

    @Test
    void fireToereGirVanligEkstraturMedPåfyll() {
        leggFra(12, TO, TO, TO, TRE, TO, FEM);
        var parti = start(new Idiotregler(false, true, true, true, true));
        parti.spill(KARI, parti.visningFor(KARI).valg().spillbareKort());
        spill(parti, OLA, 13);
        var etter = parti.visningFor(OLA);
        assertThat(etter.hånd()).hasSize(3);
        assertThat(etter.antallIKastebunken()).isZero();
        assertThat(etter.påTur()).isEqualTo(OLA);
        assertThat(etter.valg().måSpilleVidere()).isFalse();
    }

    @Test
    void fireLikeKanFordelesPåFlereSpillereOgSlåsAv() {
        leggFra(12, NI, NI, NI, NI);
        for (boolean fireLike : List.of(true, false)) {
            var parti = start(new Idiotregler(true, true, true, fireLike, false));
            parti.spill(KARI, List.of(kort.get(12).id(), kort.get(14).id()));
            assertThat(parti.visningFor(KARI).hånd()).contains(kort.get(18), kort.get(19));
            assertThat(parti.visningFor(OLA).likePåRad()).isEqualTo(2);
            parti.spill(OLA, List.of(kort.get(13).id(), kort.get(15).id()));
            assertThat(parti.visningFor(OLA).påTur()).isEqualTo(fireLike ? OLA : KARI);
            assertThat(parti.visningFor(OLA).antallIKastebunken()).isEqualTo(fireLike ? 0 : 4);
        }
    }

    @Test
    void mislykketSjanseGirBådeKortetOgBunkenSelvOmManKunneSpilt() {
        leggFra(12, DAME, ESS, FIRE, FEM, NI, SEKS, KONGE, TRE);
        var parti = start(STANDARD);
        spill(parti, KARI, 12);
        assertThat(parti.taSjansen(OLA)).isEqualTo(kort.get(19));
        assertThat(parti.visningFor(OLA).hånd()).hasSize(5).contains(kort.get(12), kort.get(19));
        assertThat(parti.visningFor(KARI).påTur()).isEqualTo(KARI);
        assertThat(parti.visningFor(KARI).antallIKastebunken()).isZero();
    }

    @Test
    void vellykketSjanseMedTierGirNyTurOgBeholderHånden() {
        leggFra(18, TI);
        var parti = start(STANDARD);
        var hånd = parti.visningFor(KARI).hånd();
        assertThat(parti.taSjansen(KARI)).isEqualTo(kort.get(18));
        var etter = parti.visningFor(KARI);
        assertThat(etter.hånd()).isEqualTo(hånd);
        assertThat(etter.påTur()).isEqualTo(KARI);
        assertThat(etter.antallITrekkbunken()).isEqualTo(33);
    }

    @Test
    void frivilligOpptakBeholderHåndenOgGirNesteSpillerTomBunke() {
        leggFra(12, TRE, ESS);
        var parti = start(STANDARD);
        spill(parti, KARI, 12);
        assertThat(parti.visningFor(OLA).valg().spillbareKort()).contains(kort.get(13).id());
        parti.taInn(OLA);
        assertThat(parti.visningFor(OLA).hånd()).hasSize(4).contains(kort.get(12), kort.get(13));
        assertThat(parti.visningFor(KARI).øversteKort()).isNull();
        assertThat(parti.visningFor(KARI).påTur()).isEqualTo(KARI);
    }

    @Test
    void utenFrivilligOpptakMåSpillerenMangleLovligeKortForÅTaInn() {
        leggFra(12, DAME, ESS, FIRE, FEM, NI, SEKS, TRE);
        var parti = start(new Idiotregler(false, false, false, false, false));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.bytt(KARI, kort.get(12).id(), 1));
        spill(parti, KARI, 12);
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taSjansen(OLA));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.taInn(OLA));
        spill(parti, OLA, 13);
        parti.taInn(KARI);
        assertThat(parti.visningFor(KARI).hånd()).hasSize(5).contains(kort.get(12), kort.get(13));
        assertThat(parti.visningFor(OLA).påTur()).isEqualTo(OLA);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void kanTaInnToEssMedIngenÉnEllerBeggeÅpneFemmere(int antall) {
        var parti = toEssPåBunken(FEM, true);
        var valg = parti.visningFor(KARI).valg();
        var femmere = List.of(kort.get(8), kort.get(10));
        assertThat(valg.kanTaInn()).isTrue();
        assertThat(valg.spillbareKort()).isEmpty();
        assertThat(valg.kanSnu()).isEmpty();
        assertThat(valg.bordkortTilOpptak()).containsExactly(kort.get(8).id(), kort.get(10).id());

        if (antall == 0) parti.taInn(KARI);
        else parti.spill(KARI, valg.bordkortTilOpptak().subList(0, antall));

        var etter = parti.visningFor(KARI);
        var bord = etter.plasser().getFirst();
        assertThat(etter.hånd()).hasSize(2 + antall).contains(kort.get(15), kort.get(17))
                .containsAll(femmere.subList(0, antall));
        assertThat(bord.åpne().values()).containsExactlyInAnyOrderElementsOf(femmere.subList(antall, 2));
        assertThat(bord.skjultePosisjoner()).containsExactly(1, 2, 3);
        assertThat(etter.antallIKastebunken()).isZero();
        assertThat(etter.påTur()).isEqualTo(OLA);
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort.subList(0, 18));

        spill(parti, OLA, 7);
        assertThat(parti.visningFor(KARI).valg().kanSnu()).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 10));
    }

    @Test
    void tvungetOpptakTillaterBareLikeÅpneBordkort() {
        var parti = toEssPåBunken(SEKS, false);
        var før = parti.visningFor(KARI);
        var fem = kort.get(8).id();
        assertThatIllegalArgumentException().isThrownBy(() -> parti.spill(KARI, List.of(fem, kort.get(10).id())));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.spill(KARI, List.of(fem, fem)));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 7));
        assertThat(parti.visningFor(KARI)).isEqualTo(før);
        spill(parti, KARI, 8);
        assertThat(parti.visningFor(KARI).hånd()).hasSize(3).contains(kort.get(8));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void enÅpenToerGjørOpptakMedFemmerAvhengigAvFrivilligOpptak(boolean frivillig) {
        var parti = toEssPåBunken(TO, frivillig);
        var valg = parti.visningFor(KARI).valg();
        assertThat(valg.spillbareKort()).containsExactly(kort.get(10).id());
        assertThat(valg.kanTaInn()).isEqualTo(frivillig);
        if (frivillig) {
            spill(parti, KARI, 8);
            assertThat(parti.visningFor(KARI).hånd()).hasSize(3).contains(kort.get(8));
        } else {
            assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 8));
            spill(parti, KARI, 10);
            assertThat(parti.visningFor(KARI).antallIKastebunken()).isEqualTo(3);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void sisteKongerKanSpillesMedÅpneKongerNårTrekkbunkenErTom(int antallPåHånden) {
        leggFra(6, KONGE, FEM, KONGE, FIRE, TRE, NI, TI, ESS, KONGE, DAME, antallPåHånden == 2 ? KONGE : TI);
        var parti = new Idiot(PLASSER, OLA, new Idiotregler(false, true, true, true, false), kort.subList(0, 18));
        var før = parti.visningFor(KARI);
        assertThat(før.valg().spillbareKort()).doesNotContain(kort.get(6).id());
        parti.spill(KARI, før.hånd().stream().filter(k -> k.verdi() == TI).map(Kort::id).toList());
        var nå = parti.visningFor(KARI);
        var alle = nå.valg().spillbareKort();
        assertThat(alle).hasSize(antallPåHånden + 2).contains(kort.get(6).id(), kort.get(8).id());
        assertThat(new EnkelIdiotstrategi().velg(nå).kort()).containsExactlyInAnyOrderElementsOf(alle);
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 6));
        if (antallPåHånden == 2) {
            assertThatIllegalArgumentException().isThrownBy(() ->
                    parti.spill(KARI, List.of(kort.get(14).id(), kort.get(6).id())));
        }
        assertThat(parti.visningFor(KARI)).isEqualTo(nå);
        parti.spill(KARI, alle);
        var etter = parti.visningFor(KARI);
        assertThat(etter.hånd()).isEmpty();
        assertThat(etter.plasser().getFirst().åpne()).containsOnly(entry(3, kort.get(10)));
        assertThat(etter.antallIKastebunken()).isEqualTo(antallPåHånden == 2 ? 0 : 3);
        assertThat(etter.påTur()).isEqualTo(antallPåHånden == 2 ? KARI : OLA);
        assertThat(parti.alleKort()).containsExactlyInAnyOrderElementsOf(kort.subList(0, 18));
    }

    @Test
    void likeBordkortErLåstSåLengeDetErKortÅTrekke() {
        leggFra(6, KONGE, FEM, TRE, FIRE, TRE, NI, KONGE, ESS, KONGE, DAME, KONGE);
        var parti = start(STANDARD);
        assertThat(parti.visningFor(KARI).valg().spillbareKort()).hasSize(3);
        assertThatIllegalArgumentException().isThrownBy(() -> spill(parti, KARI, 6));
    }

    private Idiot toEssPåBunken(Verdi sisteBordkort, boolean frivillig) {
        // Med tom trekkbunke kan Kari spille tre tiere, så en åpen treer. Ola rydder med den siste tieren.
        leggFra(6, TRE, KONGE, FEM, FIRE, sisteBordkort, NI, TI, TI, TI, ESS, TI, ESS);
        var regler = new Idiotregler(false, true, frivillig, true, false);
        var parti = new Idiot(PLASSER, OLA, regler, kort.subList(0, 18));
        parti.spill(KARI, List.of(kort.get(12).id(), kort.get(14).id(), kort.get(16).id()));
        spill(parti, KARI, 6);
        spill(parti, OLA, 13);
        parti.spill(OLA, List.of(kort.get(15).id(), kort.get(17).id()));
        return parti;
    }

    private Idiot start(Idiotregler regler) {
        var parti = new Idiot(PLASSER, OLA, regler, kort);
        if (regler.kortbytte()) {
            PLASSER.forEach(parti::meldKlar);
        }
        return parti;
    }

    private void spill(Idiot parti, PlassId plass, int indeks) {
        parti.spill(plass, List.of(kort.get(indeks).id()));
    }

    // Med to spillere starter håndkortene på indeks 12 og trekkbunken på indeks 18.
    private void leggFra(int start, Verdi... verdier) {
        for (int i = 0; i < verdier.length; i++) {
            var verdi = verdier[i];
            int indeks = start + i;
            var valgt = kort.stream().filter(k -> k.verdi() == verdi)
                    .filter(k -> !kort.subList(start, indeks).contains(k)).findFirst().orElseThrow();
            Collections.swap(kort, indeks, kort.indexOf(valgt));
        }
    }
}
