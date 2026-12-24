package com.sack.rpgroll.mobs.integration;

import com.magmaguy.freeminecraftmodels.api.ModeledEntityHitByProjectileEvent;
import com.magmaguy.freeminecraftmodels.api.ModeledEntityManager;
import com.magmaguy.freeminecraftmodels.customentity.DynamicEntity;
import com.magmaguy.freeminecraftmodels.easyminecraftgoals.NMSManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Slime;
import org.bukkit.entity.Steerable;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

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
        return ensureAttached(entity, modelId, name, 1);
    }

    /** @param babyScale tamaño del modelo mientras la criatura es cría */
    public static boolean ensureAttached(LivingEntity entity, String modelId, Component name, double babyScale) {
        if (entity.isDead()) {
            return false;
        }
        boolean attached = modelId != null && !modelId.isBlank() && isAvailable()
                && Fmm.ensure(entity, modelId, name == null ? null : NAME.serialize(name), babyScale);
        if (!attached) {
            reveal(entity);
        }
        return attached;
    }

    /**
     * Los modelos de slime y cubo de magma se dibujan al tamaño 2 (un bloque); los demás, adultos, y la cría encoge a
     * {@code babyScale}. FMM lo pide al mover cada hueso, así que el modelo crece con la criatura.
     */
    static double sizeFactor(Entity entity, double babyScale) {
        if (entity instanceof Slime slime) {
            return slime.getSize() / 2.0;
        }
        return entity instanceof Ageable ageable && !ageable.isAdult() ? babyScale : 1;
    }

    public static boolean hasModel(LivingEntity entity) {
        return isAvailable() && Fmm.has(entity);
    }

    /** Avisa de cada proyectil que alcanza a una criatura con modelo, antes de que FMM le haga daño. */
    public static void onArrow(Plugin plugin, Listener listener, BiConsumer<Entity, Projectile> hit) {
        if (isAvailable()) {
            Fmm.onArrow(plugin, listener, hit);
        }
    }

    /** ¿Lleva un modelo que le puso este plugin? */
    public static boolean isOurs(LivingEntity entity) {
        return entity.getPersistentDataContainer().has(MODELED);
    }

    /** ¿Se le puede poner ese modelo ahora mismo? Falso también mientras FreeMinecraftModels arranca. */
    public static boolean canShow(String modelId) {
        return modelId != null && isAvailable() && Fmm.canShow(modelId);
    }

    /** Esconde a la criatura como lo hace su modelo, antes de tenerlo. Lo deshace {@link #reveal}. */
    public static void conceal(LivingEntity entity) {
        entity.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, -1, 0, false, false));
        entity.getPersistentDataContainer().set(MODELED, PersistentDataType.BOOLEAN, true);
    }

    /** Quita la invisibilidad infinita que esconde al mob bajo su modelo; la que tenga por otra causa se queda. */
    public static void reveal(LivingEntity entity) {
        if (entity.getPersistentDataContainer().has(MODELED)) {
            entity.getPersistentDataContainer().remove(MODELED);
            clearInvisibility(entity);
        }
    }

    /** Al convertirse en otra criatura, Minecraft copia los efectos pero no la marca: sin esto queda invisible. */
    public static void revealConverted(LivingEntity from, List<? extends Entity> results) {
        if (from.getPersistentDataContainer().has(MODELED)) {
            for (Entity result : results) {
                if (result != from && result instanceof LivingEntity living) {
                    clearInvisibility(living);
                }
            }
        }
    }

    private static void clearInvisibility(LivingEntity entity) {
        for (PotionEffect active : List.copyOf(entity.getActivePotionEffects())) {
            if (active.isInfinite() && active.getType().getKey().getKey().equals("invisibility")) {
                entity.removePotionEffect(active.getType());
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

    /** Multiplica por {@code color} la textura de esos huesos, hasta el próximo golpe (FMM lo borra con su destello). */
    public static void paint(LivingEntity entity, Set<String> bones, Color color) {
        if (isAvailable()) {
            Fmm.paint(entity, bones, color);
        }
    }

    /** FMM los guarda como {@code freeminecraftmodels:modelo/hueso}. */
    static boolean isBone(String fmmName, Set<String> bones) {
        return bones.contains(fmmName.substring(fmmName.lastIndexOf('/') + 1));
    }

    /**
     * FMM esconde al cliente la criatura que lleva el modelo, o le quita el equipo. Un cerdo con silla solo se deja
     * montar y guiar si el cliente sabe que está ahí y que la lleva; sigue invisible, y la silla se ve sobre el modelo.
     */
    public static void showMount(Steerable mount) {
        if (isAvailable()) {
            Fmm.showMount(mount);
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

        /** En LOW: FMM hace el daño en su propio oyente del evento, con prioridad normal. */
        static void onArrow(Plugin plugin, Listener listener, BiConsumer<Entity, Projectile> hit) {
            Bukkit.getPluginManager().registerEvent(ModeledEntityHitByProjectileEvent.class, listener,
                    EventPriority.LOW, (same, event) -> {
                        ModeledEntityHitByProjectileEvent arrow = (ModeledEntityHitByProjectileEvent) event;
                        hit.accept(arrow.getEntity().getUnderlyingEntity(), arrow.getProjectile());
                    }, plugin, true);
        }

        static boolean canShow(String modelId) {
            return NMSManager.getAdapter() != null && ModeledEntityManager.modelExists(modelId);
        }

        static boolean ensure(LivingEntity entity, String modelId, String name, double babyScale) {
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
            DynamicEntity model = new MobModel(modelId, entity, babyScale);
            model.spawn(entity);
            conceal(entity);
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

        static void paint(LivingEntity entity, Set<String> bones, Color color) {
            DynamicEntity model = model(entity);
            if (model != null) {
                model.getSkeleton().getBoneMap().forEach((name, bone) -> {
                    if (isBone(name, bones)) {
                        bone.setHorseLeatherArmorColor(color);
                    }
                });
            }
        }

        static void showMount(Steerable mount) {
            Plugin fmm = Bukkit.getPluginManager().getPlugin("FreeMinecraftModels");
            for (Player player : mount.getWorld().getPlayers()) {
                player.showEntity(fmm, mount);
            }
            for (Player player : mount.getTrackedBy()) {
                if (Veil.lift(player.getUniqueId(), mount.getEntityId())) {
                    player.sendEquipmentChange(mount, EquipmentSlot.SADDLE, ItemStack.of(Material.SADDLE));
                }
            }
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

    /** Desde la 2.14, FMM enseña la criatura invisible sin equipo. La 2.12 no tiene esta clase: la esconde entera. */
    private static final class Veil {

        private static final Method IS_VEILED;
        private static final Method UNVEIL;

        static {
            Method isVeiled = null;
            Method unveil = null;
            try {
                Class<?> veil = Class.forName(
                        "com.magmaguy.freeminecraftmodels.easyminecraftgoals.internal.PacketEquipmentVeil");
                isVeiled = veil.getMethod("isVeiled", UUID.class, int.class);
                unveil = veil.getMethod("unveil", UUID.class, int.class);
            } catch (ReflectiveOperationException e) {
                isVeiled = null;
            }
            IS_VEILED = isVeiled;
            UNVEIL = unveil;
        }

        /** @return si hasta ahora se le quitaba el equipo */
        static boolean lift(UUID viewer, int entityId) {
            if (UNVEIL == null) {
                return false;
            }
            try {
                if (!(boolean) IS_VEILED.invoke(null, viewer, entityId)) {
                    return false;
                }
                UNVEIL.invoke(null, viewer, entityId);
                return true;
            } catch (ReflectiveOperationException e) {
                return false;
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

        private final double babyScale;

        MobModel(String modelId, LivingEntity entity, double babyScale) {
            super(modelId, entity.getLocation());
            this.babyScale = babyScale;
        }

        @Override
        public double getScaleModifier() {
            return super.getScaleModifier() * sizeFactor(underlyingEntity, babyScale);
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
