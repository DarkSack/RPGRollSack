package com.sack.rpgroll.mobs.gui.editor;

import com.sack.rpgroll.mobs.core.SpawnRules;
import com.sack.rpgroll.mobs.gui.ChatFormats;
import com.sack.rpgroll.mobs.gui.MobMenus;
import com.sack.rpgroll.mobs.gui.Strip;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

/** Editor de reglas de aparición natural: biomas, mundos, región, altura, hora, clima, distancia y peso. */
public class SpawnRulesEditorGUI extends EditorMenu {

    static final String BACKGROUND = "aparicion";
    static final int SIZE = 45;

    private static final List<String> WEATHERS = List.of("any", "clear", "rain", "thunder");

    static final int NATURAL_SPAWN_SLOT = 9;
    static final int MIN_HEIGHT_SLOT = 10;
    static final int MAX_HEIGHT_SLOT = 11;
    static final int HOUR_RANGE_SLOT = 12;
    static final int WEATHER_SLOT = 13;
    static final int MIN_DISTANCE_SLOT = 14;
    static final int SPAWN_WEIGHT_SLOT = 15;

    static final int ADD_BIOME_SLOT = 22;
    static final int ADD_WORLD_SLOT = 26;
    static final int ADD_REGION_SLOT = 35;

    static final int BACK_SLOT = 44;

    private final MobEditorSession session;
    private final Strip biomes = new Strip(18, 4);
    private final Strip worlds = new Strip(23, 3);
    private final Strip regions = new Strip(27, 8);

    public SpawnRulesEditorGUI(Player player, MobEditorSession session, Runnable onBack) {
        super(player, BACKGROUND, session.chatPromptManager.lang().component("gui.spawn_rules.title", "id",
                session.original.id()), SIZE, BACK_SLOT, session.chatPromptManager, onBack);
        this.session = session;
    }

    @Override
    void draw() {

        SpawnRules rules = session.spawnRules;

        setItem(NATURAL_SPAWN_SLOT, MobMenus.lamp(item(rules.naturalSpawn() ? Material.GRASS_BLOCK : Material.BARRIER,
                lang.component("gui.spawn_rules.natural_label", "value", rules.naturalSpawn()),
                lang.component("gui.common.click_toggle")), "natural", rules.naturalSpawn()));

        button(MIN_HEIGHT_SLOT, Material.LADDER, lang.component("gui.spawn_rules.min_height_label", "value",
                rules.minHeight()), lang.component("gui.spawn_rules.max_height_hint"));

        button(MAX_HEIGHT_SLOT, Material.SCAFFOLDING, lang.component("gui.spawn_rules.max_height_label", "value",
                rules.maxHeight()), lang.component("gui.spawn_rules.max_height_hint"));

        button(HOUR_RANGE_SLOT, Material.CLOCK, lang.component("gui.spawn_rules.hour_range_label", "value",
                rules.hasTimeRange() ? rules.hourMin() + "-" + rules.hourMax()
                        : lang.raw("gui.spawn_rules.any_label")),
                lang.component("gui.spawn_rules.hour_hint1"), lang.component("gui.common.shift_remove_hint"));

        button(WEATHER_SLOT, Material.WATER_BUCKET, lang.component("gui.spawn_rules.weather_label", "value",
                rules.weather() != null ? rules.weather() : "any"), lang.component("gui.spawn_rules.weather_hint"));

        button(MIN_DISTANCE_SLOT, Material.SPYGLASS, lang.component("gui.spawn_rules.min_distance_label", "value",
                number(rules.minDistanceFromPlayers())), lang.component("gui.spawn_rules.min_distance_hint"));

        button(SPAWN_WEIGHT_SLOT, Material.GOLD_NUGGET, lang.component("gui.spawn_rules.weight_label", "value",
                number(rules.spawnWeight())), lang.component("gui.spawn_rules.weight_note"),
                lang.component("gui.spawn_rules.weight_hint"));

        drawList(biomes, rules.biomes(), Material.OAK_SAPLING);
        button(ADD_BIOME_SLOT, Material.EMERALD, lang.component("gui.spawn_rules.add_biome"));

        drawList(worlds, rules.worlds(), Material.GRASS_BLOCK);
        button(ADD_WORLD_SLOT, Material.EMERALD, lang.component("gui.spawn_rules.add_world"));

        drawList(regions, rules.regions(), Material.OAK_FENCE_GATE);
        button(ADD_REGION_SLOT, Material.EMERALD, lang.component("gui.spawn_rules.add_region"));
    }

    private void drawList(Strip strip, List<String> values, Material material) {
        drawStrip(strip, values.size(), i -> item(material, Component.text(values.get(i), NamedTextColor.AQUA),
                lang.component("gui.common.shift_remove_dark")));
    }

