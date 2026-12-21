package com.sack.rpgroll.traders.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.quests.core.Quest;
import com.sack.rpgroll.quests.core.QuestCategory;
import com.sack.rpgroll.quests.core.QuestManager;
import com.sack.rpgroll.quests.core.QuestObjective;
import com.sack.rpgroll.quests.core.QuestRewards;
import com.sack.rpgroll.quests.engine.QuestEngine;
import com.sack.rpgroll.quests.player.QuestPlayerState;
import com.sack.rpgroll.quests.player.QuestPlayerStateManager;
import com.sack.rpgroll.quests.region.Region;
import com.sack.rpgroll.quests.region.RegionManager;
import com.sack.rpgroll.quests.registry.ActionRegistry;
import com.sack.rpgroll.quests.registry.ObjectiveTypeRegistry;
import com.sack.rpgroll.quests.requirement.QuestRequirementChecker;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.registry.ContractSettings;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/** Con el motor de Quests de verdad; el disco y los textos, simulados. */
class QuestContractsTest {

    static final UUID ANA = new UUID(0, 1);

    final ContractSettings settings = Settings.contracts("""
            templates:
              cosecha: { type: FARM, title: "&aCosecha", duration: 24h, variants: {
                trigo_32: { name: 32 de trigo, crop: WHEAT, amount: 32, reward: { money: 1 } } } }
              semanal: { type: HUNT, slot: weekly, duration: 24h, variants: {
                z: { name: n, entity: ZOMBIE, amount: 2, reward: { money: 1 } } } }
              especial: { type: CRAFT, slot: special, duration: 24h, variants: {
                p: { name: n, item: bread, amount: 2, reward: { money: 1 } } } }
              saco: { type: DELIVERY, duration: 24h, variants: {
                t: { name: n, item: wheat, amount: 2, reward: { money: 1 } } } }
              zona: { type: EXPLORE, duration: 24h, variants: {
                region: { name: n, region: Ruinas, reward: { money: 1 } },
                punto: { name: n, world: world, x: 100, y: 64, z: 0, radius: 10, reward: { money: 1 } } } }
            """);
    final Map<String, Quest> quests = new HashMap<>();
    final QuestPlayerState state = new QuestPlayerState(ANA);
    final QuestPlayerStateManager states = mock(QuestPlayerStateManager.class);
    final QuestManager manager = mock(QuestManager.class);
    final RegionManager regions = mock(RegionManager.class);
    final LangManager lang = mock(LangManager.class);
    final ObjectiveTypeRegistry types = new ObjectiveTypeRegistry();
    final Player ana = mock(Player.class);
    final World world = mock(World.class);
    final QuestEngine engine = new QuestEngine(null, manager, states, new QuestRequirementChecker(regions, lang), null,
            mock(ActionRegistry.class), lang);
    final QuestContracts link = new QuestContracts(engine, types, regions, Map.of(ANA, ana)::get);

    @BeforeEach
    void setUp() {
        when(ana.getUniqueId()).thenReturn(ANA);
        when(world.getName()).thenReturn("world");
        when(ana.getWorld()).thenReturn(world);
        at(0);
        when(lang.raw(any(), any(Object[].class))).thenReturn("no");
        when(lang.raw(any())).thenReturn("no");
        when(states.getOrLoad(any(Player.class))).thenReturn(state);
        when(states.getOrLoad(any(UUID.class))).thenReturn(state);
        when(manager.get(any())).thenAnswer(i -> Optional.ofNullable(quests.get(i.<String>getArgument(0))));
        doAnswer(i -> quests.put(i.<Quest>getArgument(0).id(), i.getArgument(0))).when(manager).register(any());
        link.publish(settings.contracts());
    }

    void at(double x) {
        when(ana.getLocation()).thenReturn(new Location(world, x, 64, 0));
    }

    ContractDef contract(String id) {
        return settings.contract(id).orElseThrow();
    }

    @Test
    void oneQuestPerContractExceptDeliveries() {
        assertEquals(Set.of("traders_cosecha_trigo_32", "traders_semanal_z", "traders_especial_p",
                "traders_zona_region", "traders_zona_punto"), quests.keySet());
        Quest quest = quests.get("traders_cosecha_trigo_32");
        assertTrue(quest.repeatable());
        assertEquals(QuestRewards.none(), quest.rewards());
        assertEquals(QuestCategory.DAILY, quest.category());
        assertEquals(QuestCategory.WEEKLY, quests.get("traders_semanal_z").category());
        assertEquals(QuestCategory.EVENT, quests.get("traders_especial_p").category());
        assertEquals(List.of(new QuestObjective("HARVEST_CROP", "32 de trigo", 32, Map.of("crop", "WHEAT"))),
                quest.firstStage().objectives());
        for (String type : List.of("CRAFT_ITEM", "COOK_ITEM", "HARVEST_CROP", "KILL_RPG_MOB", "TRADE_WITH")) {
            assertTrue(types.isKnown(type), type);
        }
    }

