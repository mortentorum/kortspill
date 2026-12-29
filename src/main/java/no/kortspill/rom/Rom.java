package no.kortspill.rom;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.spill.PlassId;
import no.kortspill.spill.idiot.Idiot;
import no.kortspill.spill.idiot.Idiotregler;
import no.kortspill.spill.idiot.Idiotvisning;

import static no.kortspill.spill.idiot.Idiotvisning.Fase.*;

/** Alle endringer og øyeblikksbilder lages under rommets lås. Bare kølegging skjer her. */
final class Rom {
    interface Mottaker {
        void leggIKø(Visning visning);
    }

    record Deltaker(PlassId plass, String navn, boolean tilkoblet) {}
    record Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, Idiotregler regler) {}
    record Trekk(PlassId plass, String type, List<String> kort, boolean tokInn, boolean fjernet) {}
    record Visning(String kode, long versjon, PlassId vert, PlassId minPlass, List<Deltaker> deltakere,
                   Idiotregler regler, Idiotvisning spill, Trekk sisteTrekk, UUID steg, UUID bekreftet,
                   String feil, UUID minId, List<Romchat.Melding> meldinger, String chatfeil) {}

    private static final class Plass {
        final PlassId id = new PlassId(UUID.randomUUID());
        final UUID deltakerId = UUID.randomUUID();
        final String navn;
        UUID steg = UUID.randomUUID();
        UUID bekreftet;

        Plass(String navn) {
            this.navn = navn;
        }
    }

    private final Romchat chat = new Romchat();
    private final String kode;
    private final Plass vert;
    private final Map<UUID, Plass> økter = new LinkedHashMap<>();
    private final Map<Mottaker, Plass> tilkoblet = new HashMap<>();
    private Idiotregler regler;
    private Idiot parti;
    private Trekk sisteTrekk;
    private long versjon;
    private Instant sistAktiv = Instant.now();

    Rom(String kode, UUID økt, String navn, Idiotregler regler) {
        this.kode = kode;
        this.regler = regler;
        vert = new Plass(navn);
        økter.put(økt, vert);
    }

    synchronized boolean harPlass(UUID økt) {
        return økter.containsKey(økt);
    }

    synchronized boolean utløpt(Instant nå) {
        return tilkoblet.isEmpty() && sistAktiv.plusSeconds(1800).isBefore(nå);
    }

    synchronized void bliMed(UUID økt, String navn) {
        if (harPlass(økt)) return;
        if (parti != null) throw new IllegalArgumentException("Partiet har allerede startet.");
        if (økter.size() >= 5) throw new IllegalArgumentException("Det er fullt ved bordet.");
        økter.put(økt, new Plass(navn));
        oppdater();
    }

    synchronized boolean kobleTil(UUID økt, Mottaker mottaker) {
        var plass = økter.get(økt);
        if (plass == null) return false;
        tilkoblet.put(mottaker, plass);
        oppdater();
        return true;
    }

    synchronized void kobleFra(Mottaker mottaker) {
        if (tilkoblet.remove(mottaker) != null) oppdater();
    }

    synchronized void avvis(Mottaker mottaker, String feil) {
        var plass = tilkoblet.get(mottaker);
        if (plass != null) mottaker.leggIKø(visning(plass, feil));
    }

    synchronized void skriv(Mottaker mottaker, UUID id, String tekst) {
        var plass = tilkoblet.get(mottaker);
        if (plass == null) return;
        try {
            if (chat.skriv(id, plass.deltakerId, plass.navn, tekst, Instant.now())) oppdater();
            else mottaker.leggIKø(visning(plass, null));
        } catch (IllegalArgumentException e) {
            mottaker.leggIKø(visning(plass, null, e.getMessage()));
        }
    }

    synchronized void utfør(Mottaker mottaker, Handling handling) {
        var plass = tilkoblet.get(mottaker);
        if (plass == null) return;
        if (handling == null || handling.id() == null || handling.type() == null) {
            avvis(mottaker, "Ufullstendig handling.");
            return;
        }
        if (handling.id().equals(plass.bekreftet)) {
            mottaker.leggIKø(visning(plass, null));
            return;
        }
        if (!plass.steg.equals(handling.steg())) {
            avvis(mottaker, "Bordet har endret seg. Velg på nytt.");
            return;
        }
        try {
            behandle(plass, handling);
        } catch (IllegalArgumentException e) {
            avvis(mottaker, e.getMessage());
            return;
        }
        plass.bekreftet = handling.id();
        plass.steg = UUID.randomUUID();
        oppdater();
    }

    private void behandle(Plass plass, Handling handling) {
        var før = parti == null ? null : parti.visningFor(plass.id);
        if (før == null || før.fase() == FERDIG) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan starte eller velge regler.");
            switch (handling.type()) {
                case "REGLER" -> {
                    if (handling.regler() == null) throw new IllegalArgumentException("Velg husregler.");
                    regler = handling.regler();
                }
                case "START" -> {
                    if (økter.size() < 2 || !tilkoblet.values().containsAll(økter.values())) {
                        throw new IllegalArgumentException("Minst to spillere og alle ved bordet må være tilkoblet.");
                    }
                    var plasser = økter.values().stream().map(p -> p.id).toList();
                    parti = parti == null ? Idiot.start(plasser, regler) : parti.nyttParti(regler);
                    sisteTrekk = null;
                    nyttStegForAlle();
                }
                default -> throw new IllegalArgumentException("Partiet er ikke i gang.");
            }
            return;
        }

        var kort = handling.kort() == null ? List.<UUID>of() : handling.kort();
        int posisjon = handling.posisjon() == null ? 0 : handling.posisjon();
        List<String> vist = List.of();
        switch (handling.type()) {
            case "BYTT" -> {
                if (kort.size() != 1) throw new IllegalArgumentException("Velg ett håndkort.");
                parti.bytt(plass.id, kort.getFirst(), posisjon);
            }
            case "KLAR" -> parti.meldKlar(plass.id);
            case "SPILL" -> {
                parti.spill(plass.id, kort);
                var egne = før.plasser().stream().filter(p -> p.plassId().equals(plass.id)).findFirst().orElseThrow();
                var kilde = før.hånd().isEmpty() ? egne.åpne().values() : før.hånd();
                vist = kilde.stream().filter(k -> kort.contains(k.id())).map(Kort::toString).toList();
            }
            case "SNU" -> vist = List.of(parti.snu(plass.id, posisjon).toString());
            case "SJANSE" -> vist = List.of(parti.taSjansen(plass.id).toString());
            case "TA_INN" -> parti.taInn(plass.id);
            default -> throw new IllegalArgumentException("Ukjent handling.");
        }
        var etter = parti.visningFor(plass.id);
        // Samtidig kortbytte er uavhengig. Et nytt utspill, også en ekstratur, får nye nøkler.
        if (etter.fase() != KORTBYTTE) nyttStegForAlle();
        if (før.fase() == SPILL) {
            boolean tokInn = etter.hånd().size() > før.hånd().size();
            sisteTrekk = new Trekk(plass.id, handling.type(), vist, tokInn,
                    !tokInn && etter.antallIKastebunken() == 0);
        }
    }

    private void nyttStegForAlle() {
        økter.values().forEach(p -> p.steg = UUID.randomUUID());
    }

    private Visning visning(Plass plass, String feil) {
        return visning(plass, feil, null);
    }

    private Visning visning(Plass plass, String feil, String chatfeil) {
        var deltakere = økter.values().stream()
                .map(p -> new Deltaker(p.id, p.navn, tilkoblet.containsValue(p))).toList();
        return new Visning(kode, versjon, vert.id, plass.id, deltakere, regler,
                parti == null ? null : parti.visningFor(plass.id), sisteTrekk, plass.steg, plass.bekreftet,
                feil, plass.deltakerId, chat.historikk(), chatfeil);
    }

    private void oppdater() {
        versjon++;
        sistAktiv = Instant.now();
        tilkoblet.forEach((mottaker, plass) -> mottaker.leggIKø(visning(plass, null)));
    }
}
