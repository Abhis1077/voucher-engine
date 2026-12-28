package com.Abhishek.voucher_engine.exception;

public class DuplicateClaimException extends RuntimeException {
    public DuplicateClaimException(String message) { super(message); }
}