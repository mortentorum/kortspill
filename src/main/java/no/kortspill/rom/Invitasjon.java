package no.kortspill.rom;

import io.quarkus.runtime.Startup;
import jakarta.inject.Singleton;
import java.net.URI;
import java.util.Optional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@Startup
@Singleton
class Invitasjon {
    final String basisadresse;

    Invitasjon(@ConfigProperty(name = "kortspill.basisadresse") Optional<URI> adresse) {
        basisadresse = adresse.map(Invitasjon::kontroller).orElse("");
    }

    static String kontroller(URI adresse) {
        var vert = adresse.getRawAuthority();
        String opphav = adresse.getScheme() + "://" + vert;
        if (adresse.getHost() == null || adresse.getRawUserInfo() != null || adresse.getPort() > 65535
                || !Romregister.gyldigOpphav(opphav, vert)
                || !(adresse.toString().equals(opphav) || adresse.toString().equals(opphav + "/"))) {
            throw new IllegalArgumentException("kortspill.basisadresse må være en HTTPS-adresse uten sti, eller lokal HTTP.");
        }
        return opphav;
    }
}
