package com.sack.rpgroll.mobs.integration;

import com.magmaguy.freeminecraftmodels.api.ModeledEntityManager;
import com.magmaguy.freeminecraftmodels.customentity.DynamicEntity;
import com.magmaguy.freeminecraftmodels.easyminecraftgoals.NMSManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Slime;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modelos de Blockbench sobre los mobs, con FreeMinecraftModels (gratis, GPLv3).
 * <p>
 * {@code model.model-engine-id} en el YAML del mob es el id del modelo (el nombre
 * del .bbmodel en {@code plugins/FreeMinecraftModels/models/}). El mob sigue siendo
 * el vanilla —hitbox, IA, vida—, invisible, y el modelo lo sigue y se anima solo:
 * {@code idle} y {@code walk} los pone FMM; {@code attack} y {@code death} los pide
 * este plugin, y cualquier otra animación se lanza con la acción {@code ANIMATION}.
 * <p>
 * Integración blanda: sin FMM instalado todo esto no hace nada y el mob se ve
 * vanilla. Las clases de FMM solo se tocan dentro de {@link Fmm}, que no se carga
 * si el plugin no está.
 */
public final class ModelsIntegration {

    private static final LegacyComponentSerializer NAME = LegacyComponentSerializer.builder()
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    /**
     * Tras lanzar una animación especial (la de una skill), el golpe normal no la pisa
     * durante este rato: las skills de ATTACK corren antes que {@link #playAttack}.
     */
    private static final long SPECIAL_GRACE_MILLIS = 1500;
    private static final Map<UUID, Long> SPECIAL_STARTED = new ConcurrentHashMap<>();

    /** Marca de que la invisibilidad del mob la puso {@link Fmm#ensure}, para quitar solo esa. */
    private static final NamespacedKey MODELED = new NamespacedKey("rpgroll-mobs", "modeled");

    private ModelsIntegration() {
    }

