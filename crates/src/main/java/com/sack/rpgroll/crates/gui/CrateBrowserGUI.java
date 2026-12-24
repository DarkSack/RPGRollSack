package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.crates.core.Crate;
import com.sack.rpgroll.crates.core.CrateAction;
import com.sack.rpgroll.crates.core.CrateManager;
import com.sack.rpgroll.crates.core.CrateReward;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class CrateBrowserGUI extends InventoryGUI {

    static final String ID = "crates";
    static final int SIZE = 45;
    static final int CONTENT_SLOTS = 36;
    static final int PREV_SLOT = 38;
    static final int NEW_SLOT = 40;
    static final int NEXT_SLOT = 42;
    static final int BACK_SLOT = 44;

    private final CrateManager crateManager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private final Pages<Crate> crates = new Pages<>(CONTENT_SLOTS);

    public CrateBrowserGUI(Player player, CrateManager crateManager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, CrateMenus.title(ID, lang.component("browser.title")), SIZE);
        this.crateManager = crateManager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
    }

    @Override
    public void build() {

        // El menú se abre otra vez tras crear o editar algo: la lista se vuelve a leer.
        crates.show(List.copyOf(crateManager.getAll()));
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, CrateMenus.filler());
        }

        List<Crate> visible = crates.visible();

        for (int i = 0; i < visible.size(); i++) {

            Crate crate = visible.get(i);

            setItem(i, new ItemBuilder(Material.ENDER_CHEST)
                    .setName(Component.text(crate.id(), NamedTextColor.YELLOW))
                    .setLore(lang.component("browser.reward_count", "count", crate.rewards().size()),
                            lang.component("browser.click_to_edit"))
                    .build());
        }

        if (crates.hasPrevious()) {
            setItem(PREV_SLOT, CrateMenus.arrow(lang, false));
        }

        if (crates.hasNext()) {
            setItem(NEXT_SLOT, CrateMenus.arrow(lang, true));
        }

        setItem(NEW_SLOT, CrateMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("browser.create_new"))
                .build()));

        setItem(BACK_SLOT, CrateMenus.button(ItemBuilder.createCancelButton(lang.raw("browser.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();
        List<Crate> visible = crates.visible();

        if (slot < visible.size()) {
            new CrateEditorGUI(player, visible.get(slot), crateManager, chatPromptManager, this::open, lang).open();
            return;
        }

        switch (slot) {
            case PREV_SLOT -> {
                crates.previous();
                build();
            }
            case NEXT_SLOT -> {
                crates.next();
                build();
            }
            case NEW_SLOT -> chatPromptManager.promptKey(player, "browser.prompt_new_id",
                    value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
            case BACK_SLOT -> close();
            default -> {
            }
        }
    }

    private void create(String id) {

        if (crateManager.exists(id)) {
            lang.send(player, "browser.id_exists");
            return;
        }

        CrateReward defaultReward = new CrateReward("oro", lang.raw("browser.default_reward"), Material.GOLD_INGOT,
                List.of(), 100, false,
                List.of(new CrateAction(CrateAction.CrateActionType.GIVE_ITEM, "GOLD_INGOT,1")));

        crateManager.save(new Crate(id, id, id, true, Material.TRIPWIRE_HOOK,
                lang.raw("browser.default_key").replace("{id}", id), List.of(), List.of(), List.of(defaultReward)));
    }

}
