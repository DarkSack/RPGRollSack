package com.sack.rpgroll.structures.api;

import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.project.Project;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * API pública de RPGRoll-Structures, como servicio de Bukkit:
 * {@code Bukkit.getServicesManager().load(StructuresApi.class)}. Versión semántica en {@link #VERSION}. Todo se
 * llama en el hilo principal. Los eventos están en {@code api.event}, todos en el hilo principal.
 */
public interface StructuresApi {

    String VERSION = "1.0.0";

    /** El catálogo cargado ahora, por id. */
    List<StructureDefinition> structures();

    Optional<StructureDefinition> structure(String id);

    /** Ids de las categorías, en el orden del menú. */
    List<String> categories();

    /** La obra en curso de una mesa (vacío si no tiene). */
    Optional<Project> project(UUID bench);

    /** Avance de una obra en curso, de 0 a 1; 0 si no está en memoria (no existe, terminó o se canceló). */
    double progress(UUID projectId);

    /**
     * Claves de idioma de los requisitos que el jugador no cumple para esa estructura: {@code catalog.unknown},
     * {@code catalog.locked-permission}, {@code catalog.locked-tier} (ninguna mesa suya colocada tiene el nivel) y
     * {@code preview.world-not-allowed} (el mundo donde está). Vacío = puede.
     */
    List<String> missing(Player p, String structureId);

    /** Un tipo ya registrado se sustituye (el último gana). Sobrevive a {@code /structuresadmin reload}. */
    void registerMaterialProvider(MaterialProvider p);

    /**
     * Regístralo en tu onEnable: las estructuras con su {@code module.type} se leen al cargar el servidor
     * (ServerLoadEvent) o al recargar. Sobrevive a {@code /structuresadmin reload}.
     *
     * @throws IllegalStateException si ya hay un módulo con ese tipo
     */
    void registerModule(StructureModule m);
}
