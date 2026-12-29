package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

/** Cicla el acceso PRIVATE → TRUSTED → PUBLIC y muestra la lista de confianza del dueño (se edita con /rpgu trust). */
public final class AccessMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "access";
    private static final int CYCLE = 11;
    private static final int TRUSTED = 13;
    private static final int BACK = 22;
    /** Solo en una terminal. */
    static final int PEOPLE = 15;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final Runnable back;
    private final PeopleMenu.Tools people;

    public AccessMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust, Executor main, Runnable back) {
        this(player, device, lang, index, trust, main, back, null);
    }

    /** @param people para el botón de su lista de personas; null si no tiene */
    AccessMenu(Player player, Device device, LangManager lang, ChunkIndex index,
            TrustRepository trust, Executor main,
            Runnable back, PeopleMenu.Tools people) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.access.title")), 27);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.back = back;
        this.people = people;
    }

    @Override
    public Device device() {
        return device;
    }

    /** Solo el dueño o un administrador cambian el acceso. */
    static boolean canChange(Player p, Device d) {
        return p.getUniqueId().equals(d.owner) || p.hasPermission("rpgutilities.admin");
    }

    /**
     * El botón que abre este menú desde el del dispositivo; solo para quien {@link #canChange}. Sin
     * {@code skin.button}: no siempre sale, así que el fondo dibujado solo le pone un hueco y el ítem se ve.
     */
    static ItemStack button(LangManager lang, Device d) {
        return new ItemBuilder(Material.LEVER).setName(lang.component(
                "menu.device.access", "access", lang.raw("access." + String.valueOf(d.access).toLowerCase(java.util.Locale.ROOT))))
                .setLore(lang.component("menu.device.access_hint")).build();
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
        // Palanca y cabeza se ven también con fondo (sobre un hueco): enseñan el estado de ahora
        setItem(CYCLE, new ItemBuilder(Material.LEVER)
                .setName(lang.component("menu.access.current", "access", accessName(device.access)))
                .setLore(lang.component("menu.access.cycle", "next", accessName(next(device.access)))).build());
        render(Set.of(), true);
        if (people != null) {
            setItem(PEOPLE, new ItemBuilder(Material.WRITABLE_BOOK).setName(lang.component("menu.people.open", "count", TerminalAccess.people(device).size()))
                    .setLore(List.of(lang.component("menu.people.open_hint"))).build());
        }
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
        setItem(TRUSTED, new ItemBuilder(Material.PLAYER_HEAD)
                .setName(lang.component("menu.access.trusted")).setLore(lore).build());
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        // Roto o recargado (otro objeto), o el jugador se fue lejos con el menú abierto
        if (device.busy || index.byId(device.id).orElse(null) != device || index.body(device).stream().noneMatch(at -> DeviceMenu.inReach(player, at))) {
            close();
            return;
        }
        if (!event.getClick().isLeftClick() && !event.getClick().isRightClick()) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == BACK) {
            back.run();
        } else if (slot == PEOPLE && people != null) {
            if (canChange(player, device)) {
                new PeopleMenu(player, device, lang, index, trust, people, this::open).open();
            }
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
