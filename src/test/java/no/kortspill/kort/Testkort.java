package no.kortspill.kort;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Testkort {
    private Testkort() {}

    public static Kortstokk stokk(long startverdi) {
        return new Kortstokk(1, 0, new Random(startverdi));
    }

    public static List<Kort> stokket(long startverdi) {
        return stokket(startverdi, 0);
    }

    public static List<Kort> stokket(long startverdi, int jokere) {
        var stokk = new Kortstokk(1, jokere, new Random(startverdi));
        stokk.stokk();
        return new ArrayList<>(stokk.delUt(stokk.antallIgjen()));
    }
}
