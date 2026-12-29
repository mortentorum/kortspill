package no.kortspill.kort;

public enum Sort {
    KLØVER("♣"), RUTER("♦"), HJERTER("♥"), SPAR("♠");

    private final String symbol;

    Sort(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }
}
