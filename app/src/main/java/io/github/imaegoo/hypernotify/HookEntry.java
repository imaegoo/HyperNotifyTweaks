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
        hookLongText(cl);
        hookGroupDisable(cl);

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

    /** Auto-expand long notification text. */
    private void hookLongText(ClassLoader cl) {
        // HyperOS 4 primary target (confirmed on HyperOS 4 SystemUI).
        hookBoolean(cl, "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow",
                "isExpanded$1");

        // Best-effort fallbacks: force full text on notification text views.
        hookTextWrapper(cl, "com.android.systemui.statusbar.notification.row.wrapper.MiuiNotificationBigTextViewWrapper");
        hookTextWrapper(cl, "com.android.systemui.statusbar.notification.row.wrapper.NotificationBigTextTemplateViewWrapper");
        hookTextWrapper(cl, "com.android.systemui.statusbar.notification.row.wrapper.MiuiNotificationTemplateViewWrapper");
        hookTextWrapper(cl, "com.android.systemui.statusbar.notification.row.wrapper.NotificationTemplateViewWrapper");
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

    private void hookTextWrapper(ClassLoader cl, String className) {
        try {
            Class<?> clazz = Class.forName(className, false, cl);

            for (Method method : clazz.getDeclaredMethods()) {
                String name = method.getName();
                if (!(name.equals("setUpView") || name.equals("setupView") || name.equals("updateView")
                        || name.equals("onContentUpdated") || name.equals("updateExpandability"))) {
                    continue;
                }
                if (method.getReturnType() != void.class || method.getParameterCount() > 2) {
                    continue;
                }

                hook(method).setId("wrap:" + className + "#" + name).intercept(chain -> {
                    Object result = chain.proceed();
                    expandTextViews(chain.getThisObject());
                    return result;
                });

                log(Log.INFO, TAG, "hooked wrapper " + className + "#" + name, null);
            }
        } catch (Throwable t) {
            log(Log.DEBUG, TAG, "wrapper not present: " + className, t);
        }
    }

    private static void expandTextViews(Object wrapper) {
        if (wrapper == null) {
            return;
        }

        for (Class<?> clazz = wrapper.getClass(); clazz != null && clazz != Object.class; clazz = clazz.getSuperclass()) {
            for (Field field : clazz.getDeclaredFields()) {
                String name = field.getName();
                if (!(name.contains("BigText") || name.equals("mText") || name.equals("mTitle"))) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(wrapper);
                    if (value instanceof android.widget.TextView) {
                        android.widget.TextView textView = (android.widget.TextView) value;
                        textView.setSingleLine(false);
                        textView.setMaxLines(Integer.MAX_VALUE);
                        textView.setEllipsize(null);
                    }
                } catch (Throwable ignored) {
                    // Best effort only.
                }
            }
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
