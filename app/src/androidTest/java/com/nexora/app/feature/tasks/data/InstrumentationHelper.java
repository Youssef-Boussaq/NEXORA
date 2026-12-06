package com.nexora.app.feature.tasks.data;

import androidx.test.platform.app.InstrumentationRegistry;

/** Small helpers shared by instrumented tests. */
final class InstrumentationHelper {

    private InstrumentationHelper() {
    }

    static void runOnMain(Runnable runnable) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(runnable);
    }
}
