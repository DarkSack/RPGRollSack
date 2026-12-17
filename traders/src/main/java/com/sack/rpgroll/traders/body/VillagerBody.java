package com.sack.rpgroll.traders.body;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;

import java.util.Optional;
import java.util.function.Consumer;

/** Aldeano con oficio; con {@link #WANDERING}, el comerciante errante. */
public final class VillagerBody implements Body {

    public static final Body WANDERING = (at, value, prepare) -> Optional.of(
            at.getWorld().spawn(at, WanderingTrader.class, false, e -> {
                e.setDespawnDelay(0);
                prepare.accept(e);
            }));

    @Override
    public Optional<LivingEntity> spawn(Location at, String value, Consumer<LivingEntity> prepare) {
        NamespacedKey key = NamespacedKey.fromString(value);
        Villager.Profession profession = key == null ? null : Registry.VILLAGER_PROFESSION.get(key);
        if (profession == null) {
            return Optional.empty();
        }
        return Optional.of(at.getWorld().spawn(at, Villager.class, false, e -> {
            e.setProfession(profession);
            e.setVillagerExperience(1); // con experiencia no pierde el oficio por no tener puesto
            prepare.accept(e);
        }));
    }
}
