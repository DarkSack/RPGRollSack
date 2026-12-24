package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;
import com.sack.rpgroll.ranching.core.health.Vaccine;
import com.sack.rpgroll.ranching.core.health.VaccineManager;
import com.sack.rpgroll.ranching.item.RanchingItemFactory;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

public class VaccineEditorGUI extends InventoryGUI {

    static final String BACKGROUND = "vacuna_editor";
    static final int SIZE = 45;

    static final int NAME_SLOT = 10;
    static final int ICON_SLOT = 11;
    static final int DESCRIPTION_SLOT = 12;
    static final int DISEASES_SLOT = 13;
    static final int RISK_REDUCTION_SLOT = 14;
    static final int DURATION_SLOT = 15;
    static final int GIVE_SLOT = 16;
    static final int BACK_SLOT = 40;

    private final VaccineManager vaccineManager;
    private final DiseaseManager diseaseManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private Vaccine current;

    public VaccineEditorGUI(Player player, Vaccine vaccine, VaccineManager vaccineManager,
            DiseaseManager diseaseManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, RanchMenus.title(BACKGROUND,
                ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.vaccine.editor.title", "id",
                vaccine.id()), NamedTextColor.GOLD)), SIZE);
        this.current = vaccine;
        this.vaccineManager = vaccineManager;
        this.diseaseManager = diseaseManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    private void replace(Vaccine updated) {
        current = updated;
        vaccineManager.save(current);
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

        setItem(DISEASES_SLOT, RanchMenus.button(new ItemBuilder(Material.ROTTEN_FLESH)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("item.vaccine.prevents", "diseases", String.join(", ",
                                current.preventsDiseaseIds())), NamedTextColor.GREEN))
                .setLore(ItemBuilder.toLoreLines(lang.raw("gui.editor.known_diseases", "diseases",
                        String.join(", ", diseaseManager.getAll().stream().map(d -> d.id()).toList()))
                        + "\n" + lang.raw("gui.editor.prompt_disease_ids")
                        + "\n" + lang.raw("gui.editor.clear_hint"))).build()));

        setItem(RISK_REDUCTION_SLOT, RanchMenus.button(new ItemBuilder(Material.SHIELD)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.vaccine.editor.risk_reduction_line", "value", String.format(Locale.ROOT, "%.0f",
                                current.riskReduction() * 100)), NamedTextColor.AQUA))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.editor.step10pct_hint"),
                        NamedTextColor.GRAY)).build()));

        setItem(DURATION_SLOT, RanchMenus.button(new ItemBuilder(Material.CLOCK)
                .setName(ComponentUtils.parseWithDefault(
                        current.isPermanent() ? lang.raw("gui.vaccine.editor.duration_permanent")
                        : lang.raw("gui.vaccine.editor.duration_line", "ticks", current.immunityDurationTicks()), NamedTextColor.WHITE))
                .setLore(ComponentUtils.parseWithDefault(lang.raw("gui.vaccine.editor.duration_hint"), NamedTextColor.GRAY))
                .build()));

        setItem(GIVE_SLOT, RanchMenus.button(new ItemBuilder(Material.CHEST)
                .setName(ComponentUtils.parseWithDefault(
                        lang.raw("gui.editor.give_one_female"), NamedTextColor.GREEN)).build()));

        setItem(BACK_SLOT, RanchMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        int sign = event.getClick() == ClickType.RIGHT ? -1 : 1;

        if (slot == NAME_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_name", ChatFormats::text, value ->
                    replace(new Vaccine(current.id(), value, current.icon(), current.description(),
                    current.preventsDiseaseIds(), current.riskReduction(), current.immunityDurationTicks())));
        } else if (slot == ICON_SLOT) {
            MenuPrompts.ask(chatPromptManager, player, "gui.editor.prompt_icon", line -> ChatFormats.icon(line,
                    Material::isItem), value -> replace(new Vaccine(current.id(), current.displayName(), value,
                    current.description(), current.preventsDiseaseIds(), current.riskReduction(),
                    current.immunityDurationTicks())));
        } else if (slot == DESCRIPTION_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_description", String::trim, value ->
                    replace(new Vaccine(current.id(), current.displayName(), current.icon(), value,
                    current.preventsDiseaseIds(), current.riskReduction(), current.immunityDurationTicks())));
        } else if (slot == DISEASES_SLOT) {
            MenuPrompts.askOrClear(event, chatPromptManager, "gui.editor.prompt_disease_ids", line ->
                    ChatFormats.knownList(line, diseaseManager::exists), value -> replace(new Vaccine(current.id(),
                    current.displayName(), current.icon(), current.description(), value, current.riskReduction(),
                    current.immunityDurationTicks())));
        } else if (slot == RISK_REDUCTION_SLOT) {
            replace(new Vaccine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.preventsDiseaseIds(), Math.max(0, Math.min(1, ChatFormats.step(current.riskReduction(),
                    sign * 0.1))),
                    current.immunityDurationTicks()));
        } else if (slot == DURATION_SLOT) {
            replace(new Vaccine(current.id(), current.displayName(), current.icon(), current.description(),
                    current.preventsDiseaseIds(), current.riskReduction(),
                    Math.max(0, current.immunityDurationTicks() + sign * 1200L)));
        } else if (slot == GIVE_SLOT) {
            player.getInventory().addItem(RanchingItemFactory.createVaccine(chatPromptManager.lang(), current)).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left)); // lo que no cabe
            player.sendMessage(chatPromptManager.lang().component("gui.vaccine.editor.gave_self", "name", current.displayName()));
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

}
