package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.api.CombatAttackEvent;
import com.sack.rpgroll.combat.api.CombatHitEvent;
import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.damage.ArmorPierce;
import com.sack.rpgroll.combat.damage.DamagePipeline;
import com.sack.rpgroll.combat.damage.HitInput;
import com.sack.rpgroll.combat.engine.TargetPicker.Aim;
import com.sack.rpgroll.combat.engine.TargetPicker.Candidate;
import com.sack.rpgroll.combat.integration.Allies;
import com.sack.rpgroll.combat.integration.HitEffects;
import com.sack.rpgroll.combat.integration.MagicBridge;
import com.sack.rpgroll.combat.integration.ModelsBridge;
import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.model.OnHit;
import com.sack.rpgroll.combat.model.Ranged;
import com.sack.rpgroll.combat.stamina.StaminaPort;
import com.sack.rpgroll.combat.visual.Trail;
import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.combat.MeleeHit;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.stat.Stats;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ComplexLivingEntity;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Lleva los ataques de todos los jugadores: recibe los clics, cuenta los ticks y da los golpes. Cada golpe es el
 * ataque vanilla completo ({@link Player#attack}), así que encantamientos, durabilidad, protecciones y los demás
 * módulos siguen funcionando; {@link Strike} y su listener le cambian el daño y el empujón.
 */
public final class CombatEngine {

    private static final long NEVER = Long.MIN_VALUE / 2;

    private final WeaponResolver weapons;
    private final LangManager lang;
    private final MasteryService mastery;
    private final NamespacedKey fullCharge;
    /** Flechas de los arcos de Combat que siguen en el aire: dan maestría y, si van cargadas, sus efectos. */
    private final Map<UUID, Shot> shots = new HashMap<>();

    private record Shot(UUID shooter, String family, List<OnHit> onHit, long at) {
    }

    private CombatSettings settings;
    private StaminaPort stamina = StaminaPort.NONE;

    private final Map<UUID, State> states = new HashMap<>();
    private final Set<UUID> debugging = new HashSet<>();
    private long tick;
    private Strike current;
    private AttackDef currentAttack;

    /** Bloques por tick de un arma lanzada: se ve volar y no salta por encima de nadie. */
    private static final double THROW_SPEED = 1.2;
    /** Recarga del ítem mientras vuela, de sobra; se quita al volver. */
    private static final int THROW_COOLDOWN = 100;
    /** Tumbada, como un disco: el giro de cada tick la hace rodar en el aire. */
    private static final Transformation THROWN = new Transformation(new Vector3f(),
            new AxisAngle4f((float) Math.PI / 2, 1, 0, 0), new Vector3f(0.7f), new AxisAngle4f());
    private final Map<UUID, Thrown> flights = new HashMap<>();

    /** Un arma lanzada en vuelo. */
    private static final class Thrown {
        private final Flight flight;
        private final AttackDef attack;
        private final String weapon;
        private final ItemStack item;
        private final ItemDisplay display;
        private int hits;

        private Thrown(Flight flight, AttackDef attack, String weapon, ItemStack item, ItemDisplay display) {
            this.flight = flight;
            this.attack = attack;
            this.weapon = weapon;
            this.item = item;
            this.display = display;
        }
    }

    /** Lo que hay que recordar del ataque en curso, además de sus tiempos. */
    private static final class State {
        private final UUID id;
        private final Fighter fighter;
        private final Charge charging = new Charge();
        private Weapon weapon;
        private AttackKind kind;
        private double charge;
        private boolean exhausted;
        private boolean firstStrike;
        private boolean counter;
        private long counterUntil = NEVER;
        private long shotAt = NEVER;
        /** Arma (id) → tick en que su técnica vuelve a estar lista. */
        private final Map<String, Long> techniqueReady = new HashMap<>();
        /** La técnica de arco que carga las próximas flechas, y cuántas quedan. */
        private AttackDef imbue;
        private int imbued;
        private final Tempo tempo = new Tempo();

        private State(UUID id, Fighter fighter) {
            this.id = id;
            this.fighter = fighter;
        }
    }

    public CombatEngine(Plugin plugin, WeaponResolver weapons, LangManager lang, CombatSettings settings,
                        MasteryService mastery) {
        this.weapons = weapons;
        this.lang = lang;
        this.mastery = mastery;
        this.settings = settings;
        this.fullCharge = new NamespacedKey(plugin, "strike");
    }

    /** Cambia los ajustes y corta los ataques en curso: sus tiempos eran los de antes. */
    public void configure(CombatSettings newSettings, StaminaPort newStamina) {
        settings = newSettings;
        stamina = newStamina;
        states.clear();
        for (UUID id : List.copyOf(flights.keySet())) {
            land(id);
        }
    }

    public long now() {
        return tick;
    }

    /** El golpe que se está dando ahora mismo, o null. */
    public Strike current() {
        return current;
    }

    public CombatSettings settings() {
        return settings;
    }

    public boolean toggleDebug(Player player) {
        return debugging.add(player.getUniqueId()) || !debugging.remove(player.getUniqueId());
    }

    public boolean debugging(Player player) {
        return debugging.contains(player.getUniqueId());
    }

    public StaminaPort stamina() {
        return stamina;
    }

    public MasteryService mastery() {
        return mastery;
    }

    /** Lo que multiplica la stamina de parar el golpe que da ahora {@code damager}: 1 si no es de Combat. */
    public double guardDamage(Entity damager) {
        return current != null && current.attacker() == damager ? currentAttack.guardDamage() : 1;
    }

    // ============ Entrada ============

    /** Si Combat cuenta en el mundo y el modo de juego de este jugador, lleve el arma que lleve. */
    public boolean active(Player player) {
        return player.getGameMode() != GameMode.SPECTATOR && settings.enabledIn(player.getWorld().getName());
    }

    /** Si los clics de este jugador los lleva Combat y no vanilla. */
    public boolean controls(Player player) {
        // Los arcos y ballestas no tienen combo: su clic izquierdo es el vanilla.
        return active(player) && weapons.held(player).filter(w -> !w.family().light().isEmpty()).isPresent();
    }

    public void press(Player player) {

        Optional<Weapon> weapon = weapons.held(player);
        // Con el arma en el aire no se pelea con ella.
        if (weapon.isEmpty() || !canAct(player) || flights.containsKey(player.getUniqueId())) {
            return;
        }
        State state = state(player);
        if (state.fighter.press(tick) == Fighter.Press.START) {
            start(player, state, weapon.get(), false);
        }
    }

    /** Agacharse empieza a cargar el ataque pesado. */
    public void sneak(Player player, boolean sneaking) {
        if (!sneaking) {
            State state = states.get(player.getUniqueId());
            if (state != null) {
                state.charging.stop();
            }
        } else if (controls(player)) {
            startCharging(player, state(player));
        }
    }

    /** Le hicieron {@code damage} de daño final cuerpo a cuerpo o con un proyectil. */
    public void hurt(Player player, double damage) {
        State state = states.get(player.getUniqueId());
        CombatSettings.Interrupt rule = settings.interrupt();
        if (state != null && rule.enabled() && damage >= rule.minDamage()
                && state.fighter.interrupt(rule.lockTicks(), rule.immunityTicks(), tick)) {
            player.playSound(player, Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.5f, 0.6f);
        }
    }

    public void cancel(Player player) {
        State state = states.get(player.getUniqueId());
        if (state != null) {
            state.fighter.cancel();
            state.charging.stop();
        }
        land(player.getUniqueId());
    }

    // ============ Defensa ============

    /** Su siguiente ataque en {@code ticks} es un contraataque. */
    public void openCounter(Player player, int ticks) {
        state(player).counterUntil = tick + ticks;
    }

    /** Chocó con un parry: pierde el ataque y no puede atacar en {@code ticks}. */
    public void stagger(Player player, int ticks) {
        State state = state(player);
        state.fighter.stagger(ticks, tick);
        state.charging.stop();
    }

    /** Si puede esquivar: sin atacar o en la recuperación (si la config deja cortarla). */
    public boolean freeToDodge(Player player) {
        State state = states.get(player.getUniqueId());
        return state == null || state.fighter.idle()
                || settings.defense().dodge().cancelRecovery() && state.fighter.inRecovery();
    }

    /** Esquivó: la recuperación del ataque, si la había, se corta. */
    public void dodged(Player player) {
        State state = states.get(player.getUniqueId());
        if (state != null && !state.fighter.idle()) {
            state.fighter.cancel();
        }
    }

    public void forget(Player player) {
        // El estado se queda: salir y volver a entrar no recarga las técnicas. tick() quita los que ya no hacen falta.
        cancel(player);
        shots.values().removeIf(shot -> shot.shooter().equals(player.getUniqueId()));
        debugging.remove(player.getUniqueId());
        stamina.forget(player);
    }

    private State state(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), id -> new State(id, new Fighter(settings.timing())));
    }

    private static boolean canAct(Player player) {
        return !player.isDead() && !player.isHandRaised() && !player.isGliding() && !player.isSleeping();
    }

    // ============ Fases ============

    public void tick() {
        tick++;
        stamina.tick();
        // Copia: un golpe puede echar a alguien del servidor y quitarlo del mapa.
        for (State state : List.copyOf(states.values())) {
            boolean charged = settings.chargeCue() && state.charging.completes(tick);
            if (state.fighter.idle() && !charged) {
                continue;
            }
            Player player = Bukkit.getPlayer(state.id);
            if (player == null) {
                states.remove(state.id);
                continue;
            }
            if (charged) {
                player.playSound(player, Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.PLAYERS, 0.7f, 1.4f);
            }
            switch (state.fighter.tick(tick)) {
                case STRIKE -> strike(player, state);
                case FINISHED -> recharge(player, state);
                case CHAIN -> {
                    recharge(player, state);
                    if (canAct(player) && controls(player)) {
                        weapons.held(player).ifPresent(w -> start(player, state, w, true));
                    }
                }
                case NONE -> {
                }
            }
        }
        if (tick % 200 == 0) {
            shots.values().removeIf(shot -> tick - shot.at() > 1200);
            states.values().removeIf(state -> Bukkit.getPlayer(state.id) == null
                    && state.techniqueReady.values().stream().allMatch(ready -> ready <= tick));
        }
        for (UUID id : List.copyOf(flights.keySet())) {
            Player player = Bukkit.getPlayer(id);
            Thrown thrown = flights.get(id);
            if (thrown != null && (player == null || !fly(player, thrown))) {
                land(id);
            }
        }
    }

    // ============ Armas lanzadas ============

    /**
     * Lanza el arma de la mano si su familia tiene {@code throw}.
     *
     * @return si la lanzó
     */
    public boolean throwHeld(Player player) {

        Weapon weapon = weapons.held(player).orElse(null);
        AttackDef attack = weapon == null ? null : weapon.family().special().get(AttackKind.THROW);
        if (attack == null || !controls(player) || !canAct(player) || flights.containsKey(player.getUniqueId())) {
            return false;
        }
        State state = state(player);
        if (!state.fighter.idle()) {
            return false;
        }
        attack = weapon.tune(attack);
        state.weapon = weapon;
        state.kind = AttackKind.THROW;
        state.charge = 1;
        state.counter = false;
        pay(player, state, attack.stamina() * weapon.def().stamina() * settings.stamina().costMultiplier()
                * mastery.cost(player, weapon.family().id(), Bonus.STAMINA));

        Location eye = player.getEyeLocation();
        ItemStack item = player.getInventory().getItemInMainHand().asOne();
        ItemDisplay display = player.getWorld().spawn(eye, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setPersistent(false);
            d.setTeleportDuration(1);
            d.setTransformation(THROWN);
        });
        flights.put(player.getUniqueId(), new Thrown(new Flight(eye.toVector(), eye.getDirection(), THROW_SPEED,
                attack.shape().reach(), attack.maxTargets()), attack, weapon.def().id(), item, display));
        player.setCooldown(item, THROW_COOLDOWN);
        player.swingMainHand();
        if (attack.sound() != null) {
            player.getWorld().playSound(eye, attack.sound(), SoundCategory.PLAYERS, 1, 1.4f);
        }
        return true;
    }

    /** Un tick de vuelo. @return si sigue volando */
    private boolean fly(Player player, Thrown thrown) {

        State state = states.get(player.getUniqueId());
        // Cambiar de arma, morir o irse de mundo la deja caer: el golpe es el del ítem de la mano.
        if (state == null || player.isDead() || !player.getWorld().equals(thrown.display.getWorld())
                || weapons.held(player).filter(w -> w.def().id().equals(thrown.weapon)).isEmpty()) {
            return false;
        }
        var world = player.getWorld();
        Vector from = thrown.flight.position();
        thrown.flight.step(player.getEyeLocation().toVector().subtract(new Vector(0, 0.4, 0)));
        Vector to = thrown.flight.position();
        Vector move = to.clone().subtract(from);
        double length = move.length();
        if (length > 1e-6) {
            if (!thrown.flight.returning()) {
                RayTraceResult wall = world.rayTraceBlocks(from.toLocation(world), move, length,
                        FluidCollisionMode.NEVER, true);
                if (wall != null) {
                    length = wall.getHitPosition().distance(from);
                    thrown.flight.turnBack();
                }
            }
            strikeAlong(player, state, thrown, from, move.clone().normalize(), length);
        }
        Location at = to.toLocation(world);
        at.setYaw((float) (thrown.display.getYaw() + 60));
        thrown.display.teleport(at);
        return !thrown.flight.done();
    }

    private void strikeAlong(Player player, State state, Thrown thrown, Vector from, Vector direction, double length) {

        double reach = thrown.attack.shape().radius() + settings.hitboxMargin();
        Vector to = from.clone().add(direction.clone().multiply(length));
        for (Entity entity : player.getWorld().getNearbyEntities(BoundingBox.of(from, to).expand(reach),
                e -> e instanceof LivingEntity)) {
            LivingEntity living = (LivingEntity) entity;
            BoundingBox box = living.getBoundingBox().expand(reach);
            if (!(box.contains(from) || box.rayTrace(from, direction, length) != null) || !canTarget(player, living)
                    // El primero vale siempre; los demás, como en un área.
                    || thrown.hits > 0 && settings.hostileOnly() && !isHostile(living, player)
                    || !thrown.flight.claim(living.getUniqueId())) {
                continue;
            }
            fullyCharged(player, () -> hit(player, state, thrown.attack, living, thrown.hits++));
            if (!player.isValid()) {
                return;
            }
        }
    }

    /** Termina el vuelo: el arma vuelve a estar lista. */
    private void land(UUID id) {
        Thrown thrown = flights.remove(id);
        if (thrown == null) {
            return;
        }
        thrown.display.remove();
        Player player = Bukkit.getPlayer(id);
        if (player != null) {
            player.setCooldown(thrown.item, 0);
        }
    }

    // ============ Técnicas ============

    /**
     * La técnica de la familia (tecla F). En arcos y ballestas no golpea: carga las próximas flechas.
     *
     * @return si el arma tiene técnica: entonces la tecla es de Combat, salga o no
     */
    public boolean technique(Player player) {

        Weapon weapon = player.getGameMode() == GameMode.SPECTATOR || !settings.enabledIn(player.getWorld().getName())
                ? null : weapons.held(player).orElse(null);
        AttackDef attack = weapon == null ? null : weapon.family().special().get(AttackKind.TECHNIQUE);
        if (attack == null) {
            return false;
        }
        String family = weapon.family().id();
        if (!attack.unlockedAt(mastery.level(player, family))) {
            lang.send(player, "technique.locked", "family", weapon.family().displayName(), "level", attack.mastery());
            return true;
        }
        State state = state(player);
        String key = weapon.def().id();
        long left = state.techniqueReady.getOrDefault(key, NEVER) - tick;
        if (left > 0) {
            player.sendActionBar(lang.component("technique.cooldown", "seconds", Math.ceil(left / 2.0) / 10));
            return true;
        }
        boolean ranged = weapon.family().light().isEmpty();
        if (!canAct(player) || flights.containsKey(player.getUniqueId()) || !ranged && !state.fighter.idle()) {
            return true;
        }
        if (!new CombatAttackEvent(player, key, family, AttackKind.TECHNIQUE, attack.id()).callEvent()
                || attack.spell() != null && !MagicBridge.cast(player, attack.spell())) {
            return true;
        }

        attack = weapon.tune(attack);
        pay(player, state, attack.stamina() * weapon.def().stamina() * settings.stamina().costMultiplier()
                * mastery.cost(player, family, Bonus.STAMINA));
        state.techniqueReady.put(key, tick + Math.round(attack.cooldown() * mastery.cost(player, family,
                Bonus.TECHNIQUE)));
        if (ranged) {
            state.imbue = attack;
            state.imbued = attack.hits();
            player.sendActionBar(lang.component("technique.imbued", "shots", attack.hits()));
        } else {
            state.weapon = weapon;
            state.kind = AttackKind.TECHNIQUE;
            state.charge = 1;
            state.counter = false;
            state.firstStrike = true;
            state.fighter.begin(state.tempo.apply(attack, rhythm(player)), key, false, 1,
                    weapon.family().comboWindow(), tick);
            player.swingMainHand();
        }
        if (attack.sound() != null) {
            player.getWorld().playSound(player.getLocation(), attack.sound(), SoundCategory.PLAYERS, 1, 0.9f);
        }
        return true;
    }

    /** Una flecha de un arco de Combat va a dar a un jugador: pvp.yml manda en ella como en los demás ataques. */
    public void arrowInPvp(EntityDamageByEntityEvent event) {

        Shot shot = shots.get(event.getDamager().getUniqueId());
        if (shot == null || !(event.getEntity() instanceof Player victim) || victim.hasMetadata("NPC")
                || shot.shooter().equals(victim.getUniqueId())) {
            return;
        }
        Player shooter = Bukkit.getPlayer(shot.shooter());
        if (shooter != null && !canFight(shooter, victim)) {
            event.setCancelled(true);
        } else {
            event.setDamage(event.getDamage() * settings.rules().pvp());
        }
    }

    /** Una flecha de un arco de Combat llega: maestría y los efectos de la técnica que la cargó. */
    public void arrowHit(EntityDamageByEntityEvent event) {

        // get y no remove: una flecha que perfora da a varios; las viejas se limpian en tick().
        Shot shot = shots.get(event.getDamager().getUniqueId());
        if (shot == null || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        Player player = Bukkit.getPlayer(shot.shooter());
        if (player == null || target == player) {
            return;
        }
        double dealt = event.getFinalDamage();
        if (dealt > 0) {
            HitEffects.apply(shot.onHit(), player, target);
            mastery.award(player, shot.family(), target, target.getHealth(), dealt);
        }
    }

    // ============ Arcos y ballestas ============

    /** Ajusta un disparo vanilla al de su familia: potencia según su tensado, daño, velocidad, perforación y stamina. */
    public void shoot(EntityShootBowEvent event) {

        if (!(event.getEntity() instanceof Player player) || !(event.getProjectile() instanceof AbstractArrow arrow)
                || !settings.enabledIn(player.getWorld().getName())) {
            return;
        }
        Weapon weapon = weapons.find(event.getBow()).orElse(null);
        Ranged ranged = weapon == null ? null : weapon.family().ranged();
        if (ranged == null) {
            return;
        }
        boolean crossbow = event.getBow().getType() == Material.CROSSBOW;
        double power = crossbow ? 1 : ranged.power(player.getActiveItemUsedTime());
        if (power < 0.1) {
            event.setCancelled(true);
            return;
        }
        State state = state(player);
        String family = weapon.family().id();
        // Multidisparo: tres flechas en el mismo tick, un solo cobro y una sola flecha cargada de la técnica.
        AttackDef imbue = state.imbued > 0 ? state.imbue : null;
        if (state.shotAt != tick) {
            state.shotAt = tick;
            pay(player, state, ranged.stamina() * weapon.def().stamina() * settings.stamina().costMultiplier()
                    * mastery.cost(player, family, Bonus.STAMINA));
            if (imbue != null && --state.imbued == 0) {
                state.imbue = null;
            }
        }
        double vanilla = event.getForce();
        double speed = (crossbow || vanilla <= 0 ? 1 : power / vanilla) * ranged.velocity();
        arrow.setVelocity(arrow.getVelocity().multiply(speed));
        arrow.setDamage(arrow.getDamage() * ranged.damage() * weapon.def().damage() * mastery.damage(player, family)
                * (imbue == null ? 1 : imbue.damage()) * (state.exhausted ? settings.rules().exhausted() : 1));
        shots.put(arrow.getUniqueId(), new Shot(player.getUniqueId(), family,
                imbue == null ? List.of() : imbue.onHit(), tick));
        if (imbue != null) {
            arrow.setGlowing(true);
        }
        if (!crossbow) {
            arrow.setCritical(power >= 1);
        }
        arrow.setPierceLevel(Math.min(127, arrow.getPierceLevel() + ranged.pierce()));
        if (debugging.contains(player.getUniqueId())) {
            lang.send(player, "debug.shot", "power", round(power), "damage", round(arrow.getDamage()),
                    "speed", round(arrow.getVelocity().length()));
        }
    }

    private void start(Player player, State state, Weapon weapon, boolean chained) {

        boolean dual = weapons.dualWields(player, weapon);
        String family = weapon.family().id();
        int level = mastery.level(player, family);
        List<AttackDef> combo = weapon.family().combo(dual, level);
        String id = weapon.def().id();
        boolean counter = tick <= state.counterUntil;
        AttackSelector.Choice choice = AttackSelector.select(weapon.family(), stance(player), dual,
                state.fighter.nextCombo(id, combo.size(), tick), settings.plungeMinFall(), counter, level);

        if (!new CombatAttackEvent(player, id, weapon.family().id(), choice.kind(), choice.attack().id()).callEvent()) {
            return;
        }

        state.counter = counter;
        state.counterUntil = NEVER;
        AttackDef attack = counter ? choice.attack().unstoppableCopy() : choice.attack();
        if (counter) {
            player.playSound(player, Sound.ENTITY_PLAYER_ATTACK_CRIT, SoundCategory.PLAYERS, 0.8f, 1.2f);
        }
        state.weapon = weapon;
        state.kind = choice.kind();
        state.charge = choice.kind() == AttackKind.HEAVY
                ? choice.attack().chargeAt(state.charging.ticks(id, tick)) : 1;
        state.charging.stop();
        state.firstStrike = true;
        pay(player, state, choice.attack().stamina() * weapon.def().stamina() * settings.stamina().costMultiplier()
                * mastery.cost(player, family, Bonus.STAMINA));

        state.fighter.begin(state.tempo.apply(weapon.tune(attack), rhythm(player)), id,
                choice.kind() == AttackKind.LIGHT, combo.size(), weapon.family().comboWindow(), tick);

        // El clic ya movió el brazo principal en el cliente; un ataque encadenado no tiene clic propio.
        if (choice.attack().offHand()) {
            player.swingOffHand();
        } else if (chained) {
            player.swingMainHand();
        }
    }

    /** El ritmo del jugador: sus porcentajes de velocidad de ataque, sin lo que suma el arma, que ya es su familia. */
    public double rhythm(Player player) {
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        double flat = speed == null ? 0 : speed.getBaseValue() + speed.getModifiers().stream()
                .filter(m -> m.getOperation() == AttributeModifier.Operation.ADD_NUMBER)
                .mapToDouble(AttributeModifier::getAmount).sum();
        return Tempo.of(speed == null ? 0 : speed.getValue(), flat, Stats.bonus(player, Stats.ATTACK_SPEED),
                settings.speed().min(), settings.speed().max());
    }

    /** La parte de la armadura que ignora el jugador, de 0 a 1. */
    public double penetration(Player player) {
        return Math.clamp(Stats.bonus(player, Stats.ARMOR_PENETRATION), 0, settings.maxPenetration()) / 100;
    }

    /** La penetración de armadura de un golpe de Combat o de una flecha de sus arcos. */
    public void pierce(EntityDamageByEntityEvent event) {
        Shot shot = shots.get(event.getDamager().getUniqueId());
        Player attacker = current != null && current.isBetween(event.getDamager(), event.getEntity())
                ? current.attacker() : shot == null ? null : Bukkit.getPlayer(shot.shooter());
        if (attacker != null) {
            ArmorPierce.apply(event, penetration(attacker));
        }
    }

    private static Stance stance(Player player) {
        boolean airborne = !((Entity) player).isOnGround() && !player.isFlying() && !player.isInWater()
                && !player.isInLava() && !player.isClimbing() && !player.isInsideVehicle();
        return new Stance(player.isSneaking(), player.isSprinting(), airborne, player.getFallDistance());
    }

    private void pay(Player player, State state, double cost) {
        state.exhausted = false;
        if (cost <= 0 || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        state.exhausted = stamina.value(player) < cost;
        stamina.spend(player, cost);
        if (state.exhausted) {
            player.playSound(player, Sound.ENTITY_PLAYER_BREATH, SoundCategory.PLAYERS, 0.6f, 0.8f);
        }
    }

    /** Si sigue agachado al acabar, el siguiente pesado empieza a cargarse de cero. */
    private void recharge(Player player, State state) {
        if (player.isSneaking()) {
            startCharging(player, state);
        }
    }

    private void startCharging(Player player, State state) {

        Weapon weapon = weapons.held(player).orElse(null);
        AttackDef heavy = weapon == null ? null : weapon.family().special().get(AttackKind.HEAVY);
        if (heavy == null || heavy.chargeTicks() <= 0) {
            return;
        }
        state.charging.start(weapon.def().id(), tick, heavy.chargeTicks());
    }

    // ============ Impacto ============

    private void strike(Player player, State state) {

        AttackDef attack = state.fighter.attack();
        if (player.isDead() || !controls(player) || weapons.held(player)
                .filter(w -> w.def().id().equals(state.fighter.weapon())).isEmpty()) {
            state.fighter.cancel();
            return;
        }

        boolean first = state.firstStrike;
        state.firstStrike = false;
        if (!first) {
            player.swingMainHand();
        } else if (attack.sound() != null) {
            player.getWorld().playSound(player.getLocation(), attack.sound(), SoundCategory.PLAYERS, 1, 1);
        }
        if (settings.trail()) {
            Trail.draw(attack.shape(), player.getEyeLocation(), player.getLocation());
        }

        List<LivingEntity> targets = targets(player, attack);
        if (!targets.isEmpty()) {
            hitAll(player, state, attack, targets);
        }
        if (first && attack.lunge() > 0 && player.isValid() && !player.isInsideVehicle()) {
            Vector ahead = player.getLocation().getDirection().setY(0);
            if (ahead.lengthSquared() > 1e-6) {
                player.setVelocity(ahead.normalize().multiply(attack.lunge()).setY(player.getVelocity().getY()));
            }
        }
    }

    private void hitAll(Player player, State state, AttackDef attack, List<LivingEntity> targets) {
        fullyCharged(player, () -> {
            for (int i = 0; i < targets.size(); i++) {
                // El arma pudo romperse o el jugador morir (espinas) con el objetivo anterior.
                if (player.isDead() || player.getInventory().getItemInMainHand().isEmpty()) {
                    break;
                }
                hit(player, state, attack, targets.get(i), i);
            }
        });
    }

    /** Da {@code hits} con la carga vanilla completa y sin lo que Extras cobra por golpe. */
    private void fullyCharged(Player player, Runnable hits) {

        double before = stamina.value(player);
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        // El clic y cada golpe reinician la carga vanilla: sin esto, saldrían con una fracción del daño.
        AttributeModifier instant = new AttributeModifier(fullCharge, 1024, AttributeModifier.Operation.ADD_NUMBER);
        if (speed != null) {
            speed.removeModifier(fullCharge);
            speed.addTransientModifier(instant);
        }
        try {
            hits.run();
        } finally {
            if (speed != null) {
                speed.removeModifier(fullCharge);
            }
        }
        stamina.restore(player, before);
    }

    private void hit(Player player, State state, AttackDef attack, LivingEntity target, int index) {

        if (target.isDead() || !target.isValid()) {
            return;
        }
        boolean behind = Facing.behind(player.getLocation().toVector(), target.getLocation().toVector(),
                target.getLocation().getDirection());
        if (!new CombatHitEvent(player, target, state.weapon.family().id(), state.kind, attack.id(), index == 0,
                behind).callEvent()) {
            return;
        }

        boolean playerVictim = target instanceof Player;
        String family = state.weapon.family().id();
        // La maestría va con el arma: es un multiplicador más de su daño.
        HitInput input = new HitInput(attack.damage(), state.weapon.def().damage() * mastery.damage(player, family),
                state.charge,
                behind ? attack.backstab() : 1,
                state.weapon.family().twoHanded() && !player.getInventory().getItemInOffHand().isEmpty(),
                state.exhausted, index, playerVictim, state.counter ? settings.defense().counterDamage() : 1);

        // Por encima del máximo no es la pausa entre golpes sino la protección de reaparecer: esa se respeta.
        if (settings.ignoreInvulnerability() && target.getNoDamageTicks() <= target.getMaximumNoDamageTicks()) {
            target.setNoDamageTicks(0);
        }

        Strike strike = new Strike(player, target, input, settings.rules(),
                attack.knockback() * (playerVictim ? settings.pvp().knockback() : 1), attack.launch());
        double before = target.getHealth();
        current = strike;
        currentAttack = attack;
        try {
            MeleeHit.during(player, target, DamagePipeline.scale(input, settings.rules()), strike.isExtraTarget(),
                    () -> ModelsBridge.attack(player, target));
        } finally {
            current = null;
            currentAttack = null;
        }

        if (strike.landed() && strike.dealt() > 0) {
            if (!target.isDead()) {
                HitEffects.apply(attack.onHit(), player, target);
            }
            if (attack.heal() > 0 && !player.isDead()) {
                player.heal(strike.dealt() * attack.heal(), EntityRegainHealthEvent.RegainReason.CUSTOM);
            }
            mastery.award(player, family, target, before, strike.dealt());
        }
        if (debugging.contains(player.getUniqueId())) {
            lang.send(player, "debug.hit", "attack", attack.id(), "kind", state.kind, "target", target.name(),
                    "vanilla", round(strike.vanilla()), "raised", round(strike.raised()),
                    "dealt", round(strike.dealt()));
        }
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    private List<LivingEntity> targets(Player player, AttackDef attack) {

        Location eyeAt = player.getEyeLocation();
        Vector eye = eyeAt.toVector();
        Vector feet = player.getLocation().toVector();
        Vector look = eyeAt.getDirection();
        HitShape shape = attack.shape();
        double margin = settings.hitboxMargin();
        double bound = shape.bound() + margin;

        List<Candidate<LivingEntity>> found = new ArrayList<>();
        for (Entity entity : player.getWorld().getNearbyEntities(
                BoundingBox.of(eye, bound, bound + 1, bound), e -> e instanceof LivingEntity)) {
            LivingEntity living = (LivingEntity) entity;
            BoundingBox box = living.getBoundingBox();
            if (shape.hits(eye, feet, look, box, margin) && canTarget(player, living)
                    && player.hasLineOfSight(living)) {
                found.add(new Candidate<>(living, aim(eye, look, box, margin, shape.bound()),
                        isHostile(living, player), box.getCenter().distance(eye),
                        Facing.angle(look, eye, box.getCenter())));
            }
        }
        return TargetPicker.pick(found, settings.hostileOnly(), attack.maxTargets());
    }

    private static Aim aim(Vector eye, Vector look, BoundingBox box, double margin, double distance) {
        return aims(eye, look, box, distance) ? Aim.DIRECT
                : aims(eye, look, box.clone().expand(margin), distance) ? Aim.GRAZED : Aim.NONE;
    }

    private static boolean aims(Vector eye, Vector look, BoundingBox box, double distance) {
        return box.contains(eye) || box.rayTrace(eye, look, distance) != null;
    }

    private static boolean isHostile(LivingEntity living, Player player) {
        return living instanceof Enemy || living instanceof Player
                || living instanceof Mob mob && player.equals(mob.getTarget());
    }

    /** Las protecciones de regiones no se miran aquí: cancelan el golpe vanilla, como siempre. */
    private boolean canTarget(Player player, LivingEntity living) {

        // El dragón se golpea por partes y lo lleva vanilla; los soportes de armadura son decoración.
        if (living == player || living.isDead() || living instanceof ArmorStand
                || living instanceof ComplexLivingEntity || hidden(player, living, ModelsBridge::hasModel)
                || living.getVehicle() == player || player.getVehicle() == living) {
            return false;
        }
        if (living instanceof Tameable pet && pet.getOwnerUniqueId() != null) {
            if (pet.getOwnerUniqueId().equals(player.getUniqueId())) {
                return false;
            }
            Player owner = Bukkit.getPlayer(pet.getOwnerUniqueId());
            return owner == null ? settings.pvp().enabled() : canFight(player, owner);
        }
        // Los NPC de Citizens son jugadores de mentira: ni PvP ni aliados.
        if (living instanceof Player other && !other.hasMetadata("NPC")) {
            return other.getGameMode() != GameMode.CREATIVE && other.getGameMode() != GameMode.SPECTATOR
                    && canFight(player, other);
        }
        return true;
    }

    /** Una criatura con modelo está escondida para todos y se golpea igual; un jugador invisible, nunca. */
    static boolean hidden(Player player, LivingEntity living, Predicate<LivingEntity> hasModel) {
        return !player.canSee(living) && (living instanceof Player || !hasModel.test(living));
    }

    private boolean canFight(Player player, Player other) {
        return settings.pvp().enabled() && (settings.pvp().friendlyFire() || !Allies.areAllies(player, other));
    }
}