    @Override
    void click(InventoryClickEvent event, int slot) {

        SpawnRules rules = session.spawnRules;

        if (slot == NATURAL_SPAWN_SLOT) {
            conditions(rules.hourMin(), rules.hourMax(), rules.weather(), rules.minHeight(), rules.maxHeight(),
                    rules.minDistanceFromPlayers(), !rules.naturalSpawn(), rules.spawnWeight());
        } else if (slot == MIN_HEIGHT_SLOT) {
            int height = Math.min(rules.maxHeight(), rules.minHeight() + (int) delta(event.getClick(), 8, 32));
            conditions(rules.hourMin(), rules.hourMax(), rules.weather(), height, rules.maxHeight(),
                    rules.minDistanceFromPlayers(), rules.naturalSpawn(), rules.spawnWeight());
        } else if (slot == MAX_HEIGHT_SLOT) {
            int height = Math.max(rules.minHeight(), rules.maxHeight() + (int) delta(event.getClick(), 8, 32));
            conditions(rules.hourMin(), rules.hourMax(), rules.weather(), rules.minHeight(), height,
                    rules.minDistanceFromPlayers(), rules.naturalSpawn(), rules.spawnWeight());
        } else if (slot == HOUR_RANGE_SLOT) {
            askOrClear(event, "gui.spawn_rules.prompt_hour_range",
                    line -> line.isBlank() ? new int[] {-1, -1} : ChatFormats.hours(line), hours ->
                    conditions(hours[0], hours[1], rules.weather(), rules.minHeight(), rules.maxHeight(),
                            rules.minDistanceFromPlayers(), rules.naturalSpawn(), rules.spawnWeight()));
        } else if (slot == WEATHER_SLOT) {
            String weather = rules.weather() == null ? "any" : rules.weather().toLowerCase(Locale.ROOT);
            conditions(rules.hourMin(), rules.hourMax(),
                    WEATHERS.get((WEATHERS.indexOf(weather) + 1) % WEATHERS.size()), rules.minHeight(),
                    rules.maxHeight(), rules.minDistanceFromPlayers(), rules.naturalSpawn(), rules.spawnWeight());
        } else if (slot == MIN_DISTANCE_SLOT) {
            conditions(rules.hourMin(), rules.hourMax(), rules.weather(), rules.minHeight(), rules.maxHeight(),
                    Math.max(0, ChatFormats.step(rules.minDistanceFromPlayers(), delta(event.getClick(), 4, 16))),
                    rules.naturalSpawn(), rules.spawnWeight());
        } else if (slot == SPAWN_WEIGHT_SLOT) {
            conditions(rules.hourMin(), rules.hourMax(), rules.weather(), rules.minHeight(), rules.maxHeight(),
                    rules.minDistanceFromPlayers(), rules.naturalSpawn(),
                    Math.max(0.1, ChatFormats.step(rules.spawnWeight(), delta(event.getClick(), 0.5, 2))));
        } else if (slot == ADD_BIOME_SLOT) {
            askPlace("gui.spawn_rules.prompt_biome", biome -> biomes(added(rules.biomes(), biome)));
        } else if (slot == ADD_WORLD_SLOT) {
            askPlace("gui.spawn_rules.prompt_world", world -> worlds(added(rules.worlds(), world)));
        } else if (slot == ADD_REGION_SLOT) {
            askPlace("gui.common.prompt_region_id", region -> regions(added(rules.regions(), region)));
        } else if (!clickStrip(event, biomes, rules.biomes().size(), i -> biomes(without(rules.biomes(), i)))
                && !clickStrip(event, worlds, rules.worlds().size(), i -> worlds(without(rules.worlds(), i)))) {
            clickStrip(event, regions, rules.regions().size(), i -> regions(without(rules.regions(), i)));
        }
    }

    private void askPlace(String key, Consumer<String> action) {
        Function<String, String> parser = ChatFormats::text;
        ask(key, parser, action);
    }

    private static List<String> added(List<String> values, String value) {
        List<String> updated = new ArrayList<>(values);
        updated.add(value);
        return updated;
    }

    private static List<String> without(List<String> values, int index) {
        List<String> updated = new ArrayList<>(values);
        updated.remove(index);
        return updated;
    }

    private void biomes(List<String> updated) {
        SpawnRules rules = session.spawnRules;
        places(updated, rules.regions(), rules.worlds());
    }

    private void worlds(List<String> updated) {
        SpawnRules rules = session.spawnRules;
        places(rules.biomes(), rules.regions(), updated);
    }

    private void regions(List<String> updated) {
        SpawnRules rules = session.spawnRules;
        places(rules.biomes(), updated, rules.worlds());
    }

    private void places(List<String> biomes, List<String> regions, List<String> worlds) {
        SpawnRules rules = session.spawnRules;
        session.spawnRules = new SpawnRules(biomes, regions, worlds, rules.hourMin(), rules.hourMax(),
                rules.weather(), rules.minHeight(), rules.maxHeight(), rules.minDistanceFromPlayers(),
                rules.naturalSpawn(), rules.spawnWeight(), rules.replaceChance());
    }

    private void conditions(int hourMin, int hourMax, String weather, int minHeight, int maxHeight,
            double minDistance, boolean naturalSpawn, double spawnWeight) {
        // La probabilidad de sustitución no se edita aquí: se conserva la que haya.
        SpawnRules rules = session.spawnRules;
        session.spawnRules = new SpawnRules(rules.biomes(), rules.regions(), rules.worlds(), hourMin, hourMax,
                weather, minHeight, maxHeight, minDistance, naturalSpawn, spawnWeight, rules.replaceChance());
        build();
    }

}
