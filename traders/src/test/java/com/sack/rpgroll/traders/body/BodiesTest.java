package com.sack.rpgroll.traders.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Pdc;
import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.BodyDef.Kind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class BodiesTest {

    final List<String> warnings = new ArrayList<>();
    final List<String> tried = new ArrayList<>();
    final LivingEntity entity = Pdc.on(mock(LivingEntity.class));
    final Location at = new Location(null, 0, 64, 0, 90, 0);
    boolean valid = true;

    Logger log() {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        log.addHandler(new Handler() {
            public void publish(LogRecord r) {
                warnings.add(r.getMessage());
            }

            public void flush() {
            }

            public void close() {
            }
        });
        return log;
    }

    /** Pone siempre la misma entidad, menos con el valor «falla». */
    Body body(String name) {
        return (where, value, prepare) -> {
            tried.add(name + ":" + value);
            if (value.equals("falla")) {
                return Optional.empty();
            }
            prepare.accept(entity);
            when(entity.isValid()).thenReturn(valid);
            return Optional.of(entity);
        };
    }

    static TraderDef trader(String body, String fallback) throws Exception {
        return trader(body, fallback, "{}");
    }

    static TraderDef trader(String body, String fallback, String byBiome) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("id: x\ntrades: []\nbody: '" + body + "'\nfallback-body: '" + fallback + "'\nbody-by-biome: " + byBiome + "\n");
        return new TraderParser().parse(c);
    }

    @Test
    void fallsBackWhenMobsIsMissingAndWarnsOnce() throws Exception {
        Bodies bodies = new Bodies(Map.of(Kind.VILLAGER, body("villager")), log());
        TraderDef t = trader("mobs:goblin", "villager:mason");
        assertTrue(bodies.spawn(t, UUID.randomUUID(), at).isPresent());
        assertTrue(bodies.spawn(t, UUID.randomUUID(), at).isPresent());
        assertEquals(List.of("villager:mason", "villager:mason"), tried);
        assertEquals(1, warnings.size());
    }

    @Test
    void lastResortIsAPlainVillager() throws Exception {
        Bodies bodies = new Bodies(Map.of(Kind.VILLAGER, body("villager")), log());
        assertTrue(bodies.spawn(trader("skin:x", "villager:falla"), UUID.randomUUID(), at).isPresent());
        assertEquals(List.of("villager:falla", "villager:none"), tried);
    }

    /** Sin cuerpo de ese bioma, el suyo; si no se puede poner, el de reserva. */
    @Test
    void theBodyDependsOnTheBiome() throws Exception {
        Bodies bodies = new Bodies(Map.of(Kind.VILLAGER, body("villager"), Kind.MOBS, body("mobs")),
                where -> "minecraft:desert", log());
        bodies.spawn(trader("mobs:veta", "villager:mason", "{ desert: 'mobs:arena' }"), UUID.randomUUID(), at);
        bodies.spawn(trader("mobs:veta", "villager:mason", "{ plains: 'mobs:arena' }"), UUID.randomUUID(), at);
        bodies.spawn(trader("mobs:veta", "villager:mason", "{ desert: 'mobs:falla' }"), UUID.randomUUID(), at);
        assertEquals(List.of("mobs:arena", "mobs:veta", "mobs:falla", "villager:mason"), tried);
    }

    @Test
    void npcBodyCreatesNothing() throws Exception {
        Bodies bodies = new Bodies(Map.of(Kind.VILLAGER, body("villager")), log());
        assertTrue(bodies.spawn(trader("npc:juan", "villager:none"), UUID.randomUUID(), at).isEmpty());
        assertTrue(tried.isEmpty() && warnings.isEmpty());
    }

    @Test
    void cancelledSpawnDoesNotTryTheOtherBodies() throws Exception {
        valid = false;
        Bodies bodies = new Bodies(Map.of(Kind.VILLAGER, body("villager")), log());
        assertTrue(bodies.spawn(trader("villager:mason", "villager:none"), UUID.randomUUID(), at).isEmpty());
        assertEquals(List.of("villager:mason"), tried);
    }

    @Test
    void everyBodyIsMarkedAndNotPersistent() throws Exception {
        UUID id = UUID.randomUUID();
        new Bodies(Map.of(Kind.VILLAGER, body("villager")), log()).spawn(trader("villager:mason", "wandering"), id, at);
        assertEquals(Optional.of(id), BodyMark.of(entity));
        assertEquals(Optional.of(new BodyDef(Kind.VILLAGER, "mason")), BodyMark.body(entity));
        verify(entity).setPersistent(false);
        verify(entity).setInvulnerable(true);
        verify(entity).setAI(false);
        verify(entity).setBodyYaw(90);
    }

    @Test
    void skinNameCannotLeaveTheFolder(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("fuera.yml"), "value: x");
        Path skins = Files.createDirectory(dir.resolve("skins"));
        Files.writeString(skins.resolve("dentro.yml"), "value: x");
        SkinBody body = new SkinBody(skins, () -> true, log());
        assertTrue(body.file("dentro").isPresent());
        for (String bad : List.of("../fuera", "..\\fuera", "nope", "")) {
            assertTrue(body.file(bad).isEmpty(), bad);
        }
    }
}
