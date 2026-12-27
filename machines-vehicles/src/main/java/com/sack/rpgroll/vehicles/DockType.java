package com.sack.rpgroll.vehicles;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.UtilitiesApi;
import com.sack.rpgroll.vehicles.vehicle.Vehicle;
import com.sack.rpgroll.vehicles.vehicle.VehicleService;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.function.Supplier;

/** El muelle: recarga el vehículo parado al lado, vacía su bodega y pasa lo que saca a las máquinas y tuberías pegadas. */
final class DockType implements DeviceType {
    static final String ID = "vehicle_dock";
    /** Del centro del muelle al del vehículo; con uno largo, algo más. */
    private static final double REACH = 4;

    private final UtilitiesApi api;
    private final Supplier<VehicleService> service;
    private final EnergySpec energy;

    DockType(UtilitiesApi api, Supplier<VehicleService> service, long capacity, long transfer) {
        this.api = api;
        this.service = service;
        this.energy = new EnergySpec(capacity, transfer, 0, EnergyRole.CONSUMER, 0);
    }

    @Override public String id() { return ID; }
    @Override public int tier() { return 1; }
    @Override public String model(DeviceState s) { return "rpgroll_vehicles:" + ID + (s == DeviceState.PROCESSING ? "_on" : ""); }
    @Override public String itemModel() { return "rpgroll_vehicles:" + ID; }
    @Override public int tickInterval() { return 10; }
    @Override public int inventorySize() { return 27; }
    @Override public EnergySpec energy() { return energy; }

    @Override public void tick(DeviceView d, long elapsed) {
        Vehicle v = parked(d);
        d.setState(v == null ? DeviceState.ON : DeviceState.PROCESSING);
        if (v != null) serve(d, v, elapsed);
        api.push(d);
    }

    private void serve(DeviceView d, Vehicle v, long elapsed) {
        long give = Math.min(Math.min(EnergySpec.stored(d), v.battery() - v.energy), energy.maxIn() * 2 * elapsed);
        boolean any = false;
        if (give > 0) {
            EnergySpec.setStored(d, EnergySpec.stored(d) - give);
            v.energy += give;
            any = true;
        }
        for (int i = v.plant() ? v.inputs() : 0; i < v.cargo().size(); i++) { // de una planta, solo lo hecho
            ItemStack s = v.cargo().get(i);
            int in = s.isEmpty() || Vehicle.lifted(s) ? 0 : d.items().insert(s, false);
            if (in == 0) continue;
            v.cargo().extract(i, in, false);
            d.markDirty();
            any = true;
        }
        if (!any) return;
        service.get().changed(v);
        api.storage().moved(d); // los dos, en la misma transacción
    }

    /** El más cercano que está quieto y es del dueño del muelle o de alguien que le dio su confianza. */
    private Vehicle parked(DeviceView d) {
        Location at = d.location();
        Vehicle best = null;
        double near = Double.MAX_VALUE;
        for (Vehicle v : service.get().all()) {
            if (v.world == null || v.speed != 0 || v.auto || !v.world.equals(at.getWorld().getName())) continue;
            double dist = Math.pow(at.getBlockX() + .5 - v.x, 2) + Math.pow(at.getBlockY() - v.y, 2) + Math.pow(at.getBlockZ() + .5 - v.z, 2);
            double reach = Math.max(REACH, 2.8 + v.def.length() / 2);
            if (dist <= Math.min(near, reach * reach) && (v.owner.equals(d.owner()) || api.trusts(v.owner, d.owner()))) {
                near = dist;
                best = v;
            }
        }
        return best;
    }
}
