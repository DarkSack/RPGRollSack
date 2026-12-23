package com.sack.rpgroll.traders.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.kyori.adventure.key.Key;
import org.bukkit.entity.Pose;
import org.bukkit.profile.PlayerTextures.SkinModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

class SkinBodyTest {

    static final String TEXTURE = "texture: \"rpgroll_traders:entity/skins/herrera\"\n";
    static final Key HERRERA = Key.key("rpgroll_traders", "entity/skins/herrera");

    @TempDir
    Path skins;
    final List<String> warnings = new ArrayList<>();
    final Logger log = Logger.getAnonymousLogger();
    boolean served = true;
    SkinBody body;

    @BeforeEach
    void setUp() {
        log.setUseParentHandlers(false);
        log.setFilter(r -> !warnings.add(r.getMessage()));
        body = new SkinBody(skins, () -> served, log);
    }

    Optional<SkinBody.Look> look(String yaml) throws Exception {
        Files.writeString(skins.resolve("x.yml"), yaml);
        return body.look("x");
    }

    @Test
    void theOneInThePack() throws Exception {
        assertEquals(new SkinBody.Look(HERRERA, SkinModel.CLASSIC, null, null, Pose.STANDING), look(TEXTURE).orElseThrow());
        assertEquals(new SkinBody.Look(HERRERA, SkinModel.SLIM, null, null, Pose.SNEAKING),
                look(TEXTURE + "model: slim\npose: sneaking\n").orElseThrow());
        assertEquals(List.of(), warnings);
    }

    /** Sin SackResourcePack se vería el cuadro morado y negro. */
    @Test
    void withoutThePackItUsesTheSignedOneOrNone() throws Exception {
        served = false;
        assertTrue(look(TEXTURE).isEmpty());
        assertEquals(new SkinBody.Look(null, SkinModel.CLASSIC, "abc", "firma", Pose.STANDING),
                look(TEXTURE + "value: abc\nsignature: firma\n").orElseThrow());
        assertEquals(List.of(), warnings);
    }

    @Test
    void theSignedOneAlone() throws Exception {
        assertEquals(new SkinBody.Look(null, SkinModel.CLASSIC, "abc", "", Pose.STANDING), look("value: abc\n").orElseThrow());
        assertTrue(look("value: ''\n").isEmpty());
        assertTrue(body.look("no_existe").isEmpty());
    }

    /** Se avisa una vez por archivo, no cada vez que aparece. */
    @Test
    void whatIsMisspelledIsSaidOnceWithItsFile() throws Exception {
        assertTrue(look("texture: \"Mal Escrita\"\n").isEmpty());
        assertTrue(body.look("x").isEmpty());
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("models/skins/x.yml") && warnings.get(0).contains("texture"), warnings.get(0));
        body.reload();
        assertEquals(SkinModel.CLASSIC, look(TEXTURE + "model: GORDO\n").orElseThrow().model());
        assertEquals(2, warnings.size(), warnings.toString());
        assertTrue(warnings.get(1).contains("models/skins/x.yml") && warnings.get(1).contains("model"), warnings.get(1));
    }
}
