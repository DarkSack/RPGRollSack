package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.ranching.core.species.Species;
import com.sack.rpgroll.ranching.core.species.SpeciesManager;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SpeciesEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "especie_editor";
    static final int SIZE = 45;

    static final int NAME_SLOT = 9;
    static final int ICON_SLOT = 10;
    static final int ENTITY_TYPE_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int PRODUCT_TYPES_SLOT = 13;
    static final int WEIGHT_MIN_SLOT = 14;
    static final int WEIGHT_MAX_SLOT = 15;
    static final int BABY_DURATION_SLOT = 16;
    static final int JUVENILE_DURATION_SLOT = 17;
    static final int ELDER_THRESHOLD_SLOT = 18;
    static final int GESTATION_SLOT = 19;
    static final int MIN_LITTER_SLOT = 20;
    static final int MAX_LITTER_SLOT = 21;
    static final int FERTILITY_SLOT = 22;
    static final int DIET_TAGS_SLOT = 23;
    static final int BASE_PRODUCTION_SLOT = 24;
    static final int BACK_SLOT = 40;

    private static final long TICK_STEP = 1200L;

    private final SpeciesManager speciesManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Species current;

    public SpeciesEditorGUI(Player player, Species species, SpeciesManager speciesManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, RanchMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.species.editor.title", "id",
                species.id()), NamedTextColor.GOLD)), SIZE);
        this.current = species;
        this.speciesManager = speciesManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(Species updated) {
        current = updated;
        speciesManager.save(current);
        build();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, RanchMenus.filler());
        }

        var lang = chatPromptManager.lang();

        setItem(NAME_SLOT, RanchMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("gui.editor.name_line", "name", current.displayName())).build()));

        setItem(ICON_SLOT, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(current.icon(), Material.COW_SPAWN_EGG))
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.icon_line", "icon", current.icon()), NamedTextColor.YELLOW)).build());

        setItem(ENTITY_TYPE_SLOT, RanchMenus.button(new ItemBuilder(Material.ARMOR_STAND)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.entity_type_line", "entity", current.entityType()),
                                NamedTextColor.AQUA))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.entity_type_hint"), NamedTextColor.GRAY))
                .build()));

        setItem(DESCRIPTION_SLOT, RanchMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.description_title"), NamedTextColor.YELLOW))
                .setLore(ItemBuilder.toLoreLines(
                        (current.description().isBlank() ? lang.raw("gui.editor.no_description")
                                : current.description()) + "\n" + lang.raw("gui.editor.clear_hint")))
                .build()));

        setItem(PRODUCT_TYPES_SLOT, RanchMenus.button(new ItemBuilder(Material.HOPPER)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.product_types_line", "types", String.join(", ",
                                current.productTypes())), NamedTextColor.GOLD))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.product_types_hint"),
                        NamedTextColor.GRAY),
                        lang.component("gui.editor.clear_hint"))
                .build()));

        setItem(WEIGHT_MIN_SLOT, RanchMenus.button(new ItemBuilder(Material.IRON_INGOT)
                .setName(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.weight_min_line", "weight",
                        String.format(Locale.ROOT, "%.1f", current.baseWeightMin())), NamedTextColor.AQUA))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step10_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(WEIGHT_MAX_SLOT, RanchMenus.button(new ItemBuilder(Material.GOLD_INGOT)
                .setName(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.weight_max_line", "weight",
                        String.format(Locale.ROOT, "%.1f", current.baseWeightMax())), NamedTextColor.AQUA))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step10_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(BABY_DURATION_SLOT, RanchMenus.button(new ItemBuilder(Material.EGG)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.baby_duration_line", "duration",
                                ticksToMinutes(current.babyStageDurationTicks())), NamedTextColor.GREEN))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step1min_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(JUVENILE_DURATION_SLOT, RanchMenus.button(new ItemBuilder(Material.LEATHER)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.juvenile_duration_line", "duration",
                                ticksToMinutes(current.juvenileStageDurationTicks())), NamedTextColor.GREEN))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step1min_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(ELDER_THRESHOLD_SLOT, RanchMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.elder_threshold_line", "duration",
                                ticksToMinutes(current.elderThresholdTicks())), NamedTextColor.GRAY))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.elder_threshold_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(GESTATION_SLOT, RanchMenus.button(new ItemBuilder(Material.PINK_DYE)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.gestation_line", "duration",
                                ticksToMinutes(current.gestationDurationTicks())), NamedTextColor.LIGHT_PURPLE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.gestation_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(MIN_LITTER_SLOT, RanchMenus.button(new ItemBuilder(Material.BREAD)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.min_litter_line", "value", current.minLitterSize()),
                                NamedTextColor.WHITE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step1_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(MAX_LITTER_SLOT, RanchMenus.button(new ItemBuilder(Material.CAKE)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.max_litter_line", "value", current.maxLitterSize()),
                                NamedTextColor.WHITE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step1_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(FERTILITY_SLOT, RanchMenus.button(new ItemBuilder(Material.RABBIT_FOOT)
                .setName(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.fertility_line", "value",
                        String.format(Locale.ROOT, "%.0f", current.baseFertility() * 100)), NamedTextColor.YELLOW))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step5pct_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(DIET_TAGS_SLOT, RanchMenus.button(new ItemBuilder(Material.WHEAT)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.diet_line", "tags", String.join(", ", current.dietTags())),
                                NamedTextColor.GOLD))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.species.editor.diet_hint"), NamedTextColor.GRAY),
                        lang.component("gui.editor.clear_hint"))
                .build()));

        setItem(BASE_PRODUCTION_SLOT, RanchMenus.button(new ItemBuilder(Material.BUCKET)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.species.editor.base_production_title"), NamedTextColor.AQUA))
                .setLore(ItemBuilder.toLoreLines(formatProduction(current.baseProduction())
                        + "\n" + lang.raw("gui.species.editor.base_production_hint")
                        + "\n" + lang.raw("gui.editor.clear_hint")))
                .build()));

        setItem(BACK_SLOT, RanchMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    private String ticksToMinutes(long ticks) {
        return chatPromptManager.lang().raw("gui.editor.ticks_to_minutes", "minutes", String.format(Locale.ROOT, "%.1f", ticks / 1200.0), "ticks", ticks);
    }

    private String formatProduction(Map<String, Double> production) {

        if (production.isEmpty()) {
            return chatPromptManager.lang().raw("gui.species.editor.no_production");
        }

        StringBuilder builder = new StringBuilder();

        for (var entry : production.entrySet()) {
            builder.append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }

        return builder.toString().strip();
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_name", ChatFormats::text, value ->
                    replace(withDisplayName(value)));
        } else if (slot == ICON_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_icon", line -> ChatFormats.icon(line,
                    Material::isItem), value -> replace(withIcon(value)));
        } else if (slot == ENTITY_TYPE_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.species.editor.prompt_entity_type", ChatFormats::entity,
                    value -> replace(withEntityType(value)));
        } else if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_description", String::trim, value ->
                    replace(withDescription(value)));
        } else if (slot == PRODUCT_TYPES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.species.editor.prompt_product_types",
                    ChatFormats::tags, value -> replace(withProductTypes(value)));
        } else if (slot == WEIGHT_MIN_SLOT) {
            replace(withWeightMin(current.baseWeightMin() + sign * 10));
        } else if (slot == WEIGHT_MAX_SLOT) {
            replace(withWeightMax(current.baseWeightMax() + sign * 10));
        } else if (slot == BABY_DURATION_SLOT) {
            replace(withBabyDuration(Math.max(0, current.babyStageDurationTicks() + sign * TICK_STEP)));
        } else if (slot == JUVENILE_DURATION_SLOT) {
            replace(withJuvenileDuration(Math.max(0, current.juvenileStageDurationTicks() + sign * TICK_STEP)));
        } else if (slot == ELDER_THRESHOLD_SLOT) {
            replace(withElderThreshold(Math.max(0, current.elderThresholdTicks() + sign * TICK_STEP)));
        } else if (slot == GESTATION_SLOT) {
            replace(withGestation(Math.max(0, current.gestationDurationTicks() + sign * TICK_STEP)));
        } else if (slot == MIN_LITTER_SLOT) {
            replace(withMinLitter(Math.max(1, current.minLitterSize() + sign)));
        } else if (slot == MAX_LITTER_SLOT) {
            replace(withMaxLitter(Math.max(current.minLitterSize(), current.maxLitterSize() + sign)));
        } else if (slot == FERTILITY_SLOT) {
            replace(withFertility(Math.max(0, Math.min(1, ChatFormats.step(current.baseFertility(), sign * 0.05)))));
        } else if (slot == DIET_TAGS_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.species.editor.prompt_diet_tags", ChatFormats::tags,
                    value -> replace(withDietTags(value)));
        } else if (slot == BASE_PRODUCTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.species.editor.prompt_base_production",
                    ChatFormats::production, value -> replace(withBaseProduction(value)));
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private Species withDisplayName(String value) {
        return new Species(current.id(), value, current.icon(), current.description(), current.entityType(),
                current.productTypes(), current.baseProduction(), current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withIcon(String value) {
        return new Species(current.id(), current.displayName(), value, current.description(), current.entityType(),
                current.productTypes(), current.baseProduction(), current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withEntityType(String value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(), value,
                current.productTypes(), current.baseProduction(), current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withDescription(String value) {
        return new Species(current.id(), current.displayName(), current.icon(), value, current.entityType(),
                current.productTypes(), current.baseProduction(), current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withProductTypes(Set<String> value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), value, current.baseProduction(), current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withWeightMin(double value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), value, current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withWeightMax(double value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(), value,
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withBabyDuration(long value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), value, current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withJuvenileDuration(long value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), value, current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withElderThreshold(long value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), value,
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withGestation(long value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(),
                current.elderThresholdTicks(), value, current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withMinLitter(int value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(),
                current.elderThresholdTicks(), current.gestationDurationTicks(), value, current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

    private Species withMaxLitter(int value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(),
                current.elderThresholdTicks(), current.gestationDurationTicks(), current.minLitterSize(), value,
                current.baseFertility(), current.dietTags());
    }

    private Species withFertility(double value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(),
                current.elderThresholdTicks(), current.gestationDurationTicks(), current.minLitterSize(),
                current.maxLitterSize(), value, current.dietTags());
    }

    private Species withDietTags(Set<String> value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), current.baseProduction(), current.baseWeightMin(),
                current.baseWeightMax(), current.babyStageDurationTicks(), current.juvenileStageDurationTicks(),
                current.elderThresholdTicks(), current.gestationDurationTicks(), current.minLitterSize(),
                current.maxLitterSize(), current.baseFertility(), value);
    }

    private Species withBaseProduction(Map<String, Double> value) {
        return new Species(current.id(), current.displayName(), current.icon(), current.description(),
                current.entityType(), current.productTypes(), value, current.baseWeightMin(), current.baseWeightMax(),
                current.babyStageDurationTicks(), current.juvenileStageDurationTicks(), current.elderThresholdTicks(),
                current.gestationDurationTicks(), current.minLitterSize(), current.maxLitterSize(),
                current.baseFertility(), current.dietTags());
    }

}
