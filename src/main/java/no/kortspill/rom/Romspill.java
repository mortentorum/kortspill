package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import no.kortspill.kort.Verdi;
import no.kortspill.spill.PlassId;

/** Ett roms spill og regelvalg. Bare personlige øyeblikksbilder får forlate rommet. */
interface Romspill {
    enum Status { VENTER, SPILLER, RUNDE_FERDIG, FERDIG }
    enum NyeSteg { EGEN_PLASS, ALLE }
    record Trekk(String type, List<UUID> kort, int posisjon, Verdi jokerverdi, Integer bud) {
        Trekk(String type, List<UUID> kort, int posisjon, Verdi jokerverdi) {
            this(type, kort, posisjon, jokerverdi, null);
        }
        Trekk(String type, List<UUID> kort, int posisjon) {
            this(type, kort, posisjon, null);
        }
    }

    Spillregister.Beskrivelse beskrivelse();
    Status status();
    Record regler();
    void velgRegler(JsonNode valg);
    /** Behold bare husreglene når rommet bytter spill. */
    Romspill nyttBordMedSammeRegler();
    void start(List<PlassId> plasser);
    default void nesteRunde() { throw new IllegalArgumentException("Spillet har ingen neste runde."); }
    void avslutt();
    void fjernPlass(PlassId plass, PlassId forrige);
    Record visningFor(PlassId plass);
    Record sisteTrekk();
    NyeSteg utfør(PlassId plass, Trekk trekk);

    /** Fang bare spillerens egen visning. Vurderingen kjøres senere utenfor romlåsen. */
    Supplier<Trekk> maskinvalg(PlassId plass);
}
