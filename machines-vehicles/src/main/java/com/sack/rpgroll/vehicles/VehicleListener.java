package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.vehicles.def.Catalog;
import com.sack.rpgroll.vehicles.def.SlotType;
import com.sack.rpgroll.vehicles.def.VehicleDef;
import com.sack.rpgroll.vehicles.drive.Mover;
import com.sack.rpgroll.vehicles.drive.Rails;
import com.sack.rpgroll.vehicles.gui.Menus;
import com.sack.rpgroll.vehicles.gui.PanelMenu;
import com.sack.rpgroll.vehicles.vehicle.Autopilot;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.vehicles.vehicle.VehicleBody;
import com.sack.rpgroll.vehicles.vehicle.VehicleItems;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Colocar, montar, abrir el panel y recoger; y los chunks que van y vienen. */
final class VehicleListener implements Listener {
    private final Plugin plugin;
    private final VehicleService service;
    private final VehicleItems items;
    private final Catalog catalog;
    private final Menus menus;
    private final LangManager lang;
    private final int perPlayer, perChunk;
    private final Set<String> disabledWorlds;

    VehicleListener(Plugin plugin, VehicleService service, VehicleItems items, Catalog catalog, Menus menus, LangManager lang,
            int perPlayer, int perChunk, Set<String> disabledWorlds) {
        this.plugin = plugin;
        this.service = service;
        this.items = items;
        this.catalog = catalog;
        this.menus = menus;
        this.lang = lang;
        this.perPlayer = perPlayer;
        this.perChunk = perChunk;
        this.disabledWorlds = disabledWorlds;
    }

