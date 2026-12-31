package com.apextrade.domain;

public record Fill(String orderId, long quantity, long priceE4, String venue, long timestampNanos) {

    public Fill {
        if (quantity <= 0) {
            throw new IllegalArgumentException("fill quantity must be positive");
        }
        if (priceE4 <= 0) {
            throw new IllegalArgumentException("fill price must be positive");
        }
    }
}
