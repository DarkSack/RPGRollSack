package com.sack.rpgroll.combat.integration;

import com.sack.rpgroll.magic.api.MagicAPI;
import com.sack.rpgroll.magic.core.SpellCastTrigger;
import com.sack.rpgroll.magic.item.MagicItemFactory;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Lo que Combat usa de RPGRoll-Magic, si está instalado: sus hechizos los lanza siempre Magic. */
public final class MagicBridge {

    private MagicBridge() {
    }

    /** Si un clic izquierdo al aire con este ítem lanza el hechizo elegido: entonces el clic es de Magic, no un ataque. */
    public static boolean castsOnLeftClick(Player player, ItemStack item) {
        return Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Magic") && Bridge.castsOnLeftClick(player, item);
    }

    /**
     * Lanza un hechizo de Magic como si lo lanzara el jugador: Magic cobra su maná y aplica su recarga.
     *
     * @return si salió; si no, el jugador ya sabe por qué
     */
    public static boolean cast(Player player, String spell) {
        if (!Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Magic")) {
            return false;
        }
        return Bridge.cast(player, spell);
    }

    /** Aparte para que las clases de Magic solo se carguen si el plugin está. */
    private static final class Bridge {
        static boolean cast(Player player, String spell) {
            if (!MagicAPI.isReady()) {
                return false;
            }
            var result = MagicAPI.get().cast(spell, player);
            result.reasons().forEach(player::sendMessage);
            return result.success();
        }

        static boolean castsOnLeftClick(Player player, ItemStack item) {
            if (!MagicAPI.isReady() || MagicItemFactory.getCatalystId(item) == null) {
                return false;
            }
            MagicAPI magic = MagicAPI.get();
            String spell = magic.getSpellbookManager().getOrLoad(player).selectedSpellId();
            return spell != null && magic.getSpellManager().get(spell)
                    .filter(s -> s.trigger() == SpellCastTrigger.LEFT_CLICK).isPresent();
        }
    }
}
