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
            case "isExpanded$1":
            case "shouldIgnoreEntry":
            case "access$shouldIgnoreEntry":
                return true;
            default:
                return false;
        }
    }
}
