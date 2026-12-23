package com.projectserahpisorent.launcher.services;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u008c\u0001\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0004\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u000b\u0018\u0000 92\u00020\u0001:\u00019B\u0005\u00a2\u0006\u0002\u0010\u0002J\b\u0010#\u001a\u00020$H\u0003J\b\u0010%\u001a\u00020$H\u0002J\b\u0010&\u001a\u00020$H\u0002J\b\u0010\'\u001a\u00020$H\u0003J\n\u0010(\u001a\u0004\u0018\u00010)H\u0002J\b\u0010*\u001a\u00020+H\u0002J\u0014\u0010,\u001a\u0004\u0018\u00010-2\b\u0010.\u001a\u0004\u0018\u00010/H\u0016J\b\u00100\u001a\u00020$H\u0016J\b\u00101\u001a\u00020$H\u0016J\b\u00102\u001a\u00020$H\u0002J\b\u00103\u001a\u00020$H\u0002J\b\u00104\u001a\u00020$H\u0002J\b\u00105\u001a\u00020$H\u0002J\b\u00106\u001a\u00020$H\u0002J\u0010\u00107\u001a\u00020$2\u0006\u00108\u001a\u00020\rH\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082.\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0005\u001a\u0004\u0018\u00010\u0006X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\nX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\rX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\u0010X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0011\u001a\u0004\u0018\u00010\u0012X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0014X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0015\u001a\u0004\u0018\u00010\u0016X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0017\u001a\u00020\u0018X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0019\u001a\u0004\u0018\u00010\u0006X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u001a\u001a\u0004\u0018\u00010\u001bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u001c\u001a\u0004\u0018\u00010\u001dX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0012\u0010\u001e\u001a\u00060\u001fj\u0002` X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010!\u001a\u00020\"X\u0082.\u00a2\u0006\u0002\n\u0000\u00a8\u0006:"}, d2 = {"Lcom/projectserahpisorent/launcher/services/FloatingTimerService;", "Landroid/app/Service;", "()V", "connectivityManager", "Landroid/net/ConnectivityManager;", "floatingView", "Landroid/view/View;", "forceHiddenByLockScreen", "", "handler", "Landroid/os/Handler;", "isVisible", "lastBeepSecond", "", "lastWarningTime", "networkCallback", "Landroid/net/ConnectivityManager$NetworkCallback;", "params", "Landroid/view/WindowManager$LayoutParams;", "receiver", "Landroid/content/BroadcastReceiver;", "rootLayout", "Landroid/widget/LinearLayout;", "scope", "Lkotlinx/coroutines/CoroutineScope;", "statusBarGuard", "toneGenerator", "Landroid/media/ToneGenerator;", "tvTimer", "Landroid/widget/TextView;", "visibilityChecker", "Ljava/lang/Runnable;", "Lkotlinx/coroutines/Runnable;", "windowManager", "Landroid/view/WindowManager;", "addFloatingView", "", "addStatusBarGuard", "checkVisibility", "collapseStatusBar", "getForegroundApp", "", "getStatusBarHeight", "", "onBind", "Landroid/os/IBinder;", "intent", "Landroid/content/Intent;", "onCreate", "onDestroy", "onTimerClicked", "playAlertBeep", "removeStatusBarGuard", "showMaintenanceTimerDialog", "startForegroundService", "updateUI", "remaining", "Companion", "app_debug"})
public final class FloatingTimerService extends android.app.Service {
    private android.view.WindowManager windowManager;
    @org.jetbrains.annotations.Nullable()
    private android.view.View floatingView;
    @org.jetbrains.annotations.Nullable()
    private android.view.View statusBarGuard;
    @org.jetbrains.annotations.Nullable()
    private android.view.WindowManager.LayoutParams params;
    @org.jetbrains.annotations.Nullable()
    private android.widget.TextView tvTimer;
    @org.jetbrains.annotations.Nullable()
    private android.widget.LinearLayout rootLayout;
    private boolean isVisible = false;
    private boolean forceHiddenByLockScreen = false;
    private long lastWarningTime = 0L;
    private long lastBeepSecond = -1L;
    @org.jetbrains.annotations.Nullable()
    private android.media.ToneGenerator toneGenerator;
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_HIDE_TIMER = "com.projectserahpisorent.HIDE_TIMER";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_SHOW_TIMER = "com.projectserahpisorent.SHOW_TIMER";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_COLLAPSE_STATUS_BAR = "com.projectserahpisorent.COLLAPSE_STATUS_BAR";
    @org.jetbrains.annotations.NotNull()
    private final android.os.Handler handler = null;
    @org.jetbrains.annotations.NotNull()
    private final kotlinx.coroutines.CoroutineScope scope = null;
    private android.net.ConnectivityManager connectivityManager;
    @org.jetbrains.annotations.NotNull()
    private final android.net.ConnectivityManager.NetworkCallback networkCallback = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.Runnable visibilityChecker = null;
    @org.jetbrains.annotations.NotNull()
    private final android.content.BroadcastReceiver receiver = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.projectserahpisorent.launcher.services.FloatingTimerService.Companion Companion = null;
    
    public FloatingTimerService() {
        super();
    }
    
    @android.annotation.SuppressLint(value = {"WrongConstant"})
    private final void collapseStatusBar() {
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.Nullable()
    public android.os.IBinder onBind(@org.jetbrains.annotations.Nullable()
    android.content.Intent intent) {
        return null;
    }
    
    @java.lang.Override()
    public void onCreate() {
    }
    
    private final void checkVisibility() {
    }
    
    private final void addStatusBarGuard() {
    }
    
    private final int getStatusBarHeight() {
        return 0;
    }
    
    private final void removeStatusBarGuard() {
    }
    
    private final java.lang.String getForegroundApp() {
        return null;
    }
    
    @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
    private final void addFloatingView() {
    }
    
    private final void onTimerClicked() {
    }
    
    private final void showMaintenanceTimerDialog() {
    }
    
    private final void updateUI(long remaining) {
    }
    
    private final void playAlertBeep() {
    }
    
    private final void startForegroundService() {
    }
    
    @java.lang.Override()
    public void onDestroy() {
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u0003\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0007"}, d2 = {"Lcom/projectserahpisorent/launcher/services/FloatingTimerService$Companion;", "", "()V", "ACTION_COLLAPSE_STATUS_BAR", "", "ACTION_HIDE_TIMER", "ACTION_SHOW_TIMER", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}