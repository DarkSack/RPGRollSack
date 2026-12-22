package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VanillaEntityCatalog;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;
import com.sack.rpgroll.mobs.overhaul.variant.VariantManager;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Dónde nace una criatura de spawn-rules/ con {@code place}: un mundo plano, columna por columna. */
class SpawnPlaceTest {

    private static final int MIN_Y = -64;

    private final World world = mock(World.class);
    private final SpawnContextFactory contexts = mock(SpawnContextFactory.class);
    private final List<Location> born = new ArrayList<>();
    private final SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
    private final VariantManager variants = mock(VariantManager.class);
    private final ExtraSpawnManager extras = mock(ExtraSpawnManager.class);
    /** Qué hay a cada altura, igual en todas las columnas. */
    private IntFunction<Material> column = y -> y <= 64 ? Material.GRASS_BLOCK : Material.AIR;
    private int hour = 12;
    private MockedStatic<ModelsIntegration> models;
    private MockedStatic<SpawnContextFactory> biomes;

    @BeforeEach
    void setUp() {
        models = mockStatic(ModelsIntegration.class);
        models.when(() -> ModelsIntegration.canShow(any())).thenReturn(true);
        biomes = mockStatic(SpawnContextFactory.class);
        biomes.when(() -> SpawnContextFactory.biomeKey(any())).thenReturn("minecraft:forest");
        when(world.getName()).thenReturn("world");
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(world.getMinHeight()).thenReturn(MIN_Y);
        when(world.getMaxHeight()).thenReturn(320);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getPlayers()).thenReturn(List.of());
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> block(call.getArgument(1)));
        when(world.getBlockAt(any(Location.class)))
                .thenAnswer(call -> block(call.<Location>getArgument(0).getBlockY()));
        when(world.getHighestBlockYAt(anyInt(), anyInt(), any(HeightMap.class))).thenAnswer(call -> {
            boolean leaves = call.getArgument(2) != HeightMap.MOTION_BLOCKING_NO_LEAVES;
            for (int y = 200; y >= MIN_Y; y--) {
                Material at = column.apply(y);
                if (at != Material.AIR && (leaves || at != Material.OAK_LEAVES)) {
                    return y;
                }
            }
            return MIN_Y - 1;
        });
        when(contexts.of(any(), any(), any())).thenAnswer(call -> new SpawnContext("COW", "CUSTOM", "world", "NORMAL",
                "minecraft:forest", null, 65, 0.7, hour, 0, "clear", "NORMAL", null, null, true, -1, null, null));
    }

    @AfterEach
    void tearDown() {
        models.close();
        biomes.close();
    }

    private Block block(int y) {
        Material type = column.apply(y);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        when(block.isPassable()).thenReturn(type == Material.AIR || type == Material.WATER);
        when(block.isLiquid()).thenReturn(type == Material.WATER);
        when(block.isSolid()).thenReturn(type != Material.AIR && type != Material.WATER);
        when(block.getY()).thenReturn(y);
        return block;
    }

    private Optional<Integer> find(SpawnPlace place, int nearY) {
        return place.find(world, 0, 0, nearY).map(Location::getBlockY);
    }

    @Test
    void surfaceIsNotACaveNorATreetop() {
        assertEquals(Optional.of(65), find(SpawnPlace.SURFACE, -40));
        column = y -> y <= 64 ? Material.GRASS_BLOCK : y >= 70 && y <= 72 ? Material.OAK_LEAVES : Material.AIR;
        assertEquals(Optional.of(65), find(SpawnPlace.SURFACE, -40));
        column = y -> y <= 70 ? Material.OAK_LOG : Material.AIR;
        assertEquals(Optional.empty(), find(SpawnPlace.SURFACE, 64));
        column = y -> y <= 60 ? Material.SAND : y <= 64 ? Material.WATER : Material.AIR;
        assertEquals(Optional.empty(), find(SpawnPlace.SURFACE, 64));
    }

    /** El techo del Nether no es una superficie. */
    @Test
    void bedrockIsNotGround() {
        column = y -> y <= 127 ? Material.BEDROCK : Material.AIR;
        assertEquals(Optional.empty(), find(SpawnPlace.SURFACE, 64));
        assertEquals(Optional.empty(), find(SpawnPlace.AIR, 64));
    }

    @Test
    void caveHasARoof() {
        assertEquals(Optional.empty(), find(SpawnPlace.CAVE, 64));
        column = y -> y > 64 || y >= 10 && y <= 14 ? Material.AIR : Material.STONE;
        assertEquals(Optional.of(10), find(SpawnPlace.CAVE, 12));
    }

    @Test
    void waterIsDeepEnough() {
        column = y -> y <= 63 ? Material.SAND : y == 64 ? Material.WATER : Material.AIR;
        assertEquals(Optional.empty(), find(SpawnPlace.WATER, 64));
        column = y -> y <= 40 ? Material.SAND : y <= 64 ? Material.WATER : Material.AIR;
        for (int i = 0; i < 50; i++) {
            int y = find(SpawnPlace.WATER, -30).orElseThrow();
            assertTrue(y >= 41 && y <= 63, "y=" + y);
        }
    }

    @Test
    void airIsNotOverTheVoid() {
        column = y -> y <= 64 ? Material.GRASS_BLOCK : y <= 70 ? Material.OAK_LEAVES : Material.AIR;
        for (int i = 0; i < 20; i++) {
            int y = find(SpawnPlace.AIR, 64).orElseThrow();
            assertTrue(y >= 73 && y <= 76, "y=" + y);
        }
        column = y -> Material.AIR;
        assertEquals(Optional.empty(), find(SpawnPlace.AIR, 64));
    }

    // ============ La regla entera ============

    private void naturalSpawn(String rule, String conditions) throws Exception {

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString("{id: deer, entity: COW, original: true, model: {id: m}, conditions: {" + conditions + "}}");
        VariantDefinition deer = new VariantParser().parse(yaml);
        when(variants.get("deer")).thenReturn(Optional.of(deer));

        YamlConfiguration ruleYaml = new YamlConfiguration();
        ruleYaml.loadFromString("{id: deer, variant: deer, chance: 1, biomes: [forest], " + rule + "}");
        ExtraSpawnRule parsed = new ExtraSpawnRuleParser().parse(ruleYaml);
        doAnswer(call -> ExtraSpawnManager.select(List.of(parsed), call.getArgument(0), call.getArgument(1),
                call.getArgument(2), call.getArgument(3))).when(extras).onNaturalSpawn(any(), any(), any(), any());

        VariantApplier applier = mock(VariantApplier.class);
        when(applier.variantKey()).thenReturn(new NamespacedKey("rpgroll-mobs", "variant"));
        when(applier.apply(any(), any())).thenReturn(true);
        doAnswer(call -> {
            Location at = call.getArgument(0);
            born.add(at);
            caps.add(UUID.randomUUID(), VariantGroup.ORIGINAL, VariantRuntime.chunkKey(at), "world", "deer", null);
            Cow cow = mock(Cow.class);
            when(cow.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
            when(cow.isValid()).thenReturn(true);
            return cow;
        }).when(world).spawnEntity(any(), any(), any(SpawnReason.class), any());

        Cow trigger = mock(Cow.class);
        when(trigger.getType()).thenReturn(org.bukkit.entity.EntityType.COW);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(trigger);
        when(event.getSpawnReason()).thenReturn(SpawnReason.NATURAL);
        when(event.getLocation()).thenReturn(new Location(world, 0, -30, 0));

        new SpawnRuleEngine(variants, VanillaEntityCatalog::empty, applier, mock(VariantRuntime.class), caps, extras,
                contexts, mock(MobInstanceService.class), type -> false).onSpawned(event);
    }

    @Test
    void bornOnTheSurfaceFromACaveSpawn() throws Exception {
        naturalSpawn("place: surface", "");
        assertEquals(1, born.size());
        assertEquals(65, born.getFirst().getBlockY());
    }

    /** El murciélago del que cuelga estaba en una cueva de otro bioma. */
    @Test
    void theBiomeIsTheOneOfTheSpot() throws Exception {
        biomes.when(() -> SpawnContextFactory.biomeKey(any())).thenReturn("minecraft:lush_caves", "minecraft:forest");
        naturalSpawn("place: SURFACE", "");
        assertEquals(1, born.size());

        biomes.when(() -> SpawnContextFactory.biomeKey(any())).thenReturn("minecraft:forest", "minecraft:plains");
        naturalSpawn("place: SURFACE", "");
        assertEquals(1, born.size());
    }

    @Test
    void conditionsCount() throws Exception {
        naturalSpawn("place: SURFACE", "hour: 18-5");
        assertEquals(0, born.size());
        hour = 22;
        naturalSpawn("place: SURFACE", "hour: 18-5");
        assertEquals(1, born.size());
    }

    @Test
    void neverNextToAPlayer() throws Exception {
        Player player = mock(Player.class);
        when(player.getLocation()).thenReturn(new Location(world, 0, 65, 0));
        when(world.getPlayers()).thenReturn(List.of(player));
        naturalSpawn("place: SURFACE, radius: 10", "");
        assertEquals(0, born.size());
        naturalSpawn("place: SURFACE, radius: 10, min-player-distance: 0", "");
        assertEquals(1, born.size());
    }

    @Test
    void theGroupStaysTogetherAndRespectsTheCaps() throws Exception {
        naturalSpawn("place: SURFACE, group: 3", "");
        assertEquals(3, born.size());
        for (Location at : born) {
            assertTrue(Math.abs(at.getX() - born.getFirst().getX()) <= 4, "" + born);
            assertTrue(Math.abs(at.getZ() - born.getFirst().getZ()) <= 4, "" + born);
        }
        caps.settings(new PerformanceSettings(2, 12, 120, 400, 48, 40, 12, 3, 8, 64, 1, List.of(), null,
                new PerformanceSettings.Limits(99, 99, 5, 99, 99), null));
        naturalSpawn("place: SURFACE, group: 9", "");
        assertEquals(5, born.size());
    }
}
