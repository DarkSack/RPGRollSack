package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.api.CombatAttackEvent;
import com.sack.rpgroll.combat.api.CombatHitEvent;
import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.damage.DamagePipeline;
import com.sack.rpgroll.combat.damage.HitInput;
import com.sack.rpgroll.combat.engine.TargetPicker.Candidate;
import com.sack.rpgroll.combat.integration.Allies;
import com.sack.rpgroll.combat.integration.HitEffects;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.stamina.StaminaPort;
import com.sack.rpgroll.combat.visual.Trail;
import com.sack.rpgroll.combat.weapon.Weapon;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.combat.MeleeHit;
import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ComplexLivingEntity;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Lleva los ataques de todos los jugadores: recibe los clics, cuenta los ticks y da los golpes. Cada golpe es el
 * ataque vanilla completo ({@link Player#attack}), así que encantamientos, durabilidad, protecciones y los demás
 * módulos siguen funcionando; {@link Strike} y su listener le cambian el daño y el empujón.
 */
public final class CombatEngine {

    private static final long NEVER = Long.MIN_VALUE / 2;

    private final WeaponResolver weapons;
    private final LangManager lang;
    private final NamespacedKey fullCharge;

    private CombatSettings settings;
    private StaminaPort stamina = StaminaPort.NONE;

    private final Map<UUID, State> states = new HashMap<>();
    private final Set<UUID> debugging = new HashSet<>();
    private long tick;
    private Strike current;
    private AttackDef currentAttack;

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

        private State(UUID id, Fighter fighter) {
            this.id = id;
            this.fighter = fighter;
        }
    }

    public CombatEngine(Plugin plugin, WeaponResolver weapons, LangManager lang, CombatSettings settings) {
        this.weapons = weapons;
        this.lang = lang;
        this.settings = settings;
        this.fullCharge = new NamespacedKey(plugin, "strike");
    }

    /** Cambia los ajustes y corta los ataques en curso: sus tiempos eran los de antes. */
    public void configure(CombatSettings newSettings, StaminaPort newStamina) {
        settings = newSettings;
        stamina = newStamina;
        states.clear();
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

    /** Lo que multiplica la stamina de parar el golpe que da ahora {@code damager}: 1 si no es de Combat. */
    public double guardDamage(Entity damager) {
        return current != null && current.attacker() == damager ? currentAttack.guardDamage() : 1;
    }

    // ============ Entrada ============

    /** Si los clics de este jugador los lleva Combat y no vanilla. */
    public boolean controls(Player player) {
        return player.getGameMode() != GameMode.SPECTATOR && settings.enabledIn(player.getWorld().getName())
                && weapons.held(player).isPresent();
    }

    public void press(Player player) {

        Optional<Weapon> weapon = weapons.held(player);
        if (weapon.isEmpty() || !canAct(player)) {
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
                && state.fighter.interrupt(rule.lockTicks(), tick)) {
            player.playSound(player, Sound.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 0.5f, 0.6f);
        }
    }

    public void cancel(Player player) {
        State state = states.get(player.getUniqueId());
        if (state != null) {
            state.fighter.cancel();
            state.charging.stop();
        }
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
        states.remove(player.getUniqueId());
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
    }

    private void start(Player player, State state, Weapon weapon, boolean chained) {

        boolean dual = weapons.dualWields(player, weapon);
        List<AttackDef> combo = weapon.family().combo(dual);
        String id = weapon.def().id();
        boolean counter = tick <= state.counterUntil;
        AttackSelector.Choice choice = AttackSelector.select(weapon.family(), stance(player), dual,
                state.fighter.nextCombo(id, combo.size(), tick), settings.plungeMinFall(), counter);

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
        pay(player, state, choice.attack().stamina() * weapon.def().stamina() * settings.stamina().costMultiplier());

        state.fighter.begin(weapon.tune(attack), id, choice.kind() == AttackKind.LIGHT, combo.size(),
                weapon.family().comboWindow(), tick);

        // El clic ya movió el brazo principal en el cliente; un ataque encadenado no tiene clic propio.
        if (choice.attack().offHand()) {
            player.swingOffHand();
        } else if (chained) {
            player.swingMainHand();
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

        double before = stamina.value(player);
        AttributeInstance speed = player.getAttribute(Attribute.ATTACK_SPEED);
        // El clic reinició la carga vanilla: sin esto, cada golpe saldría con una fracción del daño.
        AttributeModifier instant = new AttributeModifier(fullCharge, 1024, AttributeModifier.Operation.ADD_NUMBER);
        if (speed != null) {
            speed.removeModifier(fullCharge);
            speed.addTransientModifier(instant);
        }
        try {
            for (int i = 0; i < targets.size(); i++) {
                // El arma pudo romperse o el jugador morir (espinas) con el objetivo anterior.
                if (player.isDead() || player.getInventory().getItemInMainHand().isEmpty()) {
                    break;
                }
                hit(player, state, attack, targets.get(i), i);
            }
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
        HitInput input = new HitInput(attack.damage(), state.weapon.def().damage(), state.charge,
                behind ? attack.backstab() : 1,
                state.weapon.family().twoHanded() && !player.getInventory().getItemInOffHand().isEmpty(),
                state.exhausted, index, playerVictim, state.counter ? settings.defense().counterDamage() : 1);

        // Por encima del máximo no es la pausa entre golpes sino la protección de reaparecer: esa se respeta.
        if (settings.ignoreInvulnerability() && target.getNoDamageTicks() <= target.getMaximumNoDamageTicks()) {
            target.setNoDamageTicks(0);
        }

        Strike strike = new Strike(player, target, input, settings.rules(),
                attack.knockback() * (playerVictim ? settings.pvp().knockback() : 1), attack.launch());
        current = strike;
        currentAttack = attack;
        try {
            MeleeHit.during(player, target, DamagePipeline.scale(input, settings.rules()), strike.isExtraTarget(),
                    () -> player.attack(target));
        } finally {
            current = null;
            currentAttack = null;
        }

        if (strike.landed() && strike.dealt() > 0 && !target.isDead()) {
            HitEffects.apply(attack.onHit(), player, target);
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
                found.add(new Candidate<>(living, aims(eye, look, box.clone().expand(margin), shape.bound()),
                        isHostile(living, player), box.getCenter().distance(eye),
                        Facing.angle(look, eye, box.getCenter())));
            }
        }
        return TargetPicker.pick(found, settings.hostileOnly(), attack.maxTargets());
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
                || living instanceof ComplexLivingEntity || !player.canSee(living)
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

    private boolean canFight(Player player, Player other) {
        return settings.pvp().enabled() && (settings.pvp().friendlyFire() || !Allies.areAllies(player, other));
    }
}
