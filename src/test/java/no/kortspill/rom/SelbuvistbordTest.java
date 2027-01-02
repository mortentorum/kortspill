package no.kortspill.rom;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import no.kortspill.spill.PlassId;
import org.junit.jupiter.api.Test;

import static no.kortspill.rom.Romspill.NyeSteg.*;
import static org.assertj.core.api.Assertions.*;

class SelbuvistbordTest {
    private final Selbuvistbord bord = new Selbuvistbord();
    private final PlassId kari = new PlassId(new UUID(0, 1));
    private final PlassId ola = new PlassId(new UUID(0, 2));

    @Test
    void ugyldigeReglerBeholderForrigeValg() {
        var json = new ObjectMapper();
        var standard = bord.regler();
        var regler = json.createObjectNode().put("runder", 18).put("kortPåPanna", true).put("høyesteBudStarter", true);
        assertThatThrownBy(() -> bord.velgRegler(regler)).isInstanceOf(IllegalArgumentException.class);
        regler.put("runder", 19).put("ukjent", false);
        assertThatThrownBy(() -> bord.velgRegler(regler)).isInstanceOf(IllegalArgumentException.class);
        assertThat(bord.regler()).isEqualTo(standard);
    }

    @Test
    void bareSisteBudFornyerStegetForAlle() {
        bord.start(List.of(kari, ola));
        var nullbud = new Romspill.Trekk("MELD", List.of(), 0, null, 0);
        assertThatThrownBy(() -> bord.utfør(kari, new Romspill.Trekk("MELD", List.of(), 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(bord.utfør(kari, nullbud)).isEqualTo(EGEN_PLASS);
        assertThat(bord.maskinvalg(kari)).isNull();
        assertThat(bord.sisteTrekk()).isNull();
        assertThat(bord.utfør(ola, nullbud)).isEqualTo(ALLE);
        assertThatThrownBy(() -> bord.utfør(kari, nullbud)).isInstanceOf(IllegalArgumentException.class);
    }
}
