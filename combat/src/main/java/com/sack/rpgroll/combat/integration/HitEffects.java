package com.sack.rpgroll.combat.integration;

import com.sack.rpgroll.combat.model.OnHit;
import com.sack.rpgroll.effects.api.EffectsAPI;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Lo que un golpe le pone a su objetivo: estados de RPGRoll-Effects (si está) y pociones. */
public final class HitEffects {

    private HitEffects() {
    }

    public static void apply(List<OnHit> effects, Player attacker, LivingEntity target) {
        for (OnHit hit : effects) {
            if (ThreadLocalRandom.current().nextDouble() >= hit.chance()) {
                continue;
            }
            if (hit.potion() != null) {
                PotionEffectType type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(hit.potion()));
                if (type != null) {
                    target.addPotionEffect(new PotionEffect(type, hit.ticks(), hit.amplifier()));
                }
            } else if (Bukkit.getPluginManager().isPluginEnabled("RPGRoll-Effects")) {
                Bridge.apply(hit.effect(), attacker, target);
            }
        }
    }

    /** Aparte para que la clase de Effects solo se cargue si el plugin está. */
    private static final class Bridge {
        static void apply(String effect, Player attacker, LivingEntity target) {
            if (EffectsAPI.isReady()) {
                EffectsAPI.get().apply(effect, target, attacker);
            }
        }
    }
}
