package com.sack.rpgroll.structures.deposit;

public enum DepositResult { OK, NOTHING_TO_TAKE, BUSY, WRONG_STATE, ERROR,
    /** Un plugin canceló el evento de depósito. */
    CANCELLED }
