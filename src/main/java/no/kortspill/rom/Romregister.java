package no.kortspill.rom;

import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import io.vertx.core.Vertx;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class Romregister {
    private static final String TEGN = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom tilfeldig = new SecureRandom();
    private final Map<String, Rom> rom = new ConcurrentHashMap<>();
    private final Map<String, Integer> forsøk = new HashMap<>();
    private final int adgangsgrense;
    private long minutt;
    private long tidsur;

    Romregister(@ConfigProperty(name = "kortspill.adgangsgrense", defaultValue = "120") int adgangsgrense) {
        if (adgangsgrense < 1) throw new IllegalArgumentException("kortspill.adgangsgrense må være positiv.");
        this.adgangsgrense = adgangsgrense;
    }

    void start(@Observes StartupEvent start, Vertx vertx) {
        tidsur = vertx.setPeriodic(1000, id -> {
            var nå = Instant.now();
            rom.forEach((kode, r) -> {
                if (r.utløpt(nå)) rom.remove(kode, r);
                else r.vedlikehold(nå);
            });
        });
    }

    void stopp(@Observes ShutdownEvent stopp, Vertx vertx) {
        vertx.cancelTimer(tidsur);
    }

    synchronized boolean tillatt(String adresse) {
        long nå = Instant.now().getEpochSecond() / 60;
        if (minutt != nå) {
            forsøk.clear();
            minutt = nå;
        }
        return forsøk.merge(adresse, 1, Integer::sum) <= adgangsgrense;
    }

    synchronized String opprett(UUID økt, String navn, Romspill spill) {
        if (rom.size() >= 1000) throw new IllegalArgumentException("Ingen ledige rom. Prøv igjen senere.");
        String kode;
        do {
            var tegn = new StringBuilder();
            for (int i = 0; i < 6; i++) tegn.append(TEGN.charAt(tilfeldig.nextInt(TEGN.length())));
            kode = tegn.toString();
        } while (rom.putIfAbsent(kode, new Rom(kode, økt, navn, spill)) != null);
        return kode;
    }

    Rom finn(String kode) {
        var funnet = rom.get(kode);
        if (funnet != null && funnet.utløpt(Instant.now())) {
            rom.remove(kode, funnet);
            return null;
        }
        return funnet;
    }

    static UUID økt(String verdi) {
        try {
            return verdi == null ? null : UUID.fromString(verdi);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static boolean gyldigOpphav(String opphav, String vert) {
        if (vert == null || opphav == null) return false;
        return opphav.equals("https://" + vert) || (opphav.equals("http://" + vert)
                && vert.matches("(localhost|127[.]0[.]0[.]1|\\[::1\\])(:[0-9]+)?"));
    }
}
