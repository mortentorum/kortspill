package no.kortspill.rom;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;

/** Rommet holder låsen under både skriving og lesing. */
final class Romchat {
    record Melding(UUID id, UUID avsenderId, String navn, String tekst, long tidspunktMs) {}

    private final ArrayDeque<Melding> meldinger = new ArrayDeque<>();

    boolean skriv(UUID id, UUID avsender, String navn, String tekst, Instant nå) {
        if (id == null || tekst == null || tekst.isBlank() || tekst.length() > 300) {
            throw new IllegalArgumentException("Skriv en melding på 1–300 tegn.");
        }
        if (meldinger.stream().anyMatch(m -> m.id().equals(id))) return false;
        long nylige = meldinger.stream().filter(m -> m.avsenderId().equals(avsender)
                && m.tidspunktMs() > nå.minusSeconds(10).toEpochMilli()).count();
        if (nylige >= 5) throw new IllegalArgumentException("Vent litt før du sender flere meldinger.");
        if (meldinger.size() == 100) meldinger.removeFirst();
        meldinger.addLast(new Melding(id, avsender, navn, tekst.strip(), nå.toEpochMilli()));
        return true;
    }

    List<Melding> historikk() {
        return List.copyOf(meldinger);
    }
}
