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
 * Portrait poster loader for the {@code cell_movie} cards.
 *
 * <p>Direct port of the shipped {@code C5.f.g}: the series, lane and search
 * poster variant of the grid loader. It keeps the exact scheme normalisation,
 * the per-quality portrait size hint (including the "no hint" quality 3 case)
 * and the {@code px15} rounded corners.</p>
 */
public final class PosterThumbnail {

    private static final String REFERER = "https://www.bilibili.com/";

    private PosterThumbnail() {
    }

    /** Shipped {@code C5.f.g(String, ImageView)}. */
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
        return new GlideUrl(posterUrl(url), new LazyHeaders.Builder()
                .addHeader("referer", REFERER)
                .setHeader("user-agent", network().getCurrentUA())
                .build());
    }

    /** Shipped scheme normalisation and portrait size hint. */
    private static String posterUrl(String url) {
        String https = startsWith(url, "http") ? url : "https:" + url;
        if (!startsWith(https, "https")) {
            https = url.replace("http", "https");
        }
        int quality = config().imageQualityLevel;
        if (quality == 0) {
            return https + "@160w_213h_1c.webp";
        }
        if (quality == 1) {
            return https + "@320w_426h_1c.webp";
        }
        if (quality == 2) {
            return https + "@466w_622h.webp";
        }
        if (quality == 3) {
            return https;
        }
        return https + "@480w_640h_1c.webp";
    }

    /** Kotlin {@code startsWith(prefix)}: case-sensitive. */
    private static boolean startsWith(String value, String prefix) {
        return value.startsWith(prefix);
    }

    /** Shipped lazy {@code p020c5.d} lookup. */
    private static com.xx.blbl.session.SessionState config() {
        return CONFIG.getValue();
    }

    /** Shipped lazy {@code NetworkManager} lookup. */
    private static NetworkManager network() {
        return NETWORK.getValue();
    }

    private static final Lazy<com.xx.blbl.session.SessionState> CONFIG =
            KoinJavaComponent.inject(com.xx.blbl.session.SessionState.class, null, null);
    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);
}