    // --- Colocar ---

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() == null) return;
        ItemStack hand = e.getItem();
        VehicleDef def = items.vehicleOf(hand);
        UUID id = def == null ? null : VehicleItems.vehicleId(hand);
        if (id == null || e.useItemInHand() == org.bukkit.event.Event.Result.DENY) return;
        Player p = e.getPlayer();
        Block on = e.getClickedBlock();
        if (on.getType().isInteractable() && !p.isSneaking()) return; // abre su puerta o su cofre
        e.setCancelled(true);
        if (service.ridden(p) != null) return;
        Vehicle v = service.byId(id);
        String no = refuse(p, v, id, def);
        if (no != null) {
            lang.send(p, no, "world", v == null ? "" : v.world, "x", v == null ? 0 : (int) v.x, "y", v == null ? 0 : (int) v.y, "z", v == null ? 0 : (int) v.z);
            return;
        }
        Location hit = e.getInteractionPoint() == null ? on.getLocation() : e.getInteractionPoint();
        Block floor = e.getBlockFace() == BlockFace.UP ? on : on.getRelative(e.getBlockFace()).getRelative(BlockFace.DOWN);
        // En el borde entre bloques y mirando recto: así el túnel sale de dos justos
        boolean odd = def.tunnelWidth() % 2 == 1; // un ancho impar se centra en el bloque
        double x = odd ? Math.floor(hit.getX()) + .5 : Math.round(hit.getX()), z = odd ? Math.floor(hit.getZ()) + .5 : Math.round(hit.getZ()), y = floor.getY() + 1;
        float yaw = Math.round(p.getYaw() / 90) * 90;
        World w = p.getWorld();
        if (v == null) {
            v = new Vehicle(id, def, p.getUniqueId(), catalog, Stacks.BUKKIT);
        }
        v.yaw = yaw;
        if (def.rails()) { // se clava la vía, no el suelo de encima
            v.x = Math.floor(hit.getX()) + .5;
            v.y = on.getY();
            v.z = Math.floor(hit.getZ()) + .5;
            Rails.Track t = on.getBlockData() instanceof org.bukkit.block.data.Rail ? Rails.under(w, v) : null;
            if (t == null) {
                lang.send(p, "place.rails");
                return;
            }
            x = (t.ax() + t.bx()) / 2;
            y = (t.ay() + t.by()) / 2;
            z = (t.az() + t.bz()) / 2;
            double ahead = -Math.sin(Math.toRadians(yaw)) * (t.bx() - t.ax()) + Math.cos(Math.toRadians(yaw)) * (t.bz() - t.az());
            yaw = (float) Math.toDegrees(Math.atan2(-(t.bx() - t.ax()) * (ahead < 0 ? -1 : 1), (t.bz() - t.az()) * (ahead < 0 ? -1 : 1)));
        } else if (!Mover.free(w, v, x, y, z)) {
            lang.send(p, "place.room");
            return;
        }
        if (crowded(w, x, z)) {
            lang.send(p, "place.limit_chunk");
            return;
        }
        if (!Protection.canPlace(p, cells(w, v.def, x, y, z), null)) { // sin el ítem: Utilities lo tomaría por un dispositivo suyo
            lang.send(p, "place.protected");
            return;
        }
        v.owner = p.getUniqueId();
        service.place(v, w, x, y, z, yaw);
        hand.subtract();
    }

    /** Por qué no puede colocarlo ahí; null si puede. */
    private String refuse(Player p, Vehicle v, UUID id, VehicleDef def) {
        if (v != null && v.world != null) return "place.out"; // el ítem es una copia
        if (v == null && service.known(id)) return "place.unknown";
        if (disabledWorlds.contains(p.getWorld().getName())) return "place.world";
        if (!p.hasPermission("rpgvehicles.use")) return "place.permission";
        if (!p.hasPermission("rpgutilities.tier." + def.tier())) return "place.tier";
        return !p.hasPermission("rpgvehicles.admin") && service.all().stream().filter(o -> o.world != null && o.owner.equals(p.getUniqueId())).count() >= limit(p) ? "place.limit_player" : null;
    }

    /** Si en el chunk de ese sitio ya no caben más. */
    private boolean crowded(World w, double x, double z) {
        int cx = (int) Math.floor(x) >> 4, cz = (int) Math.floor(z) >> 4;
        return service.all().stream().filter(o -> w.getName().equals(o.world) && (int) Math.floor(o.x) >> 4 == cx && (int) Math.floor(o.z) >> 4 == cz).count() >= perChunk;
    }

    private int limit(Player p) {
        return limit(p.getEffectivePermissions().stream().filter(a -> a.getValue()).map(a -> a.getPermission()), perPlayer);
    }

    /** El mayor de los {@code rpgvehicles.limit.<n>}; {@code missing} si no hay ninguno. Un {@code rpgvehicles.limit.*} no dice cuántos: no cuenta. */
    static int limit(java.util.stream.Stream<String> permissions, int missing) {
        return permissions.filter(s -> s.matches("rpgvehicles\\.limit\\.\\d{1,9}")).mapToInt(s -> Integer.parseInt(s.substring("rpgvehicles.limit.".length()))).max().orElse(missing);
    }

    private static List<Block> cells(World w, VehicleDef def, double x, double y, double z) {
        List<Block> out = new ArrayList<>();
        int r = (int) Math.ceil(Math.max(def.length(), def.width()) / 2);
        for (int dx = -r; dx < r; dx++) for (int dz = -r; dz < r; dz++) for (int dy = 0; dy < Math.ceil(def.height()); dy++) {
            out.add(w.getBlockAt((int) Math.floor(x) + dx, (int) y + dy, (int) Math.floor(z) + dz));
        }
        return out;
    }

    // --- Montar, panel y recoger ---

    @EventHandler
    public void onUse(PlayerInteractEntityEvent e) {
        Vehicle v = service.of(e.getRightClicked());
        if (v == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || service.ridden(p) == v) return;
        boolean mine = p.hasPermission("rpgvehicles.use") && menus.access().test(p, v);
        if (!p.isSneaking() && !v.def.seats().isEmpty() && (v.auto || !mine || v.body.pilot() != null) && rides(p, v, mine)) return;
        if (v.auto) return;
        if (!allowed(p, v)) return;
        if (mine && dye(p, v)) return;
        if (p.isSneaking()) {
            new PanelMenu(p, v, menus).open();
        } else if (v.hungBy != null) {
            lang.send(p, "drive.hanging");
        } else if (v.manned()) {
            lang.send(p, Autopilot.text(v, "driving"));
        } else if (v.body.pilot() == null) {
            v.body.root().addPassenger(p);
            lang.send(p, "drive.hint");
            if (v.view() != com.sack.rpgroll.vehicles.vehicle.ViewMode.FULL) lang.send(p, "drive.hint_view");
            v.hints().forEach(k -> lang.send(p, "drive.hint_" + k));
            if (v.def.horn() > 0) lang.send(p, "drive.hint_horn");
            if (v.pours()) lang.send(p, "drive.hint_pour");
            if (v.lifts()) lang.send(p, v.forks() ? "drive.hint_lift" : "drive.hint_hook");
            else if (v.armSlot() != null) lang.send(p, "arm." + v.armMode().key() + ".hint");
            if (v.module(SlotType.BOOST) != null) lang.send(p, "drive.hint_boost");
        } else if (v.body.pilot() != p) {
            lang.send(p, "drive.busy");
        }
    }

    /** Lo sienta de acompañante. Falso si no lo dejan; y si no queda sitio, se lo dice. */
    private boolean rides(Player p, Vehicle v, boolean mine) {
        boolean lets = switch (v.riders()) {
            case ALL -> p.hasPermission("rpgvehicles.ride");
            case TRUSTED -> mine;
            case NOBODY -> v.owner.equals(p.getUniqueId());
        };
        if (!lets) return false;
        lang.send(p, v.body.ride(p) ? "drive.riding" : "drive.full");
        return true;
    }

    /** Con un tinte en la mano, pinta la carrocería. */
    private boolean dye(Player p, Vehicle v) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        String name = hand.getType().name();
        if (v.def.paint() < 0 || !name.endsWith("_DYE")) return false;
        if (!v.paint(org.bukkit.DyeColor.valueOf(name.substring(0, name.length() - 4)))) return true;
        if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) hand.subtract();
        v.body.dress();
        service.changed(v);
        p.getWorld().playSound(p.getLocation(), org.bukkit.Sound.ITEM_DYE_USE, 1, 1);
        return true;
    }

    /** La bocina, con la tecla de soltar: aparta a los animales y a las criaturas, nunca a un jugador. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onHorn(org.bukkit.event.player.PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        Vehicle v = service.driven(p);
        if (v == null || v.def.horn() <= 0) return;
        e.setCancelled(true);
        if (p.getCooldown(HORN) > 0) return;
        p.setCooldown(HORN, 8);
        Location at = v.body.root().getLocation();
        for (float third : new float[] {1, 1.26f}) at.getWorld().playSound(at, org.bukkit.Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 2, (float) Math.min(2, v.def.horn() * third));
        for (Entity o : at.getWorld().getNearbyEntities(at, 10, 4, 10)) {
            if (!(o instanceof org.bukkit.entity.Mob m) || !m.hasAI() || m.isInsideVehicle() || !m.getPassengers().isEmpty()) continue;
            org.bukkit.util.Vector away = m.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() < .01) continue;
            m.getPathfinder().moveTo(m.getLocation().add(away.normalize().multiply(8)), 1.6);
        }
    }

    /** Un ítem que nadie lleva, para contar la espera de la bocina. */
    private static final NamespacedKey HORN = new NamespacedKey("rpgroll_vehicles", "horn");

    /** Un golpe agachado lo recoge: solo su dueño y sin nadie dentro. */
    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent e) {
        Vehicle v = service.of(e.getAttacked());
        if (v == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (v.auto || service.ridden(p) != null) return;
        if (!p.isSneaking()) {
            lang.send(p, "pickup.hint");
        } else if (!v.owner.equals(p.getUniqueId()) && !p.hasPermission("rpgvehicles.admin")) {
            lang.send(p, "pickup.owner");
        } else if (v.body.pilot() != null || !v.body.riders().isEmpty()) {
            lang.send(p, "drive.busy");
        } else if (v.manned()) {
            lang.send(p, Autopilot.text(v, "driving"));
        } else if (p.getInventory().firstEmpty() < 0) {
            lang.send(p, "menu.inventory_full");
        } else {
            service.pickUp(v); // primero la base: un corte ahora lo deja en forma de ítem, no en dos sitios
            p.getInventory().addItem(items.of(v));
            p.saveData();
        }
    }

    private boolean allowed(Player p, Vehicle v) {
        if (p.hasPermission("rpgvehicles.use") && menus.access().test(p, v)) return true;
        lang.send(p, "drive.denied");
        return false;
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        Player p = e.getPlayer();
        Vehicle v = service.driven(p);
        // Montar también mueve el brazo: ese no cuenta
        if (v != null && !v.platform() && p.getOpenInventory().getTopInventory().getType() == org.bukkit.event.inventory.InventoryType.CRAFTING
                && riding(p) > 5 && !service.arms().click(v)) {
            new PanelMenu(p, v, menus).open();
        }
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Vehicle v = service.ridden(e.getPlayer());
        if (v == null) return;
        e.setCancelled(true);
        if (service.driven(e.getPlayer()) == null) return;
        new PanelMenu(e.getPlayer(), v, menus).open();
    }

    /** Cada pulsación de saltar enciende o apaga la herramienta, o es una orden para el brazo. */
    @EventHandler
    public void onInput(PlayerInputEvent e) {
        if (!e.getInput().isJump() || e.getPlayer().getCurrentInput().isJump()) return;
        Vehicle v = service.driven(e.getPlayer());
        if (v == null || v.auto) return;
        SlotType tool = v.working(e.getPlayer().getYaw());
        if (tool != null && tool == v.armSlot()) service.arms().press(v);
        else service.toggleDrill(v, e.getPlayer());
    }

    private final java.util.Map<UUID, Integer> mounted = new java.util.HashMap<>();

    /** Ticks que lleva montado. */
    private int riding(Player p) {
        return Bukkit.getCurrentTick() - mounted.getOrDefault(p.getUniqueId(), 0);
    }

    @EventHandler
    public void onMount(org.bukkit.event.entity.EntityMountEvent e) {
        if (e.getEntity() instanceof Player p && service.of(e.getMount()) != null) mounted.put(p.getUniqueId(), Bukkit.getCurrentTick());
        Vehicle v = e.getEntity() instanceof Player ? service.of(e.getMount()) : null;
        if (v != null && v.platform()) hands((Player) e.getEntity()).addTransientModifier(STEADY);
        if (v != null) eyes((Player) e.getEntity()).addTransientModifier(new AttributeModifier(AWAY, v.def.length() * .7, AttributeModifier.Operation.ADD_NUMBER));
    }

    /** Sin los pies en el suelo se pica cinco veces más lento: en la plataforma, no. */
    private static final AttributeModifier STEADY = new AttributeModifier(new NamespacedKey("rpgroll_vehicles", "platform"), 4, AttributeModifier.Operation.ADD_SCALAR);

    /** En tercera persona, la cámara se aleja con el tamaño de la máquina: si no, queda dentro. */
    private static final NamespacedKey AWAY = new NamespacedKey("rpgroll_vehicles", "camera");

    private static AttributeInstance eyes(Player p) {
        AttributeInstance camera = p.getAttribute(Attribute.CAMERA_DISTANCE);
        camera.removeModifier(AWAY);
        return camera;
    }

    private static AttributeInstance hands(Player p) {
        AttributeInstance speed = p.getAttribute(Attribute.BLOCK_BREAK_SPEED);
        speed.removeModifier(STEADY.getKey());
        return speed;
    }

    /** Desde la cabina no se pica a mano; desde la plataforma, sí. */
    @EventHandler(ignoreCancelled = true)
    public void onDamageBlock(BlockDamageEvent e) {
        if (shut(e.getPlayer())) e.setCancelled(true);
    }

    private boolean shut(Player p) {
        Vehicle v = service.ridden(p);
        return v != null && !v.platform();
    }

    /** De lo alto se baja a pie firme. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDismount(org.bukkit.event.entity.EntityDismountEvent e) {
        if (e.getEntity() instanceof Player p) {
            hands(p);
            eyes(p);
        }
        Vehicle v = e.getEntity() instanceof Player ? service.of(e.getDismounted()) : null;
        if (v == null || !plugin.isEnabled()) return;
        Player p = (Player) e.getEntity();
        if (!v.def.seats().isEmpty()) {
            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline() && !p.isDead() && p.getVehicle() == null) service.beside(p, v); });
            return;
        }
        if (v.def.seat() + v.raised < 3) return;
        double high = v.def.seat() + v.raised;
        Location was = p.getLocation();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || p.isDead() || p.getVehicle() != null) return;
            Location now = p.getLocation();
            // Si está lejos es que se bajó teletransportándose: no se le trae de vuelta
            if (now.getWorld() == was.getWorld() && now.distanceSquared(was) < 25) service.stepOff(p, v, high);
        });
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!(e instanceof MachineBreakEvent) && shut(e.getPlayer())) e.setCancelled(true);
    }

    /** El blindaje protege a quien va dentro. */
    @EventHandler(ignoreCancelled = true)
    public void onHurt(org.bukkit.event.entity.EntityDamageEvent e) {
        Vehicle v = e.getEntity() instanceof Player p ? service.ridden(p) : null;
        double armor = v == null ? 0 : Math.min(.8, v.stats().sum("armor"));
        if (armor > 0) e.setDamage(e.getDamage() * (1 - armor));
    }

    // --- El piloto se va ---

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Vehicle v = service.ridden(e.getPlayer());
        if (v != null) {
            e.getPlayer().leaveVehicle();
            service.stepOff(e.getPlayer(), v, v.def.seat() + v.raised);
        }
        mounted.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (service.ridden(e.getPlayer()) != null) e.getPlayer().leaveVehicle();
    }

    /** Paper guarda al jugador montado junto con su montura: tras un corte vuelve con una raíz que ya no es de nadie. */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Entity root = e.getPlayer().getVehicle();
        if (root == null || !root.getPersistentDataContainer().has(VehicleBody.TAG, PersistentDataType.STRING) || service.of(root) != null) return;
        for (Entity p : List.copyOf(root.getPassengers())) {
            root.removePassenger(p);
            if (!(p instanceof Player)) p.remove();
        }
        root.remove();
    }

    // --- Chunks ---

    @EventHandler
    public void onLoad(ChunkLoadEvent e) {
        Chunk c = e.getChunk();
        if (e.isNewChunk() || !service.unsettled(c)) return;
        Bukkit.getScheduler().runTask(plugin, () -> { // romper bloques durante la carga no es seguro
            if (c.getWorld().isChunkLoaded(c.getX(), c.getZ())) service.settle(c.getWorld().getChunkAt(c.getX(), c.getZ()));
        });
    }

    @EventHandler
    public void onUnload(ChunkUnloadEvent e) {
        service.unload(e.getChunk());
    }
}
