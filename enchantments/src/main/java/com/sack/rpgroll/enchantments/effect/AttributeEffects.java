package com.sack.rpgroll.enchantments.effect;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Atributos mientras se cumpla el encantamiento. En cada pasada de PASSIVE se anotan los que tocan
 * ({@link #want}) y al cerrarla ({@link #settle}) se quitan los que ya no: al soltar el ítem, o al
 * dejar de cumplirse su condición, el atributo vuelve solo. Son pasajeros: no se guardan con el jugador.
 */
public class AttributeEffects {

    private record Wanted(Attribute attribute, AttributeModifier modifier) {
    }

    private final Plugin plugin;
    private final Map<UUID, Map<NamespacedKey, Wanted>> applied = new HashMap<>();
    private final Map<UUID, Map<NamespacedKey, Wanted>> wanted = new HashMap<>();
    private final Set<String> warned = new HashSet<>();

    AttributeEffects(Plugin plugin) {
        this.plugin = plugin;
    }

    void want(Player player, String rawAttribute, double amount, String rawOperation, String source) {

        NamespacedKey name = NamespacedKey.fromString(rawAttribute.trim().toLowerCase(Locale.ROOT));
        Attribute attribute = name == null ? null : Registry.ATTRIBUTE.get(name);

        if (attribute == null) {
            if (warned.add(rawAttribute)) {
                plugin.getLogger().warning("✘ Atributo inválido en efecto de encantamiento: " + rawAttribute);
            }
            return;
        }

        if (amount == 0) {
            return;
        }

        AttributeModifier.Operation operation = switch (rawOperation.trim().toLowerCase(Locale.ROOT)) {
            case "multiply" -> AttributeModifier.Operation.MULTIPLY_SCALAR_1;
            case "multiply_base", "percent" -> AttributeModifier.Operation.ADD_SCALAR;
            default -> AttributeModifier.Operation.ADD_NUMBER;
        };

        NamespacedKey key = new NamespacedKey(plugin,
                ("passive/" + source + "/" + name.getKey()).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_"));

        wanted.computeIfAbsent(player.getUniqueId(), id -> new HashMap<>())
                .put(key, new Wanted(attribute, new AttributeModifier(key, amount, operation)));
    }

    /** Deja al jugador con lo anotado en esta pasada y nada más. */
    public void settle(Player player) {

        Map<NamespacedKey, Wanted> now = wanted.remove(player.getUniqueId());
        Map<NamespacedKey, Wanted> before = applied.remove(player.getUniqueId());

        if (now == null && before == null) {
            return;
        }

        Map<NamespacedKey, Wanted> next = now == null ? Map.of() : now;

        if (before != null) {
            before.forEach((key, old) -> {
                if (!old.equals(next.get(key))) {
                    AttributeInstance instance = player.getAttribute(old.attribute());
                    if (instance != null) {
                        instance.removeModifier(key);
                    }
                }
            });
        }

        next.forEach((key, one) -> {
            AttributeInstance instance = player.getAttribute(one.attribute());
            // Tras morir el jugador es una entidad nueva: aunque ya estuviera anotado, puede no tenerlo.
            if (instance != null && instance.getModifier(key) == null) {
                instance.addTransientModifier(one.modifier());
            }
        });

        if (!next.isEmpty()) {
            applied.put(player.getUniqueId(), next);
        }
    }

    public void forget(Player player) {
        wanted.remove(player.getUniqueId());
        settle(player);
    }

    public void shutdown() {
        Bukkit.getOnlinePlayers().forEach(this::forget);
    }

}
