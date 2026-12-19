#import <Cocoa/Cocoa.h>
#include <jni.h>

// Some arm64 LWJGL 2 ports return the screen scale but create a low-resolution
// NSOpenGLView. LWJGL exposes no Java API to request a Retina backing surface.
JNIEXPORT jboolean JNICALL
Java_com_inxups_inxvscore_client_display_MacRetina_enableSurface(JNIEnv *env, jclass type) {
    @autoreleasepool {
        NSOpenGLContext *context = [NSOpenGLContext currentContext];
        if (!context) return JNI_FALSE;

        __block BOOL enabled = NO;
        void (^configure)(void) = ^{
            @try {
                NSView *view = [context view];
                if (view && !view.wantsBestResolutionOpenGLSurface) {
                    view.wantsBestResolutionOpenGLSurface = YES;
                }
                enabled = view.wantsBestResolutionOpenGLSurface;
            } @catch (NSException *exception) {
                NSLog(@"InxvsCore could not enable Retina rendering: %@", exception.reason);
            }
        };

        // AppKit runs on the main thread. Release the render thread's binding
        // before resizing the surface and rebind the same context afterwards.
        [NSOpenGLContext clearCurrentContext];
        if ([NSThread isMainThread]) configure();
        else dispatch_sync(dispatch_get_main_queue(), configure);
        [context makeCurrentContext];
        return enabled ? JNI_TRUE : JNI_FALSE;
    }
}
