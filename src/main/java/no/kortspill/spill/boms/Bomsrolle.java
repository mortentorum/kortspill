package no.kortspill.spill.boms;

public enum Bomsrolle {
    PRESIDENT(2), VISEPRESIDENT(1), NØYTRAL(0), VISEBOMS(1), BOMS(2);

    private final int antall;

    Bomsrolle(int antall) {
        this.antall = antall;
    }

    public int antallÅBytte() { return antall; }

    static Bomsrolle fraPlassering(int nummer, int spillere) {
        if (nummer == 1) return PRESIDENT;
        if (nummer == spillere) return BOMS;
        if (spillere >= 4 && nummer == 2) return VISEPRESIDENT;
        if (spillere >= 4 && nummer == spillere - 1) return VISEBOMS;
        return NØYTRAL;
    }
}
