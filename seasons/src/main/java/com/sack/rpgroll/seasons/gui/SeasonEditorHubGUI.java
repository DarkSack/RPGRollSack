package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.ClimateProfile;
import com.sack.rpgroll.seasons.core.DurationUnit;
import com.sack.rpgroll.seasons.core.Season;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.VegetationEffectType;
import com.sack.rpgroll.seasons.core.WorldEventManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Identidad, duración, clima, tags, temperaturas por bioma, efectos de
 * vegetación e ids de eventos mundiales elegibles de una estación — en
 * una sola pantalla vía chat, salvo subestaciones y mobs de temporada
 * (demasiado estructurados, tienen su propia pantalla).
 */
public class SeasonEditorHubGUI extends InventoryGUI {

    static final String ID = "season";
    static final int SIZE = 54;

    static final int NAME_SLOT = 0;
    static final int ICON_SLOT = 1;
    static final int COLOR_SLOT = 2;
    static final int DESCRIPTION_SLOT = 3;
    static final int DURATION_SLOT = 4;

    static final int CLIMATE_SLOT = 9;
    static final int EXCLUSIVE_BOSS_SLOT = 10;
    static final int WORLD_EVENT_CHANCE_SLOT = 11;
    static final int TAGS_SLOT = 12;
    static final int BIOME_MODIFIERS_SLOT = 13;
    static final int VEGETATION_SLOT = 14;

    static final int SUB_SEASONS_SLOT = 18;
    static final int MOB_MODIFIERS_SLOT = 19;
    static final int WORLD_EVENTS_SLOT = 20;

    static final int BACK_SLOT = 49;

    private final SeasonManager seasonManager;
    private final WorldEventManager worldEventManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Season current;

