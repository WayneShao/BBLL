package com.xx.blbl;

/** Original Java callers use AppController.a.a() to obtain the process application. */
public final class ApplicationAccessor {
    public final AppController get() {
        return AppController.getInstance();
    }
}
