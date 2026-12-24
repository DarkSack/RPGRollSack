package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.crates.core.Crate;
import com.sack.rpgroll.crates.core.CrateManager;
import com.sack.rpgroll.crates.core.CrateReward;
import com.sack.rpgroll.crates.core.ItemMaterials;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

public class CrateEditorGUI extends InventoryGUI {

    static final String ID = "crate";
    static final int SIZE = 54;

    static final int NAME_SLOT = 1;
    static final int REQUIRE_KEY_SLOT = 3;
    static final int KEY_MATERIAL_SLOT = 4;
    static final int HOLOGRAM_SLOT = 6;

    static final int REWARDS_START_SLOT = 9;
    static final int REWARDS_PER_PAGE = 36;
    static final int PREV_SLOT = 47;
    static final int ADD_REWARD_SLOT = 49;
    static final int NEXT_SLOT = 51;
    static final int BACK_SLOT = 53;

    private final CrateManager crateManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Runnable onBack;
    private final Pages<CrateReward> rewards = new Pages<>(REWARDS_PER_PAGE);
    private Crate current;

    public CrateEditorGUI(Player player, Crate crate, CrateManager crateManager, ChatPromptManager chatPromptManager,
            Runnable onBack, LangManager lang) {
        super(player, CrateMenus.title(ID, lang.component("editor.title", "id", crate.id())), SIZE);
        this.current = crate;
        this.crateManager = crateManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
        this.onBack = onBack;
    }

    private void replace(Crate updated) {
        current = updated;
        crateManager.save(current);
        build();
    }

    @Override
    public void build() {

        rewards.show(current.rewards());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CrateMenus.filler());
        }

        setItem(NAME_SLOT, CrateMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(lang.component("editor.name_label", "name", current.displayName())
                        .colorIfAbsent(NamedTextColor.YELLOW))
                .setLore(lang.component("editor.click_to_rename"))
                .build()));

        setItem(REQUIRE_KEY_SLOT, CrateMenus.drawn(new ItemBuilder(current.requireKey() ? Material.TRIPWIRE_HOOK : Material.BARRIER)
                .setName(lang.component(current.requireKey() ? "editor.require_key_yes" : "editor.require_key_no"))
                .setLore(lang.component("editor.click_to_toggle"))
                .build(), current.requireKey() ? CrateMenus.ON : CrateMenus.OFF));

        setItem(KEY_MATERIAL_SLOT, new ItemBuilder(
                ItemMaterials.orElse(current.keyMaterial(), Material.TRIPWIRE_HOOK))
                .setName(lang.component("editor.key_material_label", "material", current.keyMaterial()))
                .setLore(lang.component("editor.click_to_set_material"))
                .build());

        setItem(HOLOGRAM_SLOT, CrateMenus.button(new ItemBuilder(Material.PAPER)
                .setName(lang.component("editor.hologram_label", "count", current.hologramLines().size()))
                .setLore(lang.component("editor.click_to_set_hologram"),
                        lang.component("editor.right_click_to_clear"))
                .build()));

        List<CrateReward> visible = rewards.visible();
        for (int i = 0; i < visible.size(); i++) {

            CrateReward reward = visible.get(i);

            setItem(REWARDS_START_SLOT + i, new ItemBuilder(ItemMaterials.orElse(reward.icon(), Material.PAPER))
                    .setName(ComponentUtils.parse(reward.displayName())
                            .colorIfAbsent(NamedTextColor.WHITE))
                    .setLore(lang.component("editor.reward_weight_lore",
                            "weight", reward.weight(), "actions", reward.actions().size()),
                            lang.component("editor.shift_click_remove"))
                    .build());
        }

        if (rewards.hasPrevious()) {
            setItem(PREV_SLOT, CrateMenus.arrow(lang, false));
        }

        if (rewards.hasNext()) {
            setItem(NEXT_SLOT, CrateMenus.arrow(lang, true));
        }

        setItem(ADD_REWARD_SLOT, CrateMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("editor.add_reward"))
                .build()));

        setItem(BACK_SLOT, CrateMenus.button(ItemBuilder.createCancelButton(lang.raw("editor.back_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        switch (slot) {
            case NAME_SLOT -> chatPromptManager.promptKey(player, "editor.prompt_name",
                    value -> replace(with(value, current.requireKey(), current.keyMaterial(),
                            current.hologramLines(), current.rewards())));
            case REQUIRE_KEY_SLOT -> replace(with(current.displayName(), !current.requireKey(),
                    current.keyMaterial(), current.hologramLines(), current.rewards()));
            case KEY_MATERIAL_SLOT -> chatPromptManager.promptKey(player, "editor.prompt_key_material",
                    value -> ChatFormats.read(player, lang, value, ChatFormats::material,
                            material -> replace(with(current.displayName(), current.requireKey(), material,
                                    current.hologramLines(), current.rewards()))));
            case HOLOGRAM_SLOT -> MenuPrompts.askOrClear(event, chatPromptManager, "editor.prompt_hologram",
                    value -> replace(with(current.displayName(), current.requireKey(), current.keyMaterial(),
                            value.isBlank() ? List.of() : List.of(value.trim().split("\\s*;\\s*")),
                            current.rewards())));
            case PREV_SLOT -> {
                rewards.previous();
                build();
            }
            case NEXT_SLOT -> {
                rewards.next();
                build();
            }
            case ADD_REWARD_SLOT -> chatPromptManager.promptKey(player, "editor.prompt_add_reward",
                    value -> ChatFormats.read(player, lang, value, ChatFormats::reward, this::addReward));
            case BACK_SLOT -> onBack.run();
            default -> clickReward(slot - REWARDS_START_SLOT, event.isShiftClick());
        }
    }

    private void clickReward(int position, boolean remove) {

        if (!remove || position < 0 || position >= rewards.visible().size()) {
            return;
        }

        if (current.rewards().size() <= 1) {
            lang.send(player, "editor.reward_min_required");
            return;
        }

        List<CrateReward> updated = new ArrayList<>(current.rewards());
        updated.remove(rewards.first() + position);
        replaceRewards(updated);
    }

    private void addReward(CrateReward reward) {
        List<CrateReward> updated = new ArrayList<>(current.rewards());
        updated.add(reward);
        replaceRewards(updated);
    }

    private void replaceRewards(List<CrateReward> updated) {
        replace(with(current.displayName(), current.requireKey(), current.keyMaterial(), current.hologramLines(),
                updated));
    }

    /** El crate de ahora con lo que se edita aquí cambiado; el título y los textos de la llave no se tocan. */
    private Crate with(String displayName, boolean requireKey, Material keyMaterial, List<String> hologramLines,
            List<CrateReward> rewards) {
        return new Crate(current.id(), displayName, current.guiTitle(), requireKey, keyMaterial,
                current.keyDisplayName(), current.keyLore(), hologramLines, rewards);
    }

}
