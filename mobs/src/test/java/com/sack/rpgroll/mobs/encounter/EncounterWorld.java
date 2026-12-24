package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.overhaul.FakeMob;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un altar en 0,64,0 con su jefe de 250 de vida, un reloj que se mueve a mano y jugadores de mentira. */
final class EncounterWorld {

    final EncounterDefinition altar = EncounterParserTest.parse(EncounterParserTest.MINIMAL);
    final World world = mock(World.class);
    final List<Player> players = new ArrayList<>();
    final List<Player> online = new ArrayList<>();
    final EncounterManager encounters = mock(EncounterManager.class);
    final MobEngine engine = mock(MobEngine.class);
    final ArenaGround ground = mock(ArenaGround.class);
    final Offerings offerings = mock(Offerings.class);
    final LangManager lang = mock(LangManager.class);
    final BossCooldowns cooldowns = mock(BossCooldowns.class);
    final ItemStack offering = mock(ItemStack.class);
    final Map<String, MobDefinition> mobs = new HashMap<>();
    final Block block = AltarShapeTest.altar(Material.MOSSY_COBBLESTONE, Material.OAK_LOG, Material.OAK_LOG);
    final FakeMob<Husk> boss;
    ActiveMobState state;
    double x;
    double z = 3;
    double difficulty = 1;
    boolean on = true;
    long now = 1_000_000;
    final EncounterService service;

    EncounterWorld() {

        boss = new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 20.0));
        MobDefinition definition = new MobDefinition("forest_guardian", null, null, null, 1, null, null, null,
                MobModel.defaults("HUSK"), Map.of("health", 250.0), null, null, null, null, null, null, null, null, null,
                null, null);
        mobs.put("forest_guardian", definition);
        state = new ActiveMobState(boss.entity.getUniqueId(), "forest_guardian", List.of());
        when(boss.entity.getLocation()).thenAnswer(call -> new Location(world, x, 65, z));
        when(boss.entity.teleport(any(Location.class))).thenAnswer(call -> {
            x = call.<Location>getArgument(0).getX();
            z = call.<Location>getArgument(0).getZ();
            return true;
        });
        when(engine.getState(boss.entity.getUniqueId())).thenAnswer(call -> Optional.of(state));
        when(engine.spawnMob(any(), any())).thenAnswer(call -> {
            boss.attributes.get("max_health").setBaseValue(250);
            boss.health = 250;
            return Optional.of(boss.entity);
        });

        when(world.getPlayers()).thenReturn(players);
        when(world.getName()).thenReturn("world");
        when(world.isDayTime()).thenReturn(true);
        when(ground.biome(block)).thenReturn("forest");
        when(block.getWorld()).thenReturn(world);
        when(block.getY()).thenReturn(64);
        when(block.getLocation()).thenAnswer(call -> new Location(world, 0, 64, 0));

        when(ground.openShare(any(), anyDouble(), anyInt())).thenReturn(1.0);
        when(ground.spot(any())).thenAnswer(call -> call.<Location>getArgument(0).clone().add(3, 0, 0));
        when(ground.reaches(any(), any())).thenReturn(true);
        when(ground.surface(any(), anyDouble(), anyDouble())).thenReturn(64.0);

        when(encounters.getAll()).thenReturn(List.of(altar));
        when(encounters.get("guardian")).thenReturn(Optional.of(altar));
        when(offerings.of(altar)).thenReturn(offering);

        service = new EncounterService(encounters, engine, id -> Optional.ofNullable(mobs.get(id)), ground, offerings,
                cooldowns, location -> Set.of(), location -> difficulty,
                factor -> 1 + (factor - 1) * 0.5, () -> new EncounterLimits(3, 30), () -> on,
                () -> List.copyOf(online), lang, () -> now);
    }

    Player player(String name, double x, double z) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn(name);
        when(player.getWorld()).thenReturn(world);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.isValid()).thenReturn(true);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        players.add(player);
        online.add(player);
        move(player, x, z);
        return player;
    }

    void move(Player player, double x, double z) {
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, 65, z));
    }

    /** Lleva {@code amount} de la ofrenda en la mano principal. Devuelve lo que le queda. */
    int[] holding(Player player, int amount) {
        int[] left = {amount};
        ItemStack hand = mock(ItemStack.class);
        when(hand.getAmount()).thenAnswer(call -> left[0]);
        doAnswer(call -> left[0] = call.getArgument(0)).when(hand).setAmount(anyInt());
        when(player.getInventory().getItemInMainHand()).thenReturn(hand);
        when(offerings.matches(altar, hand)).thenAnswer(call -> left[0] >= altar.offeringAmount());
        return left;
    }

    /** La pelea empezada y el jefe ya en pie. */
    Encounter fight(Player starter) {
        holding(starter, 1);
        service.start(starter, altar, block);
        pass(5);
        return service.active().iterator().next();
    }

    /** Segundos de arena, a dos pasadas por segundo. */
    void pass(double seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            now += 500;
            service.tick();
        }
    }

}
