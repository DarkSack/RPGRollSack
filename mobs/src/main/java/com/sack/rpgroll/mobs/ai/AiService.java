package com.sack.rpgroll.mobs.ai;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.sack.rpgroll.mobs.ai.AiRules.Control;
import com.sack.rpgroll.mobs.ai.AiRules.Origin;
import com.sack.rpgroll.mobs.ai.Decision.Act;
import com.sack.rpgroll.mobs.ai.Mind.Mode;
import com.sack.rpgroll.mobs.ai.Situation.Ally;
import com.sack.rpgroll.mobs.ai.Situation.Candidate;
import com.sack.rpgroll.mobs.attack.AttackRunner;
import com.sack.rpgroll.mobs.core.AIBehaviorDef;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Une {@link Brain} con el servidor: mira alrededor de cada criatura, le pregunta qué hacer y lo ejecuta. */
public final class AiService implements Listener, Runnable {

    /** Cada cuántos ticks se ejecuta {@link #run}. */
    public static final long INTERVAL = 2;
    private static final int DECIDE_EVERY = 10;
    private static final int IDLE_EVERY = 40;
    /** Buscar una ruta es lo que más cuesta. */
    private static final int ROUTE_EVERY = 20;
    /** A cuántos jugadores comprueba la visión en cada decisión. */
    private static final int LOOKS = 4;
    private static final long NOISE = 1000;
    private static final long REFUSED = 5000;
    private static final double ALLIES = 24;
    private static final NamespacedKey HOME = new NamespacedKey("rpgroll-mobs", "ai_home");
    private static final NamespacedKey RADIUS = new NamespacedKey("rpgroll-mobs", "ai_radius");
    /** Hasta dónde llega de sobra quien ataca a distancia: más cerca, no hace falta arrimarse. */
    private static final double SHOT = 14;

    /** No atacan sin motivo: avisarlas sería soltarlas contra alguien que no les ha hecho nada. */
    private static final Set<EntityType> NEUTRAL = EnumSet.of(EntityType.ZOMBIFIED_PIGLIN, EntityType.ENDERMAN,
            EntityType.SPIDER, EntityType.CAVE_SPIDER);
    private static final Set<EntityType> FLYERS = EnumSet.of(EntityType.BLAZE, EntityType.GHAST, EntityType.PHANTOM,
            EntityType.VEX);
    private static final Set<EntityType> CASTERS = EnumSet.of(EntityType.WITCH, EntityType.EVOKER, EntityType.ILLUSIONER);

    /** Lo que el servicio pregunta al resto del plugin. */
    public record Links(Function<LivingEntity, Optional<MobDefinition>> definition,
            Function<LivingEntity, Optional<String>> variantProfile, Predicate<LivingEntity> owned,
            Predicate<LivingEntity> hidden, Predicate<LivingEntity> attacking,
            Function<LivingEntity, Collection<Player>> arena, Predicate<LivingEntity> hunting,
            Predicate<LivingEntity> airborne) {

        /** Nadie vuela. */
        public Links(Function<LivingEntity, Optional<MobDefinition>> definition,
                Function<LivingEntity, Optional<String>> variantProfile, Predicate<LivingEntity> owned,
                Predicate<LivingEntity> hidden, Predicate<LivingEntity> attacking,
                Function<LivingEntity, Collection<Player>> arena, Predicate<LivingEntity> hunting) {
            this(definition, variantProfile, owned, hidden, attacking, arena, hunting, mob -> false);
        }

        /** Sin salas de otros módulos: toda arena es la de un altar. */
        public Links(Function<LivingEntity, Optional<MobDefinition>> definition,
                Function<LivingEntity, Optional<String>> variantProfile, Predicate<LivingEntity> owned,
                Predicate<LivingEntity> hidden, Predicate<LivingEntity> attacking,
                Function<LivingEntity, Collection<Player>> arena) {
            this(definition, variantProfile, owned, hidden, attacking, arena, mob -> false);
        }
    }

