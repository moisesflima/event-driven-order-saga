package com.example.orderservice.domain;

/**
 * Order status in the saga lifecycle.
 * Transitions: PENDING -> STOCK_RESERVED -> CONFIRMED
 *              PENDING -> CANCELLED (if inventory rejected)
 *              STOCK_RESERVED -> CANCELLED (if payment rejected, triggers compensation)
 */
public enum OrderStatus {
    PENDING,
    STOCK_RESERVED,
    CONFIRMED,
    CANCELLED
}