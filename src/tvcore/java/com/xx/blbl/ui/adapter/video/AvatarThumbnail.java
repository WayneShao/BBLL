package com.xx.blbl.ui.adapter.video;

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
 * Circular avatar loader for the {@code cell_user} cards.
 *
 * <p>Direct port of the shipped {@code C5.f.c}: the 240 px avatar variant with
 * the bilibili referer, the per-install user agent, the {@code default_avatar}
 * placeholder and a circle crop.</p>
 */
public final class AvatarThumbnail {

    private static final String REFERER = "https://www.bilibili.com/";

    private AvatarThumbnail() {
    }

    /** Shipped {@code C5.f.c(String, ImageView)}. */
    public static void load(String url, ImageView imageView) {
        Glide.with(imageView.getContext().getApplicationContext())
                .asDrawable()
                .load(request(url))
                .placeholder(R.mipmap.default_avatar)
                .transform(new CircleCrop())
                .into(imageView);
    }

    private static GlideUrl request(String url) {
        return new GlideUrl(avatarUrl(url), new LazyHeaders.Builder()
                .addHeader("Referer", REFERER)
                .setHeader("User-Agent", network().getCurrentUA())
                .build());
    }

    /** Shipped scheme normalisation and 240 px size hint. */
    private static String avatarUrl(String url) {
        String https = url.startsWith("http") ? url : "https:" + url;
        if (!https.startsWith("https")) {
            https = url.replace("http", "https");
        }
        return https + "@240w_240h_1c_1s.webp";
    }

    private static NetworkManager network() {
        return NETWORK.getValue();
    }

    private static final Lazy<NetworkManager> NETWORK =
            KoinJavaComponent.inject(NetworkManager.class, null, null);
}
