package no.kortspill.rom;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** Samme startside ved direkte besøk på en invitasjon eller regelside. */
@Path("/")
public class Nettside {
    @GET
    @Path("{side:rom/[A-Za-z0-9]{6}|spilleregler(/(?:idiot|boms|selbuvist))?|spill/(?:idiot|boms|selbuvist)}")
    @Produces(MediaType.TEXT_HTML)
    public Response vis() {
        var side = Nettside.class.getResourceAsStream("/META-INF/resources/index.html");
        return side == null ? Response.status(404).build() : Response.ok(side).build();
    }
}
