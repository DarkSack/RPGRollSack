package com.sack.rpgroll.traders.stall;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
import com.sack.rpgroll.traders.stall.Shops.Shop;
import com.sack.rpgroll.traders.storage.TradeStore;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Los puestos de jugador: un bloque, la tienda de Economy que enseña y el comerciante que la atiende, que está mientras estén
 * el bloque y la tienda. Solo en el hilo principal.
 */
public final class StallService {

    private record Spot(String world, int x, int y, int z) {
    }

    /** El comerciante de un puesto, con quién y con qué nombre salió: si algo cambia, se rehace. */
    private record Keeper(UUID instance, String trader, String name) {
    }

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST,
            BlockFace.UP, BlockFace.DOWN);

    private final Supplier<StallSettings> settings;
    private final Supplier<Shops> shops;
    private final TradeStore store;
    private final TraderRegistry registry;
    private final TraderSpawnService spawns;
    private final PlacedBlocks blocks;
    private final BiPredicate<Player, ItemRef> carries;
    private final Function<String, World> worlds;

    private final Map<Spot, Stall> stalls = new LinkedHashMap<>();
    /** Por id de puesto. */
    private final Map<UUID, Keeper> keepers = new HashMap<>();

    /** @param carries ¿lleva encima ese objeto? */
    public StallService(Supplier<StallSettings> settings, Supplier<Shops> shops, TradeStore store, TraderRegistry registry,
                        TraderSpawnService spawns, PlacedBlocks blocks, BiPredicate<Player, ItemRef> carries,
                        Function<String, World> worlds) {
        this.settings = settings;
        this.shops = shops;
        this.store = store;
        this.registry = registry;
        this.spawns = spawns;
        this.blocks = blocks;
        this.carries = carries;
        this.worlds = worlds;
    }

    /** Los guardados. Sus comerciantes salen en el primer {@link #tick}. */
    public void load() {
        store.allStalls().forEach(s -> stalls.put(spot(s), s));
    }

    private static Spot spot(Stall s) {
        return new Spot(s.world(), s.x(), s.y(), s.z());
    }

    /** Por qué no puede poner otro, como clave de idioma; vacío = puede. */
    public Optional<String> refuse(Player player) {
        ItemRef license = settings.get().license();
        if (!shops.get().ready() || keeper().isEmpty()) {
            return Optional.of("stall.unavailable");
        }
        if (license != null && !carries.test(player, license)) {
            return Optional.of("stall.no_license");
        }
        long has = stalls.values().stream().filter(s -> s.owner().equals(player.getUniqueId())).count();
        return has >= max() ? Optional.of("stall.too_many") : Optional.empty();
    }

    /** Cuántos puede tener cada jugador. */
    public int max() {
        return settings.get().maxPerPlayer();
    }

    private Optional<TraderDef> keeper() {
        return registry.trader(settings.get().trader());
    }

    /** @param yaw hacia dónde mira quien lo pone: el comerciante le mirará a él */
    public Stall place(Player owner, Block b, float yaw) {
        at(b).ifPresent(this::remove);
        Stall s = new Stall(UUID.randomUUID(), owner.getUniqueId(), null, b.getWorld().getName(), b.getX(), b.getY(), b.getZ(),
                Math.floorMod(Math.round(yaw / 90) + 2, 4) * 90);
        save(s);
        return s;
    }

    private void save(Stall s) {
        stalls.put(spot(s), s);
        store.saveStall(s);
    }

    /** Falso si el puesto ya no está o la tienda no es de su dueño. */
    public boolean choose(Stall stall, UUID shop) {
        Stall now = now(stall).orElse(null);
        if (now == null || shops.get().shop(shop).filter(s -> s.owner().equals(now.owner())).isEmpty()) {
            return false;
        }
        Stall chosen = now.with(shop);
        save(chosen);
        World w = worlds.apply(chosen.world());
        if (w != null) {
            attend(chosen, w);
        }
        return true;
    }

    public Shops shops() {
        return shops.get();
    }

    /** Ese mismo puesto como está ahora; vacío si ya no está. */
    public Optional<Stall> now(Stall stall) {
        return Optional.ofNullable(stalls.get(spot(stall))).filter(s -> s.id().equals(stall.id()));
    }

    /** Lo quita del mundo. @return el objeto propio que era; vacío si ya no estaba o tiene puesto el cofre */
    public Optional<String> pickUp(Stall stall) {
        World w = worlds.apply(stall.world());
        if (w == null || now(stall).filter(s -> s.chest() == null).isEmpty()) {
            return Optional.empty();
        }
        Block b = w.getBlockAt(stall.x(), stall.y(), stall.z());
        remove(stall);
        Optional<String> item = blocks.at(b); // vacío si el bloque ya no era el puesto
        if (item.isPresent()) {
            blocks.remove(b);
            b.setType(Material.AIR);
        }
        return item;
    }

    public List<Stall> all() {
        return List.copyOf(stalls.values());
    }

    /** Por qué no puede poner ahí un cofre comercial, como clave de idioma; vacío = puede. */
    public Optional<String> refuseChest(Player player, Block b) {
        List<Stall> own = SIDES.stream().flatMap(side -> beside(b, side).stream())
                .filter(s -> s.owner().equals(player.getUniqueId())).toList();
        if (own.isEmpty()) {
            return Optional.of("stall.chest_where");
        }
        return own.stream().allMatch(s -> s.chest() != null) ? Optional.of("stall.chest_taken") : Optional.empty();
    }

    /** El de su primer puesto pegado a {@code b} que no tenga. */
    public void placeChest(Player player, Block b) {
        for (BlockFace side : SIDES) {
            Stall s = beside(b, side).orElse(null);
            if (s != null && s.chest() == null && s.owner().equals(player.getUniqueId())) {
                save(s.with(side));
                return;
            }
        }
    }

    public void removeChest(Stall stall) {
        now(stall).ifPresent(s -> save(s.with((BlockFace) null)));
    }

    /** El puesto del que {@code b} es el cofre. */
    public Optional<Stall> ofChest(Block b) {
        return SIDES.stream().flatMap(side -> beside(b, side).filter(s -> s.chest() == side).stream()).findFirst();
    }

    /** El puesto que tendría {@code b} en ese lado. */
    private Optional<Stall> beside(Block b, BlockFace side) {
        return Optional.ofNullable(stalls.get(new Spot(b.getWorld().getName(), b.getX() - side.getModX(),
                b.getY() - side.getModY(), b.getZ() - side.getModZ())));
    }

    /** La tienda de Economy se queda como está. */
    public void remove(Stall stall) {
        stalls.remove(spot(stall));
        dismiss(stall);
        store.deleteStall(stall.id());
    }

    private void dismiss(Stall s) {
        Keeper k = keepers.remove(s.id());
        if (k != null) {
            spawns.despawn(k.instance());
        }
    }

    public Optional<Stall> at(Block b) {
        return Optional.ofNullable(stalls.get(new Spot(b.getWorld().getName(), b.getX(), b.getY(), b.getZ())));
    }

    /** El puesto que atiende ese comerciante. */
    public Optional<Stall> ofInstance(UUID instance) {
        return stalls.values().stream().filter(s -> {
            Keeper k = keepers.get(s.id());
            return k != null && k.instance().equals(instance);
        }).findFirst();
    }

    /** Cada segundo, donde hay alguien cerca: se va lo que ya no tiene bloque y cada comerciante queda como su tienda. */
    public void tick() {
        for (Stall s : List.copyOf(stalls.values())) {
            World w = worlds.apply(s.world());
            if (w == null || !w.isChunkLoaded(s.x() >> 4, s.z() >> 4)) {
                continue;
            }
            if (blocks.at(w.getBlockAt(s.x(), s.y(), s.z())).isEmpty()) {
                remove(s); // WorldEdit y parecidos no avisan
            } else {
                attend(s, w);
            }
        }
    }

    private void attend(Stall s, World w) {
        Shop shop = s.shop() == null ? null : shops.get().shop(s.shop()).orElse(null);
        if (shop == null && s.shop() != null && shops.get().ready()) {
            save(s.with((UUID) null)); // se borró; sin Economy no se sabe, y se guarda lo elegido
        }
        TraderDef trader = keeper().orElse(null);
        Keeper k = keepers.get(s.id());
        if (shop == null || trader == null) {
            dismiss(s);
        } else if (k == null || !spawns.permanent(k.instance()) || !k.trader().equals(trader.id())
                || !k.name().equals(shop.name())) {
            dismiss(s);
            spawns.stand(trader, spotFor(s, w), shop.name())
                    .ifPresent(i -> keepers.put(s.id(), new Keeper(i.id(), trader.id(), shop.name())));
        }
    }

    /** Detrás del bloque, de cara a quien lo puso; si ahí no hay suelo o no cabe, encima. */
    private static Location spotFor(Stall s, World w) {
        int quarter = Math.round(s.yaw() / 90); // 0 sur, 1 oeste, 2 norte, 3 este
        int x = s.x() + (quarter == 1 ? 1 : quarter == 3 ? -1 : 0);
        int z = s.z() + (quarter == 0 ? -1 : quarter == 2 ? 1 : 0);
        boolean behind = !w.getBlockAt(x, s.y() - 1, z).isPassable() && free(w, x, s.y(), z) && free(w, x, s.y() + 1, z);
        return behind ? new Location(w, x + 0.5, s.y(), z + 0.5, s.yaw(), 0)
                : new Location(w, s.x() + 0.5, s.y() + 1, s.z() + 0.5, s.yaw(), 0);
    }

    private static boolean free(World w, int x, int y, int z) {
        Block b = w.getBlockAt(x, y, z);
        return b.isPassable() && !b.isLiquid();
    }
}
