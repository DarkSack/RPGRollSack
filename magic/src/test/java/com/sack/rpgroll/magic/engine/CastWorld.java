package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.magic.core.MagicSchool;
import com.sack.rpgroll.magic.core.Spell;
import com.sack.rpgroll.magic.core.SpellComponent;
import com.sack.rpgroll.magic.core.SpellComponentType;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un mundo de aire con criaturas a la altura 64, para lanzar hechizos sin servidor. */
final class CastWorld {

    final World world = mock(World.class);
    final Block block = mock(Block.class);
    final List<Entity> entities = new ArrayList<>();

    CastWorld() {
        // El de verdad pregunta al registro del servidor, que aquí no hay.
        Material air = mock(Material.class);
        when(air.isAir()).thenReturn(true);
        when(block.getType()).thenReturn(air);
        when(block.getRelative(0, 1, 0)).thenReturn(block);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(world.getNearbyEntities(any(Location.class), anyDouble(), anyDouble(), anyDouble())).thenAnswer(call -> {
            Location at = call.getArgument(0);
            double radius = call.getArgument(1);
            return entities.stream().filter(e -> Math.abs(e.getLocation().getX() - at.getX()) <= radius
                    && Math.abs(e.getLocation().getZ() - at.getZ()) <= radius).toList();
        });
    }

    /** Mira hacia +z. Los ojos, a la misma altura que los pies: las medidas salen redondas. */
    <T extends LivingEntity> T add(Class<T> type, double x, double z) {
        T entity = mock(type);
        when(entity.getUniqueId()).thenReturn(UUID.randomUUID());
        when(entity.getWorld()).thenReturn(world);
        when(entity.isValid()).thenReturn(true);
        look(entity, x, z, 0);
        entities.add(entity);
        return entity;
    }

    void look(LivingEntity entity, double x, double z, float yaw) {
        when(entity.getLocation()).thenAnswer(call -> new Location(world, x, 64, z, yaw, 0));
        when(entity.getEyeLocation()).thenAnswer(call -> new Location(world, x, 64, z, yaw, 0));
    }

    static MagicSchool school() {
        return new MagicSchool("fuego", "Fuego", null, null, null, null, null, null, null);
    }

    static Spell spell(SpellComponent... components) {
        return new Spell("bola", "Bola", null, null, "fuego", null, 0, null, 0, 20, null, null, 0, Set.of(), null,
                List.of(components));
    }

    static SpellComponent component(SpellComponentType type, String... params) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < params.length; i += 2) {
            map.put(params[i], params[i + 1]);
        }
        return new SpellComponent(type, map);
    }

    SpellCastContext cast(Player caster) {
        return new SpellCastContext(caster, spell(), school(), null, 1, 1);
    }

}
