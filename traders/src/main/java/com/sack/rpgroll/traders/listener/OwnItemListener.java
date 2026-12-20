package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.traders.gui.CatalogMenu;
import com.sack.rpgroll.traders.gui.ContractMenu;
import com.sack.rpgroll.traders.gui.MenuIcons;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.OwnItemDef.Loot;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.OwnKind;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Clic derecho con un objeto propio: abrir la bolsa, orientar el mapa, o ver el catálogo o el encargo. */
public final class OwnItemListener implements Listener {

    private static final Set<OwnKind> USED = Set.of(OwnKind.BAG, OwnKind.COMPASS, OwnKind.CATALOG);

    private final TradersServices s;
    private final RandomGenerator random;

    public OwnItemListener(TradersServices s, RandomGenerator random) {
        this.s = s;
        this.random = random;
    }

    // Sin ignoreCancelled: un clic al aire llega siempre como cancelado. Lo prohibido se ve en useItemInHand.
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null || !event.getAction().isRightClick() || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Optional<String> contract = OwnItems.contract(item);
        OwnItemDef def = s.own().of(item).filter(d -> USED.contains(d.kind())).orElse(null);
        // Abrir un cofre con el objeto en la mano es abrir el cofre.
        if (contract.isEmpty() && def == null
                || event.getClickedBlock() != null && event.getClickedBlock().getState(false) instanceof InventoryHolder) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (contract.isPresent()) {
            contract(player, contract.get());
            return;
        }
        switch (def.kind()) {
            case BAG -> bag(event, def);
            case COMPASS -> compass(event, def);
            default -> new CatalogMenu(player, s, 0).open();
        }
    }

    private void contract(Player player, String id) {
        if (s.contracts().active(player.getUniqueId()).stream().anyMatch(a -> a.contract().id().equals(id))) {
            new ContractMenu(player, s, id, null, null).open();
        } else {
            OwnItems.takePapers(player.getInventory(), id);
            s.lang().send(player, "item.paper_closed");
        }
    }

    private void bag(PlayerInteractEvent event, OwnItemDef def) {
        List<Loot> loot = def.loot().stream().filter(l -> s.items().create(l.item(), 1).isPresent()).toList();
        if (loot.isEmpty()) {
            s.lang().send(event.getPlayer(), "item.bag_empty");
            return;
        }
        List<ItemStack> prizes = new ArrayList<>();
        for (int i = 0; i < def.rolls(); i++) {
            Loot l = pick(loot);
            s.items().stacks(l.item(), random.nextInt(l.min(), l.max() + 1)).ifPresent(prizes::addAll);
        }
        spend(event);
        give(event.getPlayer(), prizes, "bolsa " + def.id());
    }

    private Loot pick(List<Loot> loot) {
        int at = random.nextInt(loot.stream().mapToInt(Loot::weight).sum());
        for (Loot l : loot) {
            at -= l.weight();
            if (at < 0) {
                return l;
            }
        }
        throw new IllegalStateException();
    }

    private void compass(PlayerInteractEvent event, OwnItemDef def) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        // Uno de antes de cambiar el material en items.yml puede no ser una brújula.
        if (!(item.getItemMeta() instanceof CompassMeta now) || now.hasLodestone()) {
            return;
        }
        TraderInstance to = s.spawns().nearest(player.getLocation(), def.rarities()).orElse(null);
        if (to == null) {
            s.lang().send(player, "item.map_none");
            return;
        }
        ItemStack marked = item.clone();
        marked.setAmount(1);
        CompassMeta meta = (CompassMeta) marked.getItemMeta();
        meta.setLodestone(new Location(player.getWorld(), to.x(), to.y(), to.z()));
        meta.setLodestoneTracked(false);
        List<Component> lore = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
        lore.add(MenuIcons.plain(s.lang().component("item.map_trader", "trader",
                s.registry().trader(to.traderId()).map(TraderDef::displayName).orElse(to.traderId()))));
        lore.add(MenuIcons.plain(s.lang().component("item.map_left", "time",
                MenuIcons.until(Instant.ofEpochMilli(to.expiresAt())))));
        meta.lore(lore);
        marked.setItemMeta(meta);
        spend(event);
        give(player, List.of(marked), "mapa " + def.id());
    }

    /** Antes de dar nada: el hueco que deja también cuenta. */
    private static void spend(PlayerInteractEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            ItemStack item = event.getItem();
            item.setAmount(item.getAmount() - 1);
            event.getPlayer().getInventory().setItem(event.getHand(), item);
        }
    }

    private void give(Player player, List<ItemStack> stacks, String reason) {
        List<ItemStack> left = new PlayerTradeInventory(player, s.matcher()).give(stacks);
        if (!left.isEmpty()) {
            s.mailbox().post(player.getUniqueId(), left, null, 0, reason);
            s.lang().send(player, "outcome.mailed");
        }
    }
}
