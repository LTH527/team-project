package view.theme;

import com.sun.jna.Callback;
import com.sun.jna.CallbackReference;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;

/** Keep AWT's window bounds in sync after a macOS green-button animation. */
final class MacFullScreen {
    private static final CoreFoundation FOUNDATION = Native.load("CoreFoundation", CoreFoundation.class);
    private static final Dispatch DISPATCH = Native.load("System", Dispatch.class);
    // dispatch_get_main_queue() is an inline accessor for this exported queue.
    private static final Pointer MAIN_QUEUE = NativeLibrary.getInstance("System").getGlobalVariableAddress("_dispatch_main_q");
    private static final Pointer LOCAL_CENTER = FOUNDATION.CFNotificationCenterGetLocalCenter();
    private static final NativeLibrary APP_KIT = NativeLibrary.getInstance("AppKit");
    private static final Pointer DID_RESIZE = notification("NSWindowDidResizeNotification");
    private static final long DELIVER_IMMEDIATELY = 4;
    // Native code holds function pointers, so keep both Java callbacks alive for the application's lifetime.
    private static final WindowObserver OBSERVER = MacFullScreen::transitionFinished;
    private static final DispatchTask NOTIFY_RESIZE = MacFullScreen::notifyResize;
    private static boolean installed;

    private MacFullScreen() { }

    static synchronized void install() {
        if (!installed) {
            Pointer observerId = CallbackReference.getFunctionPointer(OBSERVER);
            for (String event : new String[]{"NSWindowDidEnterFullScreenNotification",
                    "NSWindowDidExitFullScreenNotification"}) {
                FOUNDATION.CFNotificationCenterAddObserver(LOCAL_CENTER, observerId, OBSERVER,
                        notification(event), null, DELIVER_IMMEDIATELY);
            }
            installed = true;
        }
    }

    private static Pointer notification(String name) {
        return APP_KIT.getGlobalVariableAddress(name).getPointer(0);
    }

    private static void transitionFinished(Pointer center, Pointer observer, Pointer name, Pointer window, Pointer info) {
        // AppKit and AWT must finish their own animation callbacks before AWT reads the final frame.
        if (window != null) {
            DISPATCH.dispatch_async_f(MAIN_QUEUE, FOUNDATION.CFRetain(window), NOTIFY_RESIZE);
        }
    }

    private static void notifyResize(Pointer window) {
        try {
            FOUNDATION.CFNotificationCenterPostNotification(LOCAL_CENTER, DID_RESIZE, window, null, (byte) 1);
        }
        finally {
            FOUNDATION.CFRelease(window);
        }
    }

    private interface WindowObserver extends Callback {
        // Core Foundation calls this entry point through the JNA function pointer.
        @SuppressWarnings("unused")
        void onNotification(Pointer center, Pointer observer, Pointer name, Pointer window, Pointer info);
    }

    private interface DispatchTask extends Callback {
        // The native dispatch queue invokes this callback on the macOS main thread.
        @SuppressWarnings("unused")
        void run(Pointer window);
    }

    private interface Dispatch extends Library {
        void dispatch_async_f(Pointer queue, Pointer context, DispatchTask task);
    }

    private interface CoreFoundation extends Library {
        Pointer CFRetain(Pointer object);

        void CFRelease(Pointer object);

        Pointer CFNotificationCenterGetLocalCenter();

        void CFNotificationCenterAddObserver(Pointer center, Pointer observer, WindowObserver callback,
                                            Pointer name, Pointer object, long suspensionBehavior);

        void CFNotificationCenterPostNotification(Pointer center, Pointer name, Pointer object,
                                                 Pointer userInfo, byte deliverImmediately);
    }
}