    /** Una criatura que piensa. */
    private static final class Entry {
        private final Mob mob;
        private final AiProfile profile;
        /** De {@code mobs/}: ve y oye según su perfil. */
        private final MobDefinition definition;
        private final boolean explicit;
        private final Mind mind;
        private final Control control;
        private final AiGoals goals;
        private Vec at;
        private boolean moving = true;
        private double health = 1;
        private boolean ranged;
        private long next;
        private boolean blocked;
        private long nextRoute;
        private Decision decision = Decision.NONE;

        private Entry(Mob mob, AiProfile profile, MobDefinition definition, boolean explicit, Mind mind) {
            this.mob = mob;
            this.profile = profile;
            this.definition = definition;
            this.explicit = explicit;
            this.mind = mind;
            this.control = AiRules.control(mob.getType(), definition != null);
            this.goals = new AiGoals(mob, control);
            this.at = vec(mob.getLocation());
        }
    }

    private final AiManager profiles;
    private final Supplier<AiRules> rules;
    private final BooleanSupplier enabled;
    private final Links links;
    private final LongSupplier clock;
    private final DoubleSupplier random;

    private final Map<UUID, Entry> entries = new HashMap<>();
    /** Las que acaban de entrar al mundo: se miran en la pasada siguiente, cuando ya se sabe qué son. */
    private final Set<UUID> arrived = new HashSet<>();
    private final Set<TNTPrimed> tnt = new HashSet<>();
    private final Map<UUID, Long> noises = new HashMap<>();
    /** De quién es el turno, por persona atacada. */
    private final Map<UUID, Squads.Shift> shifts = new HashMap<>();
    private long tick;
    private long passes;
    private long nanos;

    public AiService(AiManager profiles, Supplier<AiRules> rules, BooleanSupplier enabled, Links links,
            LongSupplier clock, DoubleSupplier random) {
        this.profiles = profiles;
        this.rules = rules;
        this.enabled = enabled;
        this.links = links;
        this.clock = clock;
        this.random = random;
    }

    // ------------------------------------------------------------ Para el resto del plugin

    /** ¿La lleva este servicio? */
    public boolean leads(LivingEntity mob) {
        return entries.containsKey(mob.getUniqueId());
    }

    /** A quién ataca según el cerebro, o {@code null}. */
    public LivingEntity target(LivingEntity mob) {
        Entry entry = entries.get(mob.getUniqueId());
        return entry == null || entry.decision.target() == null ? null : Bukkit.getPlayer(entry.decision.target());
    }

    /** Está yendo a algún sitio o quieta por decisión del cerebro: que nadie más la mueva. */
    public boolean steering(LivingEntity mob) {
        Entry entry = entries.get(mob.getUniqueId());
        return entry != null && entry.goals.steering();
    }

    /** Ya está donde quiere para atacar de lejos: que nadie lo arrime. */
    public boolean holds(LivingEntity mob, LivingEntity target) {
        Entry entry = entries.get(mob.getUniqueId());
        return entry != null && target != null && holds(entry, target);
    }

    private static boolean holds(Entry entry, LivingEntity target) {
        return entry.definition != null && entry.profile.style() == AiProfile.Style.KEEP
                && target.getWorld().equals(entry.mob.getWorld())
                && target.getLocation().distanceSquared(entry.mob.getLocation()) <= SHOT * SHOT
                && entry.mob.hasLineOfSight(target);
    }

    /** Los tiradores, los creepers y los que mueve el juego pelean a su manera aunque sean élite. */
    public static boolean followsElite(LivingEntity mob) {
        return mob instanceof Mob it && !(mob instanceof Creeper) && AiRules.steerable(mob.getType()) && !ranged(it);
    }

    /** Vuelve a mirar qué perfil le toca: ha cambiado de variante o de élite. */
    public void reconsider(LivingEntity mob) {
        Entry entry = entries.remove(mob.getUniqueId());
        if (entry != null) {
            entry.goals.remove();
        }
        if (enabled.getAsBoolean() && mob instanceof Mob) {
            arrived.add(mob.getUniqueId());
        }
    }

