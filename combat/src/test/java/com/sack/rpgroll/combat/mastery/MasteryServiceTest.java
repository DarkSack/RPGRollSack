package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.File;
import java.nio.file.Path;
import java.util.UUID;

/** Lo que frena las granjas: con el mastery.yml de fábrica (1 de exp por punto de daño, tope 1,5 × vida). */
class MasteryServiceTest {

    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final Player player = mock(Player.class);
    private final MasteryService service = new MasteryService(mock(Plugin.class), mock(LangManager.class),
            new MasteryStore(Path.of("build/tmp/mastery-test")), f -> f);

    MasteryServiceTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        service.configure(MasterySettings.from(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/mastery.yml"))));
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    @Test
    void experienceIsTheDamageButNeverMoreThanTheHealthLeft() {
        service.award(player, "longsword", UUID.randomUUID(), 1, 20, 4, 9);
        // 4 de vida que le quedaban + 0,5 × 20 por matarlo.
        assertEquals(14, service.xp(player, "longsword"), 1e-9);
    }

    @Test
    void oneTargetGivesAtMostOneAndAHalfTimesItsHealth() {
        UUID dummy = UUID.randomUUID();
        for (int i = 0; i < 20; i++) {
            service.award(player, "longsword", dummy, 1, 20, 20, 5);
        }
        assertEquals(30, service.xp(player, "longsword"), 1e-9);
    }

    @Test
    void playersArmorStandsAndPetsGiveNothingAndSpawnerMobsLess() {
        Wolf pet = mock(Wolf.class);
        when(pet.isTamed()).thenReturn(true);
        Zombie spawned = mock(Zombie.class);
        when(spawned.hasAI()).thenReturn(true);
        when(spawned.fromMobSpawner()).thenReturn(true);
        Zombie frozen = mock(Zombie.class);

        assertEquals(0, service.multiplier(player, mock(Player.class)));
        assertEquals(0, service.multiplier(player, player));
        assertEquals(0, service.multiplier(player, mock(ArmorStand.class)));
        assertEquals(0, service.multiplier(player, pet));
        assertEquals(0, service.multiplier(player, frozen));
        assertEquals(0.25, service.multiplier(player, spawned));
    }
}
