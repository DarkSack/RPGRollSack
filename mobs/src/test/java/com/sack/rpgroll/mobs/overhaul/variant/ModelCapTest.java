package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.spawn.PerformanceSettings;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnCaps;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/** Solo hay modelo con un jugador cerca, y como mucho {@code max-modeled-near-player} alrededor de cada uno. */
class ModelCapTest {

    private final World world = mock(World.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final VariantRuntime runtime = new VariantRuntime(mock(VariantManager.class), mock(VariantApplier.class),
            new SpawnCaps(new PerformanceSettings(9, 9, 9, 9, 48, 40, 2)));

    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ModelsIntegration> models;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        models = mockStatic(ModelsIntegration.class);
        MobModel model = mock(MobModel.class);
        when(model.modelEngineId()).thenReturn("mi_zombi");
        when(variant.model()).thenReturn(model);
        when(variant.group()).thenReturn(VariantGroup.HOSTILE);
        when(variant.rules()).thenReturn(VariantRules.NONE);
        Player player = mock(Player.class);
        when(player.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(world.getPlayers()).thenReturn(List.of(player));
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        models.close();
    }

    private Zombie zombie(double x) {
        UUID id = UUID.randomUUID();
        Zombie zombie = mock(Zombie.class);
        when(zombie.getUniqueId()).thenReturn(id);
        when(zombie.getWorld()).thenReturn(world);
        when(zombie.getLocation()).thenReturn(new Location(world, x, 64, 0));
        bukkit.when(() -> Bukkit.getEntity(id)).thenReturn(zombie);
        models.when(() -> ModelsIntegration.ensureAttached(zombie, "mi_zombi", null, 0.5)).thenAnswer(call -> {
            models.when(() -> ModelsIntegration.hasModel(zombie)).thenReturn(true);
            return true;
        });
        return zombie;
    }

    @Test
    void theThirdOneStaysVanilla() {
        Zombie third = zombie(12);
        runtime.attachModel(zombie(10), variant);
        runtime.attachModel(zombie(11), variant);
        runtime.attachModel(third, variant);

        assertEquals(2, runtime.modeled().size());
        models.verify(() -> ModelsIntegration.ensureAttached(third, "mi_zombi", null, 0.5), never());
    }

    /** Al volver a cargar el chunk, la vaca con etiqueta sigue llamándose igual. */
    @Test
    void aNamedAnimalKeepsItsNameOnTheModel() {
        Zombie cow = zombie(1);
        net.kyori.adventure.text.Component name = net.kyori.adventure.text.Component.text("Lola");
        when(cow.customName()).thenReturn(name);
        when(variant.group()).thenReturn(VariantGroup.FAUNA);
        runtime.attachModel(cow, variant);
        models.verify(() -> ModelsIntegration.ensureAttached(cow, "mi_zombi", name, 0.5));
    }

    /** Cuatro vacas alrededor no dejan sin modelo al zombi que viene de noche, ni al revés. */
    @Test
    void animalModelsDoNotUseTheHostileOnes() {
        VariantDefinition cow = mock(VariantDefinition.class);
        MobModel model = mock(MobModel.class);
        when(model.modelEngineId()).thenReturn("mi_zombi");
        when(cow.model()).thenReturn(model);
        when(cow.rules()).thenReturn(VariantRules.NONE);
        when(cow.group()).thenReturn(VariantGroup.FAUNA);
        runtime.attachModel(zombie(1), cow);
        runtime.attachModel(zombie(2), cow);
        runtime.attachModel(zombie(10), variant);
        runtime.attachModel(zombie(11), variant);
        runtime.attachModel(zombie(12), variant);
        runtime.attachModel(zombie(3), cow);
        assertEquals(5, runtime.modeled().size());
    }

    @Test
    void farFromPlayersThereIsNoModel() {
        Zombie far = zombie(200);
        runtime.attachModel(far, variant);
        // Guardado con su modelo puesto, vuelve del disco invisible: sin modelo se tiene que ver.
        models.verify(() -> ModelsIntegration.reveal(far));
        models.verify(() -> ModelsIntegration.ensureAttached(any(), any(), any(), anyDouble()), never());
    }
}
