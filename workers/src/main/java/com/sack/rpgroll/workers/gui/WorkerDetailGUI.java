package com.sack.rpgroll.workers.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.workers.core.economy.WageType;
import com.sack.rpgroll.workers.core.profession.Profession;
import com.sack.rpgroll.workers.core.profession.ProfessionManager;
import com.sack.rpgroll.workers.core.worker.Worker;
import com.sack.rpgroll.workers.core.worker.WorkerManager;
import com.sack.rpgroll.workers.integration.GuildsIntegration;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Locale;

/** Ficha completa de UN worker — identidad, necesidades, habilidades, contrato, y acciones de gestión. */
public class WorkerDetailGUI extends InventoryGUI {

    public static final String SET_HOME_PERMISSION = "rpgrollworkers.sethome";
    private static final String ADMIN_PERMISSION = "rpgrollworkers.admin.*";


    /** El fondo, en tools/workers/menus.py. */
    static final String BACKGROUND = "trabajador";
    static final int SIZE = 45;

    static final int IDENTITY_SLOT = 10;
    static final int NEEDS_SLOT = 12;
    static final int SKILLS_SLOT = 14;
    static final int CONTRACT_SLOT = 16;

    static final int RENAME_SLOT = 28;
    static final int HIRE_SLOT = 30;
    static final int FIRE_SLOT = 31;
    static final int SET_HOME_SLOT = 32;
    static final int SKIN_SLOT = 34;

    static final int BACK_SLOT = 40;

    private final Worker worker;
    private final WorkerManager workerManager;
    private final ProfessionManager professionManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;