    /** Su casa y hasta dónde se aleja de ella; se guarda con la criatura. */
    public static void guard(LivingEntity mob, Location home, double radius) {
        var data = mob.getPersistentDataContainer();
        data.set(HOME, PersistentDataType.STRING, home.getX() + "," + home.getY() + "," + home.getZ());
        data.set(RADIUS, PersistentDataType.DOUBLE, radius);
    }

    public int count() {
        return entries.size();
    }

    int shifts() {
        return shifts.size();
    }

    public double averageMillis() {
        return passes == 0 ? 0 : nanos / 1_000_000.0 / passes;
    }

    /** Para {@code /mobadmin ai}: perfil, qué hace, a quién ataca y si la mueve el cerebro o el juego. */
    public record Report(String profile, Mode mode, String target, Act act, boolean moving, boolean ownSenses) {
    }

    public Optional<Report> report(LivingEntity mob) {
        return Optional.ofNullable(entries.get(mob.getUniqueId())).map(entry -> new Report(entry.profile.id(),
                entry.mind.mode(), Optional.ofNullable(target(mob)).map(Entity::getName).orElse("-"), entry.decision.act(),
                entry.moving, entry.definition != null));
    }

    /** Suelta a todas y vuelve a mirar qué perfil le toca a cada una. */
    public void reload() {
        stop();
        if (enabled.getAsBoolean()) {
            for (World world : Bukkit.getWorlds()) {
                world.getEntitiesByClass(Mob.class).forEach(mob -> arrived.add(mob.getUniqueId()));
                tnt.addAll(world.getEntitiesByClass(TNTPrimed.class));
            }
        }
    }

    public void stop() {
        entries.values().forEach(entry -> entry.goals.remove());
        entries.clear();
        arrived.clear();
        tnt.clear();
        shifts.clear();
    }

    // ------------------------------------------------------------ Quién piensa

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (!enabled.getAsBoolean()) {
            return;
        }
        if (event.getEntity() instanceof Mob mob && AiRules.control(mob.getType(), true) != Control.NONE) {
            arrived.add(mob.getUniqueId());
        } else if (event.getEntity() instanceof TNTPrimed primed) {
            tnt.add(primed);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        UUID id = event.getEntity().getUniqueId();
        arrived.remove(id);
        entries.remove(id);
        if (event.getEntity() instanceof TNTPrimed primed) {
            tnt.remove(primed);
        }
    }

    private void welcome() {
        for (UUID id : List.copyOf(arrived)) {
            if (Bukkit.getEntity(id) instanceof Mob mob && mob.isValid() && !entries.containsKey(id)) {
                take(mob);
            }
        }
        arrived.clear();
    }

    /** Le pone cerebro si algún perfil le corresponde. */
    void take(Mob mob) {

        if (com.sack.rpgroll.mobs.parts.PartsService.isPart(mob)) {
            return;
        }
        MobDefinition definition = links.definition().apply(mob).orElse(null);
        if (AiRules.control(mob.getType(), definition != null) == Control.NONE) {
            return;
        }
        String written = definition != null ? definition.ai().profile() : links.variantProfile().apply(mob).orElse(null);
        String id = written;
        if (id == null) {
            Origin origin = definition != null || links.owned().test(mob) ? Origin.OWN : origin(mob.getEntitySpawnReason());
            id = definition != null && definition.bossBar().enabled() ? "boss"
                    : rules.get().profile(mob.getType(), origin).orElse(definition == null ? null : "brute");
        }
        AiProfile profile = id == null || id.equals("none") ? null : profiles.get(id).orElse(null);
        if (profile == null || definition != null && !fights(definition.ai())) {
            return;
        }
        if (definition != null) {
            profile = adapted(profile, definition.ai());
        }
        Double radius = mob.getPersistentDataContainer().get(RADIUS, PersistentDataType.DOUBLE);
        if (radius != null) {
            profile = profile.withHome(radius);
        }
        entries.put(mob.getUniqueId(), new Entry(mob, profile, definition, written != null, new Mind(home(mob, profile))));
        entries.get(mob.getUniqueId()).next = tick + Math.floorMod(mob.getUniqueId().hashCode(), DECIDE_EVERY);
    }

