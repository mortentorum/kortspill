package no.kortspill.spill;

import java.util.Objects;
import java.util.UUID;

/** Identifiserer plassen også når en annen spiller overtar den. */
public record PlassId(UUID id) {
    public PlassId {
        Objects.requireNonNull(id, "Plassen må ha en ID");
    }
}
