package com.projectserahpisorent.launcher.services;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000L\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u000b\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\t\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0005\n\u0002\u0010\u000b\n\u0002\b\n\n\u0002\u0010\b\n\u0002\b\u000e\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\b\u0010\u001b\u001a\u00020\u001cH\u0002J\u000e\u0010\u001d\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u0010J\u0010\u0010\u001f\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u0010H\u0002J\u0018\u0010 \u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\b\b\u0002\u0010!\u001a\u00020\"J\u0006\u0010#\u001a\u00020\u0014J\u000e\u0010$\u001a\u00020\u00142\u0006\u0010\u001e\u001a\u00020\u0010J\u000e\u0010%\u001a\u00020\"2\u0006\u0010\u001e\u001a\u00020\u0010J\u000e\u0010&\u001a\u00020\"2\u0006\u0010\u001e\u001a\u00020\u0010J\u0006\u0010\'\u001a\u00020\"J0\u0010(\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\u0006\u0010)\u001a\u00020\u00142\u0006\u0010*\u001a\u00020\u00142\u0006\u0010+\u001a\u00020\u00142\u0006\u0010,\u001a\u00020-H\u0002J\u001e\u0010.\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\u0006\u0010,\u001a\u00020-2\u0006\u0010/\u001a\u00020-J\u0006\u00100\u001a\u00020\u001cJ\u000e\u00101\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u0010J*\u00102\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\u0006\u00103\u001a\u00020\u00142\b\b\u0002\u00104\u001a\u00020-2\b\b\u0002\u00105\u001a\u00020\"J\u000e\u00106\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u0010J\u000e\u00107\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u0010J\u001e\u00108\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\u0006\u00103\u001a\u00020\u00142\u0006\u00104\u001a\u00020-J\u0016\u00109\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\u00102\u0006\u0010:\u001a\u00020\u0014R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u000f\u001a\u0004\u0018\u00010\u0010X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u0012X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0015\u001a\u00020\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0016\u001a\u00020\u0012X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0017\u001a\u00020\u0018X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0019\u001a\u00020\u001aX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006;"}, d2 = {"Lcom/projectserahpisorent/launcher/services/SessionManager;", "", "()V", "ACTION_SESSION_ENDED", "", "ACTION_SESSION_STARTED", "ACTION_SESSION_UPDATED", "EXTRA_DURATION_SECONDS", "EXTRA_REMAINING_SECONDS", "KEY_ACTIVE", "KEY_ADMIN", "KEY_GRACE_END", "KEY_START", "KEY_TOTAL", "PREFS", "appContext", "Landroid/content/Context;", "countdownTask", "Ljava/lang/Runnable;", "currentSeconds", "", "graceSeconds", "graceTask", "handler", "Landroid/os/Handler;", "scope", "Lkotlinx/coroutines/CoroutineScope;", "broadcastUpdate", "", "cancelGrace", "context", "disconnectRouter", "endSession", "silent", "", "getRemainingGraceSeconds", "getRemainingSeconds", "isActive", "isAdminActive", "isInGrace", "logSession", "start", "end", "duration", "amount", "", "logTransaction", "mins", "resetAdminLabel", "resumeIfNeeded", "setSession", "seconds", "amountPeso", "keepAdmin", "startAdminSession", "startGrace", "startSession", "updateRemaining", "newRemaining", "app_debug"})
public final class SessionManager {
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_SESSION_STARTED = "com.projectserahpisorent.SESSION_STARTED";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_SESSION_ENDED = "com.projectserahpisorent.SESSION_ENDED";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_SESSION_UPDATED = "com.projectserahpisorent.SESSION_UPDATED";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String EXTRA_DURATION_SECONDS = "duration_seconds";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String EXTRA_REMAINING_SECONDS = "remaining_seconds";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String PREFS = "session_prefs";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String KEY_START = "start_time";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String KEY_TOTAL = "total_seconds";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String KEY_ACTIVE = "is_active";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String KEY_ADMIN = "admin_active";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String KEY_GRACE_END = "grace_end_time";
    private static long currentSeconds = 0L;
    private static long graceSeconds = 0L;
    @org.jetbrains.annotations.NotNull()
    private static final android.os.Handler handler = null;
    @org.jetbrains.annotations.Nullable()
    private static android.content.Context appContext;
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.CoroutineScope scope = null;
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.Runnable graceTask = null;
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.Runnable countdownTask = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.projectserahpisorent.launcher.services.SessionManager INSTANCE = null;
    
    private SessionManager() {
        super();
    }
    
    public final void startGrace(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    public final void cancelGrace(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    public final boolean isInGrace() {
        return false;
    }
    
    public final long getRemainingGraceSeconds() {
        return 0L;
    }
    
    private final void broadcastUpdate() {
    }
    
    public final void startSession(@org.jetbrains.annotations.NotNull()
    android.content.Context context, long seconds, int amountPeso) {
    }
    
    public final void setSession(@org.jetbrains.annotations.NotNull()
    android.content.Context context, long seconds, int amountPeso, boolean keepAdmin) {
    }
    
    public final void startAdminSession(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    public final boolean isAdminActive(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        return false;
    }
    
    public final void resetAdminLabel() {
    }
    
    public final boolean isActive(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        return false;
    }
    
    public final long getRemainingSeconds(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        return 0L;
    }
    
    public final void resumeIfNeeded(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    public final void updateRemaining(@org.jetbrains.annotations.NotNull()
    android.content.Context context, long newRemaining) {
    }
    
    public final void endSession(@org.jetbrains.annotations.NotNull()
    android.content.Context context, boolean silent) {
    }
    
    private final void disconnectRouter(android.content.Context context) {
    }
    
    public final void logTransaction(@org.jetbrains.annotations.NotNull()
    android.content.Context context, int amount, int mins) {
    }
    
    private final void logSession(android.content.Context context, long start, long end, long duration, int amount) {
    }
}