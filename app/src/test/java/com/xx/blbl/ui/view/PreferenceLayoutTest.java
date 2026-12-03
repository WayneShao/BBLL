package com.xx.blbl.ui.view;

import android.app.Application;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import com.xx.blbl.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PreferenceLayoutTest {
    @Test public void iconViewsInflateFromThePackagedLayouts() {
        Context themed = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_Blbl);
        for (int layout : new int[] {
                androidx.preference.R.layout.image_frame, androidx.preference.R.layout.preference }) {
            View row = LayoutInflater.from(themed).inflate(layout, null, false);
            assertEquals("androidx.preference.internal.PreferenceImageView",
                    row.findViewById(android.R.id.icon).getClass().getName());
        }
    }
}
