package com.xx.blbl.ui.view.youtubeTapView.youtube.views;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.constraintlayout.widget.ConstraintLayout;
import kotlin.jvm.internal.Intrinsics;

/**
 * Layout group which handles the icon animation while forwarding and rewinding.
 *
 * <p>Since it is based on the views' alpha the fading effect is more fluid (more
 * YouTube-like) than using static drawables, especially when the cycle duration
 * is low.
 */
public final class SecondsView extends ConstraintLayout {

    /* JADX INFO: renamed from: K, reason: collision with root package name */
    public final LinearLayout K;

    /* JADX INFO: renamed from: L, reason: collision with root package name */
    public final TextView L;
    public ImageView M;

    /* JADX INFO: renamed from: N, reason: collision with root package name */
    public ImageView N;

    /* JADX INFO: renamed from: O, reason: collision with root package name */
    public ImageView O;

    /* JADX INFO: renamed from: P, reason: collision with root package name */
    public ValueAnimator P;

    /* JADX INFO: renamed from: Q, reason: collision with root package name */
    public ValueAnimator Q;

    /* JADX INFO: renamed from: R, reason: collision with root package name */
    public ValueAnimator R;

    /* JADX INFO: renamed from: S, reason: collision with root package name */
    public ValueAnimator S;

    /* JADX INFO: renamed from: T, reason: collision with root package name */
    public ValueAnimator T;

    /* JADX INFO: renamed from: U, reason: collision with root package name */
    public long U;

    /* JADX INFO: renamed from: V, reason: collision with root package name */
    public String V;

    /* JADX INFO: renamed from: W, reason: collision with root package name */
    public int W;

    /* JADX INFO: renamed from: a0, reason: collision with root package name */
    public boolean a0;

    /* JADX INFO: renamed from: b0, reason: collision with root package name */
    public int b0;

    /* JADX WARN: 'super' call moved to the top of the method (can break code semantics) */
    public SecondsView(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
        Intrinsics.checkNotNullParameter(context, "context");
        LayoutInflater.from(context).inflate(com.xx.blbl.R.layout.yt_seconds_view, (ViewGroup) this, true);

        View viewFindViewById = findViewById(com.xx.blbl.R.id.triangle_container);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById, "findViewById(...)");
        this.K = (LinearLayout) viewFindViewById;

        View viewFindViewById2 = findViewById(com.xx.blbl.R.id.tv_seconds);
        Intrinsics.checkNotNullExpressionValue(viewFindViewById2, "findViewById(...)");
        this.L = (TextView) viewFindViewById2;

        this.M = (ImageView) findViewById(com.xx.blbl.R.id.icon_1);
        this.N = (ImageView) findViewById(com.xx.blbl.R.id.icon_2);
        this.O = (ImageView) findViewById(com.xx.blbl.R.id.icon_3);

