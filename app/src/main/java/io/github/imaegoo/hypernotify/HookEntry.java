package io.github.imaegoo.hypernotify;

import android.util.Log;

import androidx.annotation.NonNull;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

import io.github.libxposed.api.XposedModule;

/**
 * Minimal HyperOS 4 SystemUI tweak module.
 *
 * Features:
 * 1. Keep notifications out of the "history" bucket (no folding).
 * 2. Auto-expand long notification text.
 *
 * Both features are always-on. There is no settings UI.
 */
public class HookEntry extends XposedModule {
    private static final String TAG = "HyperNotifyTweaks";

    @Override
    public void onPackageLoaded(@NonNull PackageLoadedParam param) {
        if (!"com.android.systemui".equals(param.getPackageName())) {
            return;
        }

        ClassLoader cl = param.getDefaultClassLoader();
        log(Log.INFO, TAG, "SystemUI loaded, installing hooks", null);

        hookNoHistory(cl);
        hookGroupDisable(cl);
        hookSummaryFilter(cl);

        log(Log.INFO, TAG, "hook installation finished", null);
    }

    /** Prevent notifications from being folded into the "history" section. */
    private void hookNoHistory(ClassLoader cl) {
        // HyperOS 4 / MIUI primary target (confirmed on HyperOS 4 SystemUI).
        hookBoolean(cl, "com.miui.systemui.notification.MiuiBaseNotifUtil", "shouldSuppressFold");

        // AOSP / older HyperOS fallbacks.
        hookBoolean(cl, "com.android.systemui.statusbar.notification.collection.coordinator.FoldCoordinator",
                "access$shouldIgnoreEntry");
        hookBoolean(cl, "com.android.systemui.statusbar.notification.collection.coordinator.FoldCoordinator",
                "shouldIgnoreEntry");
        hookBoolean(cl, "com.android.systemui.statusbar.notification.utils.NotificationUtil", "shouldIgnoreEntry");
        hookBoolean(cl, "com.android.systemui.statusbar.notification.NotificationUtil", "shouldIgnoreEntry");

        // HyperCeiler-style fallback: drop the pending "fold" queue.
        hookFoldCoordinatorClear(cl);
    }

