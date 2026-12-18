package com.dorosz.dropzone.ai.combat;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionAttackOrderTest {
    @Test
    void aNewOrderIsNotActive() {
        CompanionAttackOrder order = new CompanionAttackOrder();
        assertFalse(order.isActive(0L));
        assertEquals(Optional.empty(), order.targetId());
    }

    @Test
    void anIssuedOrderIsActiveUntilItsExpiryTick() {
        CompanionAttackOrder order = new CompanionAttackOrder();
        UUID victim = UUID.randomUUID();
        order.issue(victim, 100L);
        assertTrue(order.isActive(99L));
        assertFalse(order.isActive(100L));
        assertEquals(Optional.of(victim), order.targetId());
    }

    @Test
    void aNewOrderReplacesTheOldOne() {
        CompanionAttackOrder order = new CompanionAttackOrder();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        order.issue(first, 100L);
        order.issue(second, 500L);
        assertEquals(Optional.of(second), order.targetId());
        assertTrue(order.isActive(400L));
    }

    @Test
    void clearingEndsTheOrder() {
        CompanionAttackOrder order = new CompanionAttackOrder();
        order.issue(UUID.randomUUID(), 100L);
        order.clear();
        assertFalse(order.isActive(1L));
        assertEquals(Optional.empty(), order.targetId());
    }
}
