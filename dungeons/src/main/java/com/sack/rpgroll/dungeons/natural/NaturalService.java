package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.dungeons.natural.datapack.DatapackInstaller;
import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureLibrary;
import com.sack.rpgroll.dungeons.structure.StructureSourceType;
import com.sack.rpgroll.dungeons.structure.nbt.TemplateWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Junta biblioteca, validador e instalador: qué ruinas naturales llegan al datapack y en qué estado están. */
public final class NaturalService {

    private final NaturalLibrary naturals;
    private final StructureLibrary structures;
    private final NaturalValidator validator;
    private final DatapackInstaller installer;
    private final Path structuresDir;
    private final Predicate<String> registered;
    private final BooleanSupplier globallyEnabled;
    private final IntSupplier dataVersion;
    private final Logger logger;

    public NaturalService(NaturalLibrary naturals, StructureLibrary structures, NaturalValidator validator,
            DatapackInstaller installer, Path structuresDir, Predicate<String> registered,
            BooleanSupplier globallyEnabled, IntSupplier dataVersion, Logger logger) {
        this.naturals = naturals;
        this.structures = structures;
        this.validator = validator;
        this.installer = installer;
        this.structuresDir = structuresDir;
        this.registered = registered;
        this.globallyEnabled = globallyEnabled;
        this.dataVersion = dataVersion;
        this.logger = logger;
    }

    /** Escribe el datapack. Si el disco falla no cambia nada y lo dice en consola. */
    public DatapackInstaller.Result install() {
        List<DatapackInstaller.Entry> entries = new ArrayList<>();
        for (NaturalDefinition n : all()) {
            byte[] template = validator.writable(n) ? template(n) : null;
            entries.add(new DatapackInstaller.Entry(n, active(n), template != null, template));
        }
        try {
            return installer.install(entries);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "✘ No se pudo escribir el datapack de ruinas naturales", e);
            return new DatapackInstaller.Result(false, false, Set.of(), Set.of());
        }
    }

    public NaturalStatus status(String id) {
        NaturalDefinition n = naturals.get(id).orElse(null);
        if (n == null || !active(n) || !validator.writable(n)) {
            return NaturalStatus.DISABLED;
        }
        return installer.pendingRestart(id) || !registered.test(id) ? NaturalStatus.PENDING_RESTART
                : NaturalStatus.ACTIVE;
    }

    /** Puede salir en el mundo ahora mismo: lo usan los sitios. */
    public boolean live(NaturalDefinition n) {
        return active(n) && registered.test(n.id());
    }

    public Collection<NaturalDefinition> all() {
        return naturals.getAll();
    }

    public NaturalValidator validator() {
        return validator;
    }

    private boolean active(NaturalDefinition n) {
        return n.enabled() && globallyEnabled.getAsBoolean();
    }

    /** null si no se pudo leer: entonces no se escribe y conserva lo que ya hubiera. */
    private byte[] template(NaturalDefinition n) {
        StructureDefinition def = structures.get(n.structureId()).orElse(null);
        if (def == null) {
            return null;
        }
        try {
            return def.sourceType() == StructureSourceType.CUSTOM ? TemplateWriter.fromCustom(def, dataVersion.getAsInt())
                    : Files.readAllBytes(structuresDir.resolve(def.id() + ".nbt"));
        } catch (IOException | RuntimeException e) {
            logger.warning("✘ Ruina natural " + n.id() + ": no se pudo leer la estructura " + def.id() + ": "
                    + e.getMessage());
            return null;
        }
    }
}
