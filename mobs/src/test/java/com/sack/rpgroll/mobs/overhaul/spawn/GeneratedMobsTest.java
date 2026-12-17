package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Shulker;
import org.bukkit.event.world.ChunkLoadEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Lo que nace con una estructura (shulker, invocador, guardián anciano) no lanza CreatureSpawnEvent en Paper. */
class GeneratedMobsTest {

    private final SpawnRuleEngine engine = mock(SpawnRuleEngine.class);
    private final List<Runnable> nextTick = new ArrayList<>();
    private final GeneratedMobs listener = new GeneratedMobs(engine, nextTick::add);
    private final Chunk chunk = mock(Chunk.class);
    private final Shulker shulker = mock(Shulker.class);

    private void load(boolean isNew) {
        when(chunk.getEntities()).thenReturn(new Entity[] {mock(ItemFrame.class), shulker});
        listener.onChunkLoad(new ChunkLoadEvent(chunk, isNew));
        nextTick.forEach(Runnable::run);
    }

    @Test
    void creaturesOfANewChunkGetTheirChance() {
        when(chunk.isLoaded()).thenReturn(true);
        when(chunk.isEntitiesLoaded()).thenReturn(true);
        load(true);
        verify(engine).onGenerated(shulker);
        verifyNoMoreInteractions(engine);
    }

    /** Al volver a un sitio ya visto no se tira otra vez el dado. */
    @Test
    void aKnownChunkIsLeftAlone() {
        when(chunk.isLoaded()).thenReturn(true);
        when(chunk.isEntitiesLoaded()).thenReturn(true);
        load(false);
        verify(engine, never()).onGenerated(any());
    }

    /** Chunk#getEntities cargaría las entidades en el hilo principal. */
    @Test
    void aChunkThatIsGoneIsNotForcedBack() {
        load(true);
        verify(engine, never()).onGenerated(any());
        verify(chunk, never()).getEntities();
    }
}
