package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.api.ItemHandler;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.concurrent.Executor;

/**
 * Vista directa del inventario de un dispositivo. Ningún clic vanilla llega a las ranuras: todo se cancela y
 * depositar o retirar pasa por {@link ItemHandler}, así que ni shift, ni número, ni doble clic, ni arrastre
 * (este lo cancela GUIListener) pueden duplicar o perder ítems.
 */
public final class DeviceMenu extends InventoryGUI {
    public static final String ID = "device";
    private static final int MAX_VIEW = 45; // una fila queda para los botones

    private final Device device;
    private final LangManager lang;
    private final ChunkIndex index;
    private final TrustRepository trust;
    private final Executor main;
    private final BiPredicate<Player, Device> access;
    private final int view; // ranuras del dispositivo que se ven (las primeras)

    public DeviceMenu(Player player, Device device, LangManager lang, ChunkIndex index, TrustRepository trust,
            Executor main, BiPredicate<Player, Device> access) {
        super(player, MenuSkin.get(MainMenu.MODULE).title(ID, lang.component("menu.device.title", "type",
                UtilitiesItems.typeName(lang, device.type.id()))), Math.min(device.inventory.size(), MAX_VIEW) + 9);
        this.device = device;
        this.lang = lang;
        this.index = index;
        this.trust = trust;
        this.main = main;
        this.access = access;
        this.view = Math.min(device.inventory.size(), MAX_VIEW);
    }

    public Device device() {
        return device;
    }

    static String nameOf(UUID id) {
        String n = Bukkit.getOfflinePlayer(id).getName();
        return n == null ? id.toString().substring(0, 8) : n;
    }

    /** Se rompió, se descargó o está en plena rotura: el menú ya no tiene nada que mostrar. */
    private boolean gone() {
        // Identidad, no solo id: tras descargar y recargar el chunk el índice tiene otro objeto con el mismo id.
        // El acceso también se repite: el dueño pudo pasar a PRIVATE o quitar la confianza con el menú abierto.
        if (device.busy || index.byId(device.id).orElse(null) != device || !access.test(player, device)) {
            lang.send(player, "menu.device.gone");
            close();
            return true;
        }
        return false;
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
        setItem(base, skin.button(new ItemBuilder(Material.COMPARATOR).setName(lang.component("menu.device.state",
                "state", lang.raw("state." + device.state.name()))).build()));
        setItem(base + 2, skin.button(new ItemBuilder(Material.PLAYER_HEAD).setName(lang.component(
                "menu.device.owner", "owner", nameOf(device.owner))).build()));
        List<Component> info = new java.util.ArrayList<>(List.of(
                lang.component("menu.device.info_type", "type", UtilitiesItems.typeName(lang, device.type.id())),
                lang.component("menu.device.info_tier", "tier", device.type.tier()),
                lang.component("menu.device.info_pos", "world", device.pos.world(), "x", device.pos.x(),
                        "y", device.pos.y(), "z", device.pos.z())));
        if (device.inventory.size() > MAX_VIEW) {
            info.add(lang.component("menu.device.truncated", "size", device.inventory.size(), "shown", MAX_VIEW));
        }
        setItem(base + 4, skin.button(new ItemBuilder(Material.BOOK).setName(lang.component("menu.device.info"))
                .setLore(info).build()));
        if (AccessMenu.canChange(player, device)) {
            setItem(base + 8, skin.button(new ItemBuilder(Material.LEVER).setName(lang.component("menu.device.access",
                    "access", lang.raw("access." + String.valueOf(device.access).toLowerCase(java.util.Locale.ROOT))))
                    .setLore(lang.component("menu.device.access_hint")).build()));
        }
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
