package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.mobs.integration.ModelFolder;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitReactions;
import com.sack.rpgroll.mobs.overhaul.spawn.MobContextTags;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.registry.MobActionHandler;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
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

    /**
     * Añade las criaturas que {@code addon} trae en su jar, en carpetas como las de RPGRoll-Mobs
     * ({@code variants/}, {@code behaviors/}, {@code traits/}, {@code loot-tables/}, {@code spawn-rules/},
     * {@code models/}…). Quedan como YAML del servidor: el dueño las edita y lo editado no se pisa.
     * Se llama desde el {@code onLoad} del addon (que debe tener RPGRoll-Mobs en {@code depend}), antes de
     * que se lea el contenido; más tarde hace falta {@code /mobadmin reload}.
     */
    public static void installContent(JavaPlugin addon) {

        Path mobs = addon.getDataFolder().toPath().resolveSibling("RPGRoll-Mobs");
        try {
            Path jar = Path.of(addon.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
            int files = ContentPack.copy(jar, mobs);
            ModelFolder.sync(mobs.resolve("models"), mobs.getParent());
            addon.getLogger().info("✔ " + files + " archivo(s) de criaturas añadidos a RPGRoll-Mobs.");
        } catch (IOException | URISyntaxException e) {
            addon.getLogger().warning("✘ No se pudieron añadir las criaturas a RPGRoll-Mobs: " + e.getMessage());
        }
    }

    /** Rasgo en código: cualquier variante puede citar {@code id} en {@code traits:}. */
    public void registerTrait(String id, TraitReactions trait) {
        overhaul.traits().register(id, trait);
    }

    /** Acción en código para las habilidades de {@code behaviors/}, variantes y mobs. */
    public void registerAction(String type, MobActionHandler handler) {
        overhaul.actions().register(type, handler);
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
