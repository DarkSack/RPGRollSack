package com.sack.rpgroll.ascension.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ascension.deferred.JobEvolution;
import com.sack.rpgroll.ascension.deferred.JobEvolutionManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;

public class JobEvolutionBrowserGUI extends InventoryGUI {

    static final String ID = "jobs";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final JobEvolutionManager manager;
    private final ChatPromptManager chatPromptManager;
    private final LangManager lang;
    private List<JobEvolution> evolutions = List.of();

    public JobEvolutionBrowserGUI(Player player, JobEvolutionManager manager, ChatPromptManager chatPromptManager,
            LangManager lang) {
        super(player, AscensionMenus.title(ID, lang.component("gui.job_evolution.browser_title")), SIZE);
        this.manager = manager;
        this.chatPromptManager = chatPromptManager;
        this.lang = lang;
    }

    @Override
    public void build() {

        evolutions = List.copyOf(manager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, AscensionMenus.filler());
        }

        for (int i = 0; i < evolutions.size() && i < LIST_SLOTS; i++) {
            JobEvolution evolution = evolutions.get(i);
            setItem(i, new ItemBuilder(Material.IRON_PICKAXE)
                    .setName(Nombres.titulo(evolution.displayName(), evolution.id()))
                    .setLore(Nombres.id(evolution.id()),
                            lang.component("gui.job_evolution.item_base", "job", Nombres.oficio(evolution.baseJob())),
                            lang.component("gui.common.click_to_edit"))
                    .build());
        }

        setItem(NEW_SLOT, AscensionMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.job_evolution.create_new"))
                .build()));

        setItem(BACK_SLOT, AscensionMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.close_button"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < evolutions.size() && slot < LIST_SLOTS) {
            new JobEvolutionEditorGUI(player, evolutions.get(slot), manager, chatPromptManager, this::open, lang)
                    .open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            close();
        }
    }

    private void promptNew() {
        chatPromptManager.promptKey(player, "gui.job_evolution.prompt_new_id", value -> {

            String id = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');

            if (manager.exists(id)) {
                lang.send(player, "gui.job_evolution.id_exists");
                return;
            }

            chatPromptManager.promptKey(player, "gui.job_evolution.prompt_base_job_new", baseJob -> {
                manager.save(new JobEvolution(id, baseJob.trim().toLowerCase(Locale.ROOT), id, 0, List.of(),
                        List.of(), List.of()));
            });
        });
    }
}
