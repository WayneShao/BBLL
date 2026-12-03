package com.xx.blbl.analytics;

import android.os.Build;
import android.os.Bundle;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.microsoft.appcenter.analytics.Analytics;
import com.xx.blbl.AppController;
import java.util.Collections;
import java.util.Objects;

public final class AppAnalytics {
    private AppAnalytics() {}

    public static void event(String event, String name) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(name, "name");
        Bundle parameters = new Bundle();
        parameters.putString("name", name);
        FirebaseAnalytics.getInstance(AppController.getInstance()).logEvent(event, parameters);
        Analytics.trackEvent(event, Collections.singletonMap("name", name));
    }

    public static void displayProperties(int width, int height) {
        FirebaseAnalytics analytics = FirebaseAnalytics.getInstance(AppController.getInstance());
        analytics.setUserProperty("resolution", width + "x" + height);
        analytics.setUserProperty("manufacturer", Build.MANUFACTURER);
        analytics.setUserProperty("brand", Build.BRAND);
        analytics.setUserProperty("model", Build.MODEL);
    }
}