    /** Las que solo pasean, vigilan o se quedan quietas siguen con sus {@code goals}. */
    private static boolean fights(AIBehaviorDef ai) {
        List<String> goals = ai.goals().stream().map(goal -> goal.toUpperCase(java.util.Locale.ROOT)).toList();
        return goals.contains("ATTACK_PLAYERS") && !goals.contains("STAY_STILL");
    }

    /** Lo que escribe la criatura manda sobre su perfil: hasta dónde ve, a qué paso va y con cuánta vida huye. */
    static AiProfile adapted(AiProfile p, AIBehaviorDef ai) {
        AiProfile.Senses s = p.senses();
        AiProfile.Move m = p.move();
        boolean flees = ai.fleeHealthPercent() > 0 && ai.goals().stream().anyMatch("FLEE"::equalsIgnoreCase);
        return new AiProfile(p.id(), p.style(),
                new AiProfile.Senses(s.sight() > 0 ? s.sight() : ai.aggroRange(), s.fov(), s.hearing(), s.noticeMillis(),
                        s.memoryMillis(), s.track()),
                p.target(), new AiProfile.Move(m.min(), m.speed() * ai.moveSpeed(), m.retreatSpeed() * ai.moveSpeed(),
                        m.circle(), m.flankShield(), m.zigzag(), m.restMillis(), m.patienceMillis(), m.dodgeMillis(),
                        m.intercept()),
                p.group(), flees ? new AiProfile.Flee(ai.fleeHealthPercent() / 100, p.flee().forMillis(),
                        Math.max(1, p.flee().times())) : p.flee(),
                p.stuck(), p.homeRadius(), p.avoidBlasts(), p.warnings());
    }

    static Origin origin(SpawnReason reason) {
        return switch (reason) {
            case SPAWNER, TRIAL_SPAWNER -> Origin.SPAWNER;
            case CUSTOM, COMMAND -> Origin.PLUGIN;
            default -> Origin.NATURAL;
        };
    }

