package com.sack.rpgroll.traps.core;

import com.sack.rpgroll.common.content.ContentLoader;
import com.sack.rpgroll.traps.item.TrapItemConfig;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** Serializa un {@link TrapDefinition} completo de vuelta a YAML — inverso de {@link TrapParser}. */
public class TrapDefinitionWriter {

    private final File folder;
    private final Logger logger;

    public TrapDefinitionWriter(File folder, Logger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    public void save(TrapDefinition trap) {

        YamlConfiguration config = new YamlConfiguration();

        config.set("id", trap.id());
        config.set("display-name", trap.displayName());
        config.set("description", trap.description());
        config.set("icon", trap.icon().name());
        var model = com.sack.rpgroll.traps.item.ItemModels.get("trap", trap.id());
        config.set("model", model == null ? null : model.toString());

        TrapItemConfig.of(trap.id()).ifPresent(item -> {
            config.set("item.player-placeable", item.playerPlaceable());
            config.set("item.block", item.block().name());
            if (!item.recipeShape().isEmpty()) {
                config.set("item.recipe.shape", item.recipeShape());
                item.recipeKeys().forEach((c, m) -> config.set("item.recipe.keys." + c, m.name()));
            }
            config.set("item.detail.scale", item.detailScale());
            config.set("item.detail.y-offset", item.detailYOffset());
            config.set("item.detail.full", item.detailFull());
        });

        config.set("trigger.type", trap.trigger().name());
        for (var entry : trap.triggerParams().entrySet()) {
            config.set("trigger.params." + entry.getKey(), entry.getValue());
        }

        config.set("radius", trap.radius());
        config.set("conditions", trap.conditions());
        config.set("cooldown-millis", trap.cooldownMillis());
        config.set("charges", trap.charges());
        config.set("chain", trap.chain());

        List<Map<String, Object>> actions = new ArrayList<>();
        for (TrapAction action : trap.actions()) {
            actions.add(Map.of("type", action.type(), "params", action.params()));
        }
        config.set("actions", actions);

        TrapBlockConfig block = trap.block();
        if (!block.equals(TrapBlockConfig.none())) { // también a medias: al recargar se perdía
            config.set("block.material", block.material() == null ? null : block.material().name());
            config.set("block.breakable", block.breakable());
            config.set("block.required-item-id", block.requiredItemId());
            config.set("block.break-time-seconds", block.breakTimeSeconds());
            config.set("block.explosion-immune", block.explosionImmune());
            config.set("block.piston-immune", block.pistonImmune());
        }

        TrapDisguiseConfig disguise = trap.disguise();
        if (!disguise.equals(TrapDisguiseConfig.none())) {
            config.set("disguise.mode", disguise.mode().name());
            config.set("disguise.visible-material",
                    disguise.visibleMaterial() == null ? null : disguise.visibleMaterial().name());
            config.set("disguise.revealed-material",
                    disguise.revealedMaterial() == null ? null : disguise.revealedMaterial().name());
        }

        try {
            if (!folder.exists()) {
                folder.mkdirs();
            }
            ContentLoader.save(config, DefinitionFiles.of(folder, trap.id()));
        } catch (IOException e) {
            logger.warning("✘ Error guardando trampa '" + trap.id() + "': " + e.getMessage());
        }
    }

}
