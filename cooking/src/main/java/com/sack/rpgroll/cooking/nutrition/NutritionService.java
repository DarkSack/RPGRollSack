package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Feasts;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.nutrition.NutritionRules.Level;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.station.Kitchen;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Lo que cada jugador conectado ha comido y lo que gana con ello. Todo en el hilo del servidor. */
public final class NutritionService {

    /** Cada cuántos ticks se llama a {@link #tick()}. */
    public static final int PERIOD = 20;
    private static final int SAVE_EVERY = 60;
    private static final double VANILLA_HEALTH = 20;
    private static final int FOOD = 0;
    private static final int DRINK = 1;
    /** Lo que se alarga un efecto al comer de un banquete en compañía. */
    static final double COMPANY = 1.25;
    private static final List<String> SLOTS = List.of("effect_food", "effect_drink");
    private static final NamespacedKey KEY = new NamespacedKey(CookingItems.NAMESPACE, "nutrition");
    private static final Logger LOG = Logger.getLogger("RPGRoll-Cooking");

    /** Lo que se le hace a un jugador. */
    public interface Body {

        /** Pone, cambia o, con 0, quita ese modificador. {@code max_health} va en puntos; los demás, en fracción. */
        void attribute(Player player, String key, String attribute, double amount);

        double maxHealth(Player player);

        void potion(Player player, String type, int level, int ticks);

        /** La quita si es la que pusimos, no la de otro. */
        void endPotion(Player player, String type, int level, int ticksLeft);
    }

    /** La sed y la stamina de otro módulo. */
    public interface Needs {
        /** Vuelve a mirar qué tiene encendido. */
        void refresh();

        /** Si lleva la sed; si no, la hidratación es nuestra. */
        boolean hasThirst();

        double thirst(Player player);

        void drink(Player player, double amount);

        void stamina(Player player, double amount);
    }

    /**
     * @param ownHydration si la hidratación tiene barra propia
     * @param hearts       medios corazones de la colección
     */
    public record View(Profile profile, Level level, boolean ownHydration, double hydration, int hearts, FoodEffect food, FoodEffect drink) {
    }

    private static final class State {
        private Profile profile;
        private Level level = Level.NORMAL;
        private boolean dirty;
        /** Los efectos en marcha, como estaban al ponerlos. */
        private final FoodEffect[] running = new FoodEffect[2];
        private final Map<String, Double> applied = new HashMap<>();

        private Profile.Active active(int slot) {
            return slot == FOOD ? profile.food : profile.drink;
        }

        private void active(int slot, Profile.Active active) {
            if (slot == FOOD) {
                profile.food = active;
            } else {
                profile.drink = active;
            }
        }
    }

    private final Supplier<Kitchen> kitchen;
    private final Body body;
    private final Needs needs;
    private final BiConsumer<Player, String> rpgeffects;
    private final LangManager lang;
    private final Supplier<String> language;
    private final Map<UUID, State> states = new HashMap<>();
    private final Map<UUID, Player> players = new HashMap<>();
    private final Set<String> failed = new HashSet<>();
    private int ticks;

    /**
     * @param needs      los de Extras, o null
     * @param rpgeffects aplica un efecto de RPGRoll-Effects, o null
     */
    public NutritionService(Supplier<Kitchen> kitchen, Body body, Needs needs, BiConsumer<Player, String> rpgeffects, LangManager lang,
            Supplier<String> language) {
        this.kitchen = kitchen;
        this.body = body;
        this.needs = needs;
        this.rpgeffects = rpgeffects;
        this.lang = lang;
        this.language = language;
    }

    private ContentRegistry content() {
        return kitchen.get().content();
    }

    private NutritionRules rules() {
        return content().nutrition();
    }

    private boolean ownHydration() {
        return needs == null || !needs.hasThirst();
    }

    // ---- entrar y salir

