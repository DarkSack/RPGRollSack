package com.sack.rpgroll.structures.api.event;

import com.sack.rpgroll.structures.project.Project;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Una obra avanzó un ciclo (bloques ya escritos y cobrados). No cancelable. Hilo principal. */
public class StructureBuildProgressEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Project project;
    private final int placed;
    private final int total;

    public StructureBuildProgressEvent(Project project, int placed, int total) {
        this.project = project;
        this.placed = placed;
        this.total = total;
    }

    public Project getProject() {
        return project;
    }

    /** Posiciones del plan ya hechas (colocadas o saltadas por ser de otro): llega a {@link #getTotal()}. */
    public int getPlaced() {
        return placed;
    }

    public int getTotal() {
        return total;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
