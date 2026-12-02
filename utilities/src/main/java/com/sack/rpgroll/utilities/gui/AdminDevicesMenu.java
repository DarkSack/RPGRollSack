package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

/** Todos los dispositivos cargados, filtrables por dueño: teletransportarse, desactivar y eliminar. Solo admins. */
public final class AdminDevicesMenu extends InventoryGUI {
    public static final String ID = "admin_devices";
    private static final int PAGE = 45;
    private static final int SEARCH = 45;
    private static final int PREV = 48;
    private static final int BACK = 49;
    private static final int NEXT = 50;

    private final LangManager lang;
    private final ChunkIndex index;
    private final ChatPromptManager prompts;
    private final AuditLog audit;
    private final DeviceService devices;
    private final Executor main;
    private final Runnable back;
    private String filter = "";
    private int page;
    private List<Device> shown = List.of();

    public AdminDevicesMenu(Player player, LangManager lang, ChunkIndex index, ChatPromptManager prompts,
            AuditLog audit, DeviceService devices, Executor main, Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.admin_devices.title")), 54);
        this.lang = lang;
        this.index = index;
        this.prompts = prompts;
        this.audit = audit;
        this.devices = devices;
        this.main = main;
        this.back = back;
    }

    private List<Device> matching() {
        String f = filter.toLowerCase(Locale.ROOT);
        return index.all().stream()
                .filter(d -> f.isEmpty() || DeviceMenu.nameOf(d.owner).toLowerCase(Locale.ROOT).contains(f))
                .sorted(Comparator.comparing((Device d) -> DeviceMenu.nameOf(d.owner)).thenComparing(d -> d.type.id())
                        .thenComparing(d -> d.id))
                .toList();
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = PAGE; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        List<Device> all = matching();
        page = Math.max(0, Math.min(page, (all.size() - 1) / PAGE));
        shown = all.subList(page * PAGE, Math.min(all.size(), page * PAGE + PAGE));
        for (int i = 0; i < shown.size(); i++) {
            Device d = shown.get(i);
            ItemStack icon = new ItemBuilder(d.type.carrier())
                    .setName(lang.component("menu.admin_devices.device", "type", UtilitiesItems.typeName(lang, d.type.id())))
                    .setLore(lang.component("menu.admin_devices.owner", "owner", DeviceMenu.nameOf(d.owner)),
                            lang.component("menu.admin_devices.state", "state", lang.raw("state." + d.state.name())),
                            lang.component("menu.admin_devices.pos", "world", d.pos.world(), "x", d.pos.x(), "y", d.pos.y(),
                                    "z", d.pos.z()),
                            lang.component("menu.admin_devices.actions")).build();
            // El portador es el mismo para casi todos: se distinguen por su modelo.
            icon.editMeta(m -> m.setItemModel(new NamespacedKey("rpgroll_utilities", d.type.id())));
            setItem(i, icon); // contenido: con skin.button quedaría invisible
        }
        var search = new ItemBuilder(Material.COMPASS).setName(lang.component("menu.admin_devices.search"));
        search.setLore(filter.isEmpty() ? List.of(lang.component("menu.admin_devices.search_hint"))
                : List.of(lang.component("menu.admin_devices.search_current", "owner", filter),
                        lang.component("menu.admin_devices.search_hint")));
        setItem(SEARCH, skin.button(search.build()));
        if (page > 0) {
            // Las flechas no siempre salen: visibles sobre un hueco del fondo
            setItem(PREV, new ItemBuilder(Material.ARROW).setName(lang.component("menu.admin_devices.prev")).build());
        }
        setItem(BACK, skin.button(new ItemBuilder(Material.BARRIER).setName(lang.component("menu.back")).build()));
        if ((page + 1) * PAGE < all.size()) {
            setItem(NEXT, new ItemBuilder(Material.ARROW).setName(lang.component("menu.admin_devices.next")).build());
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!player.hasPermission("rpgutilities.admin")) { // el permiso pudo caer con el menú abierto
            lang.send(player, "menu.admin_devices.denied");
            close();
            return;
        }
        var click = event.getClick();
        int slot = event.getRawSlot();
        if (slot >= 0 && slot < shown.size()) {
            Device d = shown.get(slot);
            if (stale(d)) {
                lang.send(player, "menu.admin_devices.stale");
                close();
                return;
            }
            if (d.busy) {
                build();
                return;
            }
            switch (click) {
                case LEFT -> teleport(d);
                case RIGHT -> togglePause(d);
                case SHIFT_LEFT, SHIFT_RIGHT -> remove(d);
                default -> { }
            }
        } else if (slot == SEARCH) {
            if (click.isRightClick()) {
                filter = "";
                page = 0;
                build();
            } else if (click.isLeftClick()) {
                close();
                prompts.promptKey(player, "menu.admin_devices.prompt", text -> {
                    filter = text.trim();
                    page = 0;
                    open();
                });
            }
        } else if (slot == PREV && page > 0) {
            page--;
            build();
        } else if (slot == NEXT) {
            page++;
            build();
        } else if (slot == BACK) {
            back.run();
        }
    }

    /** Identidad, no solo id: tras recargar el chunk el índice tiene otro objeto con el mismo id. */
    private boolean stale(Device d) {
        return index.byId(d.id).orElse(null) != d;
    }

    private void teleport(Device d) {
        World w = Bukkit.getWorld(d.pos.world());
        if (w == null) {
            lang.send(player, "menu.admin_devices.no_world");
            return;
        }
        // Al centro del bloque, encima de él. Hilo principal (es un clic de menú).
        player.teleportAsync(new Location(w, d.pos.x() + 0.5, d.pos.y() + 1, d.pos.z() + 0.5));
    }

    /** PAUSED vuelve a OFF y al planificador; cualquier otro estado (también ERROR) pasa a PAUSED. */
    private void togglePause(Device d) {
        if (d.state == DeviceState.PAUSED) {
            devices.resume(d);
            audit.record(player.getName(), "device.admin.resume", d.id.toString(), d.pos.toString());
            lang.send(player, "menu.admin_devices.resumed");
        } else {
            devices.pause(d); // marca sucio: el volcado periódico lo guarda
            audit.record(player.getName(), "device.admin.pause", d.id.toString(), d.pos.toString());
            lang.send(player, "menu.admin_devices.paused");
        }
        build();
    }

    private void remove(Device d) {
        new ConfirmMenu(player, lang, lang.component("menu.admin_devices.remove_question", "type", UtilitiesItems.typeName(lang, d.type.id()),
                "owner", DeviceMenu.nameOf(d.owner)), () -> {
                    if (!player.hasPermission("rpgutilities.admin")) {
                        return;
                    }
                    if (stale(d)) {
                        lang.send(player, "menu.admin_devices.stale");
                        return;
                    }
                    if (d.busy) {
                        lang.send(player, "menu.admin_devices.busy");
                        return;
                    }
                    // El mismo camino que /rpgu machine remove: el contenido se destruye, no se suelta un ítem.
                    devices.remove(d.id, d.pos, d.owner, d.type).whenComplete((v, ex) -> main.execute(() -> {
                        if (ex != null) {
                            lang.send(player, "rpgu.db_error");
                            return;
                        }
                        audit.record(player.getName(), "device.admin.remove", d.id.toString(),
                                d.type.id() + " " + d.owner + " " + d.pos);
                        lang.send(player, "menu.admin_devices.removed");
                    }));
                }, this::open).open();
    }
}
