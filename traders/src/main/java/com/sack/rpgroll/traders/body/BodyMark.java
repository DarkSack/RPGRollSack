package com.sack.rpgroll.traders.body;

import com.sack.rpgroll.traders.model.BodyDef;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;
import java.util.UUID;

/** Lo que lleva escrito la entidad: de qué ejemplar es y con qué cuerpo se hizo. */
public final class BodyMark {

    private static final NamespacedKey TRADER = new NamespacedKey("rpgroll-traders", "trader");
    private static final NamespacedKey BODY = new NamespacedKey("rpgroll-traders", "body");

    private BodyMark() {
    }

    static void set(Entity entity, UUID instance, BodyDef body) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(TRADER, PersistentDataType.STRING, instance.toString());
        pdc.set(BODY, PersistentDataType.STRING, body.toString());
    }

    /** Para lo que acompaña al cuerpo y cuenta como él. */
    static void copy(Entity from, Entity to) {
        of(from).ifPresent(id -> to.getPersistentDataContainer().set(TRADER, PersistentDataType.STRING, id.toString()));
    }

    /** El ejemplar, o vacío si la entidad no es un comerciante. */
    public static Optional<UUID> of(Entity entity) {
        return Optional.ofNullable(entity.getPersistentDataContainer().get(TRADER, PersistentDataType.STRING))
                .map(UUID::fromString);
    }

    static Optional<BodyDef> body(Entity entity) {
        return Optional.ofNullable(entity.getPersistentDataContainer().get(BODY, PersistentDataType.STRING))
                .map(BodyDef::parse);
    }
}
