package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;

/** Alle endringer og øyeblikksbilder lages under rommets lås. Bare kølegging skjer her. */
final class Rom {
    interface Mottaker {
        void leggIKø(Visning visning);
        void utløp();
    }

    record Deltaker(PlassId plass, UUID deltakerId, String navn, boolean tilkoblet, boolean maskin) {}
    record Ventende(UUID deltakerId, String navn) {}
    record Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, JsonNode regler,
                    UUID fra, UUID til, List<UUID> nye, Verdi jokerverdi, String spillId, Integer bud) {
        Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, JsonNode regler,
                 UUID fra, UUID til, List<UUID> nye, Verdi jokerverdi, String spillId) {
            this(id, steg, type, kort, posisjon, regler, fra, til, nye, jokerverdi, spillId, null);
        }
        Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, JsonNode regler,
                 UUID fra, UUID til, List<UUID> nye) {
            this(id, steg, type, kort, posisjon, regler, fra, til, nye, null, null);
        }
        Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, JsonNode regler) {
            this(id, steg, type, kort, posisjon, regler, null, null, null);
        }
    }
    record Visning(String kode, long versjon, PlassId vert, PlassId minPlass, List<Deltaker> deltakere,
                   String spillId, Record regler, Record spill, Record sisteTrekk, UUID steg, UUID bekreftet,
                   String feil, UUID minId, List<Romchat.Melding> meldinger, String chatfeil,
                   List<Ventende> ventende, boolean pause, Long fristMs) {}

    private record Person(UUID id, String navn, boolean maskin) {
        Person(String navn) {
            this(UUID.randomUUID(), navn, false);
        }
    }

    private static final class Plass {
        final PlassId id = new PlassId(UUID.randomUUID());
        Person person;
        UUID steg = UUID.randomUUID();
        UUID bekreftet;
        UUID planlagtSteg;

        Plass(Person person) {
            this.person = person;
        }
    }

    private final Romchat chat = new Romchat();
    private final String kode;
    private final Supplier<Instant> klokke;
    private Romspill spill;
    private final Map<String, Romspill> andreSpill = new HashMap<>();
    private final Executor maskintrekk;
    private Plass vert;
    private Instant vertBorteFra;
    private boolean alleBorte;
    private boolean pause;
    private final List<Plass> bord = new ArrayList<>();
    private final Map<UUID, Person> økter = new LinkedHashMap<>();
    private final Map<Mottaker, Person> tilkoblet = new HashMap<>();
    private long versjon;
    private Instant sistAktiv;
    private Instant tomtFra;
    private Instant frist;
    private boolean stengt;

    Rom(String kode, UUID økt, String navn, Romspill spill) {
        this(kode, økt, navn, spill, Instant::now, CompletableFuture.delayedExecutor(650, TimeUnit.MILLISECONDS));
    }

    Rom(String kode, UUID økt, String navn, Romspill spill, Supplier<Instant> klokke, Executor maskintrekk) {
        this.spill = spill;
        this.maskintrekk = maskintrekk;
        this.klokke = klokke;
        sistAktiv = klokke.get();
        tomtFra = sistAktiv;
        this.kode = kode;
        vert = new Plass(new Person(navn));
        bord.add(vert);
        økter.put(økt, vert.person);
    }

    synchronized String spillId() { return spill.beskrivelse().spillId(); }

    synchronized boolean deltar(UUID økt) {
        return økter.containsKey(økt);
    }

    synchronized boolean utløpt(Instant nå) {
        if (stengt) return true;
        var slettVed = tomtFra == null ? frist : tomtFra.plusSeconds(1800);
        if (slettVed == null || nå.isBefore(slettVed)) return false;
        stengt = true;
        tilkoblet.keySet().forEach(Mottaker::utløp);
        tilkoblet.clear();
        return true;
    }

    synchronized void bliMed(UUID økt, String navn) {
        if (stengt) throw new IllegalArgumentException("Rommet finnes ikke lenger.");
        if (deltar(økt)) return;
        if (økter.size() >= 25) {
            økter.values().removeIf(p -> plassFor(p) == null && !tilkoblet.containsValue(p));
            if (økter.size() >= 25) throw new IllegalArgumentException("Ventelisten er full.");
        }
        var person = new Person(navn);
        økter.put(økt, person);
        if (!alleBorte && spill.status() == Romspill.Status.VENTER && bord.size() < spill.beskrivelse().maks()
                 && bord.stream().noneMatch(p -> p.person.navn.equals(navn))) {
            bord.add(new Plass(person));
        }
        oppdater();
    }

    private Plass plassFor(Person person) {
        for (var plass : bord) if (plass.person == person) return plass;
        return null;
    }

    synchronized boolean kobleTil(UUID økt, Mottaker mottaker) {
        var person = økter.get(økt);
        if (person == null || stengt) return false;
        kontrollerVert(klokke.get());
        tilkoblet.put(mottaker, person);
        var plass = plassFor(person);
        if (plass != null) {
            if (tomtFra != null) {
                tomtFra = null;
                registrerAktivitet();
            }
            if (alleBorte) vert = plass;
            alleBorte = false;
            if (plass == vert) vertBorteFra = null;
            else if (!tilkoblet.containsValue(vert.person) && vertBorteFra == null) vertBorteFra = klokke.get();
        }
        oppdater();
        if (plassFor(person) == null) mottaker.leggIKø(venteside(person));
        return true;
    }

    synchronized void kobleFra(Mottaker mottaker) {
        var person = tilkoblet.remove(mottaker);
        if (person == null) return;
        if (person == vert.person && !tilkoblet.containsValue(person)) vertBorteFra = klokke.get();
        if (plassFor(person) != null && bord.stream().noneMatch(p -> tilkoblet.containsValue(p.person))) {
            alleBorte = true;
            tomtFra = klokke.get();
            frist = null;
        }
        oppdater();
    }

    synchronized void vedlikehold(Instant nå) {
        if (stengt) return;
        boolean endret = kontrollerVert(nå);
        if (tomtFra == null && frist == null && !nå.isBefore(sistAktiv.plusSeconds(7200))) {
            frist = nå.plusSeconds(300);
            endret = true;
        }
        if (endret) oppdater();
    }

    private boolean kontrollerVert(Instant nå) {
        if (alleBorte || vertBorteFra == null || nå.isBefore(vertBorteFra.plusSeconds(90))) return false;
        int indeks = bord.indexOf(vert);
        for (int i = 1; i < bord.size(); i++) {
            var neste = bord.get((indeks + i) % bord.size());
            if (tilkoblet.containsValue(neste.person)) {
                vert = neste;
                vertBorteFra = null;
                return true;
            }
        }
        return false;
    }

    synchronized void avvis(Mottaker mottaker, String feil) {
        var plass = plassFor(tilkoblet.get(mottaker));
        if (plass != null) mottaker.leggIKø(visning(plass, feil));
    }

    synchronized void skriv(Mottaker mottaker, UUID id, String tekst) {
        var plass = plassFor(tilkoblet.get(mottaker));
        if (plass == null) return;
        try {
            if (chat.skriv(id, plass.person.id, plass.person.navn, tekst, klokke.get())) {
                registrerAktivitet();
                oppdater();
            } else mottaker.leggIKø(visning(plass, null));
        } catch (IllegalArgumentException e) {
            mottaker.leggIKø(visning(plass, null, e.getMessage()));
        }
    }

    synchronized void utfør(Mottaker mottaker, Handling handling) {
        var plass = plassFor(tilkoblet.get(mottaker));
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
        var forrigeSpill = spill;
        try {
            behandle(plass, handling);
        } catch (IllegalArgumentException e) {
            avvis(mottaker, e.getMessage());
            return;
        }
        registrerAktivitet();
        plass.bekreftet = handling.id();
        plass.steg = UUID.randomUUID();
        oppdater(spill != forrigeSpill);
    }

    private Person ventende(UUID id) {
        return økter.values().stream().filter(p -> p.id.equals(id) && plassFor(p) == null && tilkoblet.containsValue(p))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Spilleren venter ikke lenger."));
    }

    private void byttSpiller(Handling handling) {
        var plass = bord.stream().filter(p -> p != vert && p.person.id.equals(handling.fra()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Velg en annen spiller ved bordet."));
        var før = plass.person;
        plass.person = ventende(handling.til());
        plass.steg = UUID.randomUUID();
        plass.bekreftet = null;
        tilkoblet.forEach((mottaker, person) -> {
            if (person == før) mottaker.leggIKø(venteside(person));
        });
    }

    private void byttSpill(String valgtId) {
        if (spillId().equals(valgtId)) throw new IllegalArgumentException("Spillet er allerede valgt.");
        var neste = andreSpill.get(valgtId);
        if (neste == null) neste = Spillregister.opprett(valgtId);
        if (bord.size() > neste.beskrivelse().maks()) {
            throw new IllegalArgumentException("Det er for mange spillere ved bordet for dette spillet.");
        }
        if (!neste.beskrivelse().maskinspillere() && bord.stream().anyMatch(p -> p.person.maskin)) {
            throw new IllegalArgumentException("Fjern eller erstatt maskinspillerne før dere bytter spill.");
        }
        andreSpill.put(spillId(), spill.nyttBordMedSammeRegler());
        andreSpill.remove(valgtId);
        spill = neste;
        nyttStegForAlle();
    }

    private void tilbakeTilVenterommet() {
        if (spill.status() == Romspill.Status.VENTER) return;
        spill.avslutt();
        nyttStegForAlle();
    }

    private void leggTilMaskin() {
        if (!spill.beskrivelse().maskinspillere()) throw new IllegalArgumentException("Spillet har ingen maskinspillere.");
        if (bord.size() >= spill.beskrivelse().maks()) throw new IllegalArgumentException("Bordet er fullt.");
        var navn = List.of("Anna", "Alfred", "Olga", "Bjarne", "Vera").stream()
                .filter(n -> bord.stream().noneMatch(p -> p.person.navn.equalsIgnoreCase(n)))
                .findFirst().orElseThrow();
        tilbakeTilVenterommet();
        bord.add(new Plass(new Person(UUID.randomUUID(), navn, true)));
    }

    private void fjernMaskin(UUID id) {
        var plass = bord.stream().filter(p -> p.person.maskin && p.person.id.equals(id))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Velg en maskinspiller ved bordet."));
        tilbakeTilVenterommet();
        spill.fjernPlass(plass.id, bord.get(Math.floorMod(bord.indexOf(plass) - 1, bord.size())).id);
        bord.remove(plass);
    }

    private void start(List<UUID> nye) {
        if (bord.size() + nye.size() > spill.beskrivelse().maks() || new HashSet<>(nye).size() != nye.size()) {
            throw new IllegalArgumentException("Velg forskjellige spillere til de ledige plassene.");
        }
        var neste = new ArrayList<>(bord);
        for (var id : nye) neste.add(new Plass(ventende(id)));
        if (neste.size() < spill.beskrivelse().minst()
                || neste.stream().anyMatch(p -> !p.person.maskin && !tilkoblet.containsValue(p.person))) {
            throw new IllegalArgumentException("Velg nok spillere og vent til alle er tilkoblet.");
        }
        spill.start(neste.stream().map(p -> p.id).toList());
        bord.clear();
        bord.addAll(neste);
        nyttStegForAlle();
    }

    private void behandle(Plass plass, Handling handling) {
        if ("BEHOLD".equals(handling.type())) return;
        if ("GI_VERT".equals(handling.type())) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan gi rollen videre.");
            vert = bord.stream().filter(p -> p != plass && p.person.id.equals(handling.til())
                    && tilkoblet.containsValue(p.person)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Velg en annen tilkoblet spiller."));
            return;
        }
        if ("BYTT_SPILLER".equals(handling.type())) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan bytte spillere.");
            byttSpiller(handling);
            return;
        }
        if (spill.status() == Romspill.Status.RUNDE_FERDIG) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan styre partiet.");
            switch (handling.type()) {
                case "NESTE_RUNDE" -> {
                    if (bord.stream().anyMatch(p -> !p.person.maskin && !tilkoblet.containsValue(p.person))) {
                        throw new IllegalArgumentException("Vent til alle er tilkoblet.");
                    }
                    spill.nesteRunde();
                    nyttStegForAlle();
                }
                case "AVSLUTT" -> tilbakeTilVenterommet();
                default -> throw new IllegalArgumentException("Velg neste runde eller avslutt partiet.");
            }
            return;
        }
        if (spill.status() != Romspill.Status.SPILLER) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan endre bordet eller starte partiet.");
            switch (handling.type()) {
                case "BYTT_SPILL" -> byttSpill(handling.spillId());
                case "LEGG_TIL_MASKIN" -> leggTilMaskin();
                case "FJERN_MASKIN" -> fjernMaskin(handling.fra());
                case "REGLER" -> {
                    if (handling.regler() == null) throw new IllegalArgumentException("Velg husregler.");
                    spill.velgRegler(handling.regler());
                }
                case "START" -> start(handling.nye() == null ? List.of() : handling.nye());
                default -> throw new IllegalArgumentException("Partiet er ikke i gang.");
            }
            return;
        }

        switch (handling.type()) {
            case "BYTT_SPILL" -> throw new IllegalArgumentException("Avslutt partiet før dere bytter spill.");
            case "PAUSE", "FORTSETT", "AVSLUTT" -> {
                if (plass != vert) throw new IllegalArgumentException("Bare verten kan styre partiet.");
                pause = "PAUSE".equals(handling.type());
                if ("AVSLUTT".equals(handling.type())) tilbakeTilVenterommet();
                else nyttStegForAlle();
                return;
            }
        }
        if (pause) throw new IllegalArgumentException("Partiet er satt på pause.");
        spilltrekk(plass, new Romspill.Trekk(handling.type(), handling.kort() == null ? List.of() : handling.kort(),
                handling.posisjon() == null ? 0 : handling.posisjon(), handling.jokerverdi(), handling.bud()));
    }

    private void spilltrekk(Plass plass, Romspill.Trekk trekk) {
        if (spill.utfør(plass.id, trekk) == Romspill.NyeSteg.ALLE) nyttStegForAlle();
    }

    private void nyttStegForAlle() {
        bord.forEach(p -> p.steg = UUID.randomUUID());
    }

    private Visning venteside(Person person) {
        return new Visning(kode, versjon, null, null, List.of(), spillId(), null, null, null, null, null,
                null, person.id, List.of(), null, List.of(), false, null);
    }

    private Visning visning(Plass plass, String feil) {
        return visning(plass, feil, null);
    }

    private Visning visning(Plass plass, String feil, String chatfeil) {
        var deltakere = bord.stream().map(p -> new Deltaker(p.id, p.person.id, p.person.navn,
                tilkoblet.containsValue(p.person), p.person.maskin)).toList();
        List<Ventende> ventende = plass != vert ? List.of() : økter.values().stream()
                .filter(p -> plassFor(p) == null && tilkoblet.containsValue(p))
                .map(p -> new Ventende(p.id, p.navn)).toList();
        return new Visning(kode, versjon, vert.id, plass.id, deltakere, spillId(), spill.regler(),
                spill.visningFor(plass.id), spill.sisteTrekk(), plass.steg, plass.bekreftet,
                feil, plass.person.id, chat.historikk(), chatfeil, ventende, pause, frist == null ? null : frist.toEpochMilli());
    }

    private void registrerAktivitet() {
        sistAktiv = klokke.get();
        frist = null;
    }

    private void planleggMaskintrekk() {
        if (spill.status() != Romspill.Status.SPILLER || pause || alleBorte || stengt) return;
        for (var plass : bord) {
            if (!plass.person.maskin || plass.steg.equals(plass.planlagtSteg)) continue;
            var valg = spill.maskinvalg(plass.id);
            if (valg == null) continue;
            var steg = plass.steg;
            plass.planlagtSteg = steg;
            // Både ventetiden og vurderingen ligger utenfor romlåsen.
            maskintrekk.execute(() -> utførMaskintrekk(plass, steg, valg.get()));
        }
    }

    private synchronized void utførMaskintrekk(Plass plass, UUID steg, Romspill.Trekk trekk) {
        if (!steg.equals(plass.steg) || !plass.person.maskin) return;
        plass.planlagtSteg = null;
        if (stengt || alleBorte || pause || spill.status() != Romspill.Status.SPILLER) return;
        spilltrekk(plass, trekk);
        plass.steg = UUID.randomUUID();
        oppdater();
    }

    private void oppdater() {
        oppdater(false);
    }

    private void oppdater(boolean spillbytte) {
        versjon++;
        tilkoblet.forEach((mottaker, person) -> {
            var plass = plassFor(person);
            if (plass != null) mottaker.leggIKø(visning(plass, null));
            else if (spillbytte) mottaker.leggIKø(venteside(person));
        });
        planleggMaskintrekk();
    }
}