    /** Su sitio: donde apareció. Solo se guarda en quien tiene zona, para que lo recuerde al recargarse su chunk. */
    private static Vec home(Mob mob, AiProfile profile) {
        Vec here = vec(mob.getLocation());
        if (profile.homeRadius() <= 0) {
            return here;
        }
        String saved = mob.getPersistentDataContainer().get(HOME, PersistentDataType.STRING);
        if (saved != null) {
            String[] parts = saved.split(",");
            return new Vec(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
        }
        mob.getPersistentDataContainer().set(HOME, PersistentDataType.STRING, here.x() + "," + here.y() + "," + here.z());
        return here;
    }

    // ------------------------------------------------------------ Cada pasada

    @Override
    public void run() {

        if (!enabled.getAsBoolean()) {
            if (!entries.isEmpty()) {
                stop();
            }
            return;
        }
        long start = System.nanoTime();
        welcome();
        if (tick % DECIDE_EVERY == 0) {
            shareTurns();
            long now = clock.getAsLong();
            noises.values().removeIf(when -> now - when > NOISE);
        }
        entries.values().stream().filter(entry -> entry.next <= tick).sorted(Comparator.comparingLong(entry -> entry.next))
                .limit(rules.get().perPass()).toList().forEach(this::think);
        tick += INTERVAL;
        passes++;
        nanos += System.nanoTime() - start;
    }

    private void think(Entry entry) {

        Mob mob = entry.mob;
        if (!mob.isValid() || mob.isDead()) {
            entries.remove(mob.getUniqueId());
            return;
        }
        Location location = mob.getLocation();
        if (mob.getWorld().getPlayers().stream().noneMatch(player ->
                player.getLocation().distanceSquared(location) <= rules.get().active() * rules.get().active())) {
            entry.next = tick + IDLE_EVERY;
            rest(entry);
            return;
        }
        entry.next = tick + DECIDE_EVERY;

        Situation situation = look(entry, location);
        UUID before = entry.mind.target();
        Decision decision = Brain.decide(entry.profile, entry.mind, situation, clock.getAsLong(), random);
        entry.decision = apply(entry, decision, situation);
        if (entry.mind.target() != null && !entry.mind.target().equals(before)) {
            alert(entry, entry.mind.target());
        }
    }

    private static void rest(Entry entry) {
        entry.decision = Decision.NONE;
        entry.goals.release();
        entry.goals.hold(false);
    }

    /** Un turno por persona atacada, entre las que se turnan; y un lado para cada una de las que buscan a la misma. */
    private void shareTurns() {

        Map<UUID, List<Entry>> groups = new HashMap<>();
        Map<UUID, Integer> searching = new HashMap<>();
        for (Entry entry : entries.values()) {
            entry.mind.turn(Squads.Turn.ALONE);
            if (entry.mind.mode() == Mode.SEARCH && entry.mind.quarry() != null) {
                entry.mind.searchTurn(searching.merge(entry.mind.quarry(), 1, Integer::sum) - 1);
            }
            if (entry.profile.group().attackers() > 0 && entry.mind.target() != null) {
                groups.computeIfAbsent(entry.mind.target(), id -> new ArrayList<>()).add(entry);
            }
        }
        // Sin nadie cerca no deciden, y siguen apuntando a quien se desconectó.
        groups.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
        shifts.keySet().retainAll(groups.keySet());
        groups.forEach((id, group) -> {
            Player target = Bukkit.getPlayer(id);
            if (group.size() < 2) {
                return;
            }
            Vec at = vec(target.getLocation());
            AiProfile.Group first = group.getFirst().profile.group();
            double yaw = target.getLocation().getYaw();
            List<Squads.Fighter> fighters = group.stream().map(entry -> new Squads.Fighter(entry.mob.getUniqueId(),
                    entry.at.distance(at), at.faces(yaw, entry.at, Brain.FRONT))).toList();
            int attackers = group.stream().mapToInt(entry -> entry.profile.group().attackers()).max().orElse(1);
            var turns = first.surround()
                    ? shifts.computeIfAbsent(id, who -> new Squads.Shift())
                            .turns(fighters, attackers, first.turnMillis(), clock.getAsLong())
                    : Squads.turns(fighters, attackers, first.turnMillis(), clock.getAsLong());
            group.forEach(entry -> entry.mind.turn(turns.get(entry.mob.getUniqueId())));
        });
    }

    private void alert(Entry by, UUID target) {

        double range = by.profile.group().alert();
        Player player = Bukkit.getPlayer(target);
        if (range <= 0 || player == null || !(by.mob instanceof Enemy) || links.arena().apply(by.mob) != null) {
            return;
        }
        for (Entry other : entries.values()) {
            if (other != by && other.mob instanceof Enemy && !NEUTRAL.contains(other.mob.getType())
                    && !other.mind.busy() && other.profile.group().alert() > 0 && other.at.distance(by.at) <= range
                    && other.mob.getWorld().equals(by.mob.getWorld()) && free(other.mob)
                    && links.arena().apply(other.mob) == null) {
                other.mind.heard(target, vec(player.getLocation()), clock.getAsLong());
                other.next = Math.min(other.next, tick + 4);
            }
        }
    }

    // ------------------------------------------------------------ Mirar alrededor

    private Situation look(Entry entry, Location location) {

        Mob mob = entry.mob;
        Vec at = vec(location);
        entry.moving = at.distance(entry.at) > 0.4;
        entry.at = at;
        entry.health = share(mob);
        entry.ranged = ranged(mob) || entry.explicit && entry.definition != null
                && entry.profile.style() == AiProfile.Style.KEEP;

        Collection<Player> arena = links.arena().apply(mob);
        boolean hunting = arena != null && links.hunting().test(mob);
        double sight = entry.profile.senses().sight() > 0 ? entry.profile.senses().sight() : followRange(mob);
        UUID vanilla = mob.getTarget() instanceof Player player ? player.getUniqueId() : null;
        List<Candidate> candidates = candidates(entry, at, arena, sight, vanilla);

        List<Ally> allies = new ArrayList<>();
        for (Entry other : entries.values()) {
            if (other != entry && other.mob instanceof Enemy && other.at.distance(at) <= ALLIES
                    && other.mob.getWorld().equals(mob.getWorld())) {
                allies.add(new Ally(other.mob.getUniqueId(), other.at, other.ranged, other.health, other.mind.target()));
            }
        }
        return new Situation(at, location.getYaw(), entry.health, sight, entry.ranged, entry.definition != null,
                free(mob), links.attacking().test(mob), arena != null && !hunting, arena != null && hunting,
                entry.moving, entry.control != Control.AIM && !links.airborne().test(mob) && blocked(entry), vanilla, candidates, allies, blasts(mob));
    }

    private List<Candidate> candidates(Entry entry, Vec at, Collection<Player> arena, double sight, UUID vanilla) {

        World world = entry.mob.getWorld();
        double range = Math.max(48, sight * 2);
        List<Player> players = (arena != null ? arena : world.getPlayers()).stream()
                .filter(player -> player.getWorld().equals(world) && attackable(player)
                        && (arena != null || vec(player.getLocation()).distance(at) <= range))
                .sorted(Comparator.comparingDouble((Player player) -> player.getUniqueId().equals(entry.mind.target())
                        || player.getUniqueId().equals(vanilla) ? -1 : vec(player.getLocation()).distance(at))).toList();

        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            double distance = vec(player.getLocation()).distance(at);
            boolean using = player.isHandRaised();
            Material used = using ? player.getInventory().getItem(player.getHandRaised()).getType() : Material.AIR;
            boolean eating = using && (used.isEdible() || used == Material.POTION || used == Material.MILK_BUCKET);
            boolean hides = entry.definition != null && (player.isInvisible() && distance > 3
                    || player.isSneaking() && distance > sight * 0.6 && !player.getUniqueId().equals(entry.mind.target()));
            candidates.add(new Candidate(player.getUniqueId(), vec(player.getLocation()), player.getLocation().getYaw(),
                    !hides && (arena != null || i < LOOKS && entry.mob.hasLineOfSight(player)),
                    !player.isSneaking() && (player.isSprinting() || eating || noises.containsKey(player.getUniqueId())),
                    share(player), player.isBlocking(),
                    using && (used == Material.BOW || used == Material.CROSSBOW || used == Material.TRIDENT), eating));
        }
        return candidates;
    }

