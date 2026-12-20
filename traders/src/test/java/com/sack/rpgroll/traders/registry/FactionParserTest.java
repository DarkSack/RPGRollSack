package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sack.rpgroll.traders.model.FactionDef;
import org.junit.jupiter.api.Test;

class FactionParserTest {

    static FactionDef parse(String yaml) throws Exception {
        return new FactionParser().parse(TraderParserTest.yaml(yaml));
    }

    @Test
    void parses() throws Exception {
        assertEquals(new FactionDef("gremio", "&2Gremio", "Kingdom"),
                parse("id: Gremio\ndisplay-name: '&2Gremio'\nascension-faction: ' Kingdom '\n"));
        assertEquals(new FactionDef("gremio", "gremio", null), parse("id: gremio\nascension-faction: ''\n"));
        assertThrows(IllegalArgumentException.class, () -> parse("display-name: x\n"));
    }
}
