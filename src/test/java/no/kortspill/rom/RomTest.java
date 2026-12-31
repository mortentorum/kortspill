package no.kortspill.rom;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import no.kortspill.spill.idiot.EnkelIdiotstrategi;
import no.kortspill.spill.idiot.Idiotregler;
import no.kortspill.spill.idiot.Idiotvisning;
import no.kortspill.spill.boms.Bomsregler;
import no.kortspill.spill.boms.Bomsvisning;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class RomTest {
    private static final class Fane implements Rom.Mottaker {
        Rom.Visning sist;
        boolean utløpt;

        public void utløp() {
            utløpt = true;
        }

        public void leggIKø(Rom.Visning visning) {
            sist = visning;
        }

        Idiotvisning spill() { return (Idiotvisning) sist.spill(); }

        Rom.Handling handling(String type) {
            return new Rom.Handling(UUID.randomUUID(), sist.steg(), type, null, null, null);
        }

        Rom.Handling byttTil(String spillId) {
            return new Rom.Handling(UUID.randomUUID(), sist.steg(), "BYTT_SPILL", null, null, null,
                    null, null, null, null, spillId);
        }
    }

    private final UUID vert = UUID.randomUUID();
    private final UUID gjest = UUID.randomUUID();
    private final Fane kari = new Fane();
    private final Fane ola = new Fane();
    private final Rom rom = new Rom("ABC123", vert, "Kari", new Idiotbord());

    private void samleSpillere() {
        rom.kobleTil(vert, kari);
        rom.bliMed(gjest, "Ola");
        rom.kobleTil(gjest, ola);
    }

    private final ArrayDeque<Runnable> kø = new ArrayDeque<>();

    private Rom medMaskiner(int antall) {
        var bord = new Rom("ABC123", vert, "Kari", new Idiotbord(), Instant::now, kø::add);
        bord.kobleTil(vert, kari);
        for (int i = 0; i < antall; i++) bord.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        return bord;
    }

    private Rom.Handling fjern(UUID id) {
        return new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "FJERN_MASKIN", null, null, null, id, null, null);
    }

    @Test
    void spillbytteBeholderPlasserOgChatOgGirAlleNyeSteg() {
        samleSpillere();
        rom.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        var ekstra = UUID.randomUUID();
        var venter = new Fane();
        rom.bliMed(ekstra, "Ola");
        rom.kobleTil(ekstra, venter);
        rom.skriv(ola, UUID.randomUUID(), "En runde Boms?");
        var før = kari.sist;
        var gammeltSteg = ola.sist.steg();
        var start = kari.handling("START");
        var bytte = kari.byttTil("boms");
        rom.utfør(kari, bytte);
        assertThat(kari.sist.feil()).isNull();
        assertThat(rom.spillId()).isEqualTo("boms");
        assertThat(kari.sist.regler()).isEqualTo(Bomsregler.STANDARD);
        assertThat(kari.sist.vert()).isEqualTo(før.vert());
        assertThat(kari.sist.deltakere()).isEqualTo(før.deltakere());
        assertThat(kari.sist.ventende()).isEqualTo(før.ventende()).hasSize(1);
        assertThat(ola.sist.ventende()).isEmpty();
        assertThat(ola.sist.meldinger()).isEqualTo(før.meldinger()).hasSize(1);
        assertThat(ola.sist.steg()).isNotEqualTo(gammeltSteg);
        assertThat(kari.sist.steg()).isNotEqualTo(før.steg());
        assertThat(venter.sist.spillId()).isEqualTo("boms");
        assertThat(venter.sist.minPlass()).isNull();
        assertThat(venter.sist.deltakere()).isEmpty();
        assertThat(venter.sist.meldinger()).isEmpty();
        assertThat(venter.sist.regler()).isNull();
        var etter = kari.sist;
        rom.utfør(kari, bytte);
        assertThat(kari.sist).isEqualTo(etter);
        rom.utfør(kari, start);
        assertThat(kari.sist.feil()).contains("endret");
        assertThat(kari.sist.spill()).isNull();
    }

    @Test
    void bareVertenKanBytteOgBareMellomPartier() {
        samleSpillere();
        var før = kari.sist;
        rom.utfør(ola, ola.byttTil("boms"));
        assertThat(ola.sist.feil()).contains("verten");
        assertThat(kari.sist).isSameAs(før);
        for (var id : new String[]{null, "ukjent", "idiot"}) {
            rom.utfør(kari, kari.byttTil(id));
            assertThat(kari.sist.feil()).isNotBlank();
            assertThat(kari.sist.steg()).isEqualTo(før.steg());
            assertThat(rom.spillId()).isEqualTo("idiot");
        }
        for (var type : List.of("START", "PAUSE", "FORTSETT")) {
            rom.utfør(kari, kari.handling(type));
            var underveis = kari.sist;
            rom.utfør(kari, kari.byttTil("boms"));
            assertThat(kari.sist.feil()).contains("Avslutt");
            assertThat(kari.sist.spill()).isEqualTo(underveis.spill());
            assertThat(kari.sist.pause()).isEqualTo(underveis.pause());
            assertThat(kari.sist.steg()).isEqualTo(underveis.steg());
        }
    }

    @Test
    void gammeltMaskinvalgOgKortbytteKanIkkePåvirkeNyttSpill() {
        var bord = medMaskiner(1);
        bord.utfør(kari, kari.handling("START"));
        var klar = kari.handling("KLAR");
        assertThat(kø).hasSize(1);
        bord.utfør(kari, kari.handling("AVSLUTT"));
        bord.utfør(kari, kari.byttTil("boms"));
        bord.utfør(kari, kari.handling("START"));
        var ny = kari.sist;
        assertThat(ny.spill()).isInstanceOf(Bomsvisning.class);
        kø.remove().run();
        assertThat(kari.sist).isSameAs(ny);
        bord.utfør(kari, klar);
        assertThat(kari.sist.feil()).contains("endret");
        assertThat(kari.sist.spill()).isEqualTo(ny.spill());
    }

    @Test
    void bareVertenKanFylleLedigePlasserMedMaskinerMellomPartier() {
        samleSpillere();
        rom.utfør(ola, ola.handling("LEGG_TIL_MASKIN"));
        assertThat(ola.sist.feil()).isNotBlank();
        rom.utfør(kari, fjern(ola.sist.minId()));
        assertThat(kari.sist.feil()).isNotBlank();
        for (int i = 0; i < 3; i++) rom.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        rom.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        assertThat(kari.sist.feil()).contains("fullt");
        assertThat(kari.sist.deltakere()).hasSize(5).extracting(Rom.Deltaker::navn).doesNotHaveDuplicates();
        var maskin = kari.sist.deltakere().getLast();
        assertThat(maskin.maskin()).isTrue();
        assertThat(rom.deltar(maskin.deltakerId())).isFalse();
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "GI_VERT", null, null, null,
                null, maskin.deltakerId(), null));
        assertThat(kari.sist.feil()).isNotBlank();
        rom.utfør(kari, fjern(maskin.deltakerId()));
        assertThat(kari.sist.deltakere()).hasSize(4);
        rom.utfør(kari, kari.handling("START"));
        rom.utfør(kari, fjern(kari.sist.deltakere().getLast().deltakerId()));
        assertThat(kari.sist.feil()).isNotBlank();
        rom.utfør(kari, kari.handling("LEGG_TIL_MASKIN"));
        assertThat(kari.sist.feil()).isNotBlank();
        assertThat(kari.spill().plasser()).hasSize(4);
        rom.utfør(kari, kari.handling("AVSLUTT"));
    }

    @Test
    void pauseOgSpillerbytteForkasterPlanlagteTrekk() {
        var bord = medMaskiner(1);
        bord.utfør(kari, kari.handling("START"));
        var før = kari.spill();
        bord.skriv(kari, UUID.randomUUID(), "Hei!");
        assertThat(kø).hasSize(1);
        bord.utfør(kari, kari.handling("PAUSE"));
        bord.utfør(kari, kari.handling("FORTSETT"));
        kø.remove().run();
        assertThat(kari.spill()).isEqualTo(før);
        bord.bliMed(gjest, "Ola");
        bord.kobleTil(gjest, ola);
        var maskin = kari.sist.deltakere().getLast();
        bord.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT_SPILLER", null, null, null,
                maskin.deltakerId(), ola.sist.minId(), null));
        var overtatt = ola.sist;
        assertThat(overtatt.minPlass()).isEqualTo(maskin.plass());
        assertThat(ola.spill().valg().kanBytte()).isTrue();
        kø.remove().run();
        assertThat(ola.sist).isSameAs(overtatt);
        assertThat(kø).isEmpty();
    }

    @Test
    void maskinerVenterPåMenneskerOgHolderIkkeRommetÅpent() {
        var bord = medMaskiner(2);
        bord.utfør(kari, kari.handling("START"));
        var før = kari.spill();
        bord.kobleFra(kari);
        kø.remove().run();
        kø.remove().run();
        assertThat(kø).isEmpty();
        bord.kobleTil(vert, kari);
        assertThat(kari.spill()).isEqualTo(før);
        assertThat(kø).hasSize(2);
        bord.kobleFra(kari);
        assertThat(bord.utløpt(Instant.now().plusSeconds(1801))).isTrue();
    }

    @Test
    void énNettleserKanSpilleMedFireMaskinerOgEndreBordetEtterpå() {
        var bord = medMaskiner(4);
        bord.utfør(kari, kari.handling("START"));
        var strategi = new EnkelIdiotstrategi();
        for (int i = 0; kari.spill().fase() != Idiotvisning.Fase.FERDIG; i++) {
            assertThat(i).isLessThan(1000);
            if (!kø.isEmpty()) {
                kø.remove().run();
            } else {
                var trekk = strategi.velg(kari.spill());
                bord.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), trekk.type().name(),
                        trekk.kort(), trekk.posisjon(), null));
                assertThat(kari.sist.feil()).isNull();
            }
        }
        assertThat(kari.spill().plasseringer()).hasSize(5);
        assertThat(kø).isEmpty();
        var deltakere = kari.sist.deltakere();
        var giver = kari.spill().giver();
        var indeks = deltakere.stream().map(Rom.Deltaker::plass).toList().indexOf(giver);
        var neste = deltakere.get((indeks + 1) % 5);
        bord.utfør(kari, fjern(deltakere.get(indeks == 0 ? 2 : indeks).deltakerId()));
        assertThat(kari.spill()).isNull();
        bord.utfør(kari, kari.handling("START"));
        assertThat(kari.spill().giver()).isEqualTo(neste.plass());
        assertThat(kari.spill().plasser()).hasSize(4);
    }

    @Test
    void varslerFørSlettingOgLarEnSpillerBeholdeRommet() {
        var nå = new java.util.concurrent.atomic.AtomicReference<>(Instant.EPOCH);
        var bord = new Rom("ABC123", vert, "Kari", new Idiotbord(), nå::get, kø::add);
        bord.kobleTil(vert, kari);
        bord.bliMed(gjest, "Ola");
        bord.kobleTil(gjest, ola);
        nå.set(Instant.EPOCH.plusSeconds(7200));
        bord.vedlikehold(nå.get());
        assertThat(kari.sist.fristMs()).isEqualTo(7_500_000L);
        bord.utfør(ola, ola.handling("BEHOLD"));
        assertThat(kari.sist.fristMs()).isNull();
        nå.set(nå.get().plusSeconds(7200));
        bord.vedlikehold(nå.get());
        assertThat(bord.utløpt(nå.get().plusSeconds(299))).isFalse();
        assertThat(bord.utløpt(nå.get().plusSeconds(300))).isTrue();
        assertThat(kari.utløpt && ola.utløpt).isTrue();
        assertThat(bord.kobleTil(gjest, ola)).isFalse();
    }

    @Test
    void enVentendeKanIkkeHoldeEtForlattRomÅpent() {
        samleSpillere();
        rom.utfør(kari, kari.handling("START"));
        var ny = UUID.randomUUID();
        var venter = new Fane();
        rom.bliMed(ny, "Kari");
        rom.kobleTil(ny, venter);
        rom.kobleFra(kari);
        rom.kobleFra(ola);
        assertThat(rom.utløpt(Instant.now().plusSeconds(1799))).isFalse();
        assertThat(rom.utløpt(Instant.now().plusSeconds(1801))).isTrue();
        assertThat(venter.utløpt).isTrue();
    }

    @Test
    void vertenSkifterEtterNittiSekunderUtenÅpneFanerOgVedReturTilTomtBord() {
        var start = Instant.EPOCH;
        var bord = new Rom("ABC123", vert, "Kari", new Idiotbord(), () -> start, kø::add);
        var kopi = new Fane();
        bord.kobleTil(vert, kari);
        bord.kobleTil(vert, kopi);
        bord.bliMed(gjest, "Ola");
        bord.kobleTil(gjest, ola);
        var tredje = UUID.randomUUID();
        var per = new Fane();
        bord.bliMed(tredje, "Per");
        bord.kobleTil(tredje, per);
        bord.utfør(kari, kari.handling("START"));
        var før = ola.spill();
        bord.kobleFra(kari);
        bord.vedlikehold(start.plusSeconds(91));
        assertThat(ola.sist.vert()).isEqualTo(kari.sist.minPlass());
        bord.kobleFra(kopi);
        bord.vedlikehold(start.plusSeconds(89));
        assertThat(ola.sist.vert()).isEqualTo(kari.sist.minPlass());
        bord.vedlikehold(start.plusSeconds(90));
        assertThat(ola.sist.vert()).isEqualTo(ola.sist.minPlass());
        bord.kobleTil(vert, kari);
        assertThat(kari.sist.vert()).isEqualTo(ola.sist.minPlass());
        assertThat(ola.spill()).isEqualTo(før);
        var venter = UUID.randomUUID();
        bord.bliMed(venter, "Lise");
        bord.kobleTil(venter, new Fane());
        bord.kobleFra(ola);
        bord.kobleFra(kari);
        bord.kobleFra(per);
        bord.kobleTil(tredje, per);
        assertThat(per.sist.vert()).isEqualTo(per.sist.minPlass());
        bord.kobleTil(gjest, ola);
        assertThat(ola.sist.vert()).isEqualTo(per.sist.minPlass());
    }

    @Test
    void bareVertenStyrerPartietOgPauseStopperTrekkMenIkkeChat() {
        samleSpillere();
        rom.utfør(kari, kari.handling("START"));
        for (var type : List.of("GI_VERT", "PAUSE", "FORTSETT", "AVSLUTT")) {
            rom.utfør(ola, ola.handling(type));
            assertThat(ola.sist.feil()).isNotBlank();
        }
        var før = ola.spill();
        var gammel = ola.handling("KLAR");
        rom.utfør(kari, kari.handling("PAUSE"));
        rom.utfør(ola, ola.handling("KLAR"));
        assertThat(ola.sist.feil()).contains("pause");
        rom.skriv(ola, UUID.randomUUID(), "Pause");
        assertThat(kari.sist.meldinger()).hasSize(1);
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "GI_VERT", null, null, null,
                null, ola.sist.minId(), null));
        rom.utfør(kari, kari.handling("FORTSETT"));
        assertThat(kari.sist.feil()).isNotBlank();
        assertThat(ola.sist.pause()).isTrue();
        rom.utfør(ola, ola.handling("FORTSETT"));
        rom.utfør(ola, gammel);
        assertThat(ola.sist.feil()).isNotBlank();
        assertThat(ola.spill()).isEqualTo(før);
    }

    @Test
    void bareVertenKanFlytteEnPlassOgAlleGamleFanerMisterTilgang() {
        samleSpillere();
        var kopi = new Fane();
        rom.kobleTil(gjest, kopi);
        rom.utfør(kari, kari.handling("START"));
        rom.skriv(ola, UUID.randomUUID(), "Hei");
        var før = ola.sist;
        var ny = new Fane();
        var økt = UUID.randomUUID();
        rom.bliMed(økt, "Ola");
        rom.kobleTil(økt, ny);
        assertThat(ny.spill()).isNull();
        assertThat(ny.sist.meldinger()).isEmpty();
        assertThat(ny.sist.deltakere()).isEmpty();
        assertThat(ola.sist.ventende()).isEmpty();
        assertThat(kari.sist.ventende()).hasSize(1);
        var gammelHandling = ola.handling("KLAR");
        var fra = før.minId();
        var til = ny.sist.minId();
        rom.utfør(ola, new Rom.Handling(UUID.randomUUID(), før.steg(), "BYTT_SPILLER", null, null, null, fra, til, null));
        assertThat(ola.sist.feil()).isNotBlank();
        assertThat(ny.spill()).isNull();
        var bytte = new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT_SPILLER", null, null, null, fra, til, null);
        rom.utfør(kari, bytte);
        assertThat(ny.spill()).isEqualTo(før.spill());
        assertThat(ny.sist.minPlass()).isEqualTo(før.minPlass());
        assertThat(ny.sist.steg()).isNotEqualTo(før.steg());
        assertThat(ny.sist.meldinger().getFirst().avsenderId()).isNotEqualTo(til);
        assertThat(ola.spill()).isNull();
        assertThat(kopi.sist.meldinger()).isEmpty();
        var ventevisning = kopi.sist;
        rom.utfør(ola, gammelHandling);
        rom.skriv(kopi, UUID.randomUUID(), "Ikke tillatt");
        rom.kobleFra(ola);
        rom.kobleTil(gjest, ola);
        assertThat(ola.spill()).isNull();
        assertThat(ny.spill()).isEqualTo(før.spill());
        assertThat(ny.sist.deltakere()).allMatch(Rom.Deltaker::tilkoblet);
        assertThat(ny.sist.meldinger()).hasSize(1);
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "BYTT_SPILLER", null, null, null, fra, til, null));
        assertThat(kari.sist.feil()).isNotBlank();
        rom.utfør(ny, ny.handling("KLAR"));
        assertThat(ny.spill().valg().kanMeldeKlar()).isFalse();
        assertThat(kopi.sist).isSameAs(ventevisning);
    }

    @Test
    void chatFølgerRommetUtenÅEndreTrekkEllerBekreftelser() {
        samleSpillere();
        var id = UUID.randomUUID();
        rom.skriv(kari, id, " Hei! ");
        rom.utfør(kari, kari.handling("START"));
        var klar = ola.handling("KLAR");
        var start = kari.sist.bekreftet();
        rom.skriv(kari, id, " Hei! ");
        rom.skriv(ola, UUID.randomUUID(), "Hei tilbake");
        assertThat(ola.sist.meldinger()).extracting(Romchat.Melding::tekst).containsExactly("Hei!", "Hei tilbake");
        assertThat(ola.sist.meldinger().getFirst().avsenderId()).isEqualTo(kari.sist.minId()).isNotEqualTo(vert);
        assertThat(kari.sist.bekreftet()).isEqualTo(start);
        rom.utfør(ola, klar);
        assertThat(ola.sist.bekreftet()).isEqualTo(klar.id());
        rom.kobleFra(ola);
        rom.skriv(ola, UUID.randomUUID(), "Frakoblet");
        rom.kobleTil(gjest, ola);
        assertThat(ola.sist.meldinger()).hasSize(2);
    }

    @Test
    void chatAvgrenserLengdeFrekvensOgHistorikk() {
        var chat = new Romchat();
        for (var tekst : List.of(" ", "x".repeat(301))) {
            assertThatIllegalArgumentException().isThrownBy(() ->
                    chat.skriv(UUID.randomUUID(), vert, "Kari", tekst, Instant.EPOCH));
        }
        for (int i = 0; i < 5; i++) chat.skriv(UUID.randomUUID(), vert, "Kari", "x".repeat(300), Instant.EPOCH);
        assertThatIllegalArgumentException().isThrownBy(() ->
                chat.skriv(UUID.randomUUID(), vert, "Kari", "Hei", Instant.EPOCH.plusSeconds(9)));
        for (int i = 1; i <= 100; i++) {
            chat.skriv(UUID.randomUUID(), vert, "Kari", "Nr. " + i, Instant.EPOCH.plusSeconds(i * 10L));
        }
        assertThat(chat.historikk()).hasSize(100);
        assertThat(chat.historikk().getFirst().tekst()).isEqualTo("Nr. 1");
    }

    @Test
    void invitasjonerKreverEtGyldigOpphavUtenStiEllerBrukerinfo() {
        assertThat(Invitasjon.kontroller(URI.create("https://spill.example/"))).isEqualTo("https://spill.example");
        assertThat(Invitasjon.kontroller(URI.create("http://localhost:8091"))).isEqualTo("http://localhost:8091");
        for (var ugyldig : List.of("http://spill.example", "https://navn@spill.example", "/sti",
                "https://spill.example/sti", "https://spill.example?x", "https://spill.example/#x")) {
            assertThatIllegalArgumentException().isThrownBy(() -> Invitasjon.kontroller(URI.create(ugyldig)));
        }
    }

    @Test
    void bareVertenKanVelgeReglerOgStarteMedToTilFemTilkoblede() {
        rom.kobleTil(vert, kari);
        rom.utfør(kari, kari.handling("START"));
        assertThat(kari.sist.feil()).isNotBlank();
        rom.bliMed(gjest, "Ola");
        rom.utfør(kari, kari.handling("START"));
        assertThat(kari.spill()).isNull();
        rom.kobleTil(gjest, ola);
        rom.utfør(ola, ola.handling("START"));
        assertThat(ola.sist.feil()).isNotBlank();
        var json = new ObjectMapper();
        var utenBytte = new Idiotregler(false, true, false, true, false);
        rom.utfør(ola, new Rom.Handling(UUID.randomUUID(), ola.sist.steg(), "REGLER", null, null, json.valueToTree(utenBytte)));
        assertThat(ola.sist.regler()).isEqualTo(Idiotregler.STANDARD);
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "REGLER", null, null, json.valueToTree(utenBytte)));
        rom.utfør(kari, kari.handling("START"));
        assertThat(ola.spill().fase()).isEqualTo(Idiotvisning.Fase.SPILL);
        rom.utfør(kari, new Rom.Handling(UUID.randomUUID(), kari.sist.steg(), "REGLER", null, null, json.valueToTree(Idiotregler.STANDARD)));
        assertThat(kari.sist.feil()).isNotBlank();
        assertThat(kari.spill().regler()).isEqualTo(utenBytte);
        rom.bliMed(UUID.randomUUID(), "Per");
        assertThat(kari.sist.deltakere()).hasSize(2);
    }

    @Test
    void toFanerKanIkkeGjøreSammeTrekkToGanger() throws Exception {
        samleSpillere();
        rom.utfør(kari, kari.handling("START"));
        var klar = ola.handling("KLAR");
        rom.utfør(kari, kari.handling("KLAR"));
        rom.utfør(ola, klar);
        Fane spiller = kari.sist.minPlass().equals(kari.spill().påTur()) ? kari : ola;
        Fane kopi = new Fane();
        var sjanse = spiller.handling("SJANSE");
        rom.kobleTil(spiller == kari ? vert : gjest, kopi);
        var start = new CountDownLatch(1);
        try (var tråder = Executors.newVirtualThreadPerTaskExecutor()) {
            var oppgaver = List.of(spiller, kopi).stream().map(fane -> tråder.submit(() -> {
                start.await();
                rom.utfør(fane, sjanse);
                return true;
            })).toList();
            start.countDown();
            for (var oppgave : oppgaver) oppgave.get();
        }
        assertThat(kopi.sist.bekreftet()).isEqualTo(sjanse.id());
        assertThat(kopi.spill().antallITrekkbunken()).isEqualTo(33);
        rom.utfør(kopi, new Rom.Handling(UUID.randomUUID(), sjanse.steg(), "SJANSE", null, null, null));
        assertThat(kopi.sist.feil()).isNotBlank();
        assertThat(kopi.spill().antallITrekkbunken()).isEqualTo(33);
        rom.kobleFra(spiller);
        assertThat(kopi.sist.deltakere()).allMatch(Rom.Deltaker::tilkoblet);
    }

    @Test
    void bareRiktigØktFårTilbakeHåndenOgTrekket() throws Exception {
        samleSpillere();
        rom.utfør(kari, kari.handling("START"));
        rom.utfør(ola, ola.handling("KLAR"));
        rom.utfør(kari, kari.handling("KLAR"));
        var før = kari.sist;
        var ny = new Fane();
        rom.kobleFra(kari);
        assertThat(rom.kobleTil(UUID.randomUUID(), ny)).isFalse();
        assertThat(ny.sist).isNull();
        assertThat(ola.sist.deltakere().getFirst().tilkoblet()).isFalse();
        assertThat(rom.kobleTil(vert, ny)).isTrue();
        assertThat(ny.spill()).isEqualTo(før.spill());
        assertThat(ny.sist.steg()).isEqualTo(før.steg());
        var melding = new ObjectMapper().writeValueAsString(ny.sist);
        assertThat(melding).doesNotContain(vert.toString(), gjest.toString());
        ola.spill().hånd().forEach(k -> assertThat(melding).doesNotContain(k.id().toString()));
        rom.utfør(kari, kari.handling("SJANSE"));
        assertThat(ny.spill()).isEqualTo(før.spill());
    }

    @Test
    void romErUavhengigeOgBareTommeRomUtløper() {
        samleSpillere();
        var annet = new Rom("DEF456", vert, "Kari", new Idiotbord());
        var fane = new Fane();
        annet.kobleTil(vert, fane);
        var før = fane.sist;
        rom.utfør(kari, kari.handling("START"));
        assertThat(fane.sist).isSameAs(før);
        var senere = Instant.now().plusSeconds(1801);
        assertThat(annet.utløpt(senere)).isFalse();
        annet.kobleFra(fane);
        assertThat(annet.utløpt(senere)).isTrue();
    }

    @Test
    void bareLokalHttpFårØktkapselUtenSecure() {
        for (var vert : List.of("localhost:8091", "127.0.0.1:5173", "[::1]:8091")) {
            assertThat(Romressurs.øktkapsel(gjest, "http://" + vert, vert))
                    .contains("HttpOnly", "SameSite=Lax", "Path=/").doesNotContain("Secure", "Domain=");
            assertThat(Romressurs.øktkapsel(gjest, "https://" + vert, vert)).contains("; Secure");
        }
        assertThat(Romressurs.øktkapsel(gjest, "https://spill.example", "spill.example"))
                .contains("HttpOnly", "SameSite=Lax", "; Secure");
        assertThat(Romregister.gyldigOpphav("http://localhost.example", "localhost.example")).isFalse();
    }

    @Test
    void kontrollererOpphavOgAlleHusreglene() throws Exception {
        assertThat(Romregister.gyldigOpphav("https://spill.example", "spill.example")).isTrue();
        assertThat(Romregister.gyldigOpphav("https://annet.example", "spill.example")).isFalse();
        assertThat(Romregister.gyldigOpphav("http://spill.example", "spill.example")).isFalse();
        assertThat(Romregister.gyldigOpphav(null, "spill.example")).isFalse();
        var json = new ObjectMapper();
        var valg = json.valueToTree(Idiotregler.STANDARD);
        assertThat(Idiotbord.regler(valg)).isEqualTo(Idiotregler.STANDARD);
        assertThatIllegalArgumentException().isThrownBy(() -> Idiotbord.regler(json.createObjectNode()));
        var ugyldig = json.createObjectNode().put("sjanse", 1).put("kortbytte", true)
                .put("frivilligOpptak", false).put("fireLike", true).put("spillViderePåToer", false);
        assertThatIllegalArgumentException().isThrownBy(() -> Idiotbord.regler(ugyldig));
    }
}
