package com.sack.rpgroll.traders.body;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import java.util.Optional;
import java.util.function.Consumer;

/** Una forma de dar cuerpo a un comerciante. */
public interface Body {

    /**
     * @param prepare hay que pasarle la entidad antes de que salte su EntitySpawnEvent: le pone la marca
     * @return vacío si este cuerpo no se puede poner (se prueba el siguiente); una entidad no válida si otro plugin
     *         canceló la aparición
     */
    Optional<LivingEntity> spawn(Location at, String value, Consumer<LivingEntity> prepare);

    /** Cada segundo, para lo que se pierde solo (el modelo). */
    default void refresh(LivingEntity entity, String value) {
    }

    /** La entidad se va: quitar lo que la acompañe. */
    default void removed(LivingEntity entity) {
    }

    /** Al recargar el contenido. */
    default void reload() {
    }
}
