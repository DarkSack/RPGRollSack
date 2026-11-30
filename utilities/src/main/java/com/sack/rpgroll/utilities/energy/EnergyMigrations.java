package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.ModuleMigrations;

import java.util.List;

/** Tablas del módulo de energía: la carga de los ítems cargables, por el UUID de su reserva. */
public final class EnergyMigrations implements ModuleMigrations {

    @Override
    public String module() {
        return "energy";
    }

    @Override
    public List<List<String>> versions(Dialect d) {
        return List.of(List.of("CREATE TABLE IF NOT EXISTS u_item_energy(id " + d.shortText()
                + " PRIMARY KEY, stored BIGINT NOT NULL, updated_at BIGINT NOT NULL)"));
    }
}
