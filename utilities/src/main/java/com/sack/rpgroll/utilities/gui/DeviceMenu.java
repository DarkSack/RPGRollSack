package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.energy.charge.ChargingStation;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.concurrent.Executor;

/**
 * Vista directa del inventario de un dispositivo. Ningún clic vanilla llega a las ranuras: todo se cancela y
 * depositar o retirar pasa por {@link SlotClicks}, así que ni shift, ni número, ni doble clic, ni arrastre
 * (este lo cancela GUIListener) pueden duplicar o perder ítems.
 */
public final class DeviceMenu extends InventoryGUI implements DeviceGui {
    public static final String ID = "device";

    /** El fondo según el tamaño del menú (cada número de filas tiene su dibujo): {@code device_<filas>}. */
    static String background(int size) {
        return ID + "_" + size / 9;
    }
    private static final int MAX_VIEW = 45; // una fila queda para los botones
    static final int REACH = 8;

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final FluidIcons fluids;
    private final int view; // ranuras del dispositivo que se ven (las primeras)

    public DeviceMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access, FluidIcons fluids) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(background(Math.min(device.inventory.size(), MAX_VIEW) + 9),
                lang.component("menu.device.header", "type", UtilitiesItems.typeName(lang, device.type.id()))),
                Math.min(device.inventory.size(), MAX_VIEW) + 9);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.fluids = fluids;
        this.view = Math.min(device.inventory.size(), MAX_VIEW);
    }

    @Override
    public Device device() {
        return device;
    }

    public static String nameOf(UUID id) {
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? id.toString().substring(0, 8) : n;
    }

    /** Si el menú de {@code d} aún vale: ni roto, ni descargado, ni en plena rotura, y el jugador conserva el acceso. */
    static boolean valid(Player p, Device d, ChunkIndex index, BiPredicate<Player, Device> access) {
        // Identidad, no solo id: tras descargar y recargar el chunk el índice tiene otro objeto con el mismo id.
        // El acceso también se repite: el dueño pudo pasar a PRIVATE o quitar la confianza con el menú abierto.
        return !d.busy && index.byId(d.id).orElse(null) == d && access.test(p, d);
    }

    /** Vivo, en el mundo del dispositivo y como mucho a {@link #REACH} bloques del centro de su bloque. */
    static boolean inReach(Player p, BlockPos pos) {
        return !p.isDead() && p.getWorld().getName().equals(pos.world())
                && p.getLocation().toVector().distanceSquared(
                        new Vector(pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5)) <= REACH * REACH;
    }

    /** La clave del aviso si el menú ya no vale (null si vale). La distancia cubre un /tp con el menú abierto. */
    static String invalid(Player p, Device d, ChunkIndex index, BiPredicate<Player, Device> access) {
        if (!valid(p, d, index, access)) {
            return "menu.device.gone";
        }
        return index.body(d).stream().anyMatch(at -> inReach(p, at)) ? null : "menu.device.too_far";
    }

    private boolean gone() {
        String why = invalid(player, device, index, access);
        if (why == null) {
            return false;
        }
        lang.send(player, why);
        close();
        return true;
    }

    @Override
    public void build() {
        MenuSkin skin = MenuSkin.get(MainMenu.MODULE);
        clear();
        int base = view;
        for (int i = base; i < inventory.getSize(); i++) {
            setItem(i, skin.filler(ItemBuilder.createFiller()));
        }
        refresh();
        // La fila de abajo enseña estado y datos que cambian: con fondo dibujado, huecos con el ítem visible
        setItem(base, stateItem(lang, device));
        setItem(base + 2, ownerItem(lang, device));
        setItem(base + 4, infoItem(lang, device));
        if (device.type instanceof ChargingStation) {
            setItem(base + 6, modeItem());
        }
        tank();
        if (AccessMenu.canChange(player, device)) {
            setItem(base + 8, AccessMenu.button(lang, device));
        }
    }

    /** «x / y RE» y una barra de 10 segmentos; nada si el tipo no tiene energía. */
    static List<Component> energyLines(LangManager lang, Device d) {
        EnergySpec spec = d.type.energy();
        if (spec == null) {
            return List.of();
        }
        long stored = EnergySpec.stored(d);
        int filled = spec.capacity() <= 0 ? 0 : (int) Math.min(10, stored * 10 / spec.capacity());
        String bar = lang.raw("menu.device.energy_full").repeat(filled)
                + lang.raw("menu.device.energy_empty").repeat(10 - filled);
        return List.of(lang.component("menu.device.energy", "stored", UtilitiesItems.number(stored),
                "capacity", UtilitiesItems.number(spec.capacity())), lang.component("menu.device.energy_bar", "bar", bar));
    }

    /** El depósito del generador de lava; un dispositivo con más de uno tiene su propio menú. */
    private void tank() {
        if (device.fluids.size() > 0) {
            setItem(view + 6, fluids.tank(device, 0));
        }
    }

    /** Solo repinta el libro de información y el depósito. */
    @Override
    public void refreshEnergy() {
        if (!device.busy) {
            tank();
        }
        if (device.type.energy() != null && !device.busy) {
            setItem(view + 4, infoItem(lang, device));
        }
    }

    /** Botón de la estación de carga: muestra el modo y lo cambia. */
    private ItemStack modeItem() {
        String mode = ChargingStation.draining(device) ? "drain" : "fill";
        return new ItemBuilder(Material.REPEATER).setName(lang.component(
                "menu.device.mode", "mode", lang.raw("menu.device.mode_" + mode)))
                .setLore(lang.component("menu.device.mode_hint")).build();
    }

    static ItemStack stateItem(LangManager lang, Device d) {
        return new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.device.state",
                "state", lang.raw("state." + d.state.name()))).build();
    }

    static ItemStack ownerItem(LangManager lang, Device d) {
        return new ItemBuilder(Material.PLAYER_HEAD).setName(lang.component(
                "menu.device.owner", "owner", nameOf(d.owner))).build();
    }

    /** Tipo, nivel, posición y energía. */
    static ItemStack infoItem(LangManager lang, Device device) {
        List<Component> info = new java.util.ArrayList<>(List.of(
                lang.component("menu.device.info_type", "type", UtilitiesItems.typeName(lang, device.type.id())),
                lang.component("menu.device.info_tier", "tier", device.type.tier()),
                lang.component("menu.device.info_pos", "world", device.pos.world(), "x", device.pos.x(),
                        "y", device.pos.y(), "z", device.pos.z())));
        if (device.inventory.size() > MAX_VIEW) {
            info.add(lang.component("menu.device.truncated", "size", device.inventory.size(), "shown", MAX_VIEW));
        }
        info.addAll(energyLines(lang, device));
        return new ItemBuilder(Material.BOOK).setName(lang.component("menu.device.info")).setLore(info).build();
    }

    /** Repinta las ranuras del dispositivo desde el ItemHandler (la verdad vive allí, no en el inventario Bukkit). */
    private void refresh() {
        for (int i = 0; i < view; i++) {
            setItem(i, device.inventory.get(i));
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true); // nunca pasa el clic vanilla
        if (gone()) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw < 0) {
            return;
        }
        if (raw < view) {
            SlotClicks.device(event, player, device, raw);
            refresh();
        } else if (raw == view + 6 && device.type instanceof ChargingStation station
                && (event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            station.toggleMode(device);
            setItem(view + 6, modeItem());
        } else if (raw == view + 6 && device.fluids.size() > 0) {
            if (fluids.click(event, player, device, 0)) {
                tank();
            }
        } else if (raw == view + 8 && AccessMenu.canChange(player, device)
                && (event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            new AccessMenu(player, device, lang, index, trust, main,
                    () -> new DeviceMenu(player, device, lang, index, trust, main, access, fluids).open()).open();
        }
    }

    /** Shift+clic en el inventario del jugador. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (!SlotClicks.own(event) && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && !gone()
                && SlotClicks.player(event, device)) {
            refresh();
        }
    }
}
