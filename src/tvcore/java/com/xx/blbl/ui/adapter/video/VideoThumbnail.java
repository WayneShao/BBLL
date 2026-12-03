package com.xx.blbl.ui.adapter.video;

import android.widget.ImageView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import com.xx.blbl.R;
import com.xx.blbl.network.NetworkManager;
import kotlin.Lazy;
import org.koin.java.KoinJavaComponent;

/**
 * Thumbnail loader for the video, search and history cards.
 *
 * <p>Direct port of the shipped grid thumbnail loader (the {@code (String,
 * ImageView)} variant), which is the card variant of the plain URL loader:
 * force the https scheme, append the
 * WebP size hint that matches the configured image quality, send the bilibili
 * referer plus the per-install user agent, show {@code default_video} while
 * loading, then centre-crop and round the corners by {@code px15}.</p>
 */
public final class VideoThumbnail {

    private static final String REFERER = "https://www.bilibili.com/";

    private VideoThumbnail() {
    }

    /** Shipped grid thumbnail entry point. */
    public static void load(String url, ImageView imageView) {
        int radius = (int) imageView.getContext().getResources().getDimension(R.dimen.px15);
        Glide.with(imageView.getContext().getApplicationContext())
                .asDrawable()
                .load(request(url))
                .placeholder(R.mipmap.default_video)
                .transform(new CenterCrop(), new RoundedCorners(radius))
                .into(imageView);
    }

    private static GlideUrl request(String url) {
        // Shipped F1.k.a: the first User-Agent replaces the builder default,
        // while every other header (the referer here) is appended.
        return new GlideUrl(thumbnailUrl(url), new LazyHeaders.Builder()
                .addHeader("Referer", REFERER)
                .setHeader("User-Agent", network().getCurrentUA())
                .build());
    }

    /** Shipped scheme normalisation and size hint. */
    private static String thumbnailUrl(String url) {
        String https = startsWith(url, "http") ? url : "https:" + url;
        if (!startsWith(https, "https")) {
            https = url.replace("http", "https");
        }
        return https + sizeSuffix();
    }

    /** Kotlin {@code startsWith(prefix)}: case-sensitive. */
    private static boolean startsWith(String value, String prefix) {
        return value.startsWith(prefix);
    }

    /** Shipped {@code p020c5.d.n} image quality switch. */
    private static String sizeSuffix() {
        int quality = config().imageQualityLevel;
        if (quality == 0) {
            return "@240w_135h_1c.webp";
        }
        if (quality == 1) {
            return "@480w_270h_1c.webp";
        }
        if (quality == 2) {
            return "@672w_378h.webp";
        }
        return quality == 3 ? "" : "@480w_270h_1c.webp";
    }

    /** Shipped lazy {@code p020c5.d} lookup. */
    private static com.xx.blbl.session.SessionState config() {
        return CONFIG.getValue();
    }

    /** Shipped lazy {@code NetworkManager} lookup. */
    private static NetworkManager network() {
        return NETWORK.getValue();
    }

    /** Shipped {@code f736a}/{@code f737b}: lazy Koin lookups in the same order. */
    private static final Lazy<com.xx.blbl.session.SessionState> CONFIG =
            KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);
}
