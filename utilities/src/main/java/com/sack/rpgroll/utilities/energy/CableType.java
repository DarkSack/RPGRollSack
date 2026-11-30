package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import org.bukkit.Material;

/**
 * Cable de energía T1–T3: una barrera con un solo display cuyos brazos dibuja {@link CableDisplays}. No guarda
 * energía ni contenido, así que al romperlo sale un ítem normal que se apila ({@code plainDrop}).
 */
public final class CableType implements DeviceType {
    private final int tier;
    private final EnergySpec spec;

    /** La transferencia sale de {@code energy.yml}; un nivel fuera de 1..3 lanza IllegalArgumentException. */
    public CableType(int tier, EnergyConfig config) {
        long transfer = config.tier(tier).transfer();
        this.tier = tier;
        this.spec = new EnergySpec(0, transfer, transfer, EnergyRole.CABLE, 0);
    }

    @Override public String id() { return "energy_cable_t" + tier; }
    @Override public int tier() { return tier; }
    @Override public Material carrier() { return Material.BARRIER; }
    @Override public EnergySpec energy() { return spec; }
    @Override public boolean plainDrop() { return true; }
    @Override public float displayScale() { return 1.0f; }
}
