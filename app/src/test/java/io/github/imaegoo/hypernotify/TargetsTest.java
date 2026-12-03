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
    public void acceptsGroupTargets() {
        assertTrue(Targets.isGroupBooleanTarget("isGroupSummary"));
        assertTrue(Targets.isGroupBooleanTarget("isGroupRoot"));
        assertFalse(Targets.isGroupBooleanTarget("getChildren"));

        assertTrue(Targets.isGroupNullTarget("getGroupSummary"));
        assertTrue(Targets.isGroupNullTarget("getChildren"));
        assertTrue(Targets.isGroupNullTarget("onAttachedChildrenCountChanged"));
        assertFalse(Targets.isGroupNullTarget("isGroupSummary"));
    }

    @Test
    public void acceptsSummaryFilterTarget() {
        assertTrue(Targets.isSummaryFilterTarget("shouldFilterOut", boolean.class, 2));
        assertFalse(Targets.isSummaryFilterTarget("shouldFilterOut", int.class, 2));
        assertFalse(Targets.isSummaryFilterTarget("shouldFilterOut", boolean.class, 1));
        assertFalse(Targets.isSummaryFilterTarget("foo", boolean.class, 2));
    }
}
