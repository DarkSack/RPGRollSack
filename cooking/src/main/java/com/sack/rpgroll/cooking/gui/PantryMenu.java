package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import com.sack.rpgroll.cooking.station.StationState;
import com.sack.rpgroll.gui.listener.GUIListener;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Una despensa. Un clic en la mochila guarda esa pila y un clic en la balda la saca. */
public final class PantryMenu extends CookingMenu implements StationService.Viewer {

    static final String ID = "pantry";
    static final int SHELVES = 27;
    static final int ACCESS = 27;
    static final int TRUST = 29;
    static final int KITCHEN = 31;
    static final int RESTAURANT = 33;
    static final int CLOSE = 35;

    private final Station pantry;
    /** La revisión pintada: es la que vio quien pulsa. */
    private long revision;

    public PantryMenu(Player player, CookingServices s, Station pantry) {
        super(player, s, ID, s.name(ItemRef.own(StationKind.PANTRY.id())), 4);
        this.pantry = pantry;
    }

    @Override
    public void open() {
        super.open();
        s.stations().watch(pantry, player, this);
    }

    @Override
    public void build() {
        clear();
        StationState<ItemStack> state = pantry.state();
        revision = state.revision();
        for (int i = 0; i < SHELVES; i++) {
            setItem(i, state.outputs().get(i) == null ? null : state.outputs().get(i).clone());
        }
        setItem(ACCESS, MenuIcons.icon(switch (state.access()) {
            case OWNER -> Material.IRON_DOOR;
            case TRUSTED -> Material.OAK_DOOR;
            case PUBLIC -> Material.OAK_FENCE_GATE;
        }, text("pantry.access", "access", state.access()), List.of(text(s.stations().owns(player, pantry) ? "general.change" : "pantry.only_owner"))));
        button(TRUST, Material.PLAYER_HEAD, "pantry.trust", text("pantry.trust_about"));
        button(KITCHEN, Material.CAMPFIRE, "hub.kitchen", text("hub.kitchen_about"));
        button(RESTAURANT, Material.BELL, "restaurant.button", text("restaurant.button_about"));
        button(CLOSE, Material.BARRIER, "general.close", text("pantry.about"));
    }

    private boolean denied() {
        if (s.stations().allowed(player, pantry)) {
            return false;
        }
        close();
        s.lang().send(player, "station.denied");
        return true;
    }

    @Override
    void clicked(int slot) {
        if (denied()) {
            return;
        }
        if (slot >= 0 && slot < SHELVES) {
            if (pantry.state().outputs().get(slot) != null && !s.stations().take(player, pantry, slot, revision)) {
                s.lang().send(player, "station.no_room");
            }
        } else if (slot == ACCESS) {
            StationState.Access[] all = StationState.Access.values();
            if (!s.stations().access(player, pantry, all[(pantry.state().access().ordinal() + 1) % all.length])) {
                s.lang().send(player, "pantry.only_owner");
            }
        } else if (slot == TRUST) {
            new TrustMenu(player, s, pantry).open();
        } else if (slot == KITCHEN) {
            new KitchenMenu(player, s, pantry).open();
        } else if (slot == RESTAURANT) {
            new RestaurantMenu(player, s, pantry).open();
        } else if (slot == CLOSE) {
            close();
        }
    }

    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        ItemStack item = player.getInventory().getItem(event.getSlot());
        if (event.getClick() != ClickType.LEFT || item == null || item.isEmpty() || denied()) {
            return;
        }
        if (!s.stations().keeps(item)) {
            s.lang().send(player, "pantry.only_kitchen");
        } else if (!s.stations().store(player, pantry, event.getSlot())) {
            s.lang().send(player, "pantry.full");
        }
    }

    @Override
    public void changed() {
        if (GUIListener.getActiveGUI(player) == this) {
            build();
        } else {
            s.stations().unwatch(pantry, player);
        }
    }

    @Override
    public void gone() {
        if (GUIListener.getActiveGUI(player) == this) {
            close();
        }
    }
}
