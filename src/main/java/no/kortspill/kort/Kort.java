package no.kortspill.kort;

import java.util.Objects;
import java.util.UUID;

/** Et fysisk kort. Bare jokere mangler sort. */
public record Kort(UUID id, Verdi verdi, Sort sort) {
    public Kort {
        Objects.requireNonNull(id, "Kortet må ha en ID");
        Objects.requireNonNull(verdi, "Kortet må ha en verdi");
        if ((verdi == Verdi.JOKER) != (sort == null)) {
            throw new IllegalArgumentException("Bare jokere skal være uten sort");
        }
    }

    @Override
    public String toString() {
        return verdi.tegn() + (sort == null ? "" : sort.symbol());
    }
}