    /** ¿Es un jugador de verdad al que se puede pegar? Los NPC y los que van en vanish no cuentan. */
    private static boolean attackable(Player player) {
        return AttackRunner.fights(player) && !player.hasMetadata("NPC") && !player.hasMetadata("vanished");
    }

    /** No va montada, atada, dormida, escondida ni a punto de estallar. */
    private boolean free(Mob mob) {
        return mob.hasAI() && mob.isAware() && !mob.isInsideVehicle() && !mob.isLeashed() && !mob.isSleeping()
                && !links.hidden().test(mob) && !(mob instanceof Creeper creeper && creeper.getFuseTicks() > 0);
    }

    /** ¿Ataca de lejos por sí misma, con su arma o sus hechizos? */
    public static boolean ranged(Mob mob) {
        if (CASTERS.contains(mob.getType())) {
            return true;
        }
        ItemStack hand = mob.getEquipment().getItemInMainHand();
        return switch (hand.getType()) {
            case BOW, CROSSBOW, TRIDENT -> true;
            default -> false;
        };
    }

    /** ¿No tiene camino hasta su objetivo? Buscar una ruta cuesta: solo si se ha parado, está a otra altura o ya estaba en duda. */
    private boolean blocked(Entry entry) {
        UUID quarry = entry.mind.quarry();
        Player target = quarry == null ? null : Bukkit.getPlayer(quarry);
        if (target == null || !target.getWorld().equals(entry.mob.getWorld())
                || Brain.reaches(entry.at, vec(target.getLocation()))
                || entry.moving && !entry.mind.doubts()
                        && Math.abs(target.getLocation().getY() - entry.at.y()) < 1.5) {
            entry.blocked = false;
            return false;
        }
        if (tick < entry.nextRoute) {
            return entry.blocked;
        }
        entry.nextRoute = tick + ROUTE_EVERY;
        entry.blocked = !reachable(entry.mob, target);
        return entry.blocked;
    }

