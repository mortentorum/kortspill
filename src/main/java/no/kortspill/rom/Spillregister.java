package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.List;
import java.util.function.Supplier;

@Path("/api/spill")
public class Spillregister {
    public record Beskrivelse(String spillId, String navn, int minst, int maks,
                              boolean maskinspillere, Record standardregler) {}

    private static final List<Supplier<Romspill>> SPILL = List.of(Idiotbord::new, Bomsbord::new, Selbuvistbord::new);

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Beskrivelse> oversikt() {
        return SPILL.stream().map(Supplier::get).map(Romspill::beskrivelse).toList();
    }

    static Romspill opprett(String spillId) {
        return SPILL.stream().map(Supplier::get).filter(s -> s.beskrivelse().spillId().equals(spillId))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Velg et tilgjengelig spill."));
    }

    static Romspill opprett(String spillId, JsonNode regler) {
        var spill = opprett(spillId);
        spill.velgRegler(regler);
        return spill;
    }
}
