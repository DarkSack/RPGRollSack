package com.sack.rpgroll.traps.location;

/** Aviso de altas, bajas y cambios de estado de las trampas colocadas (lo usa el modelo de detalle). */
public interface PlacedTrapListener {

    void onAdded(PlacedTrap placed);

    void onRemoved(PlacedTrap placed);

    /** Solo cuando cambia el estado (armada, disparada, enfriando...). */
    void onStateChanged(PlacedTrap old, PlacedTrap now);
}