    public void join(Player player) {
        State state = new State();
        byte[] bytes = player.getPersistentDataContainer().get(KEY, PersistentDataType.BYTE_ARRAY);
        state.profile = bytes == null ? new Profile(rules().start()) : ProfileCodec.read(bytes);
        states.put(player.getUniqueId(), state);
        players.put(player.getUniqueId(), player);
        if (state.profile.locked) {
            LOG.warning("No se entiende la nutrición de " + player.getName() + ": no se toca. /rpgcooking resetnutrition la empieza de cero.");
            return;
        }
        double had = state.profile.health;
        state.profile.health = -1;
        for (int slot : new int[]{FOOD, DRINK}) {
            state.running[slot] = state.active(slot) == null ? null : content().effect(state.active(slot).effect()).orElse(null);
        }
        double now = player.getHealth();
        double max = body.maxHealth(player);
        refresh(player, state);
        // Al cargar, Minecraft la recorta al máximo sin nuestros corazones. Si está por debajo, no fue eso.
        if (now > 0 && had > now && now >= Math.min(max, VANILLA_HEALTH)) {
            player.setHealth(Math.min(had, body.maxHealth(player)));
        }
    }

    public void quit(Player player) {
        State state = states.remove(player.getUniqueId());
        players.remove(player.getUniqueId());
        if (state != null) {
            state.profile.health = player.isDead() ? -1 : player.getHealth();
            save(player, state);
        }
    }

