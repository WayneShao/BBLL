package com.xx.blbl.ui.view;

import android.text.TextUtils;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.xx.blbl.R;
import com.xx.blbl.network.NetworkManager;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Shared circular avatar loader for the navigation rail, the account dialog and
 * any other user avatar (for example a video uploader shown by another screen).
 *
 * <p>Direct port of the shipped {@code C5.f.f} (bundled default avatar) and
 * {@code C5.f.c}/{@code C5.f.d} (remote avatar). Requests keep the shipped
 * behaviour: the bilibili referer, the per-install user agent, the
 * {@code @<n>w_<n>h_1c_1s.webp} size hint, the {@code default_avatar}
 * placeholder and a circle crop.</p>
 *
 * <p>Callers that show a user other than the signed-in account only need a
 * url; the signed-in session is not required.</p>
 */
public final class AccountAvatar {

    /** Rail avatar size, shipped {@code C5.f.d(url, view, true)}. */
    public static final int SIZE_RAIL = 96;

    /** Account dialog avatar size, shipped {@code C5.f.c(url, view)}. */
    public static final int SIZE_DIALOG = 240;

    private static final String REFERER = "https://www.bilibili.com/";

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);

    private AccountAvatar() {
    }

    /** Shipped {@code C5.f.f}: the bundled default avatar, circle cropped. */
    public static void loadDefault(ImageView imageView) {
        Glide.with(imageView.getContext().getApplicationContext())
                .asDrawable()
                .load(Integer.valueOf(R.mipmap.default_avatar))
                .transform(new CircleCrop())
                .into(imageView);
    }

    /**
     * Loads a user avatar. An empty url falls back to {@link #loadDefault};
     * callers that must keep the current image should test for emptiness first.
     *
     * @param size one of {@link #SIZE_RAIL}, {@link #SIZE_DIALOG} or any other
     *             pixel size supported by the image host
     */
    public static void load(String url, ImageView imageView, int size) {
        if (TextUtils.isEmpty(url)) {
            loadDefault(imageView);
            return;
        }
        Glide.with(imageView.getContext().getApplicationContext())
                .asDrawable()
                .load(request(url, size))
                .placeholder(R.mipmap.default_avatar)
                .transform(new CircleCrop())
                .into(imageView);
    }

    /**
     * Shipped {@code C5.f.c}/{@code C5.f.d}: the sized, header-carrying Glide
     * request, for callers that drive Glide themselves.
     */
    public static GlideUrl request(String url, int size) {
        return new GlideUrl(sizedUrl(url, size), new LazyHeaders.Builder()
                .addHeader("Referer", REFERER)
                .setHeader("User-Agent", NETWORK.getValue().getCurrentUA())
                .build());
    }

    /** Shipped scheme normalisation plus the size hint. */
    private static String sizedUrl(String url, int size) {
        String https = url.startsWith("http") ? url : "https:" + url;
        if (!https.startsWith("https")) {
            https = url.replace("http", "https");
        }
        return https + "@" + size + "w_" + size + "h_1c_1s.webp";
    }
}