    public SeasonEditorHubGUI(Player player, Season season, SeasonManager seasonManager,
            WorldEventManager worldEventManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID,
                chatPromptManager.lang().component("gui.season_editor.title",
                        "id", ChatFormats.plain(season.displayName()))), SIZE);
        this.current = season;
        this.seasonManager = seasonManager;
        this.worldEventManager = worldEventManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(Season updated) {
        current = updated;
        seasonManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        setItem(NAME_SLOT, SeasonsMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.common.name_label", "name", current.displayName())).build()));

        setItem(ICON_SLOT, SeasonsMenus.button(new ItemBuilder(SeasonBrowserGUI.parseMaterial(current.icon()))
                .setName(lang.component("gui.common.icon_label", "icon", current.icon())).build()));

        setItem(COLOR_SLOT, SeasonsMenus.button(new ItemBuilder(Material.PAPER)
                .setName(ComponentUtils.parseWithDefault(lang.raw("gui.common.color_label", "color", current.color()),
                        SeasonBrowserGUI.parseColor(current.color())))
                .build()));

        setItem(DESCRIPTION_SLOT, SeasonsMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(lang.component("gui.common.description_title"))
                .setLore(SeasonsMenus.descriptionLore(lang, current.description()))
                .build()));

        setItem(DURATION_SLOT, SeasonsMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(lang.component("gui.season_editor.duration_label", "amount", current.durationAmount(),
                        "unit", current.durationUnit()))
                .setLore(lang.component("gui.season_editor.duration_lore"))
                .build()));

        ClimateProfile climate = current.climate();
        setItem(CLIMATE_SLOT, SeasonsMenus.button(new ItemBuilder(Material.WATER_BUCKET)
                .setName(lang.component("gui.season_editor.climate_label"))
                .setLore(
                        lang.component("gui.season_editor.climate_lore_1", "rain", climate.rainChance(), "storm",
                                climate.stormChance()),
                        lang.component("gui.season_editor.climate_lore_2", "temperature", climate.baseTemperature(),
                                "snow", climate.snowChance()),
                        lang.component("gui.season_editor.climate_lore_3"))
                .build()));

        setItem(EXCLUSIVE_BOSS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.DRAGON_HEAD)
                .setName(lang.component("gui.season_editor.exclusive_boss_label", "value",
                        current.exclusiveBossId() == null ? lang.raw("gui.common.none_masc")
                                : current.exclusiveBossId()))
                .setLore(lang.component("gui.season_editor.exclusive_boss_lore"),
                        lang.component("gui.common.clear_hint"))
                .build()));

        setItem(WORLD_EVENT_CHANCE_SLOT, SeasonsMenus.button(new ItemBuilder(Material.NETHER_STAR)
                .setName(lang.component("gui.season_editor.world_event_chance_label", "percent",
                        Math.round(current.worldEventDailyChance() * 100)))
                .setLore(lang.component("gui.season_editor.step_5pct")).build()));

        setItem(TAGS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.season_editor.tags_label", "tags", String.join(", ", current.tags())))
                .setLore(lang.component("gui.season_editor.tags_lore"),
                        lang.component("gui.common.clear_hint")).build()));

        setItem(BIOME_MODIFIERS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.GRASS_BLOCK)
                .setName(lang.component("gui.season_editor.biome_modifiers_label", "count",
                        current.biomeTemperatureModifiers().size()))
                .setLore(lang.component("gui.season_editor.biome_modifiers_lore"),
                        lang.component("gui.common.clear_hint"))
                .build()));

        setItem(VEGETATION_SLOT, SeasonsMenus.button(new ItemBuilder(Material.OAK_SAPLING)
                .setName(lang.component("gui.season_editor.vegetation_label", "count",
                        current.vegetationEffects().size()))
                .setLore(Component.text(
                        current.vegetationEffects().stream().map(Enum::name).collect(Collectors.joining(", ")),
                        NamedTextColor.GRAY),
                        lang.component("gui.season_editor.vegetation_lore"),
                        lang.component("gui.common.clear_hint"))
                .build()));

        setItem(SUB_SEASONS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.BOOK)
                .setName(lang.component("gui.season_editor.sub_seasons_label", "count", current.subSeasons().size()))
                .build()));

        setItem(MOB_MODIFIERS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.ZOMBIE_HEAD)
                .setName(lang.component("gui.season_editor.mob_modifiers_label", "count",
                        current.mobModifiers().size()))
                .build()));

        setItem(WORLD_EVENTS_SLOT, SeasonsMenus.button(new ItemBuilder(Material.END_CRYSTAL)
                .setName(lang.component("gui.season_editor.world_events_label", "count",
                        current.worldEventIds().size()))
                .setLore(lang.component("gui.season_editor.world_events_lore"),
                        lang.component("gui.common.clear_hint")).build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        ClickType click = event.getClick();
        LangManager lang = chatPromptManager.lang();

        if (slot == NAME_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_name"),
                    value -> replace(rebuild(b -> b.displayName = value)));
            return;
        }

        if (slot == ICON_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.common.prompt_icon"),
                    value -> change(value, ChatFormats::icon, (b, icon) -> b.icon = icon));
            return;
        }

        if (slot == COLOR_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.season_editor.prompt_color"),
                    value -> change(value, ChatFormats::color, (b, color) -> b.color = color));
            return;
        }

        if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.common.prompt_description",
                    value -> replace(rebuild(b -> b.description = value)));
            return;
        }

        if (slot == DURATION_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.season_editor.prompt_duration"),
                    value -> change(value, ChatFormats::duration, (b, duration) -> {
                        b.durationAmount = duration.amount();
                        b.durationUnit = duration.unit();
                    }));
            return;
        }

        if (slot == CLIMATE_SLOT) {
            chatPromptManager.prompt(player, lang.raw("gui.season_editor.prompt_climate"),
                    value -> change(value, line -> ChatFormats.climate(current.climate(), line),
                            (b, climate) -> b.climate = climate));
            return;
        }

        if (slot == EXCLUSIVE_BOSS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.season_editor.prompt_exclusive_boss",
                    value -> replace(rebuild(b -> b.exclusiveBossId = ChatFormats.optional(value))));
            return;
        }

        if (slot == WORLD_EVENT_CHANCE_SLOT) {
            int step = click == ClickType.RIGHT ? -5 : 5;
            // En centésimas: sumando 0.05 se guardaban valores como 0.15000000000000002.
            replace(rebuild(b -> b.worldEventDailyChance = Math.clamp(
                    Math.round(current.worldEventDailyChance() * 100) + step, 0, 100) / 100.0));
            return;
        }

        if (slot == TAGS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.season_editor.prompt_tags",
                    value -> replace(rebuild(b -> b.tags = ChatFormats.tags(value))));
            return;
        }

        if (slot == BIOME_MODIFIERS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.season_editor.prompt_biome_modifiers",
                    value -> change(value, ChatFormats::numbers, (b, modifiers) -> b.biomeModifiers = modifiers));
            return;
        }

        if (slot == VEGETATION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.season_editor.prompt_vegetation",
                    value -> change(value, ChatFormats::vegetation, (b, effects) -> b.vegetationEffects = effects));
            return;
        }

        if (slot == SUB_SEASONS_SLOT) {
            new SubSeasonsEditorGUI(player, current, seasonManager, chatPromptManager, this::onSubBack).open();
            return;
        }

        if (slot == MOB_MODIFIERS_SLOT) {
            new MobModifiersEditorGUI(player, current, seasonManager, chatPromptManager, this::onSubBack).open();
            return;
        }

        if (slot == WORLD_EVENTS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.season_editor.prompt_world_events",
                    value -> change(value, this::worldEvents, (b, ids) -> b.worldEventIds = ids));
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    /** Repintar no basta: quien vuelve sigue viendo el otro menú. */
    void onSubBack() {
        current = seasonManager.get(current.id()).orElse(current);
        open();
    }

    private <T> void change(String line, Function<String, T> parser, BiConsumer<Fields, T> change) {
        ChatFormats.read(player, chatPromptManager.lang(), line, parser,
                value -> replace(rebuild(fields -> change.accept(fields, value))));
    }

    private List<String> worldEvents(String line) {
        List<String> ids = ChatFormats.list(line);
        for (String id : ids) {
            if (!worldEventManager.exists(id)) {
                throw new IllegalArgumentException(id);
            }
        }
        return ids;
    }

    /** Mutable staging para reconstruir el record inmutable sin repetir sus 16 campos en cada handler. */
    private static final class Fields {
        String displayName;
        String icon;
        String color;
        String description;
        int durationAmount;
        DurationUnit durationUnit;
        ClimateProfile climate;
        String exclusiveBossId;
        double worldEventDailyChance;
        Set<String> tags;
        Map<String, Double> biomeModifiers;
        Set<VegetationEffectType> vegetationEffects;
        List<String> worldEventIds;
    }

    private Season rebuild(Consumer<Fields> mutator) {

        Fields fields = new Fields();
        fields.displayName = current.displayName();
        fields.icon = current.icon();
        fields.color = current.color();
        fields.description = current.description();
        fields.durationAmount = current.durationAmount();
        fields.durationUnit = current.durationUnit();
        fields.climate = current.climate();
        fields.exclusiveBossId = current.exclusiveBossId();
        fields.worldEventDailyChance = current.worldEventDailyChance();
        fields.tags = current.tags();
        fields.biomeModifiers = current.biomeTemperatureModifiers();
        fields.vegetationEffects = current.vegetationEffects();
        fields.worldEventIds = current.worldEventIds();

        mutator.accept(fields);

        return new Season(current.id(), fields.displayName, fields.icon, fields.color, fields.description,
                fields.durationAmount, fields.durationUnit, fields.climate, current.subSeasons(),
                fields.biomeModifiers, fields.vegetationEffects, current.mobModifiers(), fields.exclusiveBossId,
                fields.worldEventIds, fields.worldEventDailyChance, fields.tags);
    }

}
