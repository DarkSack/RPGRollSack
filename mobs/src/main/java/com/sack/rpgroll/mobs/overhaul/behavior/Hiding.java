package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Criaturas escondidas, según su {@link HideSettings}. Sin {@code reveal} solo se disimula mientras no tiene
 * objetivo. Con {@code reveal} espera quieta ({@code Mob#setAware(false)}: sin metas ni sentidos, pero con
 * gravedad y desaparición natural) hasta que alguien se acerca, la golpea o la toca.
 * <p>
 * El servidor guarda ese estado con la criatura, así que lo que se le cambió va apuntado en ella y
 * {@link #recover} lo deshace al descargar el chunk, al cargarlo, en el reload y al apagar.
 */
public final class Hiding implements Listener, Runnable {

    /** Lanza las habilidades de {@link MobTrigger#HIDE} y {@link MobTrigger#REVEAL}. */
    public interface Triggers {
        void run(MobTrigger trigger, LivingEntity entity, VariantDefinition variant, LivingEntity target);
    }

    static final NamespacedKey HIDDEN = new NamespacedKey("rpgroll-mobs", "hidden");
    private static final byte AWARE = 1;
    private static final byte SOUND = 2;
    /** La busca ella, no se defiende. */
    private static final Set<EntityTargetEvent.TargetReason> LOOKING = EnumSet.of(
            EntityTargetEvent.TargetReason.CLOSEST_PLAYER, EntityTargetEvent.TargetReason.CLOSEST_ENTITY);
    /** Por debajo, está parada: a medio paso conservaría el impulso y se deslizaría ya disfrazada. */
    private static final double STILL_SPEED_SQUARED = 1e-4;

    private final VariantRuntime runtime;
    private final Function<VariantDefinition, HideSettings> settings;
    private final LongSupplier clock;
    private final Map<UUID, Block> hidden = new HashMap<>();
    private final Map<UUID, List<BlockDisplay>> covers = new HashMap<>();
    private final Map<UUID, Long> busySince = new HashMap<>();
    private final Map<UUID, Long> leavingUntil = new HashMap<>();
    private final Map<UUID, Long> settlingUntil = new HashMap<>();
    private final Map<List<String>, Set<Material>> blocks = new HashMap<>();
    private Triggers triggers = (trigger, entity, variant, target) -> {
    };
    private boolean aligning;

    Hiding(VariantRuntime runtime, Function<VariantDefinition, HideSettings> settings, LongSupplier clock) {
        this.runtime = runtime;
        this.settings = settings;
        this.clock = clock;
    }

    public void triggers(Triggers triggers) {
        this.triggers = triggers;
    }

    /** En emboscada ahora mismo. */
    public boolean hidden(LivingEntity entity) {
        return hidden.containsKey(entity.getUniqueId());
    }

    /** Mientras la centra en su bloque: ese movimiento es nuestro. */
    public boolean aligning() {
        return aligning;
    }

    /** Las etiquetas de bloques pueden cambiar con un reload. */
    void clearCache() {
        blocks.clear();
    }

    // ============ Esconderse ============

    /** Pasada del ticker (cada 10 ticks, con un jugador cerca). */
    public void tick(LivingEntity entity, VariantDefinition variant) {

        HideSettings hide = settings.apply(variant);
        if (hide == null || !(entity instanceof Mob mob)) {
            return;
        }

        if (hide.reveal() == null) {
            if (disguised(mob, hide)) {
                disguise(mob, hide);
            }
            return;
        }

        if (!hidden(mob) && ready(mob, hide)) {
            hide(mob, variant, hide);
        }
        if (hidden(mob)) {
            disguise(mob, hide);
        }
    }

    /** Sin emboscada: escondida mientras no persigue a nadie. */
    private boolean disguised(Mob mob, HideSettings hide) {
        return mob.getTarget() == null && onItsBlock(mob, hide);
    }

    private boolean ready(Mob mob, HideSettings hide) {

        UUID id = mob.getUniqueId();
        if (mob.getTarget() != null) {
            busySince.put(id, clock.getAsLong());
            return false;
        }
        Long busy = busySince.get(id);
        if (busy != null && (hide.returnAfter() <= 0 || clock.getAsLong() - busy < hide.returnAfter() * 1000)) {
            return false;
        }

        Vector velocity = mob.getVelocity();
        return mob.isAware() && mob.isOnGround() && !mob.isLeashed() && mob.getFireTicks() <= 0
                && velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ() < STILL_SPEED_SQUARED
                && inPlace(mob, hide) && !hidden.containsValue(mob.getLocation().getBlock())
                && prey(mob, hide.reveal()) == null;
    }

    /** Lo que tiene que seguir siendo cierto mientras espera. */
    private boolean inPlace(Mob mob, HideSettings hide) {
        return onItsBlock(mob, hide) && (hide.inWater() || !mob.isInWater())
                && (!hide.needsModel() || runtime.modeled().contains(mob.getUniqueId()))
                && !mob.isInsideVehicle() && mob.getPassengers().isEmpty();
    }

    private void hide(Mob mob, VariantDefinition variant, HideSettings hide) {

        byte changed = 0;
        if (hide.still()) {
            mob.setAware(false);
            changed |= AWARE;
        }
        if (hide.silent() && !mob.isSilent()) {
            mob.setSilent(true);
            changed |= SOUND;
        }
        mob.getPersistentDataContainer().set(HIDDEN, PersistentDataType.BYTE, changed);
        hidden.put(mob.getUniqueId(), mob.getLocation().getBlock());
        leavingUntil.remove(mob.getUniqueId());

        if (hide.alignToBlock()) {
            align(mob);
        }
        cover(mob, hide.disguise());
        triggers.run(MobTrigger.HIDE, mob, variant, null);
    }

    /** Bloques de verdad, uno sobre otro: cada jugador los ve con su paquete. No se guardan con el chunk. */
    private void cover(Mob mob, List<String> blocks) {
        Location at = mob.getLocation();
        List<BlockDisplay> cover = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            BlockData block = YamlTrait.block(blocks.get(i));
            if (block != null) {
                cover.add(at.getWorld().spawn(
                        new Location(at.getWorld(), at.getX() - 0.5, at.getY() + i, at.getZ() - 0.5),
                        BlockDisplay.class, display -> {
                            display.setBlock(block);
                            display.setPersistent(false);
                        }));
            }
        }
        covers.put(mob.getUniqueId(), cover);
    }

    /** Ya no está escondida: ni ella ni sus bloques. */
    private void uncover(UUID id) {
        hidden.remove(id);
        List<BlockDisplay> cover = covers.remove(id);
        if (cover != null) {
            cover.forEach(BlockDisplay::remove);
        }
    }

    private void align(Mob mob) {
        Location at = mob.getLocation();
        float yaw = Math.round(at.getYaw() / 90) * 90f;
        aligning = true;
        try {
            mob.teleport(new Location(at.getWorld(), at.getBlockX() + 0.5, at.getY(), at.getBlockZ() + 0.5, yaw, 0));
            mob.setBodyYaw(yaw);
        } finally {
            aligning = false;
        }
    }

    /** Lo que se ve mientras está escondida: invisibilidad corta, si la pide, y la pista. */
    private void disguise(Mob mob, HideSettings hide) {

        if (hide.invisibleSeconds() > 0) {
            // Al salir deja de renovarse y se apaga sola.
            mob.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                    (int) (hide.invisibleSeconds() * 20), 0, true, false));
        }

        Particle particle = hide.particle();
        if (particle == null || !hintDue(mob.getTicksLived(), hide.particleEverySeconds())) {
            return;
        }
        boolean ofBlock = particle.getDataType() == BlockData.class;
        if (ofBlock ? hide.particleBlock() == null : particle.getDataType() != Void.class) {
            return;
        }
        Location at = mob.getLocation().add(0, hide.particleHeight(), 0);
        double spread = hide.particleSpread();
        for (Player player : mob.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(at) > hide.particleDistance() * hide.particleDistance()) {
                continue;
            }
            if (ofBlock) {
                player.spawnParticle(particle, at, hide.particleCount(), spread, 0.05, spread,
                        hide.particleBlock().createBlockData());
            } else {
                player.spawnParticle(particle, at, hide.particleCount(), spread, 0.1, spread, 0);
            }
        }
    }

    /** El ticker pasa cada 10 ticks: solo una pasada de cada periodo cae en la ventana. */
    static boolean hintDue(int ticksLived, double everySeconds) {
        int period = (int) (everySeconds * 20);
        return period <= 10 || ticksLived % period < 10;
    }

    // ============ Esperar y salir ============

    /** Cada 2 ticks, solo las escondidas: a los 10 del ticker, alguien corriendo avanza casi 3 bloques. */
    @Override
    public void run() {

        for (UUID id : List.copyOf(hidden.keySet())) {

            if (!(Bukkit.getEntity(id) instanceof Mob mob) || mob.isDead()) {
                uncover(id);
                continue;
            }

            HideSettings hide = runtime.variantOf(mob).map(settings).orElse(null);
            if (hide == null || hide.reveal() == null) {
                recover(mob);
            } else if (!inPlace(mob, hide) || !mob.getLocation().getBlock().equals(hidden.get(id))) {
                reveal(mob, null);
            } else {
                Player prey = prey(mob, hide.reveal());
                if (prey != null) {
                    reveal(mob, prey);
                }
            }
        }
    }

    /** El jugador más cercano que la haría salir, o {@code null}. */
    private static Player prey(Mob mob, HideSettings.Reveal reveal) {

        Player nearest = null;
        double best = Double.MAX_VALUE;
        Location at = mob.getLocation();

        for (Player player : mob.getWorld().getPlayers()) {
            double reach = player.isSneaking() ? reveal.sneakingDistance() : reveal.distance();
            double distance = player.getLocation().distanceSquared(at);
            if (distance <= reach * reach && distance < best && attackable(player)
                    && (!reveal.lineOfSight() || mob.hasLineOfSight(player))) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private static boolean attackable(LivingEntity target) {
        return !target.isDead() && (!(target instanceof Player player)
                || player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    /** Sale de la emboscada, y contra {@code cause} si la hay. Sin efecto si no estaba escondida. */
    public void reveal(LivingEntity entity, LivingEntity cause) {

        if (!hidden(entity)) {
            return;
        }

        UUID id = entity.getUniqueId();
        recover(entity);
        busySince.put(id, clock.getAsLong());

        runtime.variantOf(entity).ifPresent(variant -> {
            HideSettings hide = settings.apply(variant);
            if (hide == null || hide.reveal() == null) {
                return;
            }
            HideSettings.Reveal reveal = hide.reveal();
            if (reveal.animation() != null) {
                leavingUntil.put(id, clock.getAsLong() + (long) (reveal.animationSeconds() * 1000));
            }
            if (cause != null && reveal.attack() && attackable(cause) && entity instanceof Mob mob) {
                mob.setTarget(cause);
            }
            triggers.run(MobTrigger.REVEAL, entity, variant, cause);
        });
    }

    /** Entra al mundo, o se revisa tras un reload: despierta y con un margen para esconderse antes de cazar. */
    public void enter(LivingEntity entity) {
        recover(entity);
        runtime.variantOf(entity).map(settings).filter(hide -> hide.reveal() != null && hide.settleSeconds() > 0)
                .ifPresent(hide -> settlingUntil.put(entity.getUniqueId(),
                        clock.getAsLong() + (long) (hide.settleSeconds() * 1000)));
    }

    /** Deshace lo que se le cambió al esconderla, y solo eso. */
    public void recover(LivingEntity entity) {

        uncover(entity.getUniqueId());
        Byte changed = entity.getPersistentDataContainer().get(HIDDEN, PersistentDataType.BYTE);
        if (changed == null) {
            return;
        }
        entity.getPersistentDataContainer().remove(HIDDEN);

        if ((changed & SOUND) != 0) {
            entity.setSilent(false);
        }
        if ((changed & AWARE) != 0 && entity instanceof Mob mob) {
            mob.setAware(true);
        }
    }

    /** Al apagar el plugin. */
    public void recoverAll() {
        for (UUID id : List.copyOf(hidden.keySet())) {
            if (Bukkit.getEntity(id) instanceof LivingEntity entity) {
                recover(entity);
            }
            uncover(id);
        }
    }

    // ============ Animación ============

    /** La de escondida (en bucle) o la de salida (una vez), o {@code null}. */
    public String animation(LivingEntity entity, VariantDefinition variant) {

        HideSettings hide = settings.apply(variant);
        if (hide == null) {
            return null;
        }
        if (hide.reveal() == null) {
            return entity instanceof Mob mob && disguised(mob, hide) ? hide.animation() : null;
        }
        if (hidden(entity)) {
            return hide.animation();
        }
        return once(entity) ? hide.reveal().animation() : null;
    }

    /** Está saliendo: su animación no se repite. */
    public boolean once(LivingEntity entity) {
        Long until = leavingUntil.get(entity.getUniqueId());
        if (until != null && clock.getAsLong() >= until) {
            leavingUntil.remove(entity.getUniqueId());
            return false;
        }
        return until != null;
    }

    // ============ Eventos ============

    /** Mientras espera no persigue a nadie: ni por otro plugin ni por venganza. Recién llegada, no busca presa. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && event.getEntity() instanceof LivingEntity entity
                && (hidden(entity) || settling(entity) && LOOKING.contains(event.getReason()))) {
            event.setCancelled(true);
        }
    }

    private boolean settling(LivingEntity entity) {
        Long until = settlingUntil.get(entity.getUniqueId());
        if (until != null && clock.getAsLong() >= until) {
            settlingUntil.remove(entity.getUniqueId());
            return false;
        }
        return until != null;
    }

    /** El sol, por evento: en Paper 26.1 {@code Zombie#setShouldBurnInDay(false)} no evita que arda. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!(event instanceof EntityCombustByBlockEvent) && !(event instanceof EntityCombustByEntityEvent)
                && event.getEntity() instanceof LivingEntity entity && hidden(entity)
                && runtime.variantOf(entity).map(settings).filter(hide -> !hide.burnsInDay()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        if (!(event.getEntity() instanceof LivingEntity entity) || !hidden(entity)) {
            return;
        }
        if (event.getFinalDamage() >= entity.getHealth()) {
            recover(entity);
            return;
        }
        if (reveals(entity, HideSettings.Reveal::onDamage)) {
            reveal(entity, event instanceof EntityDamageByEntityEvent hit ? attacker(hit) : null);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof LivingEntity entity && hidden(entity)
                && reveals(entity, HideSettings.Reveal::onClick)) {
            reveal(entity, event.getPlayer());
        }
    }

    /** Salta antes de que el servidor guarde el chunk: en disco queda despierta, aunque luego quiten el plugin. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(EntitiesUnloadEvent event) {
        event.getEntities().forEach(entity -> {
            if (entity instanceof LivingEntity living) {
                recover(living);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        UUID id = event.getEntity().getUniqueId();
        uncover(id);
        busySince.remove(id);
        leavingUntil.remove(id);
        settlingUntil.remove(id);
    }

    // ============ Ayudantes ============

    private boolean reveals(LivingEntity entity, Function<HideSettings.Reveal, Boolean> when) {
        return runtime.variantOf(entity).map(settings).map(HideSettings::reveal).map(when).orElse(false);
    }

    private static LivingEntity attacker(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Projectile projectile) {
            return projectile.getShooter() instanceof LivingEntity shooter ? shooter : null;
        }
        return event.getDamager() instanceof LivingEntity living ? living : null;
    }

    /** El bloque de debajo, o el propio si se hunde en él (barro, arena de almas, nieve en capas). */
    private boolean onItsBlock(Mob mob, HideSettings hide) {
        Block feet = mob.getLocation().getBlock();
        return fits(feet.getRelative(0, -1, 0), hide) || fits(feet, hide);
    }

    private boolean fits(Block block, HideSettings hide) {
        return hide.onBlocks().contains(HideSettings.ANY) ? block.isSolid()
                : blocks.computeIfAbsent(hide.onBlocks(), Hiding::resolve).contains(block.getType());
    }

    private static Set<Material> resolve(List<String> names) {
        Set<Material> blocks = EnumSet.noneOf(Material.class);
        for (String name : names) {
            if (name.startsWith("#")) {
                Tag<Material> tag = YamlTrait.tag(name);
                if (tag != null) {
                    blocks.addAll(tag.getValues());
                }
            } else if (Material.matchMaterial(name) != null) {
                blocks.add(Material.matchMaterial(name));
            }
        }
        return blocks;
    }
}
