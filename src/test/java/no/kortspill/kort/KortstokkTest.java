package no.kortspill.kort;

import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class KortstokkTest {
    @Test
    void vanligStokkInneholderAlleKortÉnGang() {
        var stokk = new Kortstokk();
        stokk.stokk();
        var kort = stokk.delUt(52);
        assertThat(kort).extracting(Kort::toString)
                .doesNotHaveDuplicates().contains("A♠", "10♥", "2♣", "K♦").doesNotContain("Joker");
        assertThat(stokk.antallIgjen()).isZero();
        assertThatIllegalStateException().isThrownBy(stokk::delUt);
    }

    @Test
    void likeKortOgJokereHarEgneIdentiteter() {
        var stokk = new Kortstokk(2, 3);
        stokk.stokk();
        var kort = stokk.delUt(107);
        assertThat(kort).extracting(Kort::id).doesNotHaveDuplicates();
        assertThat(kort).filteredOn(k -> k.toString().equals("A♠")).hasSize(2);
        assertThat(kort).filteredOn(k -> k.verdi() == Verdi.JOKER)
                .hasSize(3).allMatch(k -> k.sort() == null);
    }

    @Test
    void fastStartverdiGirSammeUtdeling() {
        var første = new Kortstokk(1, 0, new Random(42));
        var andre = new Kortstokk(1, 0, new Random(42));
        første.stokk();
        andre.stokk();
        assertThat(første.delUt(52)).isEqualTo(andre.delUt(52));
    }

    @Test
    void nyStokkingSamlerInnDeSammeKortene() {
        var stokk = new Kortstokk(1, 1, new Random(15));
        var før = stokk.delUt(53);
        stokk.stokk();
        assertThat(stokk.antallIgjen()).isEqualTo(53);
        assertThat(stokk.delUt(53)).containsExactlyInAnyOrderElementsOf(før).isNotEqualTo(før);
    }

    @Test
    void ugyldigUtdelingEndrerIkkeAntallKort() {
        var stokk = new Kortstokk();
        stokk.delUt();
        stokk.delUt(48);
        assertThatIllegalArgumentException().isThrownBy(() -> stokk.delUt(4));
        assertThatIllegalArgumentException().isThrownBy(() -> stokk.delUt(-1));
        assertThat(stokk.antallIgjen()).isEqualTo(3);
    }

    @Test
    void avviserUgyldigeKortOgStokker() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Kortstokk(0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new Kortstokk(1, -1));
        var id = UUID.randomUUID();
        assertThatIllegalArgumentException().isThrownBy(() -> new Kort(id, Verdi.ESS, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new Kort(id, Verdi.JOKER, Sort.SPAR));
    }
}
