package com.sack.rpgroll.utilities.block;

/**
 * Cómo se ve un bloque: modelo apagado y encendido ({@code item_model}) y fondo de su menú. Ya con los respaldos.
 *
 * @param whole en una máquina de varios bloques, el conjunto montado y parado; {@code modelOn} es entonces el conjunto en
 *              marcha y {@code model} el controlador suelto. Null si no hay modelo grande.
 *              En un enlace que envía o recibe, el de cuando recibe
 */
public record BlockLook(String model, String modelOn, String menu, String whole) {
    public BlockLook(String model, String modelOn, String menu) {
        this(model, modelOn, menu, null);
    }

    /** Lo de la 4A: el arte con el id del bloque, en el namespace de Utilities. */
    public static BlockLook of(String id) {
        return new BlockLook("rpgroll_utilities:" + id, "rpgroll_utilities:" + id + "_on", "machine_" + id);
    }

    /**
     * Para un bloque sin arte propio: el de su tipo. Los dispositivos de energía y las mesas usan el de su bloque de
     * serie; el menú solo cuenta en el generador de combustión y en las mesas.
     */
    public static BlockLook generic(String type, int tier, boolean fluids) {
        return switch (type) {
            case "cable" -> of("energy_cable_t" + tier);
            case "pipe" -> of("pipe_item"); // el arte de estos lo trae Transport
            case "valve" -> of("valve");
            case "bridge" -> of("network_bridge");
            case "signal" -> of("signal_cable");
            case "indexer" -> of("indexer");
            case "drawer" -> of("drawer_single"); // y el de estos, Storage
            case "drawer_controller" -> of("drawer_controller");
            case "chest" -> of("chest_iron");
            case "trash" -> of("trash_item");
            case "terminal" -> of("terminal_storage");
            case "wireless" -> of("terminal_wireless");
            case "monitor" -> of("storage_monitor");
            case "crafting_processor" -> of("crafting_processor");
            case "range" -> of("range_transmitter");
            case "drive" -> of("disk_drive");
            case "disk" -> of("disk_1k");
            case "link" -> of("wireless_transmitter");
            case "conduit" -> of("conduit_fluid");
            case "switch" -> of("transport_switch");
            case "extractor", "inserter", "transfer_node" -> of(type);
            case "battery" -> of(switch (tier) {
                case 1 -> "energy_cell";
                case 2 -> "battery_bank";
                case 3 -> "accumulator_industrial";
                case 4 -> "accumulator_quantum";
                default -> "accumulator_stabilized";
            });
            case "generator_fuel" -> of("gen_coal");
            case "solar" -> of("solar_panel");
            case "generator_lava" -> of("gen_lava");
            case "charging_station" -> of("charging_station");
            case "generator_combustion" -> menu(of("gen_combustion"), "fluid_device");
            case "table" -> menu(of(BlockFile.TABLES.entrySet().stream().filter(e -> e.getValue() == tier).findFirst()
                    .orElseThrow().getKey()), "table");
            case "repairer", "enchanter", "disenchanter", "crafter", "sorter", "miner", "placer", "user", "fisher",
                 "collector", "feeder", "multiblock" -> generic("machine", tier, fluids);
            case "detector" -> menu(generic("machine", tier, false), "detector"); // el suyo es de tres filas
            case "frame" -> of(tier <= 3 ? "frame_industrial" : "frame_quantum");
            default -> {
                String model = "rpgroll_utilities:" + type + "_generic";
                yield new BlockLook(model, model + "_on",
                        type + (fluids && type.equals("machine") ? "_generic_fluid" : "_generic"));
            }
        };
    }

    private static BlockLook menu(BlockLook l, String menu) {
        return new BlockLook(l.model(), l.modelOn(), menu);
    }
}
