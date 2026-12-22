package com.example.common.outbox;

/**
 * Status of an outbox event.
 */
public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED,
    DEAD_LETTER
}