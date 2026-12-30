package no.kortspill.spill.idiot;

import java.util.List;
import no.kortspill.kort.Verdi;

import static no.kortspill.kort.Verdi.*;

public record Idiotregler(boolean kortbytte, boolean sjanse, boolean frivilligOpptak, boolean fireLike,
                          boolean spillViderePåToer) {
    public static final int VERSJON = 3;
    public static final Idiotregler STANDARD = new Idiotregler(true, true, true, true, false);

    private static final List<Verdi> RANG = List.of(TRE, FIRE, FEM, SEKS, SJU, ÅTTE, NI, KNEKT, DAME, KONGE, ESS);

    boolean passer(Verdi verdi, Verdi topp) {
        return verdi == TO || verdi == TI || topp == null || topp == TO
                || RANG.indexOf(verdi) >= RANG.indexOf(topp);
    }
}
