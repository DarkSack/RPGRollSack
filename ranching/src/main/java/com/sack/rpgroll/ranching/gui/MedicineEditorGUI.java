package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;
import com.sack.rpgroll.ranching.core.health.Medicine;
import com.sack.rpgroll.ranching.core.health.MedicineManager;
import com.sack.rpgroll.ranching.core.health.MedicineType;
import com.sack.rpgroll.ranching.item.RanchingItemFactory;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

public class MedicineEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "medicina_editor";
    static final int SIZE = 45;

    static final int NAME_SLOT = 9;
    static final int ICON_SLOT = 10;
    static final int DESCRIPTION_SLOT = 11;
    static final int TYPE_SLOT = 12;
    static final int DISEASES_SLOT = 13;
    static final int CURE_CHANCE_SLOT = 14;
    static final int RECOVERY_BOOST_SLOT = 15;
    static final int HEALTH_SLOT = 16;
    static final int HAPPINESS_SLOT = 19;
    static final int GIVE_SLOT = 20;
    static final int BACK_SLOT = 40;

    private final MedicineManager medicineManager;
    private final DiseaseManager diseaseManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Medicine current;

    public MedicineEditorGUI(Player player, Medicine medicine, MedicineManager medicineManager,
            DiseaseManager diseaseManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, RanchMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.medicine.editor.title", "id",
                medicine.id()), NamedTextColor.GOLD)), SIZE);
        this.current = medicine;
        this.medicineManager = medicineManager;
        this.diseaseManager = diseaseManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(Medicine updated) {
        current = updated;
        medicineManager.save(current);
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

        setItem(ICON_SLOT, new ItemBuilder(SpeciesBrowserGUI.parseMaterial(current.icon(), Material.POTION))
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.icon_line", "icon", current.icon()), NamedTextColor.YELLOW)).build());

        setItem(DESCRIPTION_SLOT, RanchMenus.button(new ItemBuilder(Material.WRITTEN_BOOK)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.description_title"), NamedTextColor.YELLOW))
                .setLore(ItemBuilder.toLoreLines(
                        (current.description().isBlank() ? lang.raw("gui.editor.no_description")
                                : current.description()) + "\n" + lang.raw("gui.editor.clear_hint")))
                .build()));

        setItem(TYPE_SLOT, RanchMenus.button(new ItemBuilder(Material.BREWING_STAND)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("item.medicine.type", "type", current.type()), NamedTextColor.AQUA))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.rotate_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(DISEASES_SLOT, RanchMenus.button(new ItemBuilder(Material.ROTTEN_FLESH)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("item.medicine.treats", "diseases", String.join(", ", current.curesDiseaseIds())),
                                NamedTextColor.GREEN))
                .setLore(ItemBuilder.toLoreLines(lang.raw("gui.editor.known_diseases", "diseases",
                        String.join(", ", diseaseManager.getAll().stream().map(d -> d.id()).toList()))
                        + "\n" + lang.raw("gui.editor.prompt_disease_ids")
                        + "\n" + lang.raw("gui.editor.clear_hint"))).build()));

        setItem(CURE_CHANCE_SLOT, RanchMenus.button(new ItemBuilder(Material.GOLDEN_CARROT)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.medicine.editor.cure_chance_line", "value", String.format(Locale.ROOT, "%.0f",
                                current.cureChance() * 100)), NamedTextColor.YELLOW))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step10pct_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(RECOVERY_BOOST_SLOT, RanchMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.medicine.editor.recovery_boost_line", "ticks", current.recoveryBoostTicks()),
                                NamedTextColor.WHITE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.medicine.editor.recovery_boost_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(HEALTH_SLOT, RanchMenus.button(new ItemBuilder(Material.GOLDEN_APPLE)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.health_bonus_line", "value", current.healthBonus()), NamedTextColor.RED))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step2_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(HAPPINESS_SLOT, RanchMenus.button(new ItemBuilder(Material.CAKE)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.happiness_bonus_line", "value", current.happinessBonus()),
                                NamedTextColor.LIGHT_PURPLE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step2_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(GIVE_SLOT, RanchMenus.button(new ItemBuilder(Material.CHEST)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.give_one_female"), NamedTextColor.GREEN)).build()));

        setItem(BACK_SLOT, RanchMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        double sign = event.getClick() == ClickType.RIGHT ? -2 : 2;

        if (slot == NAME_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_name", ChatFormats::text, value ->
                    replace(new Medicine(current.id(), value, current.icon(), current.description(), current.type(),
                    current.curesDiseaseIds(), current.cureChance(), current.recoveryBoostTicks(),
                    current.healthBonus(), current.happinessBonus())));
        } else if (slot == ICON_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_icon", line -> ChatFormats.icon(line,
                    Material::isItem), value -> replace(new Medicine(current.id(), current.displayName(), value,
                    current.description(), current.type(), current.curesDiseaseIds(), current.cureChance(),
                    current.recoveryBoostTicks(), current.healthBonus(), current.happinessBonus())));
        } else if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_description", String::trim, value ->
                    replace(new Medicine(current.id(), current.displayName(), current.icon(), value, current.type(),
                    current.curesDiseaseIds(), current.cureChance(), current.recoveryBoostTicks(),
                    current.healthBonus(), current.happinessBonus())));
        } else if (slot == TYPE_SLOT) {
            MedicineType[] values = MedicineType.values();
            MedicineType next = values[(current.type().ordinal() + 1) % values.length];
            replace(new Medicine(current.id(), current.displayName(), current.icon(), current.description(), next,
                    current.curesDiseaseIds(), current.cureChance(), current.recoveryBoostTicks(), current.healthBonus(),
                    current.happinessBonus()));
        } else if (slot == DISEASES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_disease_ids", line ->
                    ChatFormats.knownList(line, diseaseManager::exists), value -> replace(new Medicine(current.id(),
                    current.displayName(), current.icon(), current.description(), current.type(), value,
                    current.cureChance(), current.recoveryBoostTicks(), current.healthBonus(),
                    current.happinessBonus())));
        } else if (slot == CURE_CHANCE_SLOT) {
            replace(new Medicine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.type(), current.curesDiseaseIds(), Math.max(0, Math.min(1,
                    ChatFormats.step(current.cureChance(), sign * 0.05))),
                    current.recoveryBoostTicks(), current.healthBonus(), current.happinessBonus()));
        } else if (slot == RECOVERY_BOOST_SLOT) {
            replace(new Medicine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.type(), current.curesDiseaseIds(), current.cureChance(),
                    Math.max(0, current.recoveryBoostTicks() + (long) sign * 300), current.healthBonus(),
                    current.happinessBonus()));
        } else if (slot == HEALTH_SLOT) {
            replace(new Medicine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.type(), current.curesDiseaseIds(), current.cureChance(), current.recoveryBoostTicks(),
                    Math.max(0, current.healthBonus() + sign), current.happinessBonus()));
        } else if (slot == HAPPINESS_SLOT) {
            replace(new Medicine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.type(), current.curesDiseaseIds(), current.cureChance(), current.recoveryBoostTicks(),
                    current.healthBonus(), Math.max(0, current.happinessBonus() + sign)));
        } else if (slot == GIVE_SLOT) {
            player.getInventory().addItem(RanchingItemFactory.createMedicine(chatPromptManager.lang(),
                    current)).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left)); // lo que no cabe
            player.sendMessage(chatPromptManager.lang().component("gui.medicine.editor.gave_self", "name", current.displayName()));
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
