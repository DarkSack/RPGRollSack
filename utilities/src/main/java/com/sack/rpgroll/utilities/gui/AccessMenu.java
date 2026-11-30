package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

/** Cicla el acceso PRIVATE → TRUSTED → PUBLIC y muestra la lista de confianza del dueño (se edita con /rpgu trust). */
public final class AccessMenu extends InventoryGUI {
    public static final String ID = "access";
    private static final int CYCLE = 11;
    private static final int TRUSTED = 13;
    private static final int BACK = 22;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final Runnable back;

    public AccessMenu(Player player, Device device, LangManager lang, ChunkIndex index,
            TrustRepository trust, Executor main,
            Runnable back) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.access.title")), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.back = back;
    }

    public Device device() {
        return device;
    }

    /** Solo el dueño o un administrador cambian el acceso. */
    static boolean canChange(Player p, Device d) {
        return p.getUniqueId().equals(d.owner) || p.hasPermission("rpgutilities.admin");
    }

    static String next(String access) {
        return switch (access == null ? "" : access) {
            case "PRIVATE" -> "TRUSTED";
            case "TRUSTED" -> "PUBLIC";
            default -> "PRIVATE";
        };
    }

    private String accessName(String access) {
        return lang.raw("access." + (access == null ? "private" : access.toLowerCase(java.util.Locale.ROOT)));
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        for (int i = 0; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        setItem(CYCLE, skin.button(new ItemBuilder(Material.LEVER)
                .setName(lang.component("menu.access.current", "access", accessName(device.access)))
                .setLore(lang.component("menu.access.cycle", "next", accessName(next(device.access)))).build()));
        render(Set.of(), true);
        setItem(BACK, skin.button(new ItemBuilder(Material.ARROW).setName(lang.component("menu.back")).build()));
        // La lista viene de la base (hilo aparte); vuelve al hilo principal para tocar el inventario.
        trust.trusted(device.owner).thenAccept(set -> main.execute(() -> render(set, false)));
    }

    private void render(Set<UUID> people, boolean loading) {
        List<Component> lore = new ArrayList<>();
        if (!loading && people.isEmpty()) {
            lore.add(lang.component("menu.access.trusted_none"));
        }
        people.forEach(u -> lore.add(Component.text(DeviceMenu.nameOf(u), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false)));
        lore.add(lang.component("menu.access.trusted_hint"));
        setItem(TRUSTED, MenuSkin.get(MainMenu.MODULE).button(new ItemBuilder(Material.PLAYER_HEAD)
                .setName(lang.component("menu.access.trusted")).setLore(lore).build()));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (device.busy || index.byId(device.id).orElse(null) != device) { // roto o recargado: otro objeto
            close();
            return;
        }
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == BACK) {
            back.run();
        } else if (slot == CYCLE) {
            if (!canChange(player, device)) {
                lang.send(player, "menu.access.denied");
                return;
            }
            device.access = next(device.access);
            device.markDirty(); // el volcado periódico lo guarda
            build();
        }
    }
}
