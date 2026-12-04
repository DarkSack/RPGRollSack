package com.sack.rpgroll.utilities.block;

/** Cómo se ve un bloque: modelo apagado y encendido ({@code item_model}) y fondo de su menú. Ya con los respaldos. */
public record BlockLook(String model, String modelOn, String menu) {
    /** Lo de la 4A: el arte con el id del bloque, en el namespace de Utilities. */
    public static BlockLook of(String id) {
        return new BlockLook("rpgroll_utilities:" + id, "rpgroll_utilities:" + id + "_on", "machine_" + id);
    }

    /** Para un bloque sin arte propio: el de su tipo. */
    static BlockLook generic(String type, boolean fluids) {
        String model = "rpgroll_utilities:" + type + "_generic";
        return new BlockLook(model, model + "_on", type + (fluids && type.equals("machine") ? "_generic_fluid" : "_generic"));
    }
}
