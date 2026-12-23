package com.sack.rpgroll.mobs.integration;

import com.sack.rpgroll.common.integration.SoftDepend;
import com.sack.rpgroll.magic.api.CreatureCast;
import com.sack.rpgroll.magic.api.MagicAPI;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Reach;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction.Spells;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** RPGRoll-Magic (softdepend). Se mira en cada uso: puede apagarse o recargarse con el servidor en marcha. */
public final class MagicBridge {

    private static final String PLUGIN = "RPGRoll-Magic";

    private final Plugin plugin;
    /** Si ese Magic sabe de criaturas (1.1.14); {@code null}, sin mirar aún. */
    private Boolean modern;

    public MagicBridge(Plugin plugin) {
        this.plugin = plugin;
    }

    public Spells spells() {
        return SoftDepend.enabled(PLUGIN) && modern() && MagicAPI.isReady() ? Installed.INSTANCE : Spells.NONE;
    }

    private boolean modern() {
        if (modern == null) {
            try {
                Class.forName("com.sack.rpgroll.magic.api.CreatureCast");
                modern = true;
            } catch (ClassNotFoundException e) {
                modern = false;
                plugin.getLogger().warning("⚠ Tu RPGRoll-Magic es anterior a la 1.1.14: los ataques que lanzan un hechizo"
                        + " no saldrán hasta que lo actualices.");
            }
        }
        return modern;
    }

    private static final class Installed implements Spells {

        private static final Installed INSTANCE = new Installed();

        @Override
        public boolean has(String id) {
            return MagicAPI.get().hasSpell(id);
        }

        @Override
        public Reach reach(String id) {
            double[] reach = MagicAPI.get().reach(id);
            return new Reach(reach[0], reach[1], MagicAPI.get().ignoredByCreatures(id));
        }

        @Override
        public void cast(String id, LivingEntity caster, Location aim, boolean fromAim, double power,
                Predicate<Player> victims, BiConsumer<Player, Double> damage) {
            MagicAPI.get().castAs(id, new CreatureCast(caster, aim, fromAim, power, victims, damage));
        }
    }

}
