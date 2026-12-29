package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import com.sack.rpgroll.utilities.pipe.NetChests;
import com.sack.rpgroll.utilities.store.RangeType;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Predicate;

/** Hasta dónde llega una terminal inalámbrica: cerca de su terminal o de un transmisor cargado de la misma red. */
public final class WirelessReach {
    /** UNLOADED: no se sabe, su chunk no está cargado. GONE: rota, o puesta en otro sitio desde que se ligó. */
    public enum Why { OK, FAR, OTHER_WORLD, UNLOADED, GONE, DENIED }

    private final ChunkIndex index;
    private final NetChests nets;
    private final TerminalAccess rights;
    private final Predicate<BlockPos> loaded;

    /** @param loaded si el chunk de ese bloque lo está */
    public WirelessReach(ChunkIndex index, NetChests nets, TerminalAccess rights, Predicate<BlockPos> loaded) {
        this.index = index;
        this.nets = nets;
        this.rights = rights;
        this.loaded = loaded;
    }

    /** @param where dónde estaba al ligarla */
    public Why of(Player p, UUID terminal, BlockPos where) {
        if (!p.getWorld().getName().equals(where.world())) return Why.OTHER_WORLD;
        Device d = index.byId(terminal).filter(x -> x.pos.equals(where) && !x.busy && TerminalAccess.terminal(x)).orElse(null);
        if (d == null) return loaded.test(where) ? Why.GONE : Why.UNLOADED;
        if (!rights.may(p, d, Right.SEE)) return Why.DENIED;
        if (near(p, d, ((IndexerType) d.type).range())) return Why.OK;
        for (Device t : nets.hanging(d, x -> x.type instanceof RangeType)) if (near(p, t, ((RangeType) t.type).range())) return Why.OK;
        return Why.FAR;
    }

    private static boolean near(Player p, Device d, long range) {
        Location at = p.getLocation();
        if (p.isDead() || !p.getWorld().getName().equals(d.pos.world())) return false;
        double x = at.getX() - d.pos.x() - 0.5, y = at.getY() - d.pos.y() - 0.5, z = at.getZ() - d.pos.z() - 0.5;
        return x * x + y * y + z * z <= (double) range * range;
    }
}