    public static boolean isAvailable() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("FreeMinecraftModels");
        return plugin != null && plugin.isEnabled();
    }

    /**
     * Pone el modelo si no lo lleva ya (al aparecer, y en cada pasada de IA: así vuelve
     * tras un reinicio o una recarga de chunk, porque FMM no lo guarda con la entidad).
     *
     * @return true si el mob queda con el modelo puesto; si no, vuelve a verse el mob
     */
    public static boolean ensureAttached(LivingEntity entity, String modelId, Component name) {
        if (entity.isDead()) {
            return false;
        }
        boolean attached = modelId != null && !modelId.isBlank() && isAvailable()
                && Fmm.ensure(entity, modelId, name == null ? null : NAME.serialize(name));
        if (!attached) {
            reveal(entity);
        }
        return attached;
    }

    /**
     * Los modelos de slime y cubo de magma se dibujan al tamaño 2 (un bloque); el de un animal, a la mitad mientras
     * es cría; los demás, al suyo. FMM lo pide al mover cada hueso, así que el modelo crece con el animal.
     */
    static double sizeFactor(Entity entity) {
        if (entity instanceof Slime slime) {
            return slime.getSize() / 2.0;
        }
        return entity instanceof Ageable ageable && !(entity instanceof Enemy) && !ageable.isAdult() ? 0.5 : 1;
    }

    public static boolean hasModel(LivingEntity entity) {
        return isAvailable() && Fmm.has(entity);
    }

    /** Quita la invisibilidad infinita que esconde al mob bajo su modelo; la que tenga por otra causa se queda. */
    public static void reveal(LivingEntity entity) {
        if (entity.getPersistentDataContainer().has(MODELED)) {
            entity.getPersistentDataContainer().remove(MODELED);
            for (PotionEffect active : List.copyOf(entity.getActivePotionEffects())) {
                if (active.isInfinite() && active.getType().getKey().getKey().equals("invisibility")) {
                    entity.removePotionEffect(active.getType());
                }
            }
        }
    }

    /** Quita el modelo sin animación de muerte: el mob sigue vivo y se vuelve a ver. */
    public static void remove(LivingEntity entity) {
        if (isAvailable()) {
            Fmm.remove(entity);
        }
        reveal(entity);
    }

    /** Animación por encima de reposo y andar (solo mueve los huesos que trae), hasta {@link #stop}. */
    public static boolean overlay(LivingEntity entity, String animation, boolean loop) {
        return isAvailable() && Fmm.play(entity, animation, true, loop);
    }

    public static void stop(LivingEntity entity) {
        if (isAvailable()) {
            Fmm.stop(entity);
        }
    }

    /** Lanza una animación del modelo del mob. Devuelve false si no tiene modelo o esa animación. */
    public static boolean play(LivingEntity entity, String animation, boolean loop) {
        boolean played = isAvailable() && animation != null && !animation.isBlank()
                && Fmm.play(entity, animation, false, loop);
        if (played) {
            SPECIAL_STARTED.put(entity.getUniqueId(), System.currentTimeMillis());
        }
        return played;
    }

    public static boolean playAttack(LivingEntity entity) {
        return playAttack(entity, "attack");
    }

    /** La animación de golpe, salvo que el mob acabe de empezar una especial. */
    public static boolean playAttack(LivingEntity entity, String animation) {
        Long started = SPECIAL_STARTED.get(entity.getUniqueId());
        if (started != null && System.currentTimeMillis() - started < SPECIAL_GRACE_MILLIS) {
            return false;
        }
        return isAvailable() && Fmm.play(entity, animation, false, false);
    }

    /** Cambia el nombre que enseña el modelo. Devuelve false si el mob no lleva modelo (el nombre va en el mob). */
    public static boolean rename(LivingEntity entity, Component name) {
        return isAvailable() && Fmm.rename(entity, name == null ? null : NAME.serialize(name));
    }

    /** Al morir: el modelo hace su animación de muerte (si la tiene) y se retira. */
    public static void removeWithDeath(LivingEntity entity) {
        SPECIAL_STARTED.remove(entity.getUniqueId());
        if (isAvailable()) {
            Fmm.removeWithDeath(entity);
        }
    }

    private static final class Fmm {

        static boolean ensure(LivingEntity entity, String modelId, String name) {
            // FMM habilita el plugin antes de terminar su inicialización asíncrona.
            // No crear un modelo parcial: la siguiente pasada de IA lo reintentará.
            if (NMSManager.getAdapter() == null) {
                return false;
            }
            DynamicEntity current = DynamicEntity.getDynamicEntity(entity);
            if (current != null && !current.isRemoved()) {
                return true;
            }
            if (!ModeledEntityManager.modelExists(modelId)) {
                return false;
            }
            // Lo mismo que DynamicEntity.createWithInvisibility, con un modelo que no se lleva al mob.
            DynamicEntity model = new MobModel(modelId, entity);
            model.spawn(entity);
            entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, -1, 0, false, false));
            entity.getPersistentDataContainer().set(MODELED, PersistentDataType.BOOLEAN, true);
            if (name != null) {
                // El nombre va en el modelo (a la altura del hueso tag_ o encima), no en el
                // mob invisible, que en los modelos grandes quedaría dentro del cuerpo.
                model.setDisplayName(name);
                model.setDisplayNameVisible(true);
                entity.setCustomNameVisible(false);
            }
            return true;
        }

        /** El modelo vivo del mob, o null. */
        private static DynamicEntity model(LivingEntity entity) {
            DynamicEntity model = DynamicEntity.getDynamicEntity(entity);
            return model == null || model.isRemoved() || model.isDying() ? null : model;
        }

        static boolean has(LivingEntity entity) {
            return model(entity) != null;
        }

        static boolean play(LivingEntity entity, String animation, boolean blend, boolean loop) {
            DynamicEntity model = model(entity);
            return model != null && model.playAnimation(animation, blend, loop);
        }

        static void stop(LivingEntity entity) {
            DynamicEntity model = model(entity);
            if (model != null) {
                model.stopCurrentAnimations();
            }
        }

        static void remove(LivingEntity entity) {
            DynamicEntity model = model(entity);
            if (model != null) {
                model.remove();
            }
        }

        static boolean rename(LivingEntity entity, String name) {
            DynamicEntity model = model(entity);
            if (model == null) {
                return false;
            }
            model.setDisplayName(name == null ? "" : name);
            model.setDisplayNameVisible(name != null);
            return true;
        }

        static void removeWithDeath(LivingEntity entity) {
            DynamicEntity model = model(entity);
            if (model != null) {
                model.removeWithDeathAnimation();
            }
        }
    }

    /**
     * FMM, al quitar un modelo, borra también la entidad que lo lleva; y lo quita solo cuando el
     * chunk se descarga, así que un jefe con modelo desaparecía al alejarse. El mob tiene que
     * sobrevivir a su modelo: mientras se quita, FMM ve una entidad cuyo remove() no hace nada.
     * El modelo vuelve con {@link ModelsIntegration#ensureAttached} al recargarse el chunk. Copia del de Ranching.
     */
    private static final class MobModel extends DynamicEntity {

        MobModel(String modelId, LivingEntity entity) {
            super(modelId, entity.getLocation());
        }

        @Override
        public double getScaleModifier() {
            return super.getScaleModifier() * sizeFactor(underlyingEntity);
        }

        @Override
        public boolean isCosmeticInvisibility() {
            return true;
        }

        @Override
        public void remove() {
            Entity mob = underlyingEntity;
            if (mob != null && !isRemoved()) {
                underlyingEntity = (Entity) Proxy.newProxyInstance(Entity.class.getClassLoader(),
                        new Class<?>[] {Entity.class}, (proxy, method, args) -> method.getName().equals("remove")
                                && method.getParameterCount() == 0 ? null : method.invoke(mob, args));
            }
            super.remove();
        }
    }

}
