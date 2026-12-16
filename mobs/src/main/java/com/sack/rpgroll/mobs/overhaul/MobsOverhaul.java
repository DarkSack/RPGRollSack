package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.Locale;
import java.util.Optional;

/**
 * API del overhaul para otros plugins (Disasters, WorldForge, Seasons,
 * Dungeons…), sin dependencia dura: {@code MobsOverhaul.get()} es null si
 * RPGRoll-Mobs no está cargado o tiene {@code overhaul.enabled: false}.
 */
public final class MobsOverhaul {

    private static volatile MobsOverhaul instance;

    private final Overhaul overhaul;

    private MobsOverhaul(Overhaul overhaul) {
        this.overhaul = overhaul;
    }

    /** Lo llama {@code MobsPlugin} al montar (o desmontar, con null) el overhaul. */
    public static void install(Overhaul overhaul) {
        instance = overhaul == null ? null : new MobsOverhaul(overhaul);
    }

    public static MobsOverhaul get() {
        return instance;
    }

    /** Id de la variante que lleva la criatura, si lleva una que siga existiendo. */
    public Optional<String> variantOf(LivingEntity entity) {
        return overhaul.runtime().variantOf(entity).map(VariantDefinition::id);
    }

    /** Hace aparecer la variante {@code id} (motivo CUSTOM, sin topes); vacío si no existe o no se pudo. */
    public Optional<LivingEntity> spawnVariant(String id, Location location) {

        Optional<VariantDefinition> variant = overhaul.variants().get(id);
        if (variant.isEmpty()) {
            return Optional.empty();
        }

        EntityType type = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft(
                variant.get().entityType().toLowerCase(Locale.ROOT)));
        return type == null ? Optional.empty() : overhaul.spawns().spawnVariant(variant.get(), type, location);
    }

    /** Etiquetas de contexto ({@code corrupted}, {@code element:fire}, {@code event:<id>}) que leen las condiciones. */
    public MobContextTags contextTags() {
        return overhaul.contextTags();
    }

}
