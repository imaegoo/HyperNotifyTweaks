package io.github.imaegoo.hypernotify;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TargetsTest {
    @Test
    public void acceptsKnownBooleanTargets() {
        assertTrue(Targets.isBooleanHookCandidate("shouldSuppressFold", boolean.class));
        assertTrue(Targets.isBooleanHookCandidate("shouldIgnoreEntry", boolean.class));
        assertTrue(Targets.isBooleanHookCandidate("access$shouldIgnoreEntry", boolean.class));
    }

    @Test
    public void rejectsNonBooleanTargets() {
        assertFalse(Targets.isBooleanHookCandidate("shouldSuppressFold", int.class));
        assertFalse(Targets.isBooleanHookCandidate("shouldIgnoreEntry", void.class));
        assertFalse(Targets.isBooleanHookCandidate("shouldIgnoreEntry", Object.class));
    }

    @Test
    public void rejectsUnknownMethods() {
        assertFalse(Targets.isBooleanHookCandidate("isExpanded$1", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("isExpanded", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("foo", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("", boolean.class));
    }

    @Test
    public void doesNotAcceptRemovedGroupTargets() {
        assertFalse(Targets.isBooleanHookCandidate("isGroupSummary", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("isGroupRoot", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("shouldFilterOut", boolean.class));
        assertFalse(Targets.isBooleanHookCandidate("getChildren", boolean.class));
    }
}