    @Test
    void nobodyCanStartItWithTheCommand() {
        assertFalse(engine.startQuest(ana, quests.get("traders_cosecha_trigo_32")).isEmpty());
        assertFalse(state.isActive("traders_cosecha_trigo_32"));
        YamlConfiguration plugin = YamlConfiguration.loadConfiguration(new File("src/main/resources/plugin.yml"));
        String permission = quests.get("traders_cosecha_trigo_32").requirements().permission();
        // Los ids de los permisos llevan puntos: se leen como mapa.
        Map<String, Object> permissions = plugin.getConfigurationSection("permissions").getValues(true);
        assertEquals(false, permissions.get(permission + ".default"));
    }

    @Test
    void startsFromZeroAndSaves() {
        ContractDef wheat = contract("cosecha_trigo_32");
        link.start(ANA, wheat);
        assertEquals(OptionalInt.of(0), link.progress(ANA, wheat.questId()));
        engine.progressObjective(ana, "HARVEST_CROP", Map.of("crop", "WHEAT"), 5);
        engine.progressObjective(ana, "HARVEST_CROP", Map.of("crop", "CARROTS"), 5);
        assertEquals(OptionalInt.of(5), link.progress(ANA, wheat.questId()));
        link.start(ANA, wheat);
        assertEquals(OptionalInt.of(0), link.progress(ANA, wheat.questId()));
        verify(states, times(2)).save(ANA);
    }

    @Test
    void droppingAndActive() {
        state.startQuest("mineria_1", 1);
        link.start(ANA, contract("semanal_z"));
        assertEquals(Set.of("traders_semanal_z"), link.active(ANA));
        link.drop(ANA, "traders_semanal_z");
        assertEquals(Set.of(), link.active(ANA));
        assertEquals(OptionalInt.empty(), link.progress(ANA, "traders_semanal_z"));
        assertTrue(state.isActive("mineria_1"));
        verify(states, times(2)).save(ANA);
    }

    @Test
    void whenItWasCompleted() {
        assertTrue(link.completedAt(ANA, "traders_semanal_z").isEmpty());
        state.completeQuest("traders_semanal_z", 77);
        assertEquals(77, link.completedAt(ANA, "traders_semanal_z").getAsLong());
    }

    @Test
    void alreadyThere() {
        assertFalse(link.alreadyThere(ANA, contract("zona_punto")));
        at(95);
        assertTrue(link.alreadyThere(ANA, contract("zona_punto")));
        assertFalse(link.alreadyThere(ANA, contract("zona_region")));
        when(regions.findAt(any())).thenReturn(Optional.of(new Region("ruinas", "world", 0, 0, 0, 1, 1, 1)));
        assertTrue(link.alreadyThere(ANA, contract("zona_region")));
        assertFalse(link.alreadyThere(ANA, contract("cosecha_trigo_32")));
        when(world.getName()).thenReturn("nether");
        assertFalse(link.alreadyThere(ANA, contract("zona_punto")));
    }

    @Test
    void anotherVersionOfQuestsLeavesOnlyDeliveries() {
        List<String> warnings = new ArrayList<>();
        assertSame(ContractQuests.NONE, ContractQuests.orNone(() -> {
            throw new NoSuchMethodError("register");
        }, warnings::add));
        assertEquals(1, warnings.size());
        assertSame(link, ContractQuests.orNone(() -> link, warnings::add));
    }

    /** El objetivo de mazmorra existe para Quests, y vale con la que pide o con cualquiera. */
    @Test
    void clearingADungeonCounts() {
        assertTrue(types.isKnown("CLEAR_DUNGEON"));
        ContractSettings s = Settings.contracts("""
                templates:
                  m: { type: DUNGEON, duration: 24h, variants: {
                    una: { name: n, dungeon: cripta, amount: 2, reward: { money: 1 } },
                    todas: { name: n, dungeon: any, amount: 2, reward: { money: 1 } } } }
                """);
        link.publish(s.contracts());
        QuestObjective one = quests.get("traders_m_una").stages().getFirst().objectives().getFirst();
        QuestObjective any = quests.get("traders_m_todas").stages().getFirst().objectives().getFirst();
        assertEquals("CLEAR_DUNGEON", one.type());
        assertTrue(one.matches(Map.of("dungeon", "cripta")));
        assertFalse(one.matches(Map.of("dungeon", "mina")));
        assertTrue(any.matches(Map.of("dungeon", "mina")));
    }
}