    public WorkerDetailGUI(Player player, Worker worker, WorkerManager workerManager,
            ProfessionManager professionManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, WorkerMenus.title(BACKGROUND, ComponentUtils.parseWithDefault(chatPromptManager.lang()
                .raw("gui.worker.detail.title", "id", worker.id().toString().substring(0, 8)), NamedTextColor.GOLD)), SIZE);
        this.worker = worker;
        this.workerManager = workerManager;
        this.professionManager = professionManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, WorkerMenus.filler());
        }

        Profession profession = professionManager.get(worker.professionId()).orElse(null);

        setItem(IDENTITY_SLOT, new ItemBuilder(profession != null
                ? ProfessionBrowserGUI.parseMaterial(profession.icon(), Material.VILLAGER_SPAWN_EGG)
                : Material.BARRIER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.identity"), NamedTextColor.GOLD))
                .setLore(ItemBuilder.toLoreLines(chatPromptManager.lang().raw("gui.worker.detail.identity_lore", "name",
                        worker.customName() != null ? worker.customName()
                                : chatPromptManager.lang().raw("gui.worker.detail.no_name"),
                        "profession", profession != null ? profession.displayName() : worker.professionId(),
                        "personality", worker.personality(), "action", worker.currentAction())))
                .build());

        setItem(NEEDS_SLOT, WorkerMenus.button(new ItemBuilder(Material.GOLDEN_APPLE)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.needs"), NamedTextColor.GREEN))
                .setLore(ItemBuilder.toLoreLines(chatPromptManager.lang().raw("gui.worker.detail.needs_lore", "hunger",
                        String.format(Locale.ROOT, "%.0f", worker.hunger()), "energy",
                        String.format(Locale.ROOT, "%.0f", worker.energy()), "sleep",
                        String.format(Locale.ROOT, "%.0f", worker.sleep()), "stress",
                        String.format(Locale.ROOT, "%.0f", worker.stress()), "motivation",
                        String.format(Locale.ROOT, "%.0f", worker.motivation()), "health",
                        String.format(Locale.ROOT, "%.0f", worker.health()), "happiness",
                        String.format(Locale.ROOT, "%.0f", worker.happiness()), "morale",
                        String.format(Locale.ROOT, "%.0f", worker.morale()))))
                .build()));

        setItem(SKILLS_SLOT, WorkerMenus.button(new ItemBuilder(Material.BOOK)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.skills"), NamedTextColor.LIGHT_PURPLE))
                .setLore(ItemBuilder.toLoreLines(formatSkills()))
                .build()));

        setItem(CONTRACT_SLOT, WorkerMenus.button(new ItemBuilder(Material.PAPER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.contract"), NamedTextColor.AQUA))
                .setLore(ItemBuilder.toLoreLines(worker.isEmployed()
                        ? chatPromptManager.lang().raw("gui.worker.detail.contract_employed", "employer",
                                shortId(worker.employerId()), "wage", worker.wageAmount(), "type", worker.wageType())
                        : chatPromptManager.lang().raw("gui.worker.detail.contract_unemployed")))
                .build()));

        setItem(RENAME_SLOT, WorkerMenus.button(new ItemBuilder(Material.NAME_TAG)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.rename"), NamedTextColor.YELLOW))
                .build()));

        setItem(HIRE_SLOT, WorkerMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.hire"), NamedTextColor.GREEN))
                .build()));

        setItem(FIRE_SLOT, WorkerMenus.button(new ItemBuilder(Material.BARRIER)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.fire"), NamedTextColor.RED)).build()));

        setItem(SET_HOME_SLOT, WorkerMenus.button(new ItemBuilder(Material.RED_BED)
                .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.set_home"), NamedTextColor.LIGHT_PURPLE))
                .build()));

        if (canChangeSkin(player)) {
            setItem(SKIN_SLOT, WorkerMenus.drawn(new ItemBuilder(Material.PLAYER_HEAD)
                    .setName(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("skin.button"), NamedTextColor.AQUA))
                    .setLore(ItemBuilder.toLoreLines(chatPromptManager.lang().raw("skin.button_lore", "current",
                            chatPromptManager.lang().raw(worker.hasSkin() ? "skin.current_custom" : "skin.current_none"))))
                    .build(), "aspecto"));
        }

        setItem(BACK_SLOT, WorkerMenus.button(ItemBuilder.createCancelButton(chatPromptManager.lang().raw("gui.common.back"))));
    }

    /** La skin la pone el staff: es la cara del worker para todo el servidor. */
    private boolean canChangeSkin(Player viewer) {
        return viewer.hasPermission(ADMIN_PERMISSION) && workerManager.skins() != null;
    }

    private String formatSkills() {

        if (worker.skillLevels().isEmpty()) {
            return chatPromptManager.lang().raw("gui.worker.detail.no_skills");
        }

        StringBuilder builder = new StringBuilder();

        for (var entry : worker.skillLevels().entrySet()) {
            builder.append(chatPromptManager.lang().raw("gui.worker.detail.skill_level_line", "skill", entry.getKey(),
                    "level", entry.getValue())).append("\n");
        }

        return builder.toString().strip();
    }

    private String shortId(java.util.UUID id) {
        return id == null ? "?" : id.toString().substring(0, 8);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == RENAME_SLOT) {

            // Antes cualquiera que lo mirase podía renombrar el worker de otro (o uno del staff sin contratar).
            if (!ownsOrAdmin(player)) {
                player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.cannot_manage"), NamedTextColor.RED));
                return;
            }

            chatPromptManager.prompt(player, chatPromptManager.lang().raw("gui.worker.detail.prompt_rename"), value -> {
                // Mientras escribía pudieron despedirlo o contratarlo otro.
                if (ownsOrAdmin(player)) {
                    String name = com.sack.rpgroll.util.PlayerText.clean(value);
                    worker.setCustomName(name.isBlank() ? null : name);
                    workerManager.save(worker);
                }
            });
        } else if (slot == HIRE_SLOT) {

            if (!canManage(player)) {
                player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.already_employed_other"), NamedTextColor.RED));
                return;
            }

            Profession profession = professionManager.get(worker.professionId()).orElse(null);
            double wage = profession != null ? profession.wageAmount() : 0;
            WageType wageType = profession != null ? profession.wageType() : WageType.PER_TASK;

            worker.hire(player.getUniqueId(), wage, wageType);
            workerManager.save(worker);
            player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.hired"), NamedTextColor.GREEN));
            build();

        } else if (slot == FIRE_SLOT) {

            if (!canManage(player)) {
                player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.cannot_fire_other"), NamedTextColor.RED));
                return;
            }

            worker.fire();
            workerManager.save(worker);
            player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.fired"), NamedTextColor.YELLOW));
            build();

        } else if (slot == SET_HOME_SLOT) {

            // El hogar es el centro de su zona de trabajo: movérselo a otro era mandarle a picar,
            // talar y cosechar en la base de un tercero (las protecciones no ven a un mob).
            if (!player.hasPermission(SET_HOME_PERMISSION)) {
                player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.no_set_home"), NamedTextColor.RED));
                return;
            }

            worker.setHomeLocation(player.getLocation());
            workerManager.save(worker);
            player.sendMessage(ComponentUtils.parseWithDefault(chatPromptManager.lang().raw("gui.worker.detail.home_set"), NamedTextColor.GREEN));
            build();

        } else if (slot == SKIN_SLOT && canChangeSkin(player)) {

            chatPromptManager.prompt(player, chatPromptManager.lang().raw("skin.prompt"),
                    value -> workerManager.skins().apply(player, worker, value, this::build));

        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    /** Contratado por él (o por su gremio), o staff: lo que se le puede cambiar a un worker ajeno, nada. */
    private boolean ownsOrAdmin(Player viewer) {
        return viewer.hasPermission(ADMIN_PERMISSION) || (worker.isEmployed() && canManage(viewer));
    }

    private boolean canManage(Player viewer) {

        if (!worker.isEmployed()) {
            return true;
        }

        return worker.employerId().equals(viewer.getUniqueId())
                || GuildsIntegration.sameGuild(worker.employerId(), viewer.getUniqueId());
    }

}
