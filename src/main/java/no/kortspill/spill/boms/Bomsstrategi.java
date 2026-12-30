package no.kortspill.spill.boms;

/** Velger ett trekk når plassen kan handle, bare ut fra spillerens egen visning. */
@FunctionalInterface
public interface Bomsstrategi {
    Bomstrekk velg(Bomsvisning min);
}
