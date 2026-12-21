package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.overhaul.loot.LootTable;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableManager;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableParser;
import com.sack.rpgroll.mobs.rarity.MobRarities;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EliteLootTest {

    private final EliteWorld w = new EliteWorld("{id: a}", "{id: b}");
    private final LootTableManager tables = mock(LootTableManager.class);
    private final LootTable table = new LootTableParser().parse(YamlConfiguration.loadConfiguration(
            new File("src/main/resources/loot-tables/elite_rewards.yml")));
    /** A quién se le dio, una vez por tirada. */
    private final List<Player> granted = new ArrayList<>();
    private final EliteLoot loot = new EliteLoot(w.runtime, () -> EliteRules.from(null), tables,
            (event, rolled, killer) -> granted.add(killer));
    private final Player player = mock(Player.class);
    private final FakeMob<Zombie> zombie = w.zombie(20);

    @BeforeEach
    void setUp() {
        when(tables.get("elite_rewards")).thenReturn(Optional.of(table));
        when(zombie.entity.getEntitySpawnReason()).thenReturn(SpawnReason.NATURAL);
        when(zombie.entity.getKiller()).thenReturn(player);
        w.applier.apply(zombie.entity, w.all("a", "b"));
        w.runtime.track(zombie.entity);
    }

    @AfterEach
    void tearDown() {
        w.close();
    }

    /** @param damager {@code null}: caída, lava… */
    private void hurt(Entity damager, double damage) {
        EntityDamageEvent event = damager == null ? mock(EntityDamageEvent.class)
                : mock(EntityDamageByEntityEvent.class);
        if (damager != null) {
            when(((EntityDamageByEntityEvent) event).getDamager()).thenReturn(damager);
        }
        when(event.getEntity()).thenReturn(zombie.entity);
        when(event.getFinalDamage()).thenReturn(damage);
        loot.onDamage(event);
        zombie.health = Math.max(0, zombie.health - damage);
    }

    private int die() {
        EntityDeathEvent event = mock(EntityDeathEvent.class);
        when(event.getEntity()).thenReturn(zombie.entity);
        loot.onDeath(event);
        return granted.size();
    }

    @Test
    void oneRollPerModifier() {
        hurt(player, 20);
        assertEquals(2, die());
        assertEquals(List.of(player, player), granted);
    }

    @Test
    void aFallFarmGetsNothing() {
        hurt(null, 19);
        hurt(player, 5);
        assertEquals(0, die());
    }

    @Test
    void aLittleHelpIsFine() {
        hurt(null, 9);
        hurt(player, 50);
        assertEquals(2, die());
    }

    /** El golpe que sobra no cuenta: solo la vida que le quitó. */
    @Test
    void onlyTheHealthItLostCounts() {
        hurt(player, 11);
        hurt(null, 500);
        assertEquals(2, die());
    }

    @Test
    void aWolfCountsAsItsOwner() {
        Wolf wolf = mock(Wolf.class);
        when(wolf.isTamed()).thenReturn(true);
        hurt(wolf, 15);
        hurt(player, 5);
        assertEquals(2, die());
    }

    @Test
    void aWildWolfDoesNot() {
        hurt(mock(Wolf.class), 15);
        hurt(player, 5);
        assertEquals(0, die());
    }

    @Test
    void anArrowCountsAsItsShooter() {
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(player);
        hurt(arrow, 20);
        assertEquals(2, die());
    }

    @Test
    void noKillerNoReward() {
        when(zombie.entity.getKiller()).thenReturn(null);
        assertEquals(0, die());
    }

    @Test
    void spawnersAndMinionsGiveNothing() {
        when(zombie.entity.getEntitySpawnReason()).thenReturn(SpawnReason.SPAWNER);
        assertEquals(0, die());
        when(zombie.entity.getEntitySpawnReason()).thenReturn(SpawnReason.CUSTOM);
        zombie.data.put(FakeMob.key("minion"), true);
        assertEquals(0, die());
    }

    /** La rareza multiplica lo que ya hay en el suelo: el premio llega después. */
    @Test
    void theRarityDoesNotMultiplyIt() throws Exception {
        int rarity = MobRarities.class.getMethod("onDeath", EntityDeathEvent.class).getAnnotation(EventHandler.class)
                .priority().getSlot();
        int elite = EliteLoot.class.getMethod("onDeath", EntityDeathEvent.class).getAnnotation(EventHandler.class)
                .priority().getSlot();
        assertTrue(elite > rarity);
    }

    @Test
    void theBundledTableHasSixPrizes() {
        assertEquals(6, table.entries().size());
        assertEquals(100, table.entries().getFirst().chance());
    }

}
