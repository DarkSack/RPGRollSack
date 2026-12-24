package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.core.DungeonAction;
import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonCheckpointPolicy;
import com.sack.rpgroll.dungeons.core.DungeonInstanceSpec;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.core.DungeonReviveConfig;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.core.DungeonTrigger;
import com.sack.rpgroll.dungeons.core.DungeonWave;
import com.sack.rpgroll.dungeons.core.DungeonWaveMob;
import com.sack.rpgroll.dungeons.core.LootScope;
import com.sack.rpgroll.dungeons.core.LootType;
import com.sack.rpgroll.dungeons.integration.MobsIntegration;
import com.sack.rpgroll.dungeons.player.DungeonPlayerState;
import com.sack.rpgroll.dungeons.player.DungeonPlayerStateManager;
import com.sack.rpgroll.dungeons.ranking.DungeonRankingManager;
import com.sack.rpgroll.dungeons.registry.ActionRegistry;
import com.sack.rpgroll.guilds.team.Team;
import com.sack.rpgroll.guilds.team.TeamRole;
import com.sack.rpgroll.mobs.core.MobDefinition;

import io.papermc.paper.registry.RegistryAccess;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Motor real con el servidor y RPGRoll-Mobs simulados. Se cierra al acabar cada prueba. */
final class EngineFixture implements AutoCloseable {

    static {
        // Attribute pide sus constantes al registro del servidor una sola vez, al cargarse la clase.
        try (MockedStatic<RegistryAccess> access = mockStatic(RegistryAccess.class)) {
            RegistryAccess registries = mock(RegistryAccess.class, i -> mock(Registry.class,
                    call -> call.getMethod().getName().startsWith("getOrThrow") ? mock(Attribute.class) : null));
            access.when(RegistryAccess::registryAccess).thenReturn(registries);
            assertNotNull(Attribute.MAX_HEALTH);
        }
    }

    static final DungeonLootEntry PRIZE = new DungeonLootEntry(LootType.EXPERIENCE, null, 100, 100, 100,
            LootScope.PER_PLAYER);

    final World world = mock(World.class);
    /** El mundo de las parcelas: mismo suelo que el principal. */
    final World instanceWorld = mock(World.class);
    final ActionRegistry actions;
    final DungeonEngine engine;
    final DungeonManager manager = mock(DungeonManager.class);
    final Plugin plugin = mock(Plugin.class);
    final LangManager lang = mock(LangManager.class);

    /** Ids que RPGRoll-Mobs conoce; los demás no aparecen nunca. */
    final Set<String> knownMobs = new HashSet<>(Set.of("goblin", "boss"));
    /** Ids conocidos que aun así no llegan a aparecer (otro plugin cancela el spawn). */
    final Set<String> blockedMobs = new HashSet<>();
    /** Criaturas que han aparecido, por id y en orden. */
    final Map<String, List<LivingEntity>> spawned = new HashMap<>();
    final List<String> fired = new ArrayList<>();
    /** La vida con la que aparecen; 0, sin atributo. */
    double health;
    long now = 1_000_000;

    private final Map<UUID, Player> players = new HashMap<>();
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final MockedStatic<MobsIntegration> mobs = mockStatic(MobsIntegration.class);

    EngineFixture() {
        when(world.getName()).thenReturn("world");
        Block air = mock(Block.class);
        when(air.isPassable()).thenReturn(true);
        Block stone = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(i -> i.<Integer>getArgument(1) >= 64 ? air : stone);
        when(instanceWorld.getName()).thenReturn("rpgroll_instances");
        when(instanceWorld.getBlockAt(anyInt(), anyInt(), anyInt()))
                .thenAnswer(i -> i.<Integer>getArgument(1) >= 64 ? air : stone);
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenAnswer(i -> players.get(i.<UUID>getArgument(0)));
        bukkit.when(() -> Bukkit.getEntity(any(UUID.class))).thenAnswer(i -> spawned.values().stream()
                .flatMap(List::stream).filter(e -> e.getUniqueId().equals(i.getArgument(0))).findFirst().orElse(null));

        mobs.when(() -> MobsIntegration.resolveMob(anyString())).thenAnswer(i ->
                knownMobs.contains(i.<String>getArgument(0)) ? Optional.of(mock(MobDefinition.class)) : Optional.empty());
        mobs.when(() -> MobsIntegration.spawnMob(anyString(), any())).thenAnswer(i -> {
            String id = i.getArgument(0);
            if (!knownMobs.contains(id) || blockedMobs.contains(id)) {
                return Optional.empty();
            }
            LivingEntity entity = mock(LivingEntity.class);
            when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
            when(entity.getLocation()).thenReturn(i.getArgument(1));
            if (health > 0) {
                // Como el servidor: la base se guarda entera y el valor no pasa del tope.
                double[] base = {health};
                AttributeInstance attribute = mock(AttributeInstance.class);
                when(attribute.getBaseValue()).thenAnswer(call -> base[0]);
                when(attribute.getValue()).thenAnswer(call -> Math.min(1024, base[0]));
                doAnswer(call -> base[0] = call.getArgument(0)).when(attribute).setBaseValue(anyDouble());
                when(entity.getAttribute(any())).thenReturn(attribute);
            }
            spawned.computeIfAbsent(id, key -> new ArrayList<>()).add(entity);
            return Optional.of(entity);
        });

        when(plugin.getLogger()).thenReturn(Logger.getLogger("dungeons-test"));
        actions = new ActionRegistry(plugin);
        for (DungeonTrigger trigger : DungeonTrigger.values()) {
            actions.register("NOTE_" + trigger.name(), (action, ctx) -> fired.add(trigger.name()));
        }

        DungeonPlayerStateManager states = mock(DungeonPlayerStateManager.class);
        Map<UUID, DungeonPlayerState> byPlayer = new HashMap<>();
        when(states.getOrLoad(any(UUID.class))).thenAnswer(i ->
                byPlayer.computeIfAbsent(i.getArgument(0), DungeonPlayerState::new));

        when(lang.raw(anyString(), any(Object[].class))).thenReturn("");
        when(lang.component(anyString(), any(Object[].class))).thenReturn(Component.empty());

        engine = new DungeonEngine(plugin, manager, states, mock(DungeonRankingManager.class), actions, lang,
                () -> now);
    }

