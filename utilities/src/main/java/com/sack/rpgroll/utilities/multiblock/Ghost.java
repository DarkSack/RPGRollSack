package com.sack.rpgroll.utilities.multiblock;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.multiblock.Multiblocks.Need;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Lo que le falta a una máquina de varios bloques, visto solo por quien lo pidió: una pieza pequeña en cada hueco y rojo
 * donde estorba algo. Uno por jugador, durante un minuto o hasta completarla. Solo hilo principal.
 */
public final class Ghost {
    /** Cómo se dibuja una casilla; lo que devuelve {@code show} se quita con {@code hide}. */
    public interface View {
        Object show(Player p, BlockPos at, String piece, boolean blocked);
        void hide(Object shown);
    }

    private static final int SECONDS = 60;

    private static final class Plan {
        private final Player player;
        private final Device controller;
        private final Map<BlockPos, Need> needs = new HashMap<>();
        private final Map<BlockPos, Object> shown = new HashMap<>();
        private int left = SECONDS;

        private Plan(Player player, Device controller) {
            this.player = player;
            this.controller = controller;
        }
    }

    private final Function<Device, Map<BlockPos, Need>> missing;
    private final BiFunction<Device, BlockPos, String> piece;
    private final Predicate<Device> live;
    private final View view;
    private final Map<UUID, Plan> plans = new HashMap<>();

    /**
     * @param piece qué pieza va en esa casilla
     * @param live  si ese controlador sigue cargado
     */
    public Ghost(Function<Device, Map<BlockPos, Need>> missing, BiFunction<Device, BlockPos, String> piece, Predicate<Device> live, View view) {
        this.missing = missing;
        this.piece = piece;
        this.live = live;
        this.view = view;
    }

    /** Empieza otra vez el minuto; sustituye al que tuviera ese jugador. */
    public void show(Player p, Device controller) {
        end(p.getUniqueId());
        Plan plan = new Plan(p, controller);
        plans.put(p.getUniqueId(), plan);
        refresh(plan);
    }

    /** Pudo cambiar lo que le falta. */
    public void changed(Device controller) {
        if (plans.isEmpty()) return;
        for (Plan plan : List.copyOf(plans.values())) {
            if (plan.controller != controller) continue;
            if (controller.standing == Device.Standing.WHOLE) end(plan.player.getUniqueId()); else refresh(plan);
        }
    }

    /** Cada segundo. */
    public void tick() {
        for (Plan plan : List.copyOf(plans.values())) {
            if (--plan.left <= 0 || !plan.player.isConnected() || !live.test(plan.controller)
                    || !plan.player.getWorld().getName().equals(plan.controller.pos.world())) end(plan.player.getUniqueId());
        }
    }

    public void clear() {
        List.copyOf(plans.keySet()).forEach(this::end);
    }

    private void end(UUID player) {
        Plan plan = plans.remove(player);
        if (plan != null) plan.shown.values().forEach(view::hide);
    }

    private void refresh(Plan plan) {
        Map<BlockPos, Need> now = missing.apply(plan.controller);
        for (BlockPos p : List.copyOf(plan.needs.keySet())) {
            if (plan.needs.get(p) == now.get(p)) continue;
            plan.needs.remove(p);
            view.hide(plan.shown.remove(p));
        }
        now.forEach((p, need) -> {
            if (plan.needs.putIfAbsent(p, need) != null) return;
            plan.shown.put(p, view.show(plan.player, p, piece.apply(plan.controller, p), need != Need.MISSING));
        });
    }
}
