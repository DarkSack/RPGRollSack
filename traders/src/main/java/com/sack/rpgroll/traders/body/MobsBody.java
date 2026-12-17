package com.sack.rpgroll.traders.body;

import com.sack.rpgroll.mobs.MobsPlugin;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.integration.ModelFolder;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Mob de RPGRoll-Mobs, con su modelo si hay FreeMinecraftModels. Es la única clase que toca Mobs: usarla solo si está
 * activo, y comprobarlo fuera de aquí (la JVM carga sus tipos al verificar esta clase).
 * <p>
 * Solo se le pide el aspecto. En cuanto está vestido se saca de los mobs activos y pierde la marca de su definición,
 * así que no ataca, no lanza habilidades y no da botín aunque la definición sea la de un mob hostil.
 */
public final class MobsBody implements Body {

    private static final NamespacedKey DEFINITION = new NamespacedKey("rpgroll-mobs", "mob-definition-id");

    private final MobEngine engine;
    private final Function<String, Optional<MobDefinition>> registered;
    private final Path folder;
    private final Logger log;
    private final Map<String, MobDefinition> own = new HashMap<>();
    /** Cuerpo → su caja de clic. */
    private final Map<UUID, Interaction> clickBoxes = new HashMap<>();

    MobsBody(MobEngine engine, Function<String, Optional<MobDefinition>> registered, Path folder, Logger log) {
        this.engine = engine;
        this.registered = registered;
        this.folder = folder;
        this.log = log;
        reload();
    }

    /** @param folder definiciones propias de Traders, para lo que no está en Mobs */
    public static Body create(Plugin mobs, Path folder, Logger log) {
        MobsPlugin plugin = (MobsPlugin) mobs;
        return new MobsBody(plugin.getEngine(), id -> plugin.getMobManager().get(id), folder, log);
    }

    /** Copia los modelos a FreeMinecraftModels; hay que llamarlo en onLoad, antes de que lea su carpeta. */
    public static int syncModels(Path models, Path plugins) throws IOException {
        return ModelFolder.sync(models, plugins);
    }

    @Override
    public void reload() {
        own.clear();
        if (!Files.isDirectory(folder)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.filter(f -> f.getFileName().toString().endsWith(".yml")
                    && !f.getFileName().toString().startsWith("_")).sorted().toList();
        } catch (IOException e) {
            log.warning("✘ No se pudo leer " + folder + ": " + e.getMessage());
            return;
        }
        for (Path f : files) {
            try {
                MobDefinition d = new MobParser().parse(YamlConfiguration.loadConfiguration(f.toFile()));
                own.put(d.id().toLowerCase(Locale.ROOT), d);
            } catch (RuntimeException e) {
                log.warning("✘ Cuerpo " + f.getFileName() + ": " + e.getMessage());
            }
        }
    }

    private Optional<MobDefinition> definition(String id) {
        return registered.apply(id).or(() -> Optional.ofNullable(own.get(id)));
    }

    @Override
    public Optional<LivingEntity> spawn(Location at, String value, Consumer<LivingEntity> prepare) {
        MobDefinition d = definition(value).orElse(null);
        if (d == null) {
            return Optional.empty();
        }
        if (d.bossBar().enabled()) {
            log.warning("✘ " + value + " lleva barra de jefe: no sirve de cuerpo.");
            return Optional.empty();
        }
        Class<? extends Entity> type;
        try {
            type = EntityType.valueOf(d.model().baseEntityType()).getEntityClass();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        if (type == null || !LivingEntity.class.isAssignableFrom(type)) {
            return Optional.empty();
        }
        LivingEntity e = at.getWorld().spawn(at, type.asSubclass(LivingEntity.class), false, prepare::accept);
        if (!e.isValid()) {
            return Optional.of(e);
        }
        var name = e.customName();
        engine.adopt(e, d, true);
        engine.getActiveMobs().remove(e.getUniqueId());
        e.getPersistentDataContainer().remove(DEFINITION);
        e.customName(name);
        ModelsIntegration.rename(e, name);
        clickBox(e, ModelsIntegration.hasModel(e));
        return Optional.of(e);
    }

    /** FreeMinecraftModels puede no estar listo al arrancar, o perder el modelo al recargar. */
    @Override
    public void refresh(LivingEntity entity, String value) {
        definition(value).ifPresent(d -> clickBox(entity, ModelsIntegration.ensureAttached(entity,
                d.model().modelEngineId(), entity.customName())));
    }

    /**
     * FreeMinecraftModels esconde la entidad al cliente, y sin nada que tocar un clic derecho con la mano vacía no
     * llega al servidor: una caja invisible del tamaño del cuerpo recibe los clics.
     */
    private void clickBox(LivingEntity entity, boolean model) {
        Interaction box = clickBoxes.get(entity.getUniqueId());
        if (!model) {
            removed(entity);
        } else if (box == null || !box.isValid()) {
            removed(entity);
            clickBoxes.put(entity.getUniqueId(), entity.getWorld().spawn(entity.getLocation(), Interaction.class,
                    false, b -> {
                        BodyMark.copy(entity, b);
                        b.setPersistent(false);
                        b.setResponsive(true);
                        b.setInteractionWidth((float) entity.getWidth() + 0.2f);
                        b.setInteractionHeight((float) entity.getHeight());
                    }));
        }
    }

    @Override
    public void removed(LivingEntity entity) {
        Interaction box = clickBoxes.remove(entity.getUniqueId());
        if (box != null) {
            box.remove();
        }
    }
}