    /**
     * Prevent notifications from being merged into a notification group / group summary.
     *
     * HyperOS 4 (API 37) uses GroupMemberManagerLegacy + NotificationEntryAdapter;
     * older builds use GroupMembershipManagerImpl + PipelineEntry.
     */
    private void hookGroupDisable(ClassLoader cl) {
        // Android 17 / HyperOS 4
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.utils.GroupMemberManagerLegacy",
                "isGroupSummary", Boolean.FALSE);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.utils.GroupMemberManagerLegacy",
                "getGroupSummary", null);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.utils.GroupMemberManagerLegacy",
                "getChildren", null);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.collection.NotificationEntryAdapter",
                "isGroupRoot", Boolean.FALSE);

        // AOSP / older HyperOS fallbacks
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.collection.render.GroupMembershipManagerImpl",
                "isGroupSummary", Boolean.FALSE);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.collection.render.GroupMembershipManagerImpl",
                "getGroupSummary", null);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.collection.PipelineEntry",
                "getChildren", null);
        hookGroupResult(cl, "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow",
                "onAttachedChildrenCountChanged", null);
    }

    /**
     * MIUI hides autogroup summaries through MiuiNotifCoordinator's NotifFilter.
     * Force it to filter out any group summary so only the child notifications remain.
     */
    private void hookSummaryFilter(ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName(
                    "com.android.systemui.statusbar.notification.collection.coordinator.MiuiNotifCoordinator$miuiNotifFilter$1",
                    false, cl);
            boolean found = false;

            for (Method method : clazz.getDeclaredMethods()) {
                if (!Targets.isSummaryFilterTarget(method.getName(), method.getReturnType(),
                        method.getParameterCount())) {
                    continue;
                }

                hook(method).setId("summary-filter").intercept(chain -> {
                    try {
                        Object entry = chain.getArg(0);
                        Object sbn = getField(entry, "mSbn");
                        if (sbn instanceof android.service.notification.StatusBarNotification) {
                            android.app.Notification notification =
                                    ((android.service.notification.StatusBarNotification) sbn).getNotification();
                            if (notification != null
                                    && (notification.flags & android.app.Notification.FLAG_GROUP_SUMMARY) != 0) {
                                return true;
                            }
                        }
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "summary filter check failed", t);
                    }
                    return chain.proceed();
                });

                found = true;
                log(Log.INFO, TAG, "hooked MIUI summary filter", null);
            }

            if (!found) {
                log(Log.WARN, TAG, "summary filter target not found", null);
            }
        } catch (Throwable t) {
            log(Log.WARN, TAG, "failed to hook MIUI summary filter", t);
        }
    }

    private void hookGroupResult(ClassLoader cl, String className, String methodName, Object result) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            boolean found = false;

            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().equals(methodName)) {
                    continue;
                }
                if (result instanceof Boolean && !Targets.isGroupBooleanTarget(methodName)) {
                    continue;
                }
                if (result == null && !Targets.isGroupNullTarget(methodName)) {
                    continue;
                }
                if (result instanceof Boolean && method.getReturnType() != boolean.class) {
                    log(Log.WARN, TAG, "skip non-boolean " + className + "#" + methodName
                            + " -> " + method.getReturnType().getName(), null);
                    continue;
                }
                if (result == null && method.getReturnType().isPrimitive()) {
                    log(Log.WARN, TAG, "skip primitive " + className + "#" + methodName
                            + " -> " + method.getReturnType().getName(), null);
                    continue;
                }

                String id = "group:" + className + "#" + methodName + "#" + method.getParameterCount();
                hook(method).setId(id).intercept(chain -> result);
                found = true;
                log(Log.INFO, TAG, "hooked group " + className + "#" + methodName, null);
            }

            if (!found) {
                log(Log.WARN, TAG, "group target not found: " + className + "#" + methodName, null);
            }
        } catch (Throwable t) {
            log(Log.WARN, TAG, "failed to hook group " + className + "#" + methodName, t);
        }
    }

    private void hookBoolean(ClassLoader cl, String className, String methodName) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);
            boolean found = false;

            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().equals(methodName)) {
                    continue;
                }
                if (!Targets.isBooleanHookCandidate(method.getName(), method.getReturnType())) {
                    log(Log.WARN, TAG, "skip non-boolean " + className + "#" + methodName
                            + " -> " + method.getReturnType().getName(), null);
                    continue;
                }

                String id = "bool:" + className + "#" + methodName + "#" + method.getParameterCount();
                hook(method).setId(id).intercept(chain -> true);
                found = true;
                log(Log.INFO, TAG, "hooked " + className + "#" + methodName, null);
            }

            if (!found) {
                log(Log.WARN, TAG, "target not found: " + className + "#" + methodName, null);
            }
        } catch (Throwable t) {
            log(Log.WARN, TAG, "failed to hook " + className + "#" + methodName, t);
        }
    }

    private void hookFoldCoordinatorClear(ClassLoader cl) {
        try {
            Class<?> clazz = Class.forName(
                    "com.android.systemui.statusbar.notification.collection.coordinator.FoldCoordinator$shadeExpansionListener$1",
                    false, cl);

            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().startsWith("onPanelExpansionChanged") || method.getParameterCount() != 1) {
                    continue;
                }

                hook(method).setId("fold-clear:" + method.getName()).intercept(chain -> {
                    try {
                        Object listener = chain.getThisObject();
                        Object foldCoordinator = getField(listener, "this$0");
                        if (foldCoordinator != null) {
                            setField(foldCoordinator, "mPendingNotifications", new ArrayList<>());
                        }
                    } catch (Throwable t) {
                        log(Log.WARN, TAG, "clear mPendingNotifications failed", t);
                    }
                    return chain.proceed();
                });

                log(Log.INFO, TAG, "hooked FoldCoordinator clear: " + method.getName(), null);
            }
        } catch (Throwable t) {
            log(Log.DEBUG, TAG, "FoldCoordinator clear target not present", t);
        }
    }

    private static Object getField(Object target, String name) throws Exception {
        for (Class<?> clazz = target.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            try {
                Field field = clazz.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // Continue with superclass.
            }
        }
        return null;
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        for (Class<?> clazz = target.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            try {
                Field field = clazz.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                // Continue with superclass.
            }
        }
    }
}