    private static boolean reachable(Mob mob, Player target) {
        var path = mob.getPathfinder().findPath(target);
        Location end = path == null ? null : path.getFinalPoint();
        if (end == null) {
            return false;
        }
        Location at = target.getLocation();
        return Math.hypot(end.getX() - at.getX(), end.getZ() - at.getZ()) <= 2 && Math.abs(end.getY() - at.getY()) < 1.5;
    }

    private List<Vec> blasts(Mob mob) {
        List<Vec> blasts = new ArrayList<>();
        for (TNTPrimed primed : tnt) {
            if (primed.getWorld().equals(mob.getWorld())) {
                blasts.add(vec(primed.getLocation()));
            }
        }
        for (Entry other : entries.values()) {
            if (other.mob != mob && other.mob instanceof Creeper creeper && creeper.getFuseTicks() > 0
                    && creeper.getWorld().equals(mob.getWorld())) {
                blasts.add(vec(creeper.getLocation()));
            }
        }
        return blasts;
    }

    // ------------------------------------------------------------ Hacer

    private Decision apply(Entry entry, Decision decision, Situation situation) {

        Mob mob = entry.mob;
        Player target = decision.target() == null ? null : Bukkit.getPlayer(decision.target());

        if (target != null && !target.equals(mob.getTarget())) {
            mob.setTarget(target);
            if (entry.control == Control.WALK) {
                // Su objetivo lo guarda otra parte del juego: no se puede saber si lo aceptó.
                angry(mob, target);
            } else if (!target.equals(mob.getTarget())) {
                // Otro plugin no quiere: región segura, mascota, tregua…
                entry.mind.ignore(target.getUniqueId(), clock.getAsLong() + REFUSED);
                rest(entry);
                return Decision.NONE;
            }
        } else if (target == null && mob.getTarget() instanceof Player
                && (decision.act() != Act.NONE || entry.definition != null)) {
            mob.setTarget(null);
        }
        entry.goals.hold(decision.holdsTarget());
        if (links.airborne().test(mob)) {
            entry.goals.stay(null); // la lleva FlightService
            return decision;
        }

        switch (decision.act()) {
            case NONE -> entry.goals.release();
            case ATTACK -> {
                // Con un arco dispara el juego; quien solo tiene habilidades, si se le suelta, va a pegarse a él.
                if (target != null && !ranged(mob) && holds(entry, target)) {
                    entry.goals.stay(target);
                } else {
                    entry.goals.release();
                }
            }
            case DODGE -> dodge(entry, decision);
            case STAY -> entry.goals.stay(null);
            case LEAP -> {
                entry.goals.release();
                leap(mob, target);
            }
            case MOVE -> move(entry, decision, target);
            case COVER -> cover(entry, target, situation);
        }
        return decision;
    }

    private static void move(Entry entry, Decision decision, Player target) {
        boolean wet = entry.mob.isInWater();
        for (Vec goal : decision.goals()) {
            Location spot = Ground.spot(entry.mob.getWorld(), goal, wet);
            if (spot != null) {
                entry.goals.go(spot, decision.speed(), target);
                return;
            }
        }
        entry.goals.release();
    }

    /** Los piglins solo hacen caso de con quién están enfadados. */
    private static void angry(Mob mob, Player target) {
        if (mob instanceof org.bukkit.entity.PiglinAbstract) {
            mob.setMemory(MemoryKey.ANGRY_AT, target.getUniqueId());
        }
    }

