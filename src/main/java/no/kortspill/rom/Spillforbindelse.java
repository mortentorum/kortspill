package no.kortspill.rom;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.websockets.next.*;
import jakarta.inject.Inject;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@WebSocket(path = "/api/rom/{kode}/spill")
public class Spillforbindelse {
    @Inject Romregister register;
    @Inject ObjectMapper json;
    private final Map<String, Kanal> kanaler = new ConcurrentHashMap<>();

    @OnOpen
    public void åpne(WebSocketConnection forbindelse) {
        var håndtrykk = forbindelse.handshakeRequest();
        if (!Romregister.gyldigOpphav(håndtrykk.header("Origin"), håndtrykk.header("Host"))) {
            forbindelse.closeAndAwait(new CloseReason(4403, "Ugyldig opphav"));
            return;
        }
        String adresse = håndtrykk.remoteAddress();
        if (adresse == null || !register.tillatt(adresse.replaceFirst(":[0-9]+$", ""))) {
            forbindelse.closeAndAwait(new CloseReason(4429, "For mange forsøk"));
            return;
        }
        var rom = register.finn(forbindelse.pathParam("kode"));
        if (rom == null) {
            forbindelse.closeAndAwait(new CloseReason(4404, "Rommet finnes ikke lenger"));
            return;
        }
        var prefiks = Romressurs.KAPSEL + "=";
        String kapsler = håndtrykk.header("Cookie");
        var økt = kapsler == null ? null : Arrays.stream(kapsler.split(";")).map(String::strip)
                .filter(s -> s.startsWith(prefiks)).map(s -> s.substring(prefiks.length()))
                .findFirst().map(Romregister::økt).orElse(null);
        var kanal = new Kanal(rom, forbindelse);
        if (!rom.kobleTil(økt, kanal)) {
            forbindelse.closeAndAwait(new CloseReason(4403, "Du har ingen plass i rommet"));
            return;
        }
        kanaler.put(forbindelse.id(), kanal);
    }

    @OnTextMessage
    public void motta(WebSocketConnection forbindelse, String tekst) {
        var kanal = kanaler.get(forbindelse.id());
        if (kanal == null) return;
        if (!kanal.tillatt() || tekst.length() > 4096) {
            forbindelse.closeAndAwait(new CloseReason(4429, "For mange eller for store meldinger"));
            return;
        }
        try {
            var data = json.readTree(tekst);
            if (!data.isObject() || (data.has("bud") && (!data.get("bud").isInt() || !"MELD".equals(data.path("type").textValue())))
                    || (data.has("jokerverdi") && !data.get("jokerverdi").isTextual())
                    || (data.has("posisjon") && !data.get("posisjon").isInt())) {
                throw new IllegalArgumentException();
            }
            if ("CHAT".equals(data.path("type").asText())) {
                kanal.rom.skriv(kanal, UUID.fromString(data.path("id").asText()), data.path("tekst").textValue());
                return;
            }
            var handling = json.treeToValue(data, Rom.Handling.class);
            if (handling != null && handling.kort() != null &&
                    handling.kort().stream().anyMatch(java.util.Objects::isNull)) {
                throw new IllegalArgumentException();
            }
            kanal.rom.utfør(kanal, handling);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            kanal.rom.avvis(kanal, "Ugyldig melding.");
        }
    }

    @OnClose
    public void lukk(WebSocketConnection forbindelse) {
        var kanal = kanaler.remove(forbindelse.id());
        if (kanal != null) kanal.rom.kobleFra(kanal);
    }

    /** Én avgrenset kø per forbindelse. En treg mottaker skal ikke forsinke resten av bordet. */
    private static final class Kanal implements Rom.Mottaker {
        final Rom rom;
        private final WebSocketConnection forbindelse;
        private final ArrayBlockingQueue<Rom.Visning> kø = new ArrayBlockingQueue<>(32);
        private final AtomicBoolean sender = new AtomicBoolean();
        private long sekund;
        private int antall;

        Kanal(Rom rom, WebSocketConnection forbindelse) {
            this.rom = rom;
            this.forbindelse = forbindelse;
        }

        boolean tillatt() {
            long nå = System.currentTimeMillis() / 1000;
            if (nå != sekund) {
                antall = 0;
                sekund = nå;
            }
            return ++antall <= 40;
        }

        @Override
        public void utløp() {
            kø.clear();
            Thread.startVirtualThread(() -> {
                if (forbindelse.isOpen()) forbindelse.closeAndAwait(new CloseReason(4404, "Rommet er utløpt"));
            });
        }

        @Override
        public void leggIKø(Rom.Visning visning) {
            if (visning.minPlass() == null) kø.clear();
            if (!kø.offer(visning)) {
                forbindelse.close().subscribe().with(ferdig -> {}, feil -> {});
                return;
            }
            startSending();
        }

        private void startSending() {
            if (!sender.compareAndSet(false, true)) return;
            Thread.startVirtualThread(() -> {
                try {
                    Rom.Visning neste;
                    while ((neste = kø.poll()) != null && forbindelse.isOpen()) {
                        forbindelse.sendTextAndAwait(neste);
                    }
                } catch (RuntimeException e) {
                    if (forbindelse.isOpen()) forbindelse.closeAndAwait();
                } finally {
                    sender.set(false);
                    if (!kø.isEmpty() && forbindelse.isOpen()) startSending();
                }
            });
        }
    }
}
