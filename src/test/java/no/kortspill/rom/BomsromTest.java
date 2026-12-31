package no.kortspill.rom;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import no.kortspill.spill.boms.Bomsregler;
import no.kortspill.spill.boms.Bomstrekk;
import no.kortspill.spill.boms.Bomsvisning;
import no.kortspill.spill.boms.EnkelBomsstrategi;
import org.junit.jupiter.api.Test;

import static no.kortspill.spill.boms.Bomsvisning.Fase.*;
import static org.assertj.core.api.Assertions.*;

class BomsromTest {
    private static final class Fane implements Rom.Mottaker {
        Rom.Visning sist;
        public void utløp() {}
        public void leggIKø(Rom.Visning visning) { sist = visning; }
        Bomsvisning spill() { return (Bomsvisning) sist.spill(); }
        Rom.Handling handling(String type) {
            return new Rom.Handling(UUID.randomUUID(), sist.steg(), type, null, null, null);
        }
    }

    private final ObjectMapper json = new ObjectMapper();
    private final UUID vert = UUID.randomUUID();
    private final Fane kari = new Fane();
    private final ArrayDeque<Runnable> kø = new ArrayDeque<>();
    private final Bomsbord bord = new Bomsbord();
    private final Rom rom = new Rom("ABC123", vert, "Kari", bord, Instant::now, kø::add);
    private final Bomsregler regler = new Bomsregler(3, true, true);

