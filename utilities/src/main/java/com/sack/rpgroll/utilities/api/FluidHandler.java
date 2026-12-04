package com.sack.rpgroll.utilities.api;

/** Los depósitos de fluido de un dispositivo, en mB. Los índices son fijos: los de {@link DeviceType#tanks()}. */
public interface FluidHandler {
    int size();
    /** El fluido del depósito, o null si está vacío. */
    String fluid(int tank);
    long amount(int tank);
    long capacity(int tank);
    FluidRole role(int tank);

    /**
     * Llena el primer depósito de entrada o BUFFER que ya tenga ese fluido y, si no hay, el primero vacío que lo admita.
     *
     * @return los mB que entraron (o entrarían, con {@code simulate})
     */
    long fill(String fluid, long mB, boolean simulate);

    /** @return los mB que salieron (o saldrían, con {@code simulate}) */
    long drain(int tank, long mB, boolean simulate);

    FluidHandler EMPTY = new FluidHandler() {
        @Override public int size() { return 0; }
        @Override public String fluid(int tank) { return null; }
        @Override public long amount(int tank) { return 0; }
        @Override public long capacity(int tank) { return 0; }
        @Override public FluidRole role(int tank) { return FluidRole.BUFFER; }
        @Override public long fill(String fluid, long mB, boolean simulate) { return 0; }
        @Override public long drain(int tank, long mB, boolean simulate) { return 0; }
    };
}
