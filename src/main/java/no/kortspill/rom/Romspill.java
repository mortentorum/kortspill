package no.kortspill.rom;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import no.kortspill.spill.PlassId;

/** Ett roms spill og regelvalg. Bare personlige øyeblikksbilder får forlate rommet. */
interface Romspill {
    enum Status { VENTER, SPILLER, FERDIG }
    enum NyeSteg { EGEN_PLASS, ALLE }
    record Trekk(String type, List<UUID> kort, int posisjon) {}

    Spillregister.Beskrivelse beskrivelse();
    Status status();
    Record regler();
    void velgRegler(JsonNode valg);
    void start(List<PlassId> plasser);
    void avslutt();
    void fjernPlass(PlassId plass, PlassId forrige);
    Record visningFor(PlassId plass);
    Record sisteTrekk();
    NyeSteg utfør(PlassId plass, Trekk trekk);

    /** Fang bare spillerens egen visning. Vurderingen kjøres senere utenfor romlåsen. */
    Supplier<Trekk> maskinvalg(PlassId plass);
}
