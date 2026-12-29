package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.station.Kitchen;
import com.sack.rpgroll.common.lang.LangManager;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un jugador que come, con lo que el servidor guardaría de él. */
public final class Diner {

    /** Lo que hace de verdad {@link PlayerBody}, apuntado. */
    final class Body implements NutritionService.Body {

        @Override
        public void attribute(Player player, String key, String attribute, double amount) {
            if (amount == 0) {
                modifiers.remove(key + "/" + attribute);
            } else {
                modifiers.put(key + "/" + attribute, amount);
            }
            health = Math.min(health, maxHealth(player));
            writes++;
        }

        @Override
        public double maxHealth(Player player) {
            return 20 + modifiers.getOrDefault("discoveries/max_health", 0.0);
        }

        @Override
        public void potion(Player player, String type, int level, int ticks) {
            potions.add("+" + type + level + "@" + ticks);
        }

        @Override
        public void endPotion(Player player, String type, int level, int ticksLeft) {
            potions.add("-" + type);
        }
    }

    /** La sed y la stamina de Extras. */
    static final class Extras implements NutritionService.Needs {
        double thirst = 10;
        double stamina;
        boolean broken;
        /** Lo que dice el archivo de Extras; se nota al recargar. */
        boolean on = true;
        private boolean seen = true;

        @Override
        public void refresh() {
            seen = on;
        }

        @Override
        public boolean hasThirst() {
            return seen;
        }

        @Override
        public double thirst(Player player) {
            return thirst;
        }

        @Override
        public void drink(Player player, double amount) {
            if (broken) {
                throw new IllegalStateException("prueba");
            }
            thirst += amount;
        }

        @Override
        public void stamina(Player player, double amount) {
            stamina += amount;
        }
    }

    ContentRegistry content = Bundled.get();
    final Map<String, Double> modifiers = new TreeMap<>();
    final List<String> potions = new ArrayList<>();
    final List<String> applied = new ArrayList<>();
    final Map<NamespacedKey, Object> saved = new HashMap<>();
    final LangManager lang = mock(LangManager.class);
    public final Player player = mock(Player.class);
    double health = 20;
    int writes;
    Extras extras;
    public NutritionService service;

    public Diner() {
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(player.getPersistentDataContainer()).thenReturn(pdc);
        when(player.getUniqueId()).thenReturn(new UUID(0, 3));
        when(pdc.get(any(), any(PersistentDataType.class))).thenAnswer(i -> saved.get(i.<NamespacedKey>getArgument(0)));
        doAnswer(i -> saved.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(PersistentDataType.class), any());
        doAnswer(i -> saved.remove(i.<NamespacedKey>getArgument(0))).when(pdc).remove(any());
        when(player.getHealth()).thenAnswer(i -> health);
        when(player.isDead()).thenAnswer(i -> health <= 0);
        doAnswer(i -> health = i.getArgument(0)).when(player).setHealth(anyDouble());
        when(lang.component(any(), any(Object[].class))).thenReturn(net.kyori.adventure.text.Component.empty());
        start();
        service.join(player);
    }

    void start() {
        service = new NutritionService(this::kitchen, new Body(), extras, (p, id) -> applied.add(id), lang, () -> "es");
    }

    private Kitchen kitchen() {
        Effort effort = new Effort(content);
        return new Kitchen(content, effort, new NutrientTable(content, effort), null, null, null, Map.of());
    }

    static ItemStack item(String id) {
        return Live.stack(own(id), 1);
    }

    static ItemStack shared(ItemStack item) {
        org.mockito.Mockito.when(item.getPersistentDataContainer().has(new org.bukkit.NamespacedKey("rpgroll_cooking", "shared"),
                org.bukkit.persistence.PersistentDataType.BOOLEAN)).thenReturn(true);
        return item;
    }

    public void eat(String... ids) {
        for (String id : ids) {
            service.eat(player, item(id));
        }
    }

    Profile profile() {
        return service.view(player).profile();
    }

    /** Sale y entra: el servidor guarda la vida y los modificadores temporales se pierden. */
    void rejoin() {
        service.quit(player);
        modifiers.clear();
        health = Math.min(health, 20);
        start();
        service.join(player);
    }

    void seconds(int n) {
        for (int i = 0; i < n; i++) {
            service.tick();
        }
    }

    /** Prueba tantos platos distintos. */
    void taste(int n) {
        content.items().stream().filter(i -> i.kind().edible()).limit(n).forEach(i -> eat(i.id()));
    }
}
