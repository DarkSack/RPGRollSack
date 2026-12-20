package com.sack.rpgroll.traders.storage;

/** En qué quedó un contrato. {@code CANCELLED}: se borró de contracts.yml, o el servidor ya no puede con él. */
public enum ContractState { ACTIVE, DONE, FAILED, ABANDONED, CANCELLED }
