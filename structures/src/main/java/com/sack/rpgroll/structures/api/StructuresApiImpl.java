package com.sack.rpgroll.structures.api;

import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.catalog.StructureRegistry;
import com.sack.rpgroll.structures.config.CategorySettings;
import com.sack.rpgroll.structures.gui.ListMenu;
import com.sack.rpgroll.structures.material.MaterialRegistry;
import com.sack.rpgroll.structures.module.ModuleRegistry;
import com.sack.rpgroll.structures.project.Project;
import com.sack.rpgroll.structures.project.ProjectService;
import com.sack.rpgroll.structures.storage.WorkbenchRecord;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Delega en los registros del plugin: son los mismos objetos tras recargar, así que lo registrado se queda. */
public final class StructuresApiImpl implements StructuresApi {

    private final StructureRegistry structures;
    private final Supplier<CategorySettings> categories;
    private final ProjectService projects;
    private final MaterialRegistry materials;
    private final ModuleRegistry modules;
    /** Mesas colocadas (sin huérfanas). */
    private final Supplier<? extends Collection<WorkbenchRecord>> benches;

    public StructuresApiImpl(StructureRegistry structures, Supplier<CategorySettings> categories,
                             ProjectService projects, MaterialRegistry materials, ModuleRegistry modules,
                             Supplier<? extends Collection<WorkbenchRecord>> benches) {
        this.structures = structures;
        this.categories = categories;
        this.projects = projects;
        this.materials = materials;
        this.modules = modules;
        this.benches = benches;
    }

    @Override
    public List<StructureDefinition> structures() {
        return structures.offered();
    }

    /** Un borrador no existe para la API. */
    @Override
    public Optional<StructureDefinition> structure(String id) {
        return structures.get(id).filter(d -> !d.draft());
    }

    @Override
    public List<String> categories() {
        return categories.get().categories().stream().map(CategorySettings.Category::id).toList();
    }

    @Override
    public Optional<Project> project(UUID bench) {
        return projects.forBench(bench);
    }

    @Override
    public double progress(UUID projectId) {
        return projects.byId(projectId).filter(p -> p.total() > 0)
                .map(p -> Math.min(1.0, (double) p.cursor() / p.total())).orElse(0.0);
    }

    @Override
    public List<String> missing(Player p, String structureId) {
        Optional<StructureDefinition> found = structure(structureId);
        if (found.isEmpty()) {
            return List.of("catalog.unknown");
        }
        StructureDefinition def = found.get();
        List<String> out = new ArrayList<>();
        if (!ListMenu.permitted(p, def)) {
            out.add("catalog.locked-permission");
        }
        UUID id = p.getUniqueId();
        int needed = def.tier() == null ? 0 : def.tier().level();
        if (benches.get().stream().noneMatch(b -> id.equals(b.owner()) && b.tier().level() >= needed)) {
            out.add("catalog.locked-tier");
        }
        List<String> worlds = def.placement() == null ? List.of() : def.placement().worlds();
        String world = p.getWorld() == null ? null : p.getWorld().getName();
        if (!worlds.isEmpty() && worlds.stream().noneMatch(w -> w.equalsIgnoreCase(world))) {
            out.add("preview.world-not-allowed");
        }
        return List.copyOf(out);
    }

    @Override
    public void registerMaterialProvider(MaterialProvider p) {
        materials.register(p);
    }

    @Override
    public void registerModule(StructureModule m) {
        modules.register(m);
    }
}
