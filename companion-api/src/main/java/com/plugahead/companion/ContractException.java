package com.plugahead.companion;

/** A request or response that does not match companion API v1. */
public final class ContractException extends Exception {
    public ContractException(String message) {
        super(message);
    }
}
