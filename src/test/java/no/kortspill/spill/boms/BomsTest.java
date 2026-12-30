package no.kortspill.spill.boms;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.kort.Testkort;
import no.kortspill.spill.PlassId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static no.kortspill.kort.Verdi.*;
import static no.kortspill.spill.boms.Bomsregler.STANDARD;
import static no.kortspill.spill.boms.Bomsrolle.*;
import static no.kortspill.spill.boms.Bomsvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class BomsTest {
    private static final PlassId KARI = new PlassId(new UUID(0, 1));
    private static final PlassId OLA = new PlassId(new UUID(0, 2));
    private static final PlassId PER = new PlassId(new UUID(0, 3));
    private static final PlassId LISE = new PlassId(new UUID(0, 4));
    private static final PlassId MARI = new PlassId(new UUID(0, 5));
    private static final List<PlassId> BORD = List.of(KARI, OLA, PER, LISE, MARI);
    private Boms parti;

    private static Kort finn(List<Kort> kort, String tegn) {
        return kort.stream().filter(k -> k.toString().equals(tegn)
                || k.verdi().tegn().equals(tegn) && !Bomsregler.kløverTre(k))
                .findFirst().orElseThrow(() -> new AssertionError("Mangler " + tegn));
    }

    // Legg ønskede kort først i hver hånd, fra plassen til venstre for giveren.
    static List<Kort> stokk(int jokere, String... hender) {
        var stokk = Testkort.stokket(42, jokere);
        var utdeling = new ArrayList<Kort>(java.util.Collections.nCopies(stokk.size(), null));
        for (int i = 0; i < hender.length; i++) {
            if (hender[i].isEmpty()) continue;
            int indeks = i;
            for (var tegn : hender[i].split(" ")) {
                var valgt = finn(stokk, tegn);
                stokk.remove(valgt);
                utdeling.set(indeks, valgt);
                indeks += hender.length;
            }
        }
        int hent = 0;
        for (int i = 0; i < utdeling.size(); i++) {
            if (utdeling.get(i) == null) utdeling.set(i, stokk.get(hent++));
        }
        return utdeling;
    }

    private void start(Bomsregler regler, String... hender) {
        var plasser = BORD.subList(0, hender.length);
        parti = new Boms(plasser, plasser.getLast(), regler, stokk(regler.jokere(), hender));
    }

    private Bomsvisning vis(PlassId plass) { return parti.visningFor(plass); }
    private Bomsvisning bord() { return vis(KARI); }

    private List<UUID> velg(PlassId plass, String tegn) {
        var hånd = new ArrayList<>(vis(plass).hånd());
        var valg = new ArrayList<UUID>();
        for (var verdi : tegn.split(" ")) {
            var kort = finn(hånd, verdi);
            valg.add(kort.id());
            hånd.remove(kort);
        }
        return valg;
    }

    private void spill(PlassId plass, String tegn) {
        parti.utfør(plass, new Bomstrekk.Spill(velg(plass, tegn)));
    }

    private void pass(PlassId... plasser) {
        for (var plass : plasser) parti.utfør(plass, new Bomstrekk.Pass());
    }

    private void bytt(PlassId plass, String tegn) {
        parti.utfør(plass, new Bomstrekk.Bytt(velg(plass, tegn)));
    }

    @Test
    void bareToTilFemUlikePlasserOgInntilTreJokere() {
        assertThatIllegalArgumentException().isThrownBy(() -> Boms.start(List.of(KARI), STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> Boms.start(List.of(KARI, KARI), STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> Boms.start(
                List.of(KARI, OLA, PER, LISE, MARI, new PlassId(new UUID(0, 6))), STANDARD));
        assertThatIllegalArgumentException().isThrownBy(() -> new Bomsregler(-1, true, false));
        assertThatIllegalArgumentException().isThrownBy(() -> new Bomsregler(4, true, false));
        assertThat(STANDARD).isEqualTo(new Bomsregler(0, true, false));
    }

    @Test
    void førsteTilVenstreForGiverVelgerFrittOgBareEgneKortErSynlige() throws Exception {
        var kort = stokk(0, "7 7", "", "3♦");
        parti = new Boms(BORD.subList(0, 3), PER, STANDARD, kort);
        assertThat(bord().påTur()).isEqualTo(KARI);
        assertThat(bord().plasser()).allMatch(p -> p.antallPåHånden() == 13 && p.rolle() == null);
        assertThat(vis(OLA).utspill()).isEmpty();
        var melding = new ObjectMapper().writeValueAsString(bord());
        for (var k : kort) assertThat(melding.contains(k.id().toString())).isEqualTo(bord().hånd().contains(k));
        spill(KARI, "7 7");
        assertThat(vis(OLA).kanPasse()).isTrue();
        assertThat(bord().topp().kort()).hasSize(2);
    }

    @Test
    void fullStokkMedTreJokereGirOpptilTjueåtteKort() {
        start(new Bomsregler(3, false, false), "", "");
        assertThat(bord().hånd()).hasSize(28);
        assertThat(vis(OLA).hånd()).hasSize(27);
    }

    @Test
    void ulovligeTrekkBeholderBådeHåndOgTur() {
        start(STANDARD, "Q Q", "4 4 A 2 3♣");
        assertThatIllegalArgumentException().isThrownBy(() -> pass(KARI));
        assertThatIllegalArgumentException().isThrownBy(() -> spill(OLA, "A"));
        assertThatIllegalStateException().isThrownBy(parti::nesteRunde);
        var fremmed = velg(KARI, "Q");
        spill(KARI, "Q Q");
        var før = vis(OLA);
        for (var feil : List.of("4 4", "A 2", "2", "4 3♣")) {
            assertThatIllegalArgumentException().isThrownBy(() -> spill(OLA, feil));
        }
        var ess = velg(OLA, "A").getFirst();
        assertThatIllegalArgumentException().isThrownBy(() -> parti.utfør(OLA, new Bomstrekk.Spill(List.of(ess, ess))));
        assertThatIllegalArgumentException().isThrownBy(() -> parti.utfør(OLA, new Bomstrekk.Spill(fremmed)));
        assertThat(vis(OLA)).isEqualTo(før);
        spill(OLA, "3♣");
        assertThat(bord().topp()).isNull();
        assertThat(bord().påTur()).isEqualTo(OLA);
    }

    @Test
    void treKongerOgEnKongeMedToJokereGirUtslag() {
        start(new Bomsregler(2, true, false), "K K K", "K Joker Joker");
        spill(KARI, "K K K");
        spill(OLA, "K Joker Joker");
        assertThat(bord().topp()).isNull();
        assertThat(bord().sisteUtspill().likePåRad()).isEqualTo(6);
        assertThat(bord().sisteUtspill().verdi()).isEqualTo(KONGE);
        assertThat(bord().påTur()).isEqualTo(OLA);
    }

    @Test
    void jokerMåHaVerdiOgKanIkkeSlåEnToer() {
        start(new Bomsregler(1, true, false), "2 2", "Joker");
        spill(KARI, "2");
        var joker = velg(OLA, "Joker");
        assertThatIllegalArgumentException().isThrownBy(() -> spill(OLA, "Joker"));
        for (var verdi : List.of(ESS, JOKER)) {
            assertThatIllegalArgumentException().isThrownBy(() -> parti.utfør(OLA, new Bomstrekk.Spill(joker, verdi)));
        }
        parti.utfør(OLA, new Bomstrekk.Spill(joker, TO));
        spill(KARI, "2");
        assertThat(bord().topp().likePåRad()).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void treTreereGirBareUtslagMedHusregelen(boolean på) {
        start(new Bomsregler(1, true, på), "3 3", "Joker 3");
        spill(KARI, "3");
        parti.utfør(OLA, new Bomstrekk.Spill(velg(OLA, "Joker"), TRE));
        spill(KARI, "3");
        if (!på) {
            assertThat(bord().topp().likePåRad()).isEqualTo(3);
            spill(OLA, "3");
        }
        assertThat(bord().topp()).isNull();
        assertThat(bord().påTur()).isEqualTo(på ? KARI : OLA);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void fortsetterPåSammeBunkeNårKariGårUt(boolean perSvarer) {
        start(STANDARD, "4 4 4 4 5 5 5 5 6 6 6 Q Q", "", "K K");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6 6 6");
        pass(OLA, PER);
        spill(KARI, "Q Q");
        assertThat(bord().topp().verdi()).isEqualTo(DAME);
        pass(OLA);
        if (perSvarer) spill(PER, "K K");
        else pass(PER);
        assertThat(bord().påTur()).isEqualTo(perSvarer ? PER : OLA);
        assertThat(bord().topp()).isNull();
        assertThat(bord().plasser()).noneMatch(Bomsvisning.Plass::passet);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void olaSomHarPassetBegynnerEtterKariVedUtslagEllerPass(boolean utslag) {
        var siste = utslag ? "8 8" : "9 9";
        start(STANDARD, "4 4 4 4 5 5 5 5 6 7 7 " + siste, "", "8 8");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6");
        pass(OLA, PER);
        spill(KARI, "7 7");
        pass(OLA);
        spill(PER, "8 8");
        spill(KARI, siste);
        if (!utslag) {
            assertThat(bord().påTur()).isEqualTo(PER);
            pass(PER);
        }
        assertThat(bord().påTur()).isEqualTo(OLA);
        assertThat(bord().topp()).isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void kløverTreFørFemmerenGirSeierOgOmvendtGirTap(boolean kløverFørst) {
        start(STANDARD, "7 7 7 7 8 8 8 8 9 9 9 5 3♣", "4 10 10 10");
        spill(KARI, "7 7 7 7");
        spill(KARI, "8 8 8 8");
        spill(KARI, "9 9 9");
        spill(OLA, "10 10 10");
        pass(KARI);
        spill(OLA, "4");
        if (kløverFørst) {
            spill(KARI, "3♣");
            assertThat(bord().påTur()).isEqualTo(KARI);
            spill(KARI, "5");
        } else {
            spill(KARI, "5");
            assertThat(bord().automatiskBoms()).isNull();
            assertThat(bord().topp().verdi()).isEqualTo(FEM);
            assertThat(bord().hånd()).singleElement().matches(Bomsregler::kløverTre);
            pass(OLA);
            spill(KARI, "3♣");
            assertThat(bord().automatiskBoms()).isEqualTo(KARI);
        }
        assertThat(bord().fase()).isEqualTo(RUNDE_FERDIG);
        assertThat(bord().plasser().getFirst().rolle()).isEqualTo(kløverFørst ? PRESIDENT : BOMS);
    }

    @Test
    void kløverTrePåTomtBordGirNyttUtspillOgSeierMedEssOgJoker() {
        start(new Bomsregler(1, true, false), "4 4 4 4 5 5 5 5 6 6 A♦ Joker 3♣", "");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6 6");
        pass(OLA);
        assertThat(bord().topp()).isNull();
        var maskin = new EnkelBomsstrategi();
        parti.utfør(KARI, maskin.velg(bord()));
        assertThat(bord().sisteUtspill().kort()).singleElement().matches(Bomsregler::kløverTre);
        assertThat(bord().automatiskBoms()).isNull();
        assertThat(bord().topp()).isNull();
        assertThat(bord().påTur()).isEqualTo(KARI);
        parti.utfør(KARI, maskin.velg(bord()));
        assertThat(bord().sisteUtspill().verdi()).isEqualTo(ESS);
        assertThat(bord().plasser().getFirst().rolle()).isEqualTo(PRESIDENT);
    }

    @Test
    void bareKløverTreIgjenKanPasseEllerSpilleOgTape() {
        start(STANDARD, "4 4 4 4 5 5 5 5 6 6 6 6 3♣", "7 8");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6 6 6");
        pass(OLA);
        spill(KARI, "6");
        spill(OLA, "7");
        assertThat(bord().kanPasse()).isTrue();
        pass(KARI);
        assertThat(bord().automatiskBoms()).isNull();
        spill(OLA, "8");
        spill(KARI, "3♣");
        assertThat(bord().automatiskBoms()).isEqualTo(KARI);
    }

    @Test
    void toRunderMedSammePlasserOgBytteAvRoller() {
        start(STANDARD, "4 4 4 4 5 5 5 5 6 6 6 6 7", "");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6 6 6 6");
        spill(KARI, "7");
        assertThat(bord().plasser()).extracting(Bomsvisning.Plass::rolle).containsExactly(PRESIDENT, BOMS);
        parti.nesteRunde(stokk(0, "7 7", "8 8 8 8 9 9 9 9 10 10 10 2 2"));
        assertThat(bord().giver()).isEqualTo(OLA);
        assertThat(bord().runde()).isEqualTo(2);
        var hånd = bord().hånd();
        bytt(KARI, "7 7");
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(KARI, "7 7"));
        assertThat(bord().hånd()).isEqualTo(hånd);
        bytt(OLA, "2 2");
        assertThat(bord().påTur()).isEqualTo(OLA);
        spill(OLA, "8 8 8 8");
        spill(OLA, "9 9 9 9");
        spill(OLA, "10 10 10");
        pass(KARI);
        spill(OLA, "7 7");
        var slutt = bord();
        assertThat(slutt.plasser()).extracting(Bomsvisning.Plass::rolle).containsExactly(BOMS, PRESIDENT);
        for (var plass : slutt.plasser()) {
            assertThat(plass.resultat()).containsOnly(entry(PRESIDENT, 1), entry(BOMS, 1));
        }
        assertThatIllegalArgumentException().isThrownBy(() -> pass(KARI));
        assertThat(bord()).isEqualTo(slutt);
    }

    @Test
    void femSpillereGirUjevnUtdelingOgNøytralStårOverByttet() {
        start(STANDARD, "4 4 4 4 5 5 5 5 6 6 6", "7 7 7 7 8 8 8 8 9 9 9",
                "10 10 10 10 J J J J Q Q", "K K K K A A A A 2 3♣", "");
        spill(KARI, "4 4 4 4");
        spill(KARI, "5 5 5 5");
        spill(KARI, "6 6 6");
        spill(OLA, "9 9 9");
        pass(PER, LISE, MARI);
        spill(OLA, "7 7 7 7");
        spill(OLA, "8 8 8 8");
        spill(PER, "10 10 10 10");
        spill(PER, "J J J J");
        spill(PER, "Q Q");
        pass(LISE, MARI);
        spill(LISE, "K K K K");
        spill(LISE, "A A A A");
        spill(LISE, "2");
        pass(MARI);
        spill(LISE, "3♣");
        assertThat(bord().plasser().get(2).rolle()).isEqualTo(NØYTRAL);
        assertThat(bord().plasser().get(2).resultat()).isEmpty();
        parti.nesteRunde(stokk(0, "2", "3♣ 5", "4", "", "A A A A 7 7 7 7 8 8"));
        assertThat(bord().giver()).isEqualTo(LISE);
        assertThat(bord().plasser()).extracting(Bomsvisning.Plass::antallPåHånden).containsExactly(11, 10, 10, 10, 11);
        var hånd = vis(PER).hånd();
        assertThat(vis(PER).bytte()).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(PER, hånd.getFirst().toString()));
        bytt(KARI, "3♣ 5");
        bytt(OLA, "4");
        bytt(MARI, "2");
        bytt(LISE, "A A");
        assertThat(vis(PER).hånd()).isEqualTo(hånd);
        assertThat(vis(LISE).hånd()).anyMatch(Bomsregler::kløverTre);
        assertThat(bord().påTur()).isEqualTo(LISE);
    }

    @Test
    void automatiskBomsReservererSisteplassOgAlleBytterSamtidig() throws Exception {
        start(new Bomsregler(3, true, false), "Q Q Q Q K K K K A A A A 2 3♣", "4 4 4 4 5 5 5 5 6 6 6 6 7 7",
                "8 8 8 8 9 9 9 9 10 10 10 10 J J", "");
        spill(KARI, "Q Q Q Q");
        spill(KARI, "K K K K");
        spill(KARI, "A A A A");
        spill(KARI, "2");
        pass(OLA, PER, LISE);
        spill(KARI, "3♣");
        assertThat(bord().automatiskBoms()).isEqualTo(KARI);
        assertThat(bord().plasser().getFirst().plassering()).isEqualTo(4);
        spill(OLA, "4 4 4 4");
        spill(OLA, "5 5 5 5");
        spill(OLA, "6 6 6 6");
        spill(OLA, "7 7");
        spill(PER, "J J");
        pass(LISE);
        spill(PER, "8 8 8 8");
        spill(PER, "9 9 9 9");
        spill(PER, "10 10 10 10");
        assertThat(bord().plasser()).extracting(Bomsvisning.Plass::rolle)
                .containsExactly(BOMS, PRESIDENT, VISEPRESIDENT, VISEBOMS);

        parti.nesteRunde(stokk(3, "4 4", "5", "Joker A A 6 6 6 6 7 7 7 7 8 8 8", "3♣ Joker Joker 2 2 A"));
        assertThat(bord().giver()).isEqualTo(KARI);
        assertThat(bord().påTur()).isNull();
        assertThat(bord().bytte().pålagt()).containsExactly(TO, TO);
        assertThat(vis(LISE).bytte().pålagt()).containsExactly(ESS);
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(KARI, "Joker 2"));
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(KARI, "3♣ 2"));
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(KARI, "A 2"));
        assertThatIllegalArgumentException().isThrownBy(() -> bytt(LISE, "Joker"));
        var før = vis(OLA).hånd();
        var toere = velg(KARI, "2 2");
        bytt(KARI, "2 2");
        bytt(OLA, "4 4");
        bytt(PER, "5");
        assertThat(vis(OLA).hånd()).isEqualTo(før);
        var melding = new ObjectMapper().writeValueAsString(vis(OLA));
        toere.forEach(id -> assertThat(melding).doesNotContain(id.toString()));
        bytt(LISE, "A");
        assertThat(vis(OLA).hånd()).extracting(Kort::id).containsAll(toere);
        assertThat(vis(PER).hånd()).extracting(Kort::verdi).contains(ESS);
        assertThat(bord().påTur()).isEqualTo(KARI);
        assertThat(bord().plasser()).extracting(Bomsvisning.Plass::antallPåHånden).containsExactly(13, 14, 14, 14);
    }
}
