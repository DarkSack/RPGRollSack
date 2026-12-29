package com.sack.rpgroll.workers.core.behavior;

import com.sack.rpgroll.common.crop.CropAdapter;
import com.sack.rpgroll.workers.core.profession.Profession;
import com.sack.rpgroll.workers.core.worker.Worker;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.LivingEntity;

import java.util.Map;

/** Cosecha el cultivo maduro más cercano y lo replanta al instante — siembra/riego real de tierra no están modelados. */
public class FarmerBehavior implements ProfessionBehavior {

    private static final Map<Material, Material> HARVEST_YIELD = Map.of(
            Material.WHEAT, Material.WHEAT,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT);

    private final double searchRadius;
    private final boolean others;

    /** @param others si la Lib conoce los cultivos de otros plugins (1.1.22), como los de RPGRoll-Cooking */
    public FarmerBehavior(double searchRadius, boolean others) {
        this.searchRadius = searchRadius;
        this.others = others;
    }

    @Override
    public void work(Worker worker, LivingEntity entity, Profession profession) {

        if (worker.isInventoryFull()) {
            return;
        }

        Location origin = entity.getLocation();
        Block crop = findMatureCrop(worker, WorkSite.anchor(worker, entity));

        if (crop == null) {
            return;
        }

        if (origin.distance(crop.getLocation()) > 2.5) {
            MovementUtil.moveToward(entity, crop.getLocation());
            return;
        }

        if (!HARVEST_YIELD.containsKey(crop.getType())) {
            // El permiso se pide aquí, con el trabajador: quien lo contrató puede no estar conectado.
            if (WorkSite.mayChange(worker, entity, crop, crop.getBlockData())) {
                CropAdapter.reap(crop, null).forEach(worker::addCarried);
            }
            return;
        }

        Material yield = HARVEST_YIELD.get(crop.getType());

        if (yield == null || !(crop.getBlockData() instanceof Ageable ageable)) {
            return;
        }

        ageable.setAge(0);

        if (!WorkSite.mayChange(worker, entity, crop, ageable)) {
            return;
        }

        crop.setBlockData(ageable);
        worker.addCarried(yield.name(), 1 + (int) (Math.random() * 2));
    }

    private boolean isMature(Block block) {

        Material type = block.getType();

        if (HARVEST_YIELD.containsKey(type)) {
            return block.getBlockData() instanceof Ageable ageable && ageable.getAge() >= ageable.getMaximumAge();
        }

        return others && type != Material.AIR && type != Material.CAVE_AIR
                && CropAdapter.find(block).filter(CropAdapter.State::ripe).isPresent();
    }

    private Block findMatureCrop(Worker worker, Location origin) {

        World world = origin.getWorld();

        if (world == null) {
            return null;
        }

        int radius = (int) searchRadius;
        Block nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        int baseX = origin.getBlockX();
        int baseY = origin.getBlockY();
        int baseZ = origin.getBlockZ();

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {

                if (!WorkSite.isLoaded(world, baseX + x, baseZ + z)) {
                    continue;
                }

                for (int y = -2; y <= 2; y++) {

                    Block block = world.getBlockAt(baseX + x, baseY + y, baseZ + z);

                    if (!isMature(block) || !WorkSite.mayWorkAt(worker, block)) {
                        continue;
                    }

                    double distance = block.getLocation().distanceSquared(origin);

                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = block;
                    }
                }
            }
        }

        return nearest;
    }

}
