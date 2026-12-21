package com.sack.rpgroll.traders.contract;

import com.sack.rpgroll.quests.QuestsPlugin;
import com.sack.rpgroll.quests.core.Quest;
import com.sack.rpgroll.quests.core.QuestCategory;
import com.sack.rpgroll.quests.core.QuestObjective;
import com.sack.rpgroll.quests.core.QuestRequirements;
import com.sack.rpgroll.quests.core.QuestRewards;
import com.sack.rpgroll.quests.core.QuestStage;
import com.sack.rpgroll.quests.engine.QuestEngine;
import com.sack.rpgroll.quests.player.QuestPlayerState;
import com.sack.rpgroll.quests.region.RegionManager;
import com.sack.rpgroll.quests.registry.ObjectiveTypeRegistry;
import com.sack.rpgroll.traders.listener.GoalListener;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Los contratos como misiones de RPGRoll-Quests. Sin él instalado esta clase no se carga. */
public final class QuestContracts implements ContractQuests {

    /** No lo tiene nadie: así {@code /quest start} no empieza un contrato que no se aceptó. */
    private static final String NOBODY = "rpgtraders.internal.contract";

    private final QuestEngine engine;
    private final RegionManager regions;
    private final Function<UUID, Player> online;

    QuestContracts(QuestEngine engine, ObjectiveTypeRegistry types, RegionManager regions,
                   Function<UUID, Player> online) {
        this.engine = engine;
        this.regions = regions;
        this.online = online;
        List.of("HARVEST_CROP", "CRAFT_ITEM", "COOK_ITEM", "KILL_RPG_MOB", "TRADE_WITH", "CLEAR_DUNGEON").forEach(types::register);
    }

    public static QuestContracts of(Plugin quests) {
        QuestsPlugin plugin = (QuestsPlugin) quests;
        return new QuestContracts(plugin.getQuestEngine(), plugin.getObjectiveTypeRegistry(),
                plugin.getRegionManager(), plugin.getServer()::getPlayer);
    }

    /** Lo que avanza los objetivos de las misiones, las nuestras y las del admin. */
    public static GoalListener.Progress progress(Plugin quests) {
        return ((QuestsPlugin) quests).getQuestEngine()::progressObjective;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public void publish(Collection<ContractDef> contracts) {
        contracts.stream().filter(c -> !c.delivery()).map(QuestContracts::quest)
                .forEach(engine.getQuestManager()::register);
    }

    private static Quest quest(ContractDef c) {
        QuestRequirements nobody = new QuestRequirements(0, null, null, null, null, NOBODY, 0, List.of(), List.of(),
                null, null, null, null, -1, -1);
        QuestObjective goal = new QuestObjective(c.goal().objective(), c.name(), c.goal().amount(), c.goal().params());
        QuestCategory category = switch (c.slot()) {
            case DAILY -> QuestCategory.DAILY;
            case WEEKLY -> QuestCategory.WEEKLY;
            case SPECIAL -> QuestCategory.EVENT;
        };
        return new Quest(c.questId(), c.title(), category, null, true, 0, nobody,
                List.of(new QuestStage("contrato", List.of(goal), List.of(), null, null)), QuestRewards.none(), null);
    }

    private QuestPlayerState state(UUID player) {
        return engine.getStateManager().getOrLoad(player);
    }

    @Override
    public void start(UUID player, ContractDef contract) {
        Player p = online.apply(player);
        state(player).abandonQuest(contract.questId()); // forceStart no hace nada si ya la tiene
        engine.getQuestManager().get(contract.questId()).ifPresent(q -> engine.forceStartQuest(p, q));
        engine.getStateManager().save(player);
    }

    @Override
    public void drop(UUID player, String questId) {
        state(player).abandonQuest(questId);
        engine.getStateManager().save(player);
    }

    @Override
    public OptionalInt progress(UUID player, String questId) {
        return state(player).getActive(questId).map(a -> OptionalInt.of(a.getProgress(0))).orElse(OptionalInt.empty());
    }

    @Override
    public OptionalLong completedAt(UUID player, String questId) {
        return state(player).completedAt(questId).map(OptionalLong::of).orElse(OptionalLong.empty());
    }

    @Override
    public Set<String> active(UUID player) {
        return state(player).allActive().keySet().stream().filter(id -> id.startsWith(ContractDef.QUEST_PREFIX))
                .collect(Collectors.toSet());
    }

    /** Con las mismas cuentas que hace Quests cada segundo. */
    @Override
    public boolean alreadyThere(UUID player, ContractDef contract) {
        if (contract.type() != ContractType.EXPLORE) {
            return false;
        }
        Location at = online.apply(player).getLocation();
        Map<String, String> goal = contract.goal().params();
        if (goal.containsKey("region")) {
            return regions.findAt(at).filter(r -> r.id().equalsIgnoreCase(goal.get("region"))).isPresent();
        }
        double radius = number(goal, "radius");
        return at.getWorld().getName().equals(goal.get("world")) && at.distanceSquared(new Location(at.getWorld(),
                number(goal, "x"), number(goal, "y"), number(goal, "z"))) <= radius * radius;
    }

    private static double number(Map<String, String> goal, String key) {
        return Double.parseDouble(goal.get(key));
    }
}
