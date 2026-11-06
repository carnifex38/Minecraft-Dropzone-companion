package com.dorosz.dropzone.compat;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModIntegrationsTest {

    private static OptionalModIntegration counting(AtomicInteger activations) {
        return new OptionalModIntegration() {
            @Override
            public void activate() {
                activations.incrementAndGet();
            }

            @Override
            public String summary() {
                return "counting";
            }
        };
    }

    private static OptionalModIntegration throwing(Throwable failure) {
        return new OptionalModIntegration() {
            @Override
            public void activate() {
                if (failure instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw (Error) failure;
            }

            @Override
            public String summary() {
                return "throwing";
            }
        };
    }

    @Test
    void activatesOnlyIntegrationsWhoseModIsLoaded() {
        AtomicInteger loadedActivations = new AtomicInteger();
        AtomicInteger absentActivations = new AtomicInteger();
        AtomicInteger absentFactoryCalls = new AtomicInteger();

        ModIntegrations integrations = ModIntegrations.detect(Set.of("present")::contains, List.of(
                new ModIntegrations.Candidate("present", () -> counting(loadedActivations)),
                new ModIntegrations.Candidate("absent", () -> {
                    absentFactoryCalls.incrementAndGet();
                    return counting(absentActivations);
                })
        ));

        assertTrue(integrations.isActive("present"));
        assertFalse(integrations.isActive("absent"));
        assertEquals(1, loadedActivations.get());
        assertEquals(0, absentActivations.get());
        assertEquals(0, absentFactoryCalls.get(), "the factory of an absent mod's integration must never run, so its classes never load");
        assertEquals(Set.of("present"), integrations.activeModIds());
        assertTrue(integrations.failures().isEmpty());
        assertEquals("counting", integrations.get("present").orElseThrow().summary());
    }

    @Test
    void containsActivationFailuresAndKeepsActivatingTheRest() {
        AtomicInteger activations = new AtomicInteger();
        IllegalStateException brokenApi = new IllegalStateException("api changed");

        ModIntegrations integrations = ModIntegrations.detect(modId -> true, List.of(
                new ModIntegrations.Candidate("broken", () -> throwing(brokenApi)),
                new ModIntegrations.Candidate("missing_classes", () -> throwing(new NoClassDefFoundError("gone"))),
                new ModIntegrations.Candidate("factory_fails", () -> {
                    throw new UnsupportedOperationException("cannot construct");
                }),
                new ModIntegrations.Candidate("healthy", () -> counting(activations))
        ));

        assertFalse(integrations.isActive("broken"));
        assertFalse(integrations.isActive("missing_classes"));
        assertFalse(integrations.isActive("factory_fails"));
        assertTrue(integrations.isActive("healthy"));
        assertEquals(1, activations.get());
        assertEquals(3, integrations.failures().size());
        assertEquals("broken", integrations.failures().get(0).modId());
        assertEquals(brokenApi, integrations.failures().get(0).cause());
        assertInstanceOf(NoClassDefFoundError.class, integrations.failures().get(1).cause());
        assertInstanceOf(UnsupportedOperationException.class, integrations.failures().get(2).cause());
    }

    @Test
    void noneHasNothingActiveAndNoFailures() {
        ModIntegrations none = ModIntegrations.none();

        assertTrue(none.activeModIds().isEmpty());
        assertTrue(none.failures().isEmpty());
        assertFalse(none.isActive("anything"));
        assertTrue(none.get("anything").isEmpty());
    }
}
