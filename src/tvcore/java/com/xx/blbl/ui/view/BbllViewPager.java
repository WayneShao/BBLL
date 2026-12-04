package com.xx.blbl.ui.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.KeyEvent;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;
import com.xx.blbl.platform.Presentation;

/**
 * ViewPager subclass that defers unhandled horizontal DPAD arrows to ViewRoot focus
 * search on RayNeo X3 Pro instead of flipping pages mid-grid navigation.
 */
public class BbllViewPager extends ViewPager {
    public BbllViewPager(@NonNull Context context) {
        super(context);
    }

    public BbllViewPager(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public boolean executeKeyEvent(@NonNull KeyEvent event) {
        if (Presentation.deferPagerArrow(this, event)) {
            return false;
        }
        return super.executeKeyEvent(event);
    }
}
