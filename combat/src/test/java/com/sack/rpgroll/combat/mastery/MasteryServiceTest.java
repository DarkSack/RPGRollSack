package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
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
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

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

    // ============ Guardado ============

    private static final String LEVELED = "families:\n  katana:\n    xp: 500.0\n";

    private MasteryService over(Path dir, List<Runnable> tasks) {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        when(scheduler.runTaskAsynchronously(any(Plugin.class), any(Runnable.class))).thenAnswer(call -> {
            tasks.add(call.getArgument(1));
            return null;
        });
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        MasteryService out = new MasteryService(plugin, mock(LangManager.class), new MasteryStore(dir), f -> f);
        out.configure(service.settings());
        return out;
    }

    private void hit(MasteryService mastery) {
        mastery.award(player, "katana", UUID.randomUUID(), 1, 20, 4, 9);
    }

    @Test
    void anUnreadableFileIsNeverOverwritten(@TempDir Path dir) throws Exception {
        Path file = dir.resolve(player.getUniqueId() + ".yml");
        String broken = LEVELED + "  \t: [roto";
        Files.writeString(file, broken);
        List<Runnable> tasks = new ArrayList<>();
        MasteryService mastery = over(dir, tasks);
        mastery.load(player);
        hit(mastery);
        mastery.unload(player);
        tasks.forEach(Runnable::run);
        assertEquals(broken, Files.readString(file));

        // Arreglado el archivo, vuelve a contar.
        Files.writeString(file, LEVELED);
        mastery.load(player);
        assertEquals(500, mastery.xp(player, "katana"), 1e-9);
        hit(mastery);
        mastery.saveDirty(false);
        assertEquals(514, new MasteryStore(dir).load(player.getUniqueId()).get("katana").xp(), 1e-9);
    }

    @Test
    void comingBackBeforeTheWriteKeepsTheLastVisit(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(player.getUniqueId() + ".yml"), LEVELED);
        List<Runnable> tasks = new ArrayList<>();
        MasteryService mastery = over(dir, tasks);
        mastery.load(player);
        hit(mastery);
        mastery.unload(player);
        mastery.load(player);
        assertEquals(514, mastery.xp(player, "katana"), 1e-9);

        // Dos guardados pendientes, escritos al revés: queda el último.
        hit(mastery);
        mastery.unload(player);
        for (int i = tasks.size() - 1; i >= 0; i--) {
            tasks.get(i).run();
        }
        assertEquals(528, new MasteryStore(dir).load(player.getUniqueId()).get("katana").xp(), 1e-9);
    }

    @Test
    void aLevelGivenByCommandSurvivesTheFile(@TempDir Path dir) {
        MasteryService mastery = over(dir, new ArrayList<>());
        for (int level = 1; level <= 30; level++) {
            mastery.setLevel(player, "katana", level);
            mastery.unload(player);
            mastery.load(player);
            assertEquals(level, mastery.level(player, "katana"));
        }
    }

    @Test
    void whatWasStillToWriteIsWrittenOnShutdown(@TempDir Path dir) throws Exception {
        MasteryService mastery = over(dir, new ArrayList<>());
        mastery.load(player);
        hit(mastery);
        mastery.unload(player);
        mastery.saveDirty(false);
        assertEquals(14, new MasteryStore(dir).load(player.getUniqueId()).get("katana").xp(), 1e-9);
    }
}
