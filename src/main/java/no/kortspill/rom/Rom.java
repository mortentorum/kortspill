package no.kortspill.rom;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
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
        void utløp();
    }

    record Deltaker(PlassId plass, UUID deltakerId, String navn, boolean tilkoblet) {}
    record Ventende(UUID deltakerId, String navn) {}
    record Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, Idiotregler regler,
                    UUID fra, UUID til, List<UUID> nye) {
        Handling(UUID id, UUID steg, String type, List<UUID> kort, Integer posisjon, Idiotregler regler) {
            this(id, steg, type, kort, posisjon, regler, null, null, null);
        }
    }
    record Trekk(PlassId plass, String type, List<String> kort, boolean tokInn, boolean fjernet) {}
    record Visning(String kode, long versjon, PlassId vert, PlassId minPlass, List<Deltaker> deltakere,
                   Idiotregler regler, Idiotvisning spill, Trekk sisteTrekk, UUID steg, UUID bekreftet,
                   String feil, UUID minId, List<Romchat.Melding> meldinger, String chatfeil,
                   List<Ventende> ventende, boolean pause, Long fristMs) {}

    private record Person(UUID id, String navn) {
        Person(String navn) {
            this(UUID.randomUUID(), navn);
        }
    }

    private static final class Plass {
        final PlassId id = new PlassId(UUID.randomUUID());
        Person person;
        UUID steg = UUID.randomUUID();
        UUID bekreftet;

        Plass(Person person) {
            this.person = person;
        }
    }

    private final Romchat chat = new Romchat();
    private final String kode;
    private final Supplier<Instant> klokke;
    private Plass vert;
    private Instant vertBorteFra;
    private boolean alleBorte;
    private boolean pause;
    private PlassId avbruttGiver;
    private final List<Plass> bord = new ArrayList<>();
    private final Map<UUID, Person> økter = new LinkedHashMap<>();
    private final Map<Mottaker, Person> tilkoblet = new HashMap<>();
    private Idiotregler regler;
    private Idiot parti;
    private Trekk sisteTrekk;
    private long versjon;
    private Instant sistAktiv;
    private Instant tomtFra;
    private Instant frist;
    private boolean stengt;

    Rom(String kode, UUID økt, String navn, Idiotregler regler) {
        this(kode, økt, navn, regler, Instant::now);
    }

    Rom(String kode, UUID økt, String navn, Idiotregler regler, Supplier<Instant> klokke) {
        this.klokke = klokke;
        sistAktiv = klokke.get();
        tomtFra = sistAktiv;
        this.kode = kode;
        this.regler = regler;
        vert = new Plass(new Person(navn));
        bord.add(vert);
        økter.put(økt, vert.person);
    }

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
        if (!alleBorte && parti == null && bord.size() < 5 && bord.stream().noneMatch(p -> p.person.navn.equals(navn))) {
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
        try {
            behandle(plass, handling);
        } catch (IllegalArgumentException e) {
            avvis(mottaker, e.getMessage());
            return;
        }
        registrerAktivitet();
        plass.bekreftet = handling.id();
        plass.steg = UUID.randomUUID();
        oppdater();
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

    private void start(List<UUID> nye) {
        if (bord.size() + nye.size() > 5 || new HashSet<>(nye).size() != nye.size()) {
            throw new IllegalArgumentException("Velg forskjellige spillere til de ledige plassene.");
        }
        var neste = new ArrayList<>(bord);
        for (var id : nye) neste.add(new Plass(ventende(id)));
        if (neste.size() < 2 || neste.stream().anyMatch(p -> !tilkoblet.containsValue(p.person))) {
            throw new IllegalArgumentException("Minst to spillere og alle ved bordet må være tilkoblet.");
        }
        var plasser = neste.stream().map(p -> p.id).toList();
        if (avbruttGiver != null) parti = Idiot.startEtter(plasser, avbruttGiver, regler);
        else parti = parti == null ? Idiot.start(plasser, regler) : parti.nyttParti(plasser, regler);
        avbruttGiver = null;
        bord.clear();
        bord.addAll(neste);
        sisteTrekk = null;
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
        var før = parti == null ? null : parti.visningFor(plass.id);
        if (før == null || før.fase() == FERDIG) {
            if (plass != vert) throw new IllegalArgumentException("Bare verten kan starte eller velge regler.");
            switch (handling.type()) {
                case "REGLER" -> {
                    if (handling.regler() == null) throw new IllegalArgumentException("Velg husregler.");
                    regler = handling.regler();
                }
                case "START" -> start(handling.nye() == null ? List.of() : handling.nye());
                default -> throw new IllegalArgumentException("Partiet er ikke i gang.");
            }
            return;
        }

        switch (handling.type()) {
            case "PAUSE", "FORTSETT", "AVSLUTT" -> {
                if (plass != vert) throw new IllegalArgumentException("Bare verten kan styre partiet.");
                if ("AVSLUTT".equals(handling.type())) {
                    avbruttGiver = før.giver();
                    parti = null;
                    sisteTrekk = null;
                }
                pause = "PAUSE".equals(handling.type());
                nyttStegForAlle();
                return;
            }
        }
        if (pause) throw new IllegalArgumentException("Partiet er satt på pause.");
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
        bord.forEach(p -> p.steg = UUID.randomUUID());
    }

    private Visning venteside(Person person) {
        return new Visning(kode, versjon, null, null, List.of(), null, null, null, null, null,
                null, person.id, List.of(), null, List.of(), false, null);
    }

    private Visning visning(Plass plass, String feil) {
        return visning(plass, feil, null);
    }

    private Visning visning(Plass plass, String feil, String chatfeil) {
        var deltakere = bord.stream().map(p -> new Deltaker(p.id, p.person.id, p.person.navn,
                tilkoblet.containsValue(p.person))).toList();
        List<Ventende> ventende = plass != vert ? List.of() : økter.values().stream()
                .filter(p -> plassFor(p) == null && tilkoblet.containsValue(p))
                .map(p -> new Ventende(p.id, p.navn)).toList();
        return new Visning(kode, versjon, vert.id, plass.id, deltakere, regler,
                parti == null ? null : parti.visningFor(plass.id), sisteTrekk, plass.steg, plass.bekreftet,
                feil, plass.person.id, chat.historikk(), chatfeil, ventende, pause, frist == null ? null : frist.toEpochMilli());
    }

    private void registrerAktivitet() {
        sistAktiv = klokke.get();
        frist = null;
    }

    private void oppdater() {
        versjon++;
        tilkoblet.forEach((mottaker, person) -> {
            var plass = plassFor(person);
            if (plass != null) mottaker.leggIKø(visning(plass, null));
        });
    }
}