    private void save(Player player, State state) {
        state.dirty = false;
        if (!state.profile.locked) {
            player.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE_ARRAY, ProfileCodec.write(state.profile));
        }
    }

    /** El perfil de fábrica, también para uno que no se entiende. */
    public void reset(Player player) {
        State old = states.get(player.getUniqueId());
        if (old != null) {
            endEffects(player, old);
            old.applied.keySet().stream().toList().forEach(k -> set(player, old, k, 0));
        }
        player.getPersistentDataContainer().remove(KEY);
        join(player);
        save(player, states.get(player.getUniqueId()));
    }

    /** Han cambiado los YAML. */
    public void reload() {
        if (needs != null) {
            attempt("sed", needs::refresh);
        }
        states.forEach((id, state) -> {
            if (state.profile.locked) {
                return;
            }
            Player player = players.get(id);
            for (int slot : new int[]{FOOD, DRINK}) {
                Profile.Active active = state.active(slot);
                FoodEffect now = active == null ? null : content().effect(active.effect()).orElse(null);
                if (active != null && now == null) {
                    end(player, state, slot);
                }
                state.running[slot] = now;
            }
            refresh(player, state);
        });
    }

    /** Se apaga: escribe y deja a todos como los haría Minecraft. */
    public void close() {
        for (UUID id : List.copyOf(states.keySet())) {
            State state = states.get(id);
            Player player = players.get(id);
            quit(player);
            state.applied.keySet().stream().toList().forEach(k -> set(player, state, k, 0));
        }
    }

    // ---- comer y gastar

    /** Se comió uno de esos. */
    public void eat(Player player, ItemStack item) {
        State state = states.get(player.getUniqueId());
        if (state == null || state.profile.locked) {
            return;
        }
        String id = CookingItems.id(item).orElse(null);
        if (id == null) {
            if (item.getType() == Material.MILK_BUCKET) {
                endEffects(player, state);
            }
            Nutrients gives = kitchen.get().nutrients().of(new ItemRef(ItemRef.VANILLA, item.getType().name().toLowerCase(java.util.Locale.ROOT)));
            state.profile.feed(ownHydration() ? gives : gives.with(Nutrient.HYDRATION, 0)); // la de Minecraft ya la suma Extras
        } else {
            CookItem dish = content().item(id).filter(i -> i.kind().edible()).orElse(null);
            if (dish == null) {
                return;
            }
            dish(player, state, dish, Qualities.of(item).factor, Feasts.isShared(item) ? COMPANY : 1);
        }
        refresh(player, state);
        save(player, state);
    }

    private void dish(Player player, State state, CookItem dish, double quality, double company) {
        double longer = quality * company;
        Nutrients gives = kitchen.get().nutrients().of(dish.ref()).times(quality);
        int hearts = hearts(state);
        boolean first = state.profile.eat(dish.id(), ownHydration() ? gives : gives.with(Nutrient.HYDRATION, 0));
        FoodEffect effect = content().effect(dish.effect()).orElse(null);
        if (!ownHydration() && gives.get(Nutrient.HYDRATION) > 0) {
            attempt("sed", () -> needs.drink(player, gives.get(Nutrient.HYDRATION)));
        }
        if (effect != null) {
            start(player, state, dish.kind() == ItemKind.DRINK ? DRINK : FOOD, effect, longer);
        }
        tell(player, state, dish, effect, first);
        if (hearts(state) > hearts) {
            lang.send(player, "nutrition.heart", "count", tasted(state));
        }
    }

    private void start(Player player, State state, int slot, FoodEffect effect, double longer) {
        end(player, state, slot);
        int time = (int) Math.round(effect.ticks() * state.profile.durationFactor(rules()) * longer);
        state.active(slot, new Profile.Active(effect.id(), time));
        state.running[slot] = effect;
        effect.potions().forEach((type, level) -> body.potion(player, type, level, time));
        if (needs != null && effect.stamina() > 0) {
            attempt("stamina", () -> needs.stamina(player, effect.stamina()));
        }
        if (rpgeffects != null && effect.rpgeffects() != null) {
            attempt("rpgeffects " + effect.rpgeffects(), () -> rpgeffects.accept(player, effect.rpgeffects()));
        }
    }

    private void tell(Player player, State state, CookItem dish, FoodEffect effect, boolean first) {
        String name = dish.name(language.get());
        if (first) {
            player.sendActionBar(lang.component("nutrition.first", "dish", name, "count", tasted(state)));
        } else if (effect != null) {
            player.sendActionBar(effectLine(effect, state.active(dish.kind() == ItemKind.DRINK ? DRINK : FOOD).ticksLeft()));
        }
    }

    /** «Picante 0:45 · El fuego no te quema». */
    public Component effectLine(FoodEffect effect, int ticksLeft) {
        return lang.component("nutrition.effect", "effect", effect.name(language.get()), "time", time(ticksLeft), "about", effect.about(language.get()));
    }

    public static String time(int ticks) {
        int seconds = Math.ceilDiv(ticks, 20);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    /** Un fallo de otro módulo no quita la comida. Se avisa una vez. */
    private void attempt(String what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException | LinkageError e) {
            if (failed.add(what)) {
                LOG.log(java.util.logging.Level.SEVERE, "Nutrición: falla " + what, e);
            }
        }
    }

    public void spend(Player player, float exhaustion) {
        State state = states.get(player.getUniqueId());
        if (state != null && !state.profile.locked && exhaustion > 0) {
            state.profile.spend(exhaustion, rules(), ownHydration());
            state.dirty = true;
        }
    }

    /** Por cuánto se multiplica su cansancio. */
    public double exhaustion(Player player) {
        State state = states.get(player.getUniqueId());
        if (state == null) {
            return 1;
        }
        double out = state.level.compareTo(Level.BALANCED) >= 0 ? rules().hunger() : 1;
        for (FoodEffect effect : state.running) {
            out *= effect == null ? 1 : effect.exhaustion();
        }
        return out;
    }

    /** Por cuánto se multiplica la vida que da estar saciado. */
    public double regeneration(Player player) {
        State state = states.get(player.getUniqueId());
        return state != null && state.level.compareTo(Level.BALANCED) >= 0 ? rules().regeneration() : 1;
    }

    // ---- efectos

    public void died(Player player) {
        State state = states.get(player.getUniqueId());
        if (state != null) {
            endEffects(player, state);
            refresh(player, state);
            save(player, state);
        }
    }

    /** Al reaparecer, el servidor puede haber perdido los modificadores temporales. */
    public void respawned(Player player) {
        State state = states.get(player.getUniqueId());
        if (state != null) {
            state.applied.clear();
            refresh(player, state);
        }
    }

    private void endEffects(Player player, State state) {
        end(player, state, FOOD);
        end(player, state, DRINK);
    }

    private void end(Player player, State state, int slot) {
        Profile.Active active = state.active(slot);
        FoodEffect effect = state.running[slot];
        if (active != null && effect != null) {
            effect.potions().forEach((type, level) -> body.endPotion(player, type, level, active.ticksLeft()));
        }
        state.active(slot, null);
        state.running[slot] = null;
    }

    /** Cada {@link #PERIOD} ticks. */
    public void tick() {
        ticks++;
        states.forEach((id, state) -> {
            if (state.profile.locked) {
                return;
            }
            Player player = players.get(id);
            boolean warm = false;
            for (int slot : new int[]{FOOD, DRINK}) {
                Profile.Active active = state.active(slot);
                if (active == null) {
                    continue;
                }
                int left = active.ticksLeft() - PERIOD;
                state.active(slot, left <= 0 ? null : new Profile.Active(active.effect(), left));
                if (left <= 0) {
                    state.running[slot] = null; // la poción se acaba sola
                }
                state.dirty = true;
                warm |= state.running[slot] != null && state.running[slot].freezeProof();
            }
            if (warm && player.getFreezeTicks() > 0) {
                player.setFreezeTicks(0);
            }
            refresh(player, state);
            if (ticks % SAVE_EVERY == 0 && state.dirty) {
                save(player, state);
            }
        });
    }

    private boolean exists(String dish) {
        return content().item(dish).filter(i -> i.kind().edible()).isPresent();
    }

    /** Cuántos ha probado de los que siguen existiendo, como en la colección. */
    private long tasted(State state) {
        return state.profile.tried.stream().filter(this::exists).count();
    }

    private int hearts(State state) {
        return state.profile.hearts(rules(), this::exists);
    }

    /** Pone al día los atributos: solo escribe lo que cambia. */
    private void refresh(Player player, State state) {
        if (state.profile.locked) {
            return;
        }
        state.level = rules().level(state.profile.bars, ownHydration());
        double speed = state.level == Level.EXCELLENT ? rules().speed() : state.level == Level.LOW && rules().penalties() ? -rules().speed() : 0;
        set(player, state, "nutrition_level/mining_speed", speed);
        set(player, state, "nutrition_level/attack_speed", speed);
        set(player, state, "discoveries/max_health", hearts(state));
        for (int slot : new int[]{FOOD, DRINK}) {
            for (String attribute : FoodEffect.ATTRIBUTES) {
                set(player, state, SLOTS.get(slot) + "/" + attribute, state.running[slot] == null ? 0
                        : state.running[slot].attributes().getOrDefault(attribute, 0.0));
            }
        }
    }

    private void set(Player player, State state, String where, double amount) {
        if (state.applied.getOrDefault(where, 0.0) != amount) {
            int cut = where.indexOf('/');
            body.attribute(player, where.substring(0, cut), where.substring(cut + 1), amount);
            state.applied.put(where, amount);
        }
    }

    /** Null si no está conectado. */
    public View view(Player player) {
        State state = states.get(player.getUniqueId());
        if (state == null) {
            return null;
        }
        double[] thirst = {state.profile.bars.get(Nutrient.HYDRATION)};
        if (!ownHydration()) {
            attempt("sed", () -> thirst[0] = needs.thirst(player));
        }
        return new View(state.profile, state.level, ownHydration(), thirst[0], hearts(state), state.running[FOOD], state.running[DRINK]);
    }

    /** Lo que duraría para él. */
    public int duration(Player player, FoodEffect effect) {
        double factor = Optional.ofNullable(states.get(player.getUniqueId())).map(s -> s.profile.durationFactor(rules())).orElse(1.0);
        return (int) Math.round(effect.ticks() * factor);
    }
}
