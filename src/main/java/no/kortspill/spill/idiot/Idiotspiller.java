package no.kortspill.spill.idiot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import no.kortspill.kort.Kort;
import no.kortspill.spill.PlassId;

final class Idiotspiller {
    private final List<Kort> hånd = new ArrayList<>();
    private final Map<Integer, Kort> åpne = new LinkedHashMap<>();
    private final Map<Integer, Kort> skjulte = new LinkedHashMap<>();
    boolean klar;

    void motta(int omgang, Kort kort) {
        if (omgang <= 3) {
            skjulte.put(omgang, kort);
        } else if (omgang <= 6) {
            åpne.put(omgang - 3, kort);
        } else {
            hånd.add(kort);
        }
    }

    void bytt(UUID håndkort, int posisjon) {
        Kort åpent = åpne.get(posisjon);
        if (åpent == null) {
            throw new IllegalArgumentException("Velg en posisjon med et åpent kort");
        }
        for (int i = 0; i < hånd.size(); i++) {
            if (hånd.get(i).id().equals(håndkort)) {
                åpne.put(posisjon, hånd.set(i, åpent));
                return;
            }
        }
        throw new IllegalArgumentException("Velg et kort på egen hånd");
    }

    List<Kort> hånd() {
        return List.copyOf(hånd);
    }

    void fyllOppFra(Deque<Kort> trekkbunke) {
        while (hånd.size() < 3 && !trekkbunke.isEmpty()) {
            hånd.add(trekkbunke.removeFirst());
        }
    }

    void taInn(Collection<Kort> kort) {
        hånd.addAll(kort);
    }

    // Hånden fylles opp etter hvert utspill så lenge det er kort i trekkbunken.
    List<Kort> synligeUtspillskort() {
        return hånd.isEmpty() ? List.copyOf(åpne.values()) : hånd();
    }

    List<Integer> skjultePosisjoner() {
        return List.copyOf(skjulte.keySet());
    }

    void leggUt(List<Kort> kort) {
        if (hånd.isEmpty()) {
            åpne.values().removeAll(kort);
        } else {
            hånd.removeAll(kort);
        }
    }

    Kort snu(int posisjon) {
        return skjulte.remove(posisjon);
    }

    boolean ferdig() {
        return hånd.isEmpty() && åpne.isEmpty() && skjulte.isEmpty();
    }

    Idiotvisning.Plass visning(PlassId plass) {
        return new Idiotvisning.Plass(plass, klar, hånd.size(), Map.copyOf(åpne), skjultePosisjoner());
    }

    void samleInn(List<Kort> alle) {
        alle.addAll(hånd);
        alle.addAll(åpne.values());
        alle.addAll(skjulte.values());
    }
}