        // The durations intentionally use the not yet initialised cycle duration
        // (0 / 5), exactly like the original: YouTubeOverlay always calls
        // setCycleDuration(...) right after inflation.
        ValueAnimator firstAnimator = ValueAnimator.ofFloat(0.0f, 1.0f);
        firstAnimator.setDuration(this.U / 5);
        firstAnimator.addListener(new AnimatorListenerAdapter() {
            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationStart(Animator animation) {
                setIconAlphas(0.0f, 0.0f, 0.0f);
            }

            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationEnd(Animator animation) {
                ValueAnimator next = SecondsView.this.Q;
                if (next != null) {
                    next.start();
                }
            }
        });
        firstAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator animation) {
                ImageView icon = SecondsView.this.M;
                if (icon != null) {
                    icon.setAlpha(animatedFloat(animation));
                }
            }
        });
        this.P = firstAnimator;

        ValueAnimator secondAnimator = ValueAnimator.ofFloat(0.0f, 1.0f);
        secondAnimator.setDuration(this.U / 5);
        secondAnimator.addListener(new AnimatorListenerAdapter() {
            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationStart(Animator animation) {
                setIconAlphas(1.0f, 0.0f, 0.0f);
            }

            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationEnd(Animator animation) {
                ValueAnimator next = SecondsView.this.R;
                if (next != null) {
                    next.start();
                }
            }
        });
        secondAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator animation) {
                ImageView icon = SecondsView.this.N;
                if (icon != null) {
                    icon.setAlpha(animatedFloat(animation));
                }
            }
        });
        this.Q = secondAnimator;

        ValueAnimator thirdAnimator = ValueAnimator.ofFloat(0.0f, 1.0f);
        thirdAnimator.setDuration(this.U / 5);
        thirdAnimator.addListener(new AnimatorListenerAdapter() {
            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationStart(Animator animation) {
                setIconAlphas(1.0f, 1.0f, 0.0f);
            }

            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationEnd(Animator animation) {
                ValueAnimator next = SecondsView.this.S;
                if (next != null) {
                    next.start();
                }
            }
        });
        thirdAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator animation) {
                ImageView icon1 = SecondsView.this.M;
                ImageView icon3 = SecondsView.this.O;
                if (icon1 != null && icon3 != null) {
                    icon1.setAlpha(1.0f - icon3.getAlpha());
                    icon3.setAlpha(animatedFloat(animation));
                }
            }
        });
        this.R = thirdAnimator;

        ValueAnimator fourthAnimator = ValueAnimator.ofFloat(0.0f, 1.0f);
        fourthAnimator.setDuration(this.U / 5);
        fourthAnimator.addListener(new AnimatorListenerAdapter() {
            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationStart(Animator animation) {
                setIconAlphas(0.0f, 1.0f, 1.0f);
            }

            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationEnd(Animator animation) {
                ValueAnimator next = SecondsView.this.T;
                if (next != null) {
                    next.start();
                }
            }
        });
        fourthAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator animation) {
                ImageView icon = SecondsView.this.N;
                if (icon != null) {
                    icon.setAlpha(1.0f - animatedFloat(animation));
                }
            }
        });
        this.S = fourthAnimator;

        ValueAnimator fifthAnimator = ValueAnimator.ofFloat(0.0f, 1.0f);
        fifthAnimator.setDuration(this.U / 5);
        fifthAnimator.addListener(new AnimatorListenerAdapter() {
            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationStart(Animator animation) {
                setIconAlphas(0.0f, 0.0f, 1.0f);
            }

            @Override // android.animation.AnimatorListenerAdapter
            public void onAnimationEnd(Animator animation) {
                ValueAnimator next = SecondsView.this.P;
                if (next != null) {
                    next.start();
                }
            }
        });
        fifthAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public void onAnimationUpdate(ValueAnimator animation) {
                ImageView icon = SecondsView.this.O;
                if (icon != null) {
                    icon.setAlpha(1.0f - animatedFloat(animation));
                }
            }
        });
        this.T = fifthAnimator;

        this.U = 750L;
        this.V = "";
        this.a0 = true;
        this.b0 = com.xx.blbl.R.drawable.ic_play_triangle;
    }

    private static float animatedFloat(ValueAnimator animation) {
        Object animatedValue = animation.getAnimatedValue();
        Intrinsics.checkNotNull(animatedValue, "null cannot be cast to non-null type kotlin.Float");
        return ((Float) animatedValue).floatValue();
    }

    private void setIconAlphas(float icon1Alpha, float icon2Alpha, float icon3Alpha) {
        ImageView icon1 = this.M;
        if (icon1 != null) {
            icon1.setAlpha(icon1Alpha);
        }
        ImageView icon2 = this.N;
        if (icon2 != null) {
            icon2.setAlpha(icon2Alpha);
        }
        ImageView icon3 = this.O;
        if (icon3 != null) {
            icon3.setAlpha(icon3Alpha);
        }
    }

    public final String getCurrentProgressStr() {
        return this.V;
    }

    public final long getCycleDuration() {
        return this.U;
    }

    public final int getIcon() {
        return this.b0;
    }

    public final int getSeconds() {
        return this.W;
    }

    public final TextView getTextView() {
        return this.L;
    }

    /**
     * Stops the triangle animation and resets the icon alphas.
     */
    public final void m() {
        ValueAnimator valueAnimator = this.P;
        if (valueAnimator != null) {
            valueAnimator.cancel();
        }
        ValueAnimator valueAnimator2 = this.Q;
        if (valueAnimator2 != null) {
            valueAnimator2.cancel();
        }
        ValueAnimator valueAnimator3 = this.R;
        if (valueAnimator3 != null) {
            valueAnimator3.cancel();
        }
        ValueAnimator valueAnimator4 = this.S;
        if (valueAnimator4 != null) {
            valueAnimator4.cancel();
        }
        ValueAnimator valueAnimator5 = this.T;
        if (valueAnimator5 != null) {
            valueAnimator5.cancel();
        }
        ImageView imageView = this.M;
        if (imageView != null) {
            imageView.setAlpha(0.0f);
        }
        ImageView imageView2 = this.N;
        if (imageView2 != null) {
            imageView2.setAlpha(0.0f);
        }
        ImageView imageView3 = this.O;
        if (imageView3 == null) {
            return;
        }
        imageView3.setAlpha(0.0f);
    }

    public final void setCurrentProgressStr(String str) {
        Intrinsics.checkNotNullParameter(str, "<set-?>");
        this.V = str;
    }

    /**
     * Defines the duration for a full cycle of the triangle animation. Each of
     * the five animation steps takes 20% of it.
     */
    public final void setCycleDuration(long j7) {
        ValueAnimator valueAnimator = this.P;
        if (valueAnimator != null) {
            valueAnimator.setDuration(j7 / ((long) 5));
        }
        ValueAnimator valueAnimator2 = this.Q;
        if (valueAnimator2 != null) {
            valueAnimator2.setDuration(j7 / ((long) 5));
        }
        ValueAnimator valueAnimator3 = this.R;
        if (valueAnimator3 != null) {
            valueAnimator3.setDuration(j7 / ((long) 5));
        }
        ValueAnimator valueAnimator4 = this.S;
        if (valueAnimator4 != null) {
            valueAnimator4.setDuration(j7 / ((long) 5));
        }
        ValueAnimator valueAnimator5 = this.T;
        if (valueAnimator5 != null) {
            valueAnimator5.setDuration(j7 / ((long) 5));
        }
        this.U = j7;
    }

    /**
     * Mirrors the triangles depending on the seek direction.
     */
    public final void setForward(boolean z7) {
        this.K.setRotation(z7 ? 0.0f : 180.0f);
        this.a0 = z7;
    }

    public final void setIcon(int i4) {
        if (i4 > 0) {
            ImageView imageView = this.M;
            if (imageView != null) {
                imageView.setImageResource(i4);
            }
            ImageView imageView2 = this.N;
            if (imageView2 != null) {
                imageView2.setImageResource(i4);
            }
            ImageView imageView3 = this.O;
            if (imageView3 != null) {
                imageView3.setImageResource(i4);
            }
        }
        this.b0 = i4;
    }

    public final void setSeconds(int i4) {
        boolean zIsEmpty = TextUtils.isEmpty(this.V);
        TextView textView = this.L;
        if (zIsEmpty) {
            textView.setText(getContext().getResources().getQuantityString(com.xx.blbl.R.plurals.quick_seek_x_second, i4, Integer.valueOf(i4)));
        } else {
            textView.setText(String.format("%s(%s)", getContext().getResources().getQuantityString(com.xx.blbl.R.plurals.quick_seek_x_second, i4, Integer.valueOf(i4)), this.V));
        }
        this.W = i4;
    }
}
