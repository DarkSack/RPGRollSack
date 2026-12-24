package com.sack.rpgroll.gui.character;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.CoreMenus;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.api.playerclass.ClassManager;
import com.sack.rpgroll.api.playerclass.PlayerClass;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * GUI para seleccionar la clase del personaje. Las clases provienen de
 * ClassManager (classes/*.yml), mismo patrón que RaceSelectionGUI.
 */
public class ClassSelectionGUI extends InventoryGUI {
        public static final String BACKGROUND = "clase";
        public static final int INFO_SLOT = 4;

        public static final int[] CONTENT_SLOTS = { 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25 };
        public static final int CANCEL_SLOT = 31;

        private final ClassManager classManager;
        private final Consumer<String> onClassSelected;
        private final Map<Integer, String> slotToClass;
        private final String selectedRace;
        private final boolean mandatory;
        private final LangManager lang;
        private final Runnable onBack;

        public ClassSelectionGUI(Player player, ClassManager classManager, String selectedRace,
                        Consumer<String> onClassSelected, boolean mandatory, LangManager lang) {
                this(player, classManager, selectedRace, onClassSelected, mandatory, lang, null);
        }

        /**
         * @param onBack en la creación obligatoria, vuelve a elegir raza (botón "Volver a razas");
         *               null = sin ese botón. Fuera de la creación sigue el botón de cancelar.
         */
        public ClassSelectionGUI(Player player, ClassManager classManager, String selectedRace,
                        Consumer<String> onClassSelected, boolean mandatory, LangManager lang, Runnable onBack) {
                super(player, CoreMenus.title(BACKGROUND,
                                lang.component("class_selection_gui.title").decorate(TextDecoration.BOLD)),
                                36);
                this.classManager = classManager;
                this.onClassSelected = onClassSelected;
                this.slotToClass = new HashMap<>();
                this.selectedRace = selectedRace;
                this.mandatory = mandatory;
                this.lang = lang;
                this.onBack = onBack;
        }

        @Override
        public boolean isSelectionRequired() {
                return mandatory;
        }

        @Override
        public void build() {

                clear();
                slotToClass.clear();

                for (int i = 0; i < 9; i++) {
                        setItem(i, CoreMenus.filler());
                }

                setItem(INFO_SLOT, CoreMenus.button(new ItemBuilder(Material.PAPER)
                                .setName(lang.component("class_selection_gui.selected_race_name")
                                                .decorate(TextDecoration.BOLD))
                                .setLore(mandatory
                                                ? new Component[] {
                                                                ComponentUtils.parseWithDefault(selectedRace, NamedTextColor.YELLOW),
                                                                lang.component("class_selection_gui.selected_race_lore"),
                                                                Component.text(""),
                                                                lang.component("class_selection_gui.step_lore") }
                                                : new Component[] {
                                                                ComponentUtils.parseWithDefault(selectedRace, NamedTextColor.YELLOW),
                                                                lang.component("class_selection_gui.selected_race_lore") })
                                .build()));

                List<PlayerClass> classes = new ArrayList<>(classManager.getAll());

                if (classes.isEmpty()) {
                        setItem(13, new ItemBuilder(Material.BARRIER)
                                        .setName(lang.component("class_selection_gui.none_available"))
                                        .setLore(lang.component("class_selection_gui.none_available_lore"))
                                        .build());
                } else {
                        for (int i = 0; i < classes.size() && i < CONTENT_SLOTS.length; i++) {
                                addClass(CONTENT_SLOTS[i], classes.get(i));
                        }
                }

                for (int i = 27; i < 36; i++) {
                        setItem(i, CoreMenus.filler());
                }

                if (!mandatory) {
                        setItem(CANCEL_SLOT, CoreMenus.drawn(
                                        ItemBuilder.createCancelButton(lang.raw("class_selection_gui.back_button")),
                                                "volver"));
                } else if (onBack != null) {
                        setItem(CANCEL_SLOT, CoreMenus.drawn(new ItemBuilder(Material.ARROW)
                                        .setName(lang.component("class_selection_gui.back_to_races").decorate(TextDecoration.BOLD))
                                        .build(), "volver"));
                }
        }

        private void addClass(int slot, PlayerClass playerClass) {

                List<Component> lore = new ArrayList<>();

                lore.addAll(ItemBuilder.toLoreLines(playerClass.description()));

                playerClass.baseAttributes().forEach((stat, value) -> {
                        String sign = value >= 0 ? "+" : "";
                        lore.add(Component.text(sign + value + " "
                                        + lang.raw("my_stats_command.label_" + stat.name().toLowerCase(java.util.Locale.ROOT)),
                                        NamedTextColor.DARK_GRAY));
                });

                for (String loreLine : playerClass.lore()) {
                        lore.addAll(ItemBuilder.toLoreLines(loreLine));
                }

                ItemStack item = ItemBuilder.icon(playerClass.icon())
                                .setName(ComponentUtils.parse(playerClass.displayName())
                                                .decorate(TextDecoration.BOLD))
                                .setLore(lore.toArray(new Component[0]))
                                .build();

                setItem(slot, item);
                slotToClass.put(slot, playerClass.id());
        }

        @Override
        public void handleClick(InventoryClickEvent event) {

                event.setCancelled(true);

                int slot = event.getRawSlot();

                if (!mandatory && slot == CANCEL_SLOT) {
                        close();
                        lang.send(player, "class_selection_gui.cancelled");
                        return;
                }

                if (mandatory && onBack != null && slot == CANCEL_SLOT) {
                        markSelectionMade();
                        close();
                        onBack.run();
                        return;
                }

                if (slotToClass.containsKey(slot)) {
                        String selectedClassId = slotToClass.get(slot);
                        markSelectionMade();
                        close();
                        onClassSelected.accept(selectedClassId);
                }
        }

}
