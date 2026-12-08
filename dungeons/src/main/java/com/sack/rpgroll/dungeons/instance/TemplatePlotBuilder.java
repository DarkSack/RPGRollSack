package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.IntConsumer;

/**
 * El {@link PlotBuilder} de verdad: quita las entidades que quedaron, pega la plantilla por tandas escribiendo aire
 * en todo lo que se pegó alguna vez en la parcela y, al acabar, crea las entidades decorativas de la plantilla.
 */
public final class TemplatePlotBuilder implements PlotBuilder {

    private final Plugin plugin;
    private final TemplateStore templates;
    private final PlotRegistry plots;
    private final World world;
    private final InstancesConfig config;
    private final BlockPaster paster;

    public TemplatePlotBuilder(Plugin plugin, TemplateStore templates, PlotRegistry plots, World world,
            InstancesConfig config) {
        this.plugin = plugin;
        this.templates = templates;
        this.plots = plots;
        this.world = world;
        this.config = config;
        this.paster = new BlockPaster(plugin, config.blocksPerTick());
    }

    @Override
    public void build(Plot plot, DungeonDefinition definition, IntConsumer percent, Runnable done) {

        String name = definition.instance().template();
        BlockSource source = templates.get(name).orElse(null);
        if (source == null) {
            plugin.getLogger().warning("✘ No se pudo leer la plantilla '" + name + "' de la mazmorra '"
                    + definition.id() + "': la parcela " + plot.index() + " queda vacía.");
            percent.accept(100);
            done.run();
            return;
        }

        int ox = plot.originX(config.plotSpacing());
        int oy = plot.minY();
        int oz = plot.originZ();
        int[] dirty = plots.previousBox(plot.index());
        int[] clear = dirty == null ? null : new int[] { dirty[0], dirty[1], dirty[2], dirty[3] - oy };

        removeEntities(ox, oz, dirty != null ? dirty : plot.box());

        long start = System.currentTimeMillis();
        paster.paste(world, ox, oy, oz, new PastePlan(source, clear), percent, () -> {
            Path file = templates.file(name);
            try {
                TemplateEntities.spawn(file.toFile(), world, ox, oy, oz);
            } catch (IOException | RuntimeException e) {
                plugin.getLogger().warning("✘ Plantilla '" + name + "': no se pudieron crear sus entidades: "
                        + e.getMessage());
            }
            plugin.getLogger().info("✔ Parcela " + plot.index() + " lista para '" + definition.id() + "' en "
                    + (System.currentTimeMillis() - start) + " ms.");
            done.run();
        });
    }

    /** Antes de pegar: si no, al reutilizar la parcela se duplican marcos y soportes. */
    private void removeEntities(int ox, int oz, int[] box) {
        BoundingBox area = new BoundingBox(ox, box[3], oz, ox + box[0], box[3] + box[1], oz + box[2]);
        for (Entity entity : world.getNearbyEntities(area)) {
            if (!(entity instanceof Player)) {
                entity.remove();
            }
        }
    }
}
