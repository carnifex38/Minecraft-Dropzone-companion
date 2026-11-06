package com.dorosz.dropzone.compat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ModIntegrations {

    public record Candidate(String modId, Supplier<OptionalModIntegration> factory) {}

    public record Failure(String modId, Throwable cause) {}

    private final Map<String, OptionalModIntegration> active;
    private final List<Failure> failures;

    private ModIntegrations(Map<String, OptionalModIntegration> active, List<Failure> failures) {
        this.active = Collections.unmodifiableMap(active);
        this.failures = Collections.unmodifiableList(failures);
    }

    public static ModIntegrations none() {
        return new ModIntegrations(new LinkedHashMap<>(), new ArrayList<>());
    }

    public static ModIntegrations detect(Predicate<String> isModLoaded, List<Candidate> candidates) {
        Map<String, OptionalModIntegration> active = new LinkedHashMap<>();
        List<Failure> failures = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (!isModLoaded.test(candidate.modId())) {
                continue;
            }
            try {
                OptionalModIntegration integration = candidate.factory().get();
                integration.activate();
                active.put(candidate.modId(), integration);
            } catch (RuntimeException | LinkageError activationFailure) {
                failures.add(new Failure(candidate.modId(), activationFailure));
            }
        }
        return new ModIntegrations(active, failures);
    }

    public boolean isActive(String modId) {
        return this.active.containsKey(modId);
    }

    public Optional<OptionalModIntegration> get(String modId) {
        return Optional.ofNullable(this.active.get(modId));
    }

    public Set<String> activeModIds() {
        return this.active.keySet();
    }

    public List<Failure> failures() {
        return this.failures;
    }
}
