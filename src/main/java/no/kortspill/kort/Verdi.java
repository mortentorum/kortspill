package no.kortspill.kort;

/** Spillreglene avgjør hvilke verdier som slår hverandre. */
public enum Verdi {
    TO("2"), TRE("3"), FIRE("4"), FEM("5"), SEKS("6"), SJU("7"), ÅTTE("8"),
    NI("9"), TI("10"), KNEKT("J"), DAME("Q"), KONGE("K"), ESS("A"), JOKER("Joker");

    private final String tegn;

    Verdi(String tegn) {
        this.tegn = tegn;
    }

    public String tegn() {
        return tegn;
    }
}