    private void start(int maskiner) {
        rom.kobleTil(vert, kari);
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "REGLER", null, null,
                json.valueToTree(regler)));
        for (int i = 0; i < maskiner; i++) rom.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        rom.utfør(kari, kari.handling("START"));
        assertThat(kari.sist.spillId()).isEqualTo("boms");
        assertThat(kari.spill().regler()).isEqualTo(regler);
    }

    // Rommet stokker selv. Spillerens valg følger den faktiske, personlige visningen.
    private void spillFerdig() {
        for (int i = 0; kari.spill().fase() != RUNDE_FERDIG; i++) {
            assertThat(i).isLessThan(300);
            if (!kø.isEmpty()) {
                kø.remove().run();
            } else {
                var id = UUID.randomUUID();
                var steg = kari.sist.steg();
                var valg = switch (new EnkelBomsstrategi().velg(kari.spill())) {
                    case Bomstrekk.Spill s -> new Rom.Handling(id, steg, "SPILL", s.kort(), null, null,
                            null, null, null, s.jokerverdi(), null);
                    case Bomstrekk.Bytt b -> new Rom.Handling(id, steg, "BYTT", b.kort(), null, null);
                    case Bomstrekk.Pass p -> kari.handling("PASS");
                };
                rom.utfør(kari, valg);
                assertThat(kari.sist.feil()).isNull();
            }
        }
    }

    @Test
    void husreglerKreverRiktigeFelterOgTyper() {
        com.fasterxml.jackson.databind.node.ObjectNode valg = json.valueToTree(regler);
        bord.velgRegler(valg);
        for (var feil : List.of(json.createObjectNode(), valg.deepCopy().put("jokere", "2"),
                valg.deepCopy().put("jokere", 4), valg.deepCopy().put("treTreere", 1),
                valg.deepCopy().put("sjanse", true))) {
            assertThatIllegalArgumentException().isThrownBy(() -> bord.velgRegler(feil));
        }
        assertThat(bord.regler()).isEqualTo(regler);
    }

    @Test
    void fireMaskinerSpillerToRunderOgBareNyttPartiNullstillerResultatet() {
        start(4);
        spillFerdig();
        var første = kari.spill();
        var neste = kari.handling("NESTE_RUNDE");
        for (var feil : List.of("REGLER", "START", "LEGG_TIL_MASKIN", "PAUSE")) {
            rom.utfør(kari, kari.handling(feil));
            assertThat(kari.sist.feil()).isNotBlank();
            assertThat(kari.spill()).isEqualTo(første);
        }
        rom.utfør(kari, neste);
        rom.utfør(kari, neste);
        assertThat(kari.spill().runde()).isEqualTo(2);
        assertThat(kari.spill().fase()).isEqualTo(KORTBYTTE);
        assertThat(kari.spill().giver()).isEqualTo(første.plasser().stream()
                .filter(p -> p.plassering() == 5).findFirst().orElseThrow().plassId());
        spillFerdig();
        assertThat(kari.spill().plasser()).extracting(Bomsvisning.Plass::plassering)
                .containsExactlyInAnyOrder(1, 2, 3, 4, 5);
        rom.utfør(kari, kari.handling("AVSLUTT"));
        assertThat(kari.spill()).isNull();
        rom.utfør(kari, kari.handling("START"));
        assertThat(kari.spill().runde()).isOne();
        assertThat(kari.spill().plasser()).allMatch(p -> p.resultat().isEmpty() && p.rolle() == null);
    }

    @Test
    void spillbytteKreverAvsluttetPartiOgBeholderBareHusreglene() {
        start(1);
        spillFerdig();
        var resultat = kari.spill();
        rom.utfør(kari, byttTil("idiot"));
        assertThat(kari.sist.feil()).contains("avslutt");
        assertThat(kari.spill()).isEqualTo(resultat);
        rom.utfør(kari, kari.handling("AVSLUTT"));
        rom.utfør(kari, byttTil("idiot"));
        assertThat(kari.sist.spillId()).isEqualTo("idiot");
        assertThat(kari.sist.spill()).isNull();
        rom.utfør(kari, byttTil("boms"));
        assertThat(kari.sist.regler()).isEqualTo(regler);
        assertThat(kari.sist.sisteTrekk()).isNull();
        rom.utfør(kari, kari.handling("START"));
        assertThat(kari.spill().runde()).isOne();
        assertThat(kari.spill().plasser()).allMatch(p -> p.rolle() == null && p.resultat().isEmpty());
    }

    private Rom.Handling byttTil(String spillId) {
        return new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT_SPILL", null, null, null,
                null, null, null, null, spillId);
    }

    @Test
    void vennOvertarMaskinUnderKortbytteUtenÅMisteValget() {
        start(1);
        spillFerdig();
        rom.utfør(kari, kari.handling("NESTE_RUNDE"));
        var maskin = kari.sist.deltakere().getLast();
        var før = bord.visningFor(maskin.plass());
        assertThat(kø).hasSize(1);
        rom.utfør(kari, kari.handling("PAUSE"));
        rom.utfør(kari, kari.handling("FORTSETT"));
        kø.remove().run();
        assertThat(bord.visningFor(maskin.plass())).isEqualTo(før);

        var økt = UUID.randomUUID();
        var ola = new Fane();
        rom.bliMed(økt, "Ola");
        rom.kobleTil(økt, ola);
        assertThat(ola.spill()).isNull();
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT_SPILLER", null, null, null,
                maskin.deltakerId(), ola.sist.minId(), null));
        kø.remove().run();
        assertThat(ola.spill()).isEqualTo(før);
        assertThat(kø).isEmpty();
        var valg = (Bomstrekk.Bytt) new EnkelBomsstrategi().velg(kari.spill());
        var steg = ola.sist.steg();
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT", valg.kort(), null, null));
        assertThat(ola.sist.steg()).isEqualTo(steg);
        assertThat(ola.spill().hånd()).isEqualTo(før.hånd());
        assertThat(ola.sist.sisteTrekk()).isNull();
        rom.kobleFra(kari);
        rom.kobleTil(vert, kari);
        assertThat(kari.spill().bytte()).isNull();
        var svar = (Bomstrekk.Bytt) new EnkelBomsstrategi().velg(ola.spill());
        rom.utfør(ola, new Rom.Handling(UUID.randomUUID(), steg, "BYTT", svar.kort(), null, null));
        assertThat(ola.spill().fase()).isEqualTo(SPILL);
        assertThat(ola.spill().påTur()).isEqualTo(før.giver());
    }
}
