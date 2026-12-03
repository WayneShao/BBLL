package com.xx.blbl.ui.view.subtitles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.xx.blbl.session.SessionState;
import com.xx.blbl.R;
import java.util.Collections;
import kotlin.Unit;
import kotlin.jvm.internal.Reflection;
import kotlin.reflect.KClass;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.koin.core.Koin;
import org.koin.core.context.GlobalContext;
import org.koin.core.definition.BeanDefinition;
import org.koin.core.definition.BeanDefinitionKt;
import org.koin.core.definition.Kind;
import org.koin.core.instance.SingleInstanceFactory;
import org.koin.core.qualifier.Qualifier;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class SubtitleAppearanceTest {

    private Application application;
    private FrameLayout host;
    private TextView caption;
    private int hiddenBase;
    private int visibleBase;

    @Before
    public void setUp() {
        application = RuntimeEnvironment.getApplication();
        hiddenBase = application.getResources().getDimensionPixelSize(R.dimen.px60);
        visibleBase = application.getResources().getDimensionPixelSize(R.dimen.px300);
        host = new FrameLayout(application);
        caption = new TextView(application);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = hiddenBase;
        host.addView(caption, params);
    }

    @Test
    public void firstApplyAddsToTheExistingHiddenMarginInsteadOfZeroingIt() {
        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 16));

        int expected = hiddenBase + SubtitleAppearance.dp(application, 16);
        assertEquals(expected, margin());
        assertNotEquals("the shipped margin must survive", 0, margin());
        assertNotEquals("the offset must not replace the shipped margin",
                SubtitleAppearance.dp(application, 16), margin());
    }

    @Test
    public void firstApplyPreservesAnAlreadyVisibleControlBarMargin() {
        setMargin(visibleBase);

        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 8));

        int expected = visibleBase + SubtitleAppearance.dp(application, 8);
        assertEquals(expected, margin());
        assertTrue(margin() > visibleBase);
    }

    @Test
    public void applyingTheSameStyleTwiceDoesNotAccumulateTheOffset() {
        SubtitleStyle style = new SubtitleStyle(0x77, 16);
        SubtitleAppearance.apply(caption, style);
        int once = margin();

        SubtitleAppearance.apply(caption, style);

        assertEquals(once, margin());
        assertEquals(hiddenBase + SubtitleAppearance.dp(application, 16), margin());
    }

    @Test
    public void zeroOffsetLeavesTheControlBarMarginUntouched() {
        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 0));
        assertEquals(hiddenBase, margin());

        SubtitleAppearance.onControllerVisibilityChanged(caption, true);
        assertEquals(visibleBase, margin());

        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 0));
        assertEquals("apply must not pull the caption down to zero", visibleBase, margin());
    }

    @Test
    public void controllerVisibilityMovesBetweenTheShippedBaselinesAndKeepsTheOffset() {
        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 16));
        int offset = SubtitleAppearance.dp(application, 16);

        SubtitleAppearance.onControllerVisibilityChanged(caption, true);
        assertEquals(visibleBase + offset, margin());

        SubtitleAppearance.onControllerVisibilityChanged(caption, false);
        assertEquals(hiddenBase + offset, margin());

        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 16));
        assertEquals("re-applying keeps the last hidden baseline", hiddenBase + offset, margin());
    }

    @Test
    public void visibilityChangesWorkBeforeTheFirstApply() {
        SubtitleAppearance.onControllerVisibilityChanged(caption, true);
        assertEquals(visibleBase, margin());

        SubtitleAppearance.onControllerVisibilityChanged(caption, false);
        assertEquals(hiddenBase, margin());
    }

    @Test
    public void backgroundAlphaIsExactlyTheSelectedOpacity() {
        SubtitleAppearance.apply(caption, new SubtitleStyle(0, 0));
        assertEquals(0, backgroundAlpha());

        SubtitleAppearance.apply(caption, new SubtitleStyle(255, 0));
        assertEquals(255, backgroundAlpha());

        SubtitleAppearance.apply(caption, new SubtitleStyle(191, 0));
        assertEquals(191, backgroundAlpha());
    }

    @Test
    public void rebuiltBackgroundKeepsTheShippedCornerRadius() {
        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 0));
        GradientDrawable drawable = (GradientDrawable) caption.getBackground();
        assertEquals(application.getResources().getDimension(R.dimen.px15),
                drawable.getCornerRadius(), 0.5f);
    }

    @Test
    public void singleArgumentApplyUsesSavedValues() {
        SubtitlePreferences.save(application, new SubtitleStyle(191, 24));

        SubtitleAppearance.apply(caption);

        assertEquals(191, backgroundAlpha());
        assertEquals(hiddenBase + SubtitleAppearance.dp(application, 24), margin());
    }

    @Test
    public void nullViewsAndStylesAreIgnored() {
        SubtitleAppearance.apply(null);
        SubtitleAppearance.apply(caption, null);
        SubtitleAppearance.onControllerVisibilityChanged(null, true);
        assertEquals(hiddenBase, margin());
    }

    @Test
    public void keyedTagKeysAreApplicationResourceIds() {
        assertTrue((R.id.subtitle_style_base_margin >>> 24) >= 2);
        assertTrue((R.id.subtitle_style_bottom_offset >>> 24) >= 2);

        // On a device View.setTag(int, Object) throws for keys below 0x02000000.
        SubtitleAppearance.apply(caption, new SubtitleStyle(0x77, 8));
        assertEquals(hiddenBase + SubtitleAppearance.dp(application, 8), margin());
    }

    /**
     * Regression on the shipped caption view itself: inflate
     * {@code fragment_video_player}, apply the saved style to the real
     * {@code text_subtitle} and move the controller through both shipped
     * baselines.
     */
    @Test
    public void theRealSubtitleViewKeepsItsControlBarAvoidance() {
        try (ActivityController<Activity> controller =
                     Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity = controller.get();
            activity.setTheme(R.style.Theme_Blbl);

            // The shipped layout constructs the real settings panel, which resolves
            // c5.d from Koin. Start Koin exactly like PlayerViewLifecycleTest and
            // stop only the instance this test created.
            Koin koin = GlobalContext.INSTANCE.startKoin(application -> {
                application.modules();
                return Unit.INSTANCE;
            }).getKoin();
            try {
                declareInstance(koin, new SessionState(activity), SessionState.class);

                View root = LayoutInflater.from(activity)
                        .inflate(R.layout.fragment_video_player, null, false);
                TextView subtitle = root.findViewById(R.id.text_subtitle);
                assertNotNull("fragment_video_player must expose text_subtitle", subtitle);
                assertEquals(hiddenBase, frameMargin(subtitle));

                SubtitlePreferences.save(activity, new SubtitleStyle(191, 24));
                SubtitleAppearance.apply(subtitle);

                int offset = SubtitleAppearance.dp(activity, 24);
                assertEquals(hiddenBase + offset, frameMargin(subtitle));
                assertEquals(191, ((GradientDrawable) subtitle.getBackground()).getColor().getDefaultColor() >>> 24);

                SubtitleAppearance.onControllerVisibilityChanged(subtitle, true);
                assertEquals(visibleBase + offset, frameMargin(subtitle));

                SubtitleAppearance.onControllerVisibilityChanged(subtitle, false);
                assertEquals(hiddenBase + offset, frameMargin(subtitle));
            } finally {
                if (GlobalContext.INSTANCE.getOrNull() == koin) {
                    GlobalContext.INSTANCE.stopKoin();
                }
            }
        }
    }

    /** Mirrors PlayerViewLifecycleTest's Java-side Koin registration. */
    private static void declareInstance(Koin koin, Object instance, Class<?> type) {
        Qualifier scopeQualifier = koin.getScopeRegistry().getRootScope().getScopeQualifier();
        KClass<?> primaryType = Reflection.getOrCreateKotlinClass(type);
        BeanDefinition<Object> definition = new BeanDefinition<>(
                scopeQualifier,
                primaryType,
                null,
                (scope, parameters) -> instance,
                Kind.Scoped,
                Collections.emptyList());
        SingleInstanceFactory<Object> factory = new SingleInstanceFactory<>(definition);
        koin.getInstanceRegistry().saveMapping(
                false,
                BeanDefinitionKt.indexKey(primaryType, null, scopeQualifier),
                factory,
                false);
    }

    private static int frameMargin(TextView view) {
        return ((FrameLayout.LayoutParams) view.getLayoutParams()).bottomMargin;
    }

    private int margin() {
        return ((FrameLayout.LayoutParams) caption.getLayoutParams()).bottomMargin;
    }

    private void setMargin(int value) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) caption.getLayoutParams();
        params.bottomMargin = value;
        caption.setLayoutParams(params);
    }

    private int backgroundAlpha() {
        return ((GradientDrawable) caption.getBackground()).getColor().getDefaultColor() >>> 24;
    }
}
