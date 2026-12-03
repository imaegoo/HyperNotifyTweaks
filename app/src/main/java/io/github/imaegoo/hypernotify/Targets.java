package io.github.imaegoo.hypernotify;

/**
 * Pure-Java hook target rules. Kept free of Android classes so it can be unit-tested in CI.
 */
final class Targets {
    private Targets() {
    }

    static boolean isBooleanHookCandidate(String methodName, Class<?> returnType) {
        if (returnType != boolean.class) {
            return false;
        }

        switch (methodName) {
            case "shouldSuppressFold":
            case "shouldIgnoreEntry":
            case "access$shouldIgnoreEntry":
                return true;
            default:
                return false;
        }
    }

    static boolean isGroupBooleanTarget(String methodName) {
        return methodName.equals("isGroupSummary") || methodName.equals("isGroupRoot");
    }

    static boolean isGroupNullTarget(String methodName) {
        return methodName.equals("getGroupSummary")
                || methodName.equals("getChildren")
                || methodName.equals("onAttachedChildrenCountChanged");
    }

    static boolean isSummaryFilterTarget(String methodName, Class<?> returnType, int parameterCount) {
        return methodName.equals("shouldFilterOut")
                && returnType == boolean.class
                && parameterCount == 2;
    }
}
