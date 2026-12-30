package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import io.vertx.core.http.HttpServerRequest;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.UUID;

@Path("/api/rom")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class Romressurs {
    static final String KAPSEL = "kortspill-okt";

    @Inject Invitasjon invitasjon;
    @Inject Romregister register;
    @Inject HttpServerRequest forespørsel;

    @GET
    @Path("/{kode}")
    public Response status(@PathParam("kode") String kode, @CookieParam(KAPSEL) String nøkkel) {
        if (!tillatt()) return feil(429, "For mange forsøk. Vent litt.");
        var rom = register.finn(kode);
        if (rom == null) return feil(404, "Rommet finnes ikke lenger.");
        return Response.ok(Map.of("basisadresse", invitasjon.basisadresse, "spillId", rom.spillId(),
                        "deltar", rom.deltar(Romregister.økt(nøkkel))))
                .header("Cache-Control", "no-store").build();
    }

    @POST
    public Response opprett(JsonNode data, @CookieParam(KAPSEL) String nøkkel) {
        return adgang(null, nøkkel, data);
    }

    @POST
    @Path("/{kode}")
    public Response bliMed(@PathParam("kode") String kode, JsonNode data, @CookieParam(KAPSEL) String nøkkel) {
        return adgang(kode, nøkkel, data);
    }

    private Response adgang(String kode, String nøkkel, JsonNode data) {
        if (!tillatt()) return feil(429, "For mange forsøk. Vent litt.");
        var opphav = forespørsel.getHeader("Origin");
        var vert = forespørsel.getHeader("Host");
        if (!Romregister.gyldigOpphav(opphav, vert)) {
            return feil(403, "Ugyldig opphav.");
        }
        String navn = data != null && data.path("navn").isTextual() ? data.get("navn").textValue().strip() : "";
        if (navn.isBlank() || navn.length() > 24 || navn.chars().anyMatch(Character::isISOControl)) {
            return feil(400, "Skriv et navn på 1–24 tegn.");
        }
        UUID økt = Romregister.økt(nøkkel);
        // Vent med å reservere en plass til nettleseren har sendt øktnøkkelen tilbake.
        if (økt == null) {
            return Response.ok(Map.of("bekreftØkt", true))
                    .header("Set-Cookie", øktkapsel(UUID.randomUUID(), opphav, vert))
                    .header("Cache-Control", "no-store").build();
        }
        try {
            if (kode == null) {
                var spill = Spillregister.opprett(data.path("spillId").textValue(), data.get("regler"));
                kode = register.opprett(økt, navn, spill);
            } else {
                var rom = register.finn(kode);
                if (rom == null) return feil(404, "Fant ikke rommet. Kontroller koden.");
                rom.bliMed(økt, navn);
            }
        } catch (IllegalArgumentException e) {
            return feil(400, e.getMessage());
        }
        return Response.ok(Map.of("kode", kode)).build();
    }

    static String øktkapsel(UUID økt, String opphav, String vert) {
        // WebKit sender ikke Secure-kapsler over HTTP, heller ikke på localhost.
        boolean lokalHttp = Romregister.gyldigOpphav(opphav, vert) && opphav.startsWith("http://");
        return KAPSEL + "=" + økt + "; Path=/; HttpOnly; SameSite=Lax" + (lokalHttp ? "" : "; Secure");
    }

    private boolean tillatt() {
        return register.tillatt(forespørsel.remoteAddress().host());
    }

    private Response feil(int status, String melding) {
        return Response.status(status).entity(Map.of("feil", melding)).build();
    }
}