    Player player() {
        UUID id = UUID.randomUUID();
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getName()).thenReturn("p" + players.size());
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, 500, 70, 500));
        PersistentDataContainer saved = savedData();
        when(player.getPersistentDataContainer()).thenReturn(saved);
        when(player.teleport(any(Location.class))).thenAnswer(i -> {
            when(player.getLocation()).thenReturn(i.<Location>getArgument(0).clone());
            return true;
        });
        when(player.spigot()).thenReturn(mock(Player.Spigot.class));
        players.put(id, player);
        return player;
    }

    /** Lo que se guarda en el jugador, de verdad: sobrevive a la corrida y al motor. */
    private static PersistentDataContainer savedData() {
        Map<NamespacedKey, Object> values = new HashMap<>();
        PersistentDataContainer container = mock(PersistentDataContainer.class);
        doAnswer(i -> values.put(i.getArgument(0), i.getArgument(2))).when(container).set(any(), any(), any());
        doAnswer(i -> values.remove(i.<NamespacedKey>getArgument(0))).when(container).remove(any(NamespacedKey.class));
        when(container.get(any(), any())).thenAnswer(i -> values.get(i.<NamespacedKey>getArgument(0)));
        return container;
    }

    /** Vuelve a entrar: aparece donde el servidor lo deje (aquí, lejos de la mazmorra). */
    void join(Player player) {
        players.put(player.getUniqueId(), player);
        player.teleport(new Location(world, 500, 70, 500));
    }

    /** Se desconecta: el servidor ya no lo encuentra. */
    void quit(Player player) {
        players.remove(player.getUniqueId());
    }

    /** Como en el servidor: a quien está en la pantalla de muerte no se le puede teletransportar. */
    void onDeathScreen(Player player) {
        when(player.isDead()).thenReturn(true);
        when(player.teleport(any(Location.class))).thenReturn(false);
    }

    Team team(Player leader, Player... others) {
        Team team = new Team(leader.getUniqueId());
        for (Player other : others) {
            team.addMember(other.getUniqueId(), TeamRole.MEMBER);
        }
        return team;
    }

    DungeonEngine.EnterResult enter(DungeonDefinition definition, Player leader, Player... others) {
        return engine.tryEnter(team(leader, others), definition, definition.difficulties().get(0).id());
    }

    DungeonSession session(DungeonDefinition definition) {
        List<DungeonSession> sessions = engine.sessionsOf(definition.id());
        return sessions.isEmpty() ? null : sessions.get(0);
    }

    /** Deja pasar {@code seconds} con el latido de un segundo que tiene el plugin. */
    void seconds(int seconds) {
        for (int i = 0; i < seconds; i++) {
            now += 1000;
            engine.tick();
        }
    }

    void kill(String mobId, int index) {
        engine.onMobDeath(spawned.get(mobId).get(index).getUniqueId());
    }

    int count(String mobId) {
        return spawned.getOrDefault(mobId, List.of()).size();
    }

    // ============ Definiciones ============

    static DungeonPoint at(double x) {
        return new DungeonPoint("world", x, 64, 0, 0, 0);
    }

    static DungeonWave wave(String mobId, int amount, long limitMillis, long delayMillis) {
        return new DungeonWave("w", List.of(new DungeonWaveMob(mobId, amount)), limitMillis, delayMillis);
    }

    static DungeonRoom room(DungeonRoomType type, String boss, List<DungeonObjective> objectives,
            DungeonWave... waves) {
        Map<DungeonTrigger, List<DungeonAction>> events = new HashMap<>();
        for (DungeonTrigger trigger : DungeonTrigger.values()) {
            events.put(trigger, List.of(new DungeonAction("NOTE_" + trigger.name(), Map.of())));
        }
        return new DungeonRoom(type.name() + waves.length, type, at(0), objectives, List.of(waves), boss, events);
    }

    Dungeon dungeon(DungeonRoom... rooms) {
        return new Dungeon(List.of(rooms));
    }

    /** Lo que cambia entre pruebas; el resto va por defecto. */
    final class Dungeon {
        private final List<DungeonRoom> rooms;
        DungeonDifficulty difficulty = DungeonDifficulty.defaultNormal();
        DungeonBounds bounds = DungeonBounds.none();
        DungeonReviveConfig revive = DungeonReviveConfig.none();
        DungeonCheckpointPolicy policy = DungeonCheckpointPolicy.defaultPolicy();
        List<DungeonLootEntry> loot = List.of(PRIZE);
        DungeonInstanceSpec instance = null;
        String id = "crypt";

        private Dungeon(List<DungeonRoom> rooms) {
            this.rooms = rooms;
        }

        DungeonDefinition build() {
            DungeonDefinition definition = new DungeonDefinition(id, "misc", "Cripta", null, "", 1, 1, 1, 5, 0,
                    true, List.of(), at(0), bounds, rooms, List.of(difficulty),
                    policy, revive, loot, Map.of(), instance);
            when(manager.get(id)).thenReturn(Optional.of(definition));
            return definition;
        }
    }

    @Override
    public void close() {
        mobs.close();
        bukkit.close();
    }
}