    /** Un salto corto al primer lado con sitio. En el aire no se impulsa, salvo que vuele. */
    private static void dodge(Entry entry, Decision decision) {

        Mob mob = entry.mob;
        entry.goals.release();
        boolean flies = FLYERS.contains(mob.getType());
        if (!flies && !mob.isOnGround()) {
            return;
        }
        for (Vec side : decision.goals()) {
            if (flies ? Ground.open(mob.getWorld(), side) : Ground.spot(mob.getWorld(), side, false) != null) {
                double dx = side.x() - entry.at.x();
                double dz = side.z() - entry.at.z();
                double length = Math.max(0.01, Math.hypot(dx, dz));
                mob.setVelocity(new Vector(dx / length * 0.6, flies ? 0 : 0.25, dz / length * 0.6));
                return;
            }
        }
    }

    private static void leap(Mob mob, Player target) {
        Vector to = target.getLocation().toVector().subtract(mob.getLocation().toVector());
        double up = Math.max(0, to.getY());
        double flat = Math.hypot(to.getX(), to.getZ());
        double push = flat < 0.01 ? 0 : Math.min(0.6, flat * 0.13) / flat;
        // Lo justo para subir esa altura y un poco más, con la gravedad del juego.
        mob.setVelocity(new Vector(to.getX() * push, Math.sqrt(2 * 0.08 * (up + 0.9)), to.getZ() * push));
    }

    /** Al sitio más cercano donde no le vea; si no hay, lejos. */
    private static void cover(Entry entry, Player target, Situation situation) {

        Location here = entry.mob.getLocation();
        if (!Ground.exposed(target, here)) {
            entry.goals.stay(null);
            return;
        }
        if (entry.goals.steering() && entry.moving) {
            return;
        }
        double back = vec(target.getLocation()).angleTo(situation.self());
        for (int distance : new int[] {4, 8, 12}) {
            for (int turn : new int[] {0, 45, -45, 90, -90, 135, -135}) {
                Location spot = Ground.spot(here.getWorld(), situation.self().polar(back + turn, distance), false);
                if (spot != null && !Ground.exposed(target, spot)) {
                    entry.goals.go(spot, entry.profile.move().retreatSpeed(), null);
                    return;
                }
            }
        }
        move(entry, Decision.move(null, List.of(situation.self().polar(back, 14), situation.self().polar(back + 50, 14),
                situation.self().polar(back - 50, 14)), entry.profile.move().retreatSpeed()), null);
    }

    // ------------------------------------------------------------ Lo que pasa

    /** Las de {@code mobs/} no usan la vista del juego contra jugadores: ve por la espalda y no oye. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player
                && event.getReason() == EntityTargetEvent.TargetReason.CLOSEST_PLAYER) {
            Entry entry = entries.get(event.getEntity().getUniqueId());
            if (entry != null && entry.definition != null && !player.getUniqueId().equals(entry.mind.target())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {

        Entity from = event.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Entity shooter
                ? shooter : event.getDamager();
        if (from instanceof Player player) {
            noises.put(player.getUniqueId(), clock.getAsLong());
            Entry victim = entries.get(event.getEntity().getUniqueId());
            if (victim != null && attackable(player)) {
                victim.mind.hurt(player.getUniqueId(), vec(player.getLocation()), event.getFinalDamage(),
                        clock.getAsLong());
                victim.next = Math.min(victim.next, tick + INTERVAL);
            }
        } else if (event.getEntity() instanceof Player) {
            Entry attacker = entries.get(from.getUniqueId());
            if (attacker != null && from == event.getDamager()) {
                attacker.mind.landed(clock.getAsLong());
                attacker.next = Math.min(attacker.next, tick + INTERVAL);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        noises.put(event.getPlayer().getUniqueId(), clock.getAsLong());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player) {
            noises.put(player.getUniqueId(), clock.getAsLong());
        }
    }

    // ------------------------------------------------------------

    private static Vec vec(Location at) {
        return new Vec(at.getX(), at.getY(), at.getZ());
    }

    private static double share(LivingEntity entity) {
        var max = VariantApplier.instance(entity, "max_health");
        return max == null || max.getValue() <= 0 ? 1 : Math.clamp(entity.getHealth() / max.getValue(), 0, 1);
    }

    private static double followRange(Mob mob) {
        var range = VariantApplier.instance(mob, "follow_range");
        return range == null ? 16 : Math.max(16, Math.min(48, range.getValue()));
    }

}
