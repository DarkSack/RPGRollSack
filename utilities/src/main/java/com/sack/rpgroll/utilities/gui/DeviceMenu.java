package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.ItemHandler;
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
 * depositar o retirar pasa por {@link ItemHandler}, así que ni shift, ni número, ni doble clic, ni arrastre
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
    private final int view; // ranuras del dispositivo que se ven (las primeras)

    public DeviceMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(background(Math.min(device.inventory.size(), MAX_VIEW) + 9),
                lang.component("menu.device.title", "type", UtilitiesItems.typeName(lang, device.type.id()))),
                Math.min(device.inventory.size(), MAX_VIEW) + 9);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.view = Math.min(device.inventory.size(), MAX_VIEW);
    }

    @Override
    public Device device() {
        return device;
    }

    static String nameOf(UUID id) {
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
        return inReach(p, d.pos) ? null : "menu.device.too_far";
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
        setItem(base, new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.device.state",
                "state", lang.raw("state." + device.state.name()))).build());
        setItem(base + 2, new ItemBuilder(Material.PLAYER_HEAD).setName(lang.component(
                "menu.device.owner", "owner", nameOf(device.owner))).build());
        setItem(base + 4, infoItem());
        if (device.type instanceof ChargingStation) {
            setItem(base + 6, modeItem());
        }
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

    /** Solo repinta el libro de información. */
    @Override
    public void refreshEnergy() {
        if (device.type.energy() != null && !device.busy) {
            setItem(view + 4, infoItem());
        }
    }

    /** Botón de la estación de carga: muestra el modo y lo cambia. */
    private ItemStack modeItem() {
        String mode = ChargingStation.draining(device) ? "drain" : "fill";
        return new ItemBuilder(Material.REPEATER).setName(lang.component(
                "menu.device.mode", "mode", lang.raw("menu.device.mode_" + mode)))
                .setLore(lang.component("menu.device.mode_hint")).build();
    }

    private ItemStack infoItem() {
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
            deviceSlot(event, raw);
        } else if (raw == view + 6 && device.type instanceof ChargingStation station
                && (event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            station.toggleMode(device);
            setItem(view + 6, modeItem());
        } else if (raw == view + 8 && AccessMenu.canChange(player, device)
                && (event.getClick().isLeftClick() || event.getClick().isRightClick())) {
            new AccessMenu(player, device, lang, index, trust, main,
                    () -> new DeviceMenu(player, device, lang, index, trust, main, access).open()).open();
        }
    }

    /** Solo clic simple y shift; número, doble clic, soltar y mano secundaria se ignoran (ya cancelados). */
    private void deviceSlot(InventoryClickEvent event, int slot) {
        ItemHandler h = device.inventory;
        switch (event.getClick()) {
            case LEFT, RIGHT -> {
                ItemStack cursor = event.getCursor();
                if (cursor != null && !cursor.isEmpty()) {
                    int amount = event.getClick().isLeftClick() ? cursor.getAmount() : 1;
                    int in = h.insert(cursor.asQuantity(amount), false);
                    if (in > 0) {
                        int rest = cursor.getAmount() - in;
                        player.setItemOnCursor(rest <= 0 ? null : cursor.asQuantity(rest));
                        device.markDirty();
                    }
                } else {
                    ItemStack there = h.get(slot);
                    if (there.isEmpty()) {
                        return;
                    }
                    int amount = event.getClick().isLeftClick() ? there.getAmount() : (there.getAmount() + 1) / 2;
                    ItemStack got = h.extract(slot, amount, false);
                    if (!got.isEmpty()) {
                        player.setItemOnCursor(got);
                        device.markDirty();
                    }
                }
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                ItemStack there = h.get(slot);
                if (there.isEmpty()) {
                    return;
                }
                // Se mira cuánto cabe en el jugador y solo eso se retira: lo que no cabe se queda en el dispositivo.
                ItemStack sim = h.extract(slot, there.getAmount(), true);
                int want = sim.getAmount(); // addItem muta el argumento (rellenar pilas parciales): se lee antes
                int left = player.getInventory().addItem(sim).values().stream().mapToInt(ItemStack::getAmount).sum();
                int moved = want - left;
                if (moved > 0) {
                    h.extract(slot, moved, false);
                    device.markDirty();
                }
            }
            default -> { }
        }
        refresh();
    }

    /** Shift+clic en el inventario del jugador: lo que cabe entra por {@link ItemHandler#insert}. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY || gone()) {
            return;
        }
        ItemStack stack = event.getCurrentItem();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        int in = device.inventory.insert(stack, false);
        if (in <= 0) {
            return;
        }
        int rest = stack.getAmount() - in;
        event.setCurrentItem(rest <= 0 ? null : stack.asQuantity(rest));
        device.markDirty();
        refresh();
    }
}
