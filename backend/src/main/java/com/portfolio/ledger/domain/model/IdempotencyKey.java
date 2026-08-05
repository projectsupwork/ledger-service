package com.portfolio.ledger.domain.model;

public record IdempotencyKey(String value) {

    public IdempotencyKey {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("idempotency key must not be blank");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
