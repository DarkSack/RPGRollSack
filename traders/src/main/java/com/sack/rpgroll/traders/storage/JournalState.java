package com.sack.rpgroll.traders.storage;

/**
 * PENDING: comprobado, sin cobrar. TAKEN: cobrado, sin entregar. COMMITTED: entregado. ROLLED_BACK: devuelto.
 * MAILED: lo que faltaba entregar está en el buzón. ABANDONED: PENDING que no siguió (se cerró al arrancar).
 */
public enum JournalState { PENDING, TAKEN, COMMITTED, ROLLED_BACK, MAILED, ABANDONED }
