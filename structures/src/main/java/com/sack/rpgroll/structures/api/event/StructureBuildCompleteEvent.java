package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.api.BuiltStructure;
import com.sack.rpgroll.structures.project.Project;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Una obra terminó y la base de datos ya la registró (COMPLETED). No cancelable. Hilo principal. */
public class StructureBuildCompleteEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Project project;
    private final BuiltStructure built;

    public StructureBuildCompleteEvent(Project project, BuiltStructure built) {
        this.project = project;
        this.built = built;
    }

    public Project getProject() {
        return project;
    }

    /** La construcción registrada; null en una reparación (la construcción ya existía y no cambia). */
    public BuiltStructure getBuilt() {
        return built;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
