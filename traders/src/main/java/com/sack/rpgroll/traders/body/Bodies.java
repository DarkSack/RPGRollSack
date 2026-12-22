package com.sack.rpgroll.traders.body;

import com.sack.rpgroll.traders.model.BodyDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.util.ComponentUtils;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Logger;

/** Pone el cuerpo que pide el comerciante; si no se puede, el de reserva. */
public final class Bodies {

    private final Map<BodyDef.Kind, Body> kinds;
    private final Function<Location, String> biome;
    private final Logger log;
    private final Set<String> warned = new HashSet<>();

    /** @param kinds los que hay en este servidor; un tipo que falta cae al de reserva */
    public Bodies(Map<BodyDef.Kind, Body> kinds, Logger log) {
        this(kinds, at -> at.getBlock().getBiome().getKey().toString(), log);
    }

    Bodies(Map<BodyDef.Kind, Body> kinds, Function<Location, String> biome, Logger log) {
        this.kinds = Map.copyOf(kinds);
        this.biome = biome;
        this.log = log;
    }

    public void reload() {
        warned.clear();
        kinds.values().forEach(Body::reload);
    }

    /** Vacío si el cuerpo lo pone otro ({@code npc:}) o si otro plugin canceló la aparición. */
    public Optional<LivingEntity> spawn(TraderDef trader, UUID instance, Location at) {
        BodyDef first = trader.biomeBodies().isEmpty() ? trader.body()
                : trader.bodyAt(biome.apply(at));
        for (BodyDef def : List.of(first, trader.fallbackBody(), BodyDef.PLAIN)) {
            if (def.kind() == BodyDef.Kind.NPC) {
                return Optional.empty();
            }
            Body body = kinds.get(def.kind());
            Optional<LivingEntity> made = body == null ? Optional.empty()
                    : body.spawn(at, def.value(), e -> prepare(e, trader, instance, def, at));
            if (made.isPresent()) {
                return made.filter(LivingEntity::isValid);
            }
            if (warned.add(trader.id() + " " + def)) {
                log.warning("• Comerciante " + trader.id() + ": el cuerpo " + def
                        + " no se puede poner; se usa el de reserva.");
            }
        }
        return Optional.empty();
    }

    private static void prepare(LivingEntity e, TraderDef trader, UUID instance, BodyDef def, Location at) {
        BodyMark.set(e, instance, def);
        e.setPersistent(false); // el mundo no lo guarda: un cierre en seco no deja cuerpos sueltos
        e.setRemoveWhenFarAway(false);
        e.setInvulnerable(true);
        e.setAI(false);
        e.setSilent(true);
        e.setCollidable(false);
        e.customName(ComponentUtils.parse(trader.displayName()));
        e.setCustomNameVisible(true);
        e.setRotation(at.getYaw(), 0);
        e.setBodyYaw(at.getYaw());
    }

    public void remove(LivingEntity entity) {
        kinds.values().forEach(b -> b.removed(entity));
        entity.remove();
    }

    public void refresh(LivingEntity entity) {
        BodyMark.body(entity).ifPresent(def -> {
            Body body = kinds.get(def.kind());
            if (body != null) {
                body.refresh(entity, def.value());
            }
        });
    }
}
