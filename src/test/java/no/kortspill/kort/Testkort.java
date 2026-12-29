package no.kortspill.kort;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class Testkort {
    private Testkort() {}

    public static List<Kort> stokket(long startverdi) {
        var stokk = new Kortstokk(1, 0, new Random(startverdi));
        stokk.stokk();
        return new ArrayList<>(stokk.delUt(52));
    }
}
