package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.character.Characters;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.generator.structure.GeneratedStructure;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Arma el {@link SpawnContext} de un sitio real. Lo caro (estructuras,
 * bloques cercanos) va perezoso; las etiquetas de bioma solo se miran para
 * las que alguna variante pide, con caché por bioma.
 */
public final class SpawnContextFactory {

    private final MobContextTags contextTags;
    private Set<String> wantedBiomeTags = Set.of();
    private final Map<String, Set<String>> biomeTagCache = new HashMap<>();
    private int playerLevelRange = PerformanceSettings.DEFAULTS.playerLevelRange();

    public SpawnContextFactory(MobContextTags contextTags) {
        this.contextTags = contextTags;
    }

    /** Etiquetas de bioma ({@code minecraft:is_jungle}, sin '#') que usan las variantes cargadas. */
    public void wantedBiomeTags(Set<String> tags) {
        this.wantedBiomeTags = Set.copyOf(tags);
        biomeTagCache.clear();
    }

    /** Distancia (bloques) a la que cuenta el nivel del jugador más cercano. */
    public void playerLevelRange(int blocks) {
        this.playerLevelRange = blocks;
    }

    public SpawnContext of(String entityType, String reason, Location location) {

        World world = location.getWorld();
        Block block = location.getBlock();
        Biome biome = block.getBiome();
        String biomeKey = biomeKey(biome);

        String weather = world.isThundering() ? "thunder" : world.hasStorm() ? "rain" : "clear";
        int hour = (int) (((world.getTime() / 1000) + 6) % 24);
        int moon = (int) ((world.getFullTime() / 24000) % 8);
        boolean seesSky = location.getBlockY() >= world.getHighestBlockYAt(location);

        Supplier<Set<String>> structures = () -> structureKeys(world, location);
        Predicate<List<String>> nearby = materials -> blocksNearby(block, materials);

        return new SpawnContext(entityType, reason, world.getName(), world.getEnvironment().name(), biomeKey,
                biomeTags(biome, biomeKey), location.getBlockY(), block.getTemperature(), hour, moon, weather,
                world.getDifficulty().name(), contextTags.regionIds(location), contextTags.tags(world, location),
                seesSky, playerLevel(location), structures, nearby);
    }

    /** ¿Conoce el servidor este bioma, o esta etiqueta si empieza por {@code #}? */
    public static boolean biomeExists(String name) {

        Registry<Biome> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
        boolean tag = name.startsWith("#");
        NamespacedKey key = NamespacedKey.fromString(tag ? name.substring(1) : name);

        if (key == null) {
            return false;
        }
        return tag ? registry.hasTag(TagKey.create(RegistryKey.BIOME, key)) : registry.get(key) != null;
    }

    @SuppressWarnings("deprecation")
    static String biomeKey(Biome biome) {
        return biome.getKey().toString().toLowerCase(Locale.ROOT);
    }

    private Set<String> biomeTags(Biome biome, String biomeKey) {

        if (wantedBiomeTags.isEmpty()) {
            return Set.of();
        }

        return biomeTagCache.computeIfAbsent(biomeKey, key -> {
            Registry<Biome> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
            Set<String> result = new HashSet<>();
            for (String tag : wantedBiomeTags) {
                try {
                    TagKey<Biome> tagKey = TagKey.create(RegistryKey.BIOME, tag);
                    if (registry.hasTag(tagKey) && registry.getTagValues(tagKey).contains(biome)) {
                        result.add(tag);
                    }
                } catch (IllegalArgumentException ignored) {
                    // Etiqueta mal escrita: el validador la marca; aquí simplemente no encaja.
                }
            }
            return Set.copyOf(result);
        });
    }

    private static Set<String> structureKeys(World world, Location location) {

        Collection<GeneratedStructure> found = world.getStructures(location.getBlockX() >> 4,
                location.getBlockZ() >> 4);
        Set<String> keys = new HashSet<>();
        for (GeneratedStructure structure : found) {
            if (structure.getBoundingBox().contains(location.toVector())) {
                keys.add(structure.getStructure().getKey().toString());
            }
        }
        return keys;
    }

    /** Cubo de 5×5×5 alrededor del sitio: ¿hay alguno de esos materiales? */
    static boolean blocksNearby(Block center, List<String> materials) {

        Set<Material> wanted = new HashSet<>();
        for (String name : materials) {
            Material material = Material.matchMaterial(name);
            if (material != null) {
                wanted.add(material);
            }
        }
        if (wanted.isEmpty()) {
            return false;
        }

        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (wanted.contains(center.getRelative(dx, dy, dz).getType())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private int playerLevel(Location location) {

        Player nearest = null;
        double best = (double) playerLevelRange * playerLevelRange;
        for (Player player : location.getWorld().getPlayers()) {
            double d = player.getLocation().distanceSquared(location);
            if (d <= best) {
                best = d;
                nearest = player;
            }
        }

        if (nearest == null) {
            return -1;
        }

        Player target = nearest;
        return Characters.get()
                .filter(characters -> characters.hasCharacter(target.getUniqueId()))
                .map(characters -> characters.level(target.getUniqueId()))
                .orElse(target.getLevel());
    }

}
