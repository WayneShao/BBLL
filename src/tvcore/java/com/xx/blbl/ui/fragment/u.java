package com.xx.blbl.ui.fragment;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ProgressBar;
import android.widget.TextClock;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.fragment.app.Fragment;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Timeline;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.kuaishou.akdanmaku.data.DanmakuItemData;
import com.xx.blbl.AppController;
import com.xx.blbl.model.ContinuationPlayEnum;
import com.xx.blbl.model.episode.EpisodeModel;
import com.xx.blbl.model.live.LiveDUrlModel;
import com.xx.blbl.model.player.DashInfoModel;
import com.xx.blbl.model.player.DashMediaModel;
import com.xx.blbl.model.player.DolbyModel;
import com.xx.blbl.model.player.FlacInfoModel;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.model.player.VideoCodecEnum;
import com.xx.blbl.model.player.VideoSegmentModel;
import com.xx.blbl.model.series.UgcEpisodeModel;
import com.xx.blbl.model.series.UgcSeriesModel;
import com.xx.blbl.model.subtitle.SubtitleInfoModel;
import com.xx.blbl.model.subtitle.SubtitleModel;
import com.xx.blbl.model.user.OwnerModel;
import com.xx.blbl.model.video.VideoModel;
import com.xx.blbl.model.video.VideoPvModel;
import com.xx.blbl.model.video.VideoStatModel;
import com.xx.blbl.model.video.quality.AudioQuality;
import com.xx.blbl.model.video.quality.VideoQuality;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.chat.WebSocketEcho;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.playback.DashAudioSelector;
import com.xx.blbl.playback.DashPlaybackFlow;
import com.xx.blbl.playback.DashVideoSelector;
import com.xx.blbl.playback.PlaybackHeaders;
import com.xx.blbl.playback.PlaybackVideoState;
import com.xx.blbl.playback.QualitySelection;
import com.xx.blbl.playback.UgcEpisodes;
import com.xx.blbl.playback.media3.BbllMediaSources;
import com.xx.blbl.playback.reload.PlaybackReloadPolicy;
import com.xx.blbl.playback.reload.PlaybackReloadSession;
import com.xx.blbl.playback.reload.PlaybackReloadSnapshot;
import com.xx.blbl.diagnostics.DiagnosticsSession;
import com.xx.blbl.ui.MainActivity;
import com.xx.blbl.ui.adapter.video.VideoTextFormat;
import com.xx.blbl.ui.adapter.video.VideoThumbnail;
import com.xx.blbl.ui.dialog.EpisodeChooserDialog;
import com.xx.blbl.ui.dialog.UploaderVideosDialog;
import com.xx.blbl.ui.view.exoplayer.DebugTextViewHelper;
import com.xx.blbl.ui.view.exoplayer.MyPlayerView;
import com.xx.blbl.ui.view.interaction.InteractionVideoHandleView;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewIdentity;
import com.xx.blbl.ui.view.seekpreview.SeekPreviewRequestToken;
import java.io.Serializable;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.greenrobot.eventbus.EventBus;
import org.koin.java.KoinJavaComponent;

/* JADX INFO: loaded from: classes.dex */
@SuppressLint({"UnsafeOptInUsageError"})
public final class u extends Fragment {

    /* JADX INFO: renamed from: A0, reason: collision with root package name */
    public AppCompatTextView A0;

    /* JADX INFO: renamed from: B0, reason: collision with root package name */
    public AppCompatImageView B0;

    /* JADX INFO: renamed from: C0, reason: collision with root package name */
    public LinearLayoutCompat C0;

    /* JADX INFO: renamed from: D0, reason: collision with root package name */
    public AppCompatTextView D0;
    public AppCompatTextView E0;

    /* JADX INFO: renamed from: F0, reason: collision with root package name */
    public InteractionVideoHandleView F0;

    /* JADX INFO: renamed from: I0, reason: collision with root package name */
    public DebugTextViewHelper I0;
    public long J0;

    /* JADX INFO: renamed from: K0, reason: collision with root package name */
    public boolean K0;

    /* JADX INFO: renamed from: r0, reason: collision with root package name */
    public MyPlayerView r0;

    /**
     * Identity of the part the control view currently has bound. Only a
     * successful install of a normal UGC part updates it; a request that fails
     * or never installs must not move it.
     */
    private SeekPreviewIdentity seekPreviewBound;

    /**
     * Immutable snapshot of the part the newest play-info request was made for.
     * {@code o5.e} rewrites its mutable {@code VideoModel} before asking, so the
     * request boundary and the eventual install both read this snapshot.
     *
     * <p>The token is a fresh object per request. Callbacks carry the token of
     * the request they belong to, so an older request that answers late can
     * neither bind its part nor cancel the newer request's preview.</p>
     */
    private SeekPreviewRequestToken seekPreviewRequested;

    /* JADX INFO: renamed from: s0, reason: collision with root package name */
    public ExoPlayer s0;

    /* JADX INFO: renamed from: t0, reason: collision with root package name */
    public TextClock t0;

    /* JADX INFO: renamed from: u0, reason: collision with root package name */
    public ProgressBar u0;

    /* JADX INFO: renamed from: v0, reason: collision with root package name */
    public o v0;

    /* JADX INFO: renamed from: w0, reason: collision with root package name */
    public RecyclerView w0;

    /* JADX INFO: renamed from: x0, reason: collision with root package name */
    public ConstraintLayout x0;

    /* JADX INFO: renamed from: y0, reason: collision with root package name */
    public e5.h y0;

    /* JADX INFO: renamed from: z0, reason: collision with root package name */
    public LinearLayoutCompat z0;

    /* JADX INFO: renamed from: G0, reason: collision with root package name */
    public final o5.e G0 = new o5.e(this);

    /* JADX INFO: renamed from: H0, reason: collision with root package name */
    public final c5.d H0 = KoinJavaComponent.get(c5.d.class);

    /* JADX INFO: renamed from: L0, reason: collision with root package name */
    public final Handler L0 = new Handler(Looper.getMainLooper());

    /* JADX INFO: renamed from: M0, reason: collision with root package name */
    public final Runnable M0 = this::updatePlaybackProgress;

    public void markPlaybackReload(boolean completed) {
        if (completed) DiagnosticsSession.markReloadEnd();
        else DiagnosticsSession.markReloadStart();
    }

    /**
     * Reloads the play url of the title that is already playing.
     *
     * <p>This is a manual refresh of one stream, not a new play: the fragment
     * keeps its player, episode, danmaku cursor, subtitles and progress timer.
     * The captured snapshot records the tracks the player is actually presenting
     * rather than the user's configured request ({@code k0}/{@code b0}), so
     * {@link #Y(PlayInfoModel)} can restore them when the refreshed stream still
     * carries them and fall back to the normal ladder when it does not.
     */
    public final void reloadCurrentPlayback() {
        o5.e controller = this.G0;
        VideoModel videoModel = controller.b;
        ExoPlayer player = this.s0;
        if (videoModel == null || player == null || videoModel.getCid() <= 0L) {
            return;
        }
        if (controller.V == 2) {
            return; // live playback has no play-url to reload
        }
        // The snapshot must describe what is on screen, not what was requested:
        // the resolved tier can be lower than k0/K and the codec can differ from
        // b0. PlaybackVideoState is the record Y writes after each response; it
        // may be null before the first source, in which case only position, speed
        // and play intent are captured and the normal ladder chooses the track.
        PlaybackVideoState.State video = controller.playbackVideo.current();
        int kind = controller.V == 1 || videoModel.getEpid() != 0 || videoModel.getSid() != 0
                ? PlaybackReloadSnapshot.KIND_PGC
                : PlaybackReloadSnapshot.KIND_UGC;
        // DURL playback is a concatenated multi-window list, so the position alone
        // is not enough: keep the playing window too. DASH has one item (index 0).
        int windowIndex = player.getCurrentMediaItemIndex();
        long positionMs = Math.max(0L, player.getContentPosition());
        // The window/offset pair is only valid for the layout that is playing. A
        // reload may re-split the same title (durl 60s+10s -> one DASH window), so
        // also record where that window starts in the whole title. It is computed
        // from the timeline that is actually installed, never from the answer that
        // is about to arrive.
        long absolutePositionMs = PlaybackReloadPolicy.absolutePosition(
                windowDurations(player.getCurrentTimeline()), windowIndex, positionMs);
        PlaybackReloadSnapshot snapshot = new PlaybackReloadSnapshot(kind,
                videoModel.getAid(), videoModel.getCid(), videoModel.getEpid(), videoModel.getSid(),
                windowIndex, positionMs, absolutePositionMs,
                video != null ? video.quality() : null,
                video != null ? video.codec() : null,
                controller.c0,
                player.getPlaybackParameters().speed,
                player.getPlayWhenReady(),
                video != null && video.dash());
        PlaybackReloadSession session = controller.reloadSlot.begin(snapshot);
        if (session == null) {
            return;
        }
        markPlaybackReload(false);
        controller.reloadCurrent(session);
    }

    /**
     * Puts the captured playback intent back onto the freshly installed source.
     *
     * <p>Called after {@code setMediaSource}/{@code prepare} and before the
     * reload session is completed. DURL playback is a concatenated multi-window
     * source, so a plain position seek would land in the first segment. The
     * snapshot's whole-title position is mapped onto the layout this answer
     * installed, which also survives a different segmentation and a durl/DASH
     * switch. A reload that was paused must not start playing even for one frame,
     * so the flag is assigned instead of calling {@code play()} and then pausing
     * again.
     *
     * @param installedDurationsMs duration per window of the source just installed,
     *        or {@link PlaybackReloadPolicy#UNKNOWN_DURATION} for a single item
     *        whose duration the player has not resolved yet
     */
    private void applyReloadedPlayback(PlaybackReloadSnapshot snapshot, long[] installedDurationsMs) {
        ExoPlayer player = this.s0;
        if (player == null) {
            return;
        }
        PlaybackReloadPolicy.Position target = PlaybackReloadPolicy.position(
                snapshot.absolutePositionMs(), installedDurationsMs);
        if (target != null) {
            player.seekTo(target.window(), target.positionMs());
        } else {
            // The captured timeline did not reveal where the playing window starts.
            // Keep the raw window/offset, clamped to the items actually installed.
            int window = Math.min(PlaybackReloadPolicy.resumeWindow(snapshot),
                    Math.max(0, player.getMediaItemCount() - 1));
            player.seekTo(window, PlaybackReloadPolicy.resumePosition(snapshot));
        }
        float pitch = player.getPlaybackParameters().pitch;
        player.setPlaybackParameters(new PlaybackParameters(
                PlaybackReloadPolicy.speed(snapshot), pitch));
        if (PlaybackReloadPolicy.playWhenReady(snapshot)) {
            player.play();
        } else {
            player.setPlayWhenReady(false);
        }
    }

    /**
     * Durations (ms) of every window in {@code timeline}, in order.
     *
     * <p>{@code ExoPlayer} returns {@code C.TIME_UNSET} for a window it has not
     * resolved. It is converted to {@link PlaybackReloadPolicy#UNKNOWN_DURATION}
     * so the position mapper does not treat it as a real (negative) duration.
     */
    private static long[] windowDurations(Timeline timeline) {
        if (timeline == null || timeline.isEmpty()) {
            return new long[0];
        }
        long[] durations = new long[timeline.getWindowCount()];
        Timeline.Window window = new Timeline.Window();
        for (int i = 0; i < durations.length; i++) {
            long duration = timeline.getWindow(i, window).getDurationMs();
            durations[i] = duration >= 0L ? duration : PlaybackReloadPolicy.UNKNOWN_DURATION;
        }
        return durations;
    }

    /**
     * The window layout the source just installed has, for position mapping.
     *
     * <p>The durl branch clips every segment to its declared length, so those
     * lengths are the new window durations. A DASH source is one window whose
     * duration may still be unresolved right after {@code prepare}; the mapper
     * keeps the whole-title offset in that window instead of folding it back into
     * a segment.
     */
    private static long[] installedLayout(DashPlaybackFlow.Source source, List<?> segments) {
        if (source == DashPlaybackFlow.Source.SEGMENTS && segments != null) {
            long[] durations = new long[segments.size()];
            for (int i = 0; i < durations.length; i++) {
                Object item = segments.get(i);
                durations[i] = item instanceof VideoSegmentModel
                        ? ((VideoSegmentModel) item).getLength()
                        : PlaybackReloadPolicy.UNKNOWN_DURATION;
            }
            return durations;
        }
        return new long[] {PlaybackReloadPolicy.UNKNOWN_DURATION};
    }

    private void detachPlaybackDiagnostics(ExoPlayer player) {
        if (I0 != null) {
            I0.stop();
            I0 = null;
        }
        DiagnosticsSession.detach(player);
    }

    public static final void S(u uVar, int i4) {
        o5.e eVar = uVar.G0;
        if (eVar.w == null || eVar.I.isEmpty() || i4 < 0 || i4 >= eVar.I.size()) {
            return;
        }
        Object obj = eVar.I.get(i4);
        // A manual track choice wins over a reload that is still in flight: the
        // pending answer was captured with the previous track and would restore it.
        eVar.reloadSlot.cancel();
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
        String videoUrl = eVar.i();
        if (videoUrl.isEmpty()) {
            // No playable DASH video track: keep the current source rather than installing an
            // empty one that would stall playback.
            return;
        }
        eVar.c0 = (AudioQuality) obj;
        ExoPlayer f7 = uVar.s0;
        long jH = f7 != null ? f7.getCurrentPosition() : 0L;
        MediaSource abstractC0942aB = BbllMediaSources.source(uVar.X(), videoUrl);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
        String strE = eVar.e();
        if (strE != null) {
            MediaSource abstractC0942aB2 = BbllMediaSources.source(uVar.X(), strE);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
            ExoPlayer f8 = uVar.s0;
            if (f8 != null) {
                f8.setMediaSource(BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2));
            }
            ExoPlayer f9 = uVar.s0;
            if (f9 != null) {
                f9.seekTo(jH);
            }
            ExoPlayer f10 = uVar.s0;
            if (f10 != null) {
                f10.prepare();
            }
            ExoPlayer f11 = uVar.s0;
            if (f11 != null) {
                f11.play();
            }
        }
    }

    public static final void T(u uVar, int i4) {
        MainActivity mainActivityH;
        if (i4 < 0) {
            uVar.getClass();
            return;
        }
        o5.e eVar = uVar.G0;
        // accept_quality is requestable even for DURL: switching quality re-fetches the stream
        // through g(), so a missing DASH video list must not block the request.
        if (i4 >= eVar.H.size()) {
            return;
        }
        eVar.z = i4;
        ArrayList arrayList = eVar.H;
        Object obj = arrayList.get(i4);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
        eVar.K = (VideoQuality) obj;
        ExoPlayer f7 = uVar.s0;
        if (f7 != null) {
            eVar.d0 = f7.getCurrentPosition();
        }
        if (((VideoQuality) arrayList.get(i4)).getCode() > 64 && !uVar.H0.b && (mainActivityH = ((MainActivity) uVar.getActivity())) != null) {
            com.xx.blbl.ui.view.InAppToast.show(mainActivityH, uVar.getString(com.xx.blbl.R.string.change_resolution_need_vip), 0);
        }
        Object obj2 = arrayList.get(i4);
        kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj2, "get(...)");
        eVar.k0 = (VideoQuality) obj2;
        eVar.g();
    }

    public static final void U(u uVar, int i4) {
        if (uVar.s0 != null && i4 >= 0) {
            o5.e eVar = uVar.G0;
            if (i4 >= eVar.J.size()) {
                return;
            }
            Object obj = eVar.J.get(i4);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(obj, "get(...)");
            // Same as the audio menu: a manual codec switch supersedes a pending reload.
            eVar.reloadSlot.cancel();
            eVar.b0 = (VideoCodecEnum) obj;
            if (eVar.v != null) {
                String videoUrl = eVar.i();
                if (videoUrl.isEmpty()) {
                    // No playable DASH video track for this codec: keep the current source.
                    return;
                }
                // The track about to be installed can fall back to another codec at this tier,
                // so the row follows the actual one (or unknown), not the clicked preference.
                PlaybackVideoState.State installedState = eVar.playbackVideo.current();
                VideoCodecEnum installedCodec = installedState != null ? installedState.codec() : null;
                MyPlayerView codecRowView = uVar.r0;
                if (codecRowView != null) {
                    codecRowView.selectVideoCodec(installedCodec);
                }
                ExoPlayer f7 = uVar.s0;
                kotlin.jvm.internal.Intrinsics.checkNotNull(f7);
                long jH = f7.getCurrentPosition();
                MediaSource abstractC0942aB = BbllMediaSources.source(uVar.X(), videoUrl);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                String strE = eVar.e();
                if (strE == null) {
                    ExoPlayer f8 = uVar.s0;
                    if (f8 != null) {
                        f8.setMediaSource(abstractC0942aB);
                    }
                    ExoPlayer f9 = uVar.s0;
                    if (f9 != null) {
                        f9.prepare();
                    }
                    ExoPlayer f10 = uVar.s0;
                    if (f10 != null) {
                        f10.seekTo(jH);
                    }
                    ExoPlayer f11 = uVar.s0;
                    if (f11 != null) {
                        f11.play();
                        return;
                    }
                    return;
                }
                MediaSource abstractC0942aB2 = BbllMediaSources.source(uVar.X(), strE);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
                ExoPlayer f12 = uVar.s0;
                if (f12 != null) {
                    f12.setMediaSource(BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2));
                }
                ExoPlayer f13 = uVar.s0;
                if (f13 != null) {
                    f13.prepare();
                }
                ExoPlayer f14 = uVar.s0;
                if (f14 != null) {
                    f14.seekTo(jH);
                }
                ExoPlayer f15 = uVar.s0;
                if (f15 != null) {
                    f15.play();
                }
                MyPlayerView myPlayerView = uVar.r0;
                if (myPlayerView == null) {
                    return;
                }
                myPlayerView.setKeepScreenOn(true);
            }
        }
    }

    public static final void V(u uVar) {
        if (uVar.isAdded()) {
            o5.e eVar = uVar.G0;
            UgcSeriesModel ugcSeriesModel = eVar.d;
            if (ugcSeriesModel != null) {
                ExoPlayer f7 = uVar.s0;
                if (f7 != null) {
                    f7.pause();
                }
                Context contextJ = uVar.getContext();
                if (contextJ == null) {
                    return;
                }
                List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(ugcSeriesModel);
                if (episodes.isEmpty()) {
                    return;
                }
                if (!(contextJ instanceof MainActivity) || ((MainActivity) contextJ).isFinishing()) {
                    return;
                }
                String seriesTitle = ugcSeriesModel.getTitle();
                kotlin.jvm.internal.Intrinsics.checkNotNullParameter(seriesTitle, "title");
                EpisodeChooserDialog.show(contextJ,
                        EpisodeChooserDialog.MODE_UGC,
                        episodes, seriesTitle, eVar.b,
                        new p(uVar, episodes, 1),
                        new n(uVar, 4));
                return;
            }
            List list = eVar.e;
            if (list != null) {
                ExoPlayer f8 = uVar.s0;
                if (f8 != null) {
                    f8.pause();
                }
                Context contextJ2 = uVar.getContext();
                if (contextJ2 == null || list.isEmpty() || !(uVar.getContext() instanceof MainActivity)) {
                    return;
                }
                Context contextJ3 = uVar.getContext();
                kotlin.jvm.internal.Intrinsics.checkNotNull(contextJ3, "null cannot be cast to non-null type com.xx.blbl.ui.MainActivity");
                if (((MainActivity) contextJ3).isFinishing()) {
                    return;
                }
                VideoModel videoModel = eVar.b;
                String title2 = videoModel != null ? videoModel.getTitle() : null;
                EpisodeChooserDialog.show(contextJ2,
                        EpisodeChooserDialog.MODE_PGC,
                        list, title2, eVar.b,
                        new p(uVar, list, 0),
                        new n(uVar, 0));
                return;
            }
            List list2 = eVar.c;
            if (list2 != null) {
                ExoPlayer f9 = uVar.s0;
                if (f9 != null) {
                    f9.pause();
                }
                Context contextJ4 = uVar.getContext();
                if (contextJ4 == null || list2.isEmpty() || !(uVar.getContext() instanceof MainActivity)) {
                    return;
                }
                Context contextJ5 = uVar.getContext();
                kotlin.jvm.internal.Intrinsics.checkNotNull(contextJ5, "null cannot be cast to non-null type com.xx.blbl.ui.MainActivity");
                if (((MainActivity) contextJ5).isFinishing()) {
                    return;
                }
                EpisodeChooserDialog.show(contextJ4,
                        EpisodeChooserDialog.MODE_MULTIPART,
                        list2, null, eVar.b,
                        new a5.c() {
                            @Override
                            public void onClick(View view, int position) {
                                VideoModel current = uVar.G0.b;
                                if (current != null) {
                                    current.setCid(((VideoPvModel) list2.get(position)).getCid());
                                }
                                // g() snapshots the new part at the request boundary
                                // and only then drops the previous part's preview.
                                uVar.G0.g();
                                uVar.p0();
                            }
                        },
                        new n(uVar, 2));
            }
        }
    }

    public static final void W(u uVar) {
        VideoModel videoModel;
        OwnerModel owner;
        if (!uVar.isAdded() || (videoModel = uVar.G0.b) == null || (owner = videoModel.getOwner()) == null || TextUtils.isEmpty(owner.getMid())) {
            return;
        }
        ExoPlayer f7 = uVar.s0;
        if (f7 != null) {
            f7.pause();
        }
        Context contextJ = uVar.getContext();
        if (contextJ == null || !(contextJ instanceof MainActivity) || ((MainActivity) contextJ).isFinishing()) {
            return;
        }
        VideoModel current = uVar.G0.b;
        kotlin.jvm.internal.Intrinsics.checkNotNull(current);
        UploaderVideosDialog.show(contextJ, owner, current, uVar.G0.f(),
                selected -> {
                    if (selected.getOwner() == null && uVar.G0.b != null) {
                        selected.setOwner(uVar.G0.b.getOwner());
                    }
                    uVar.G0.b = selected;
                    // k() compares the new uploader video with the bound identity at
                    // the request boundary; the previous sprites are dropped there.
                    uVar.G0.k();
                },
                new n(uVar, 1));
    }

    @Override // androidx.fragment.app.Fragment
    public final void onPause() {
        super.onPause();
        if (Build.VERSION.SDK_INT <= 23) {
            ExoPlayer f7 = this.s0;
            if (f7 != null) {
                this.G0.d0 = f7.getCurrentPosition();
            }
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.onPause();
                // The control view may stay attached while the player is gone:
                // hide the bubble and invalidate any preview answer in flight.
                myPlayerView.suspendSeekPreview();
            }
            // No request is current while the page is paused: an answer that
            // lands now must not bind, while the already installed part stays
            // bound for the next resume.
            // A request that is still open survives this stop as a stage marker:
            // the token below is dropped, so the foreground has to know it must
            // ask again for the selected part.
            this.G0.markOrdinaryRequestInterrupted();
            this.seekPreviewRequested = null;
            ExoPlayer f8 = this.s0;
            if (f8 != null) {
                detachPlaybackDiagnostics(f8);
                f8.release();
            }
            this.s0 = null;
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT <= 23) {
            o5.e eVar = this.G0;
            if (eVar.y != null) {
                Z();
            }
            // A stop may have interrupted a request for the part selected now:
            // reissue it once instead of installing the previous part's answer.
            // Only an installed answer for this same part may be resumed; a failed
            // request for a different part must not play that part instead.
            boolean reissued = eVar.resumeInterruptedOrdinaryRequest();
            if (!reissued && eVar.canRestoreInstalledPlayback()) {
                PlayInfoModel playInfoModel = eVar.x0;
                if (playInfoModel != null) {
                    Y(playInfoModel);
                }
            }
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.onResume();
            }
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStart() {
        super.onStart();
        if (Build.VERSION.SDK_INT > 23) {
            o5.e eVar = this.G0;
            if (eVar.y != null) {
                Z();
            }
            // A stop may have interrupted a request for the part selected now:
            // reissue it once instead of installing the previous part's answer.
            // Only an installed answer for this same part may be resumed; a failed
            // request for a different part must not play that part instead.
            boolean reissued = eVar.resumeInterruptedOrdinaryRequest();
            if (!reissued && eVar.canRestoreInstalledPlayback()) {
                PlayInfoModel playInfoModel = eVar.x0;
                if (playInfoModel != null) {
                    Y(playInfoModel);
                }
            }
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.onResume();
            }
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onStop() {
        super.onStop();
        // The player is released below; a reload answer that arrives while the page
        // is stopped must not recreate a player and start playback in the background.
        this.G0.reloadSlot.cancel();
        if (Build.VERSION.SDK_INT > 23) {
            ExoPlayer f7 = this.s0;
            if (f7 != null) {
                this.G0.d0 = f7.getCurrentPosition();
            }
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.onPause();
                // A late preview answer must not repaint the bubble over a
                // stopped parent; the bound part is kept for the next resume.
                myPlayerView.suspendSeekPreview();
            }
            // A stop ends this page's request generation: answers that land while
            // it is stopped must not install a part for it.
            // Remember an open request before its token is dropped, so the next
            // start reissues exactly that stage once for the selected part.
            this.G0.markOrdinaryRequestInterrupted();
            this.seekPreviewRequested = null;
            ExoPlayer f8 = this.s0;
            if (f8 != null) {
                detachPlaybackDiagnostics(f8);
                f8.release();
            }
            this.s0 = null;
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onViewCreated(View view, Bundle bundle) {
        Context contextJ;
        MyPlayerView myPlayerView;
        MyPlayerView myPlayerView2;
        MyPlayerView myPlayerView3;
        o5.e eVar = this.G0;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(view, "view");
        MyPlayerView myPlayerView4 = (MyPlayerView) view.findViewById(com.xx.blbl.R.id.playerView);
        this.r0 = myPlayerView4;
        if (Build.VERSION.SDK_INT >= 26 && myPlayerView4 != null) {
            myPlayerView4.setDefaultFocusHighlightEnabled(false);
        }
        this.v0 = new o(this);
        this.x0 = (ConstraintLayout) view.findViewById(com.xx.blbl.R.id.view_related);
        RecyclerView recyclerView = (RecyclerView) view.findViewById(com.xx.blbl.R.id.recyclerViewRelated);
        this.w0 = recyclerView;
        if (recyclerView != null) {
            recyclerView.setLayoutManager(
                    new GridLayoutManager(view.getContext(), 1, 0, false));
        }
        e5.h hVar = new e5.h();
        this.y0 = hVar;
        RecyclerView recyclerView2 = this.w0;
        if (recyclerView2 != null) {
            recyclerView2.setAdapter(hVar);
        }
        this.z0 = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_next);
        this.A0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_next);
        this.B0 = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.imageView_next);
        this.C0 = (LinearLayoutCompat) view.findViewById(com.xx.blbl.R.id.view_debug);
        this.D0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_debug);
        this.E0 = (AppCompatTextView) view.findViewById(com.xx.blbl.R.id.text_subtitle);
        if (E0 != null) com.xx.blbl.ui.view.subtitles.SubtitleAppearance.apply(E0);
        this.t0 = (TextClock) view.findViewById(com.xx.blbl.R.id.text_clock);
        this.u0 = (ProgressBar) view.findViewById(com.xx.blbl.R.id.bottom_progress_bar);
        AppCompatImageView appCompatImageView = (AppCompatImageView) view.findViewById(com.xx.blbl.R.id.button_close_related);
        if (appCompatImageView != null) {
            appCompatImageView.setOnClickListener(clickedView -> l0(false));
        }
        try {
            eVar.d();
        } catch (Exception e) {
            e.printStackTrace();
        }
        MyPlayerView myPlayerView5 = this.r0;
        if (myPlayerView5 != null) {
            myPlayerView5.setControllerVisibilityListener(new r(this));
        }
        MyPlayerView myPlayerView6 = this.r0;
        if (myPlayerView6 != null) {
            myPlayerView6.setOnVideoSettingChangeListener(new com.xx.blbl.ui.fragment.s(this));
        }
        MyPlayerView myPlayerView7 = this.r0;
        if (myPlayerView7 != null) {
            myPlayerView7.setOnPlayerSettingChange(new com.xx.blbl.ui.fragment.q(this));
        }
        e5.h hVar2 = this.y0;
        if (hVar2 != null) {
            hVar2.b = new com.xx.blbl.ui.fragment.s(this);
        }
        eVar.k();
        LinearLayoutCompat linearLayoutCompat = this.C0;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.setVisibility(eVar.n0 ? 0 : 8);
        }
        boolean z7 = eVar.o0;
        if (isAdded() && (myPlayerView3 = this.r0) != null) {
            myPlayerView3.showHideFfRe(z7);
        }
        boolean z8 = eVar.p0;
        if (isAdded() && (myPlayerView2 = this.r0) != null) {
            myPlayerView2.showHideNextPrevious(z8);
        }
        boolean z9 = eVar.g0;
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.showHideDmSwitchButton(z9);
        }
        MyPlayerView myPlayerView8 = this.r0;
        if (myPlayerView8 != null) {
            myPlayerView8.setSeekSecond(eVar.j0);
        }
        if (eVar.d0 > 0 && (contextJ = getContext()) != null) {
            com.xx.blbl.ui.view.InAppToast.show(contextJ, getString(com.xx.blbl.R.string.tip_play_from_history), 0);
        }
        AppCompatTextView appCompatTextView = this.E0;
        if (appCompatTextView != null) {
            appCompatTextView.setTextSize(0, eVar.s0);
        }
        ProgressBar progressBar = this.u0;
        if (progressBar != null) {
            progressBar.setVisibility(eVar.f0 ? 0 : 8);
        }
        InteractionVideoHandleView interactionVideoHandleView = (InteractionVideoHandleView) view.findViewById(com.xx.blbl.R.id.interaction_view);
        this.F0 = interactionVideoHandleView;
        if (interactionVideoHandleView == null) {
            return;
        }
        interactionVideoHandleView.setCallback(new com.xx.blbl.ui.fragment.q(this));
    }

    public final Map<String, String> X() {
        return PlaybackHeaders.video(this.G0.b);
    }

    /* JADX WARN: Code duplicated, block: B:103:0x01bf  */
    /* JADX WARN: Code duplicated, block: B:105:0x01cd  */
    /* JADX WARN: Code duplicated, block: B:107:0x01d9  */
    /* JADX WARN: Code duplicated, block: B:129:0x0223  */
    /* JADX WARN: Code duplicated, block: B:137:0x0247  */
    /* JADX WARN: Code duplicated, block: B:164:0x02db  */
    /* JADX WARN: Code duplicated, block: B:167:0x02e2  */
    /* JADX WARN: Code duplicated, block: B:173:0x02f3  */
    /* JADX WARN: Code duplicated, block: B:197:0x0363  */
    /* JADX WARN: Code duplicated, block: B:205:0x038f  */
    /* JADX WARN: Code duplicated, block: B:213:0x03c3 A[EDGE_INSN: B:213:0x03c3->B:214:0x03ca BREAK  A[LOOP:9: B:195:0x035d->B:361:?]] */
    /* JADX WARN: Code duplicated, block: B:240:0x0452  */
    /* JADX WARN: Code duplicated, block: B:243:0x0459  */
    /* JADX WARN: Code duplicated, block: B:246:0x0462  */
    /* JADX WARN: Code duplicated, block: B:248:0x0466  */
    /* JADX WARN: Code duplicated, block: B:252:0x0471  */
    /* JADX WARN: Code duplicated, block: B:253:0x0475  */
    /* JADX WARN: Code duplicated, block: B:289:0x051d  */
    /* JADX WARN: Code duplicated, block: B:292:0x0525  */
    /* JADX WARN: Code duplicated, block: B:295:0x052c  */
    /* JADX WARN: Code duplicated, block: B:299:0x053f  */
    /* JADX WARN: Code duplicated, block: B:305:0x055a  */
    /* JADX WARN: Code duplicated, block: B:310:0x056a  */
    /* JADX WARN: Code duplicated, block: B:313:0x0594  */
    /* JADX WARN: Code duplicated, block: B:315:0x0598  */
    /* JADX WARN: Code duplicated, block: B:318:0x05b2  */
    /* JADX WARN: Code duplicated, block: B:325:0x05cb  */
    /* JADX WARN: Code duplicated, block: B:332:0x05e0  */
    /* JADX WARN: Code duplicated, block: B:359:0x0385 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:35:0x0090  */
    /* JADX WARN: Code duplicated, block: B:360:0x0379 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:361:? A[LOOP:9: B:195:0x035d->B:361:?, LOOP_END, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:362:0x03b1 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:363:0x03a5 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:364:? A[LOOP:10: B:203:0x0389->B:364:?, LOOP_END, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:376:? A[RETURN, SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:377:? A[RETURN, SYNTHETIC] */
    /* JADX WARN: Instruction removed from duplicated block: B:103:0x01bf, please report this as an issue */
    public final void Y(PlayInfoModel info) {
        // Restoring an already applied response (resume) has no request token:
        // it re-binds the part that was installed, never a part still in flight.
        Y(info, null, null);
    }

    /**
     * Applies a normal (non-reload) response, tagged with the request it answers.
     *
     * <p>Named rather than overloaded on {@code Y(PlayInfoModel, ...)} so that an
     * untyped {@code Y(info, null)} keeps meaning the reload entry point and stays
     * unambiguous.</p>
     */
    public final boolean installOrdinaryPlayback(PlayInfoModel info,
            SeekPreviewRequestToken seekPreviewRequest) {
        return Y(info, null, seekPreviewRequest);
    }

    public final void Y(PlayInfoModel info, PlaybackReloadSession reloadSession) {
        Y(info, reloadSession, null);
    }

    /**
     * Applies one play-info response.
     *
     * @param reloadSession the manual reload this exact response was fetched for,
     *        or {@code null} for a normal play/episode/quality load. Only this
     *        explicit association can complete a pending reload: a normal answer
     *        that arrives while a reload is open must not be mistaken for it.
     * @param seekPreviewRequest the preview request this exact response was
     *        fetched for, or {@code null} for a reload/resume rebuild. A response
     *        whose token is no longer current cannot move the preview.
     */
    public final boolean Y(PlayInfoModel info, PlaybackReloadSession reloadSession,
            SeekPreviewRequestToken seekPreviewRequest) {
        boolean z7;
        ArrayList arrayList;
        DashInfoModel dash;
        DashInfoModel dash2;
        DashInfoModel dash3;
        MyPlayerView myPlayerView;
        DashInfoModel dash4;
        List<DashMediaModel> video;
        ArrayList<VideoQuality> videoMenu;
        VideoQuality videoRequested;
        int videoRequestCode;
        ArrayList arrayList2;
        MyPlayerView myPlayerView2;
        List<DashMediaModel> audio;
        boolean z13;
        DashMediaModel dashMediaModel;
        MyPlayerView myPlayerView9;
        OwnerModel owner;
        ExoPlayer f11;
        MyPlayerView myPlayerView10;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(info, "info");
        if (isAdded()) {
            if (isAdded() && (myPlayerView10 = this.r0) != null) {
                myPlayerView10.showHideLiveSettingButton(false);
            }
            if (this.s0 == null) {
                ExoPlayer f12 = BbllMediaSources.createPlayer(AppController.a.a(), X());
                this.s0 = f12;
                DiagnosticsSession.attach(f12);
                MyPlayerView myPlayerView11 = this.r0;
                if (myPlayerView11 != null) {
                    myPlayerView11.setPlayer(f12);
                }
            }
            o oVar = this.v0;
            if (oVar != null && (f11 = this.s0) != null) {
                f11.addListener(oVar);
            }
            o5.e eVar = this.G0;
            PlaybackReloadSnapshot reload = null;
            if (reloadSession != null) {
                VideoModel reloadModel = eVar.b;
                if (eVar.reloadSlot.isCurrent(reloadSession) && reloadModel != null
                        && reloadSession.snapshot().matches(reloadModel.getAid(),
                                reloadModel.getCid(), reloadModel.getEpid())) {
                    reload = reloadSession.snapshot();
                } else {
                    eVar.reloadSlot.fail(reloadSession);
                    reloadSession = null;
                }
            }
            VideoModel videoModel2 = eVar.b;
            if ((videoModel2 != null ? videoModel2.getOwner() : null) == null) {
                z7 = false;
            } else {
                VideoModel videoModel3 = eVar.b;
                if (TextUtils.isEmpty((videoModel3 == null || (owner = videoModel3.getOwner()) == null) ? null : owner.getMid())) {
                    z7 = false;
                } else {
                    z7 = true;
                }
            }
            if (isAdded() && (myPlayerView9 = this.r0) != null) {
                myPlayerView9.setShowHideOwnerInfo(z7);
            }
            ArrayList<Integer> accept_quality = info.getAccept_quality();
            // Rebuild the audio and codec menus from this response only, for every accept_quality
            // shape: an empty list or a DURL response must replace the previous episode's entries
            // instead of leaving tracks on screen that this stream does not carry.
            arrayList = new ArrayList();
            dash = info.getDash();
            audio = dash != null ? dash.getAudio() : null;
            if (audio != null) {
                z13 = false;
                for (DashMediaModel audioTrack : audio) {
                    // A null entry or a track without a base/backup URL is not a
                    // selectable audio quality: offering it would later install an
                    // empty source (or crash in the selector).
                    if (QualitySelection.firstPlayableUrl(audioTrack) == null) {
                        continue;
                    }
                    for (AudioQuality audioQuality : AudioQuality.values()) {
                        if (audioQuality.getCode() == audioTrack.getId()) {
                            arrayList.add(audioQuality);
                        }
                        if (audioQuality.getCode() == eVar.L.getCode() && !z13) {
                            eVar.c0 = audioQuality;
                            z13 = true;
                        }
                    }
                }
            }
            dash2 = info.getDash();
            if (dash2 != null && dash2.getDolby() != null
                    && DashAudioSelector.hasPlayableTrack(dash2.getDolby().getAudio())) {
                arrayList.add(AudioQuality.DolbyAtoms);
            }
            dash3 = info.getDash();
            if (dash3 != null && dash3.getFlac() != null
                    && QualitySelection.firstPlayableUrl(dash3.getFlac().getAudio()) != null) {
                arrayList.add(AudioQuality.Lossless);
            }
            eVar.I = arrayList;
            myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.setAudiosSelect(arrayList);
            }
            dash4 = info.getDash();
            video = dash4 != null ? dash4.getVideo() : null;
            arrayList2 = video != null ? QualitySelection.availableCodecs(video)
                    : new ArrayList<VideoCodecEnum>();
            eVar.J = arrayList2;
            myPlayerView2 = this.r0;
            if (myPlayerView2 != null) {
                myPlayerView2.setVideoCodec(arrayList2);
            }
            // Rebuild the quality menu from this response only. accept_quality is what the server
            // allows requesting, so it stays visible even when this response carried only a
            // lower DASH track; without any tier information the menu is cleared so the previous
            // episode's options cannot linger.
            videoMenu = QualitySelection.menu(accept_quality, video);
            eVar.H.clear();
            eVar.H.addAll(videoMenu);
            // The selector below must target the tier this response was fetched for, not the
            // closest entry the accept menu happens to offer. The two can differ: a response
            // fetched for 1080P can carry the 1080P DASH track while accept_quality only lists
            // 720P, and rewriting the request to the menu tier would install the lower track
            // that is also present. A normal response was requested with k0; a manual reload
            // asks for the tier recorded in its snapshot, falling back to k0 only when the
            // snapshot has none.
            VideoQuality requestQuality = reload != null
                    ? PlaybackReloadPolicy.requestQuality(reload, eVar.k0)
                    : eVar.k0;
            if (requestQuality == null) {
                requestQuality = eVar.K;
            }
            if (requestQuality != null) {
                eVar.K = requestQuality;
            }
            if (!videoMenu.isEmpty()) {
                // Menu position only: the nearest offered tier to the request, never a new
                // request. Keeping the two apart is what lets the request stay 1080P while the
                // menu still offers (and highlights) 720P.
                videoRequestCode = requestQuality != null ? requestQuality.getCode() : -1;
                videoRequested = QualitySelection.select(videoMenu, videoRequestCode);
                eVar.z = videoRequested != null ? videoMenu.indexOf(videoRequested) : 0;
                if (eVar.z < 0) {
                    eVar.z = 0;
                }
            } else {
                eVar.z = 0;
            }
            myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.setQualities(videoMenu);
            }
            if (reload != null) {
                VideoCodecEnum keepCodec = PlaybackReloadPolicy.codec(eVar.J, reload);
                if (keepCodec != null) {
                    eVar.b0 = keepCodec;
                }
                AudioQuality keepAudio = PlaybackReloadPolicy.audio(eVar.I, reload);
                if (keepAudio != null) {
                    eVar.c0 = keepAudio;
                    eVar.L = keepAudio;
                }
            }
            List list = eVar.v;
            int targetQn = eVar.K != null ? eVar.K.getCode() : -1;
            DashVideoSelector.Selection selection = DashVideoSelector.select(list, targetQn,
                    eVar.b0, eVar.M);
            if (selection.codec != null) {
                eVar.b0 = selection.codec;
            }
            VideoCodecEnum actualVideoCodec = selection.actualCodec;
            dashMediaModel = selection.media;
            String selectedVideoUrl = selection.url;
            String str = "";
            String strE = null;
            MediaSource abstractC0942aB = null;
            if (dashMediaModel != null) {
                str = selectedVideoUrl != null
                        ? selectedVideoUrl
                        : QualitySelection.firstPlayableUrl(dashMediaModel);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(str, "get(...)");
                abstractC0942aB = BbllMediaSources.source(X(), str);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                strE = eVar.e();
            }
            boolean hasSegments = eVar.p != null;
            DashPlaybackFlow.Plan plan = DashPlaybackFlow.plan(
                    dashMediaModel != null,
                    strE != null,
                    hasSegments,
                    hasSegments && eVar.p.isEmpty(),
                    this.s0 != null,
                    eVar.d0 != 0,
                    eVar.t0);
            if (plan.source == DashPlaybackFlow.Source.MERGED) {
                MediaSource abstractC0942aB2 = BbllMediaSources.source(X(), strE);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB2, "createMediaSource(...)");
                ExoPlayer player = this.s0;
                if (player != null) {
                    player.setMediaSource(BbllMediaSources.merge(abstractC0942aB, abstractC0942aB2));
                    player.prepare();
                }
            } else if (plan.source == DashPlaybackFlow.Source.VIDEO_ONLY) {
                ExoPlayer player = this.s0;
                if (player != null) {
                    player.setMediaSource(abstractC0942aB);
                    player.prepare();
                }
            } else if (plan.source == DashPlaybackFlow.Source.SEGMENTS) {
                ArrayList arrayList5 = eVar.p;
                ArrayList arrayList6 = new ArrayList();
                for (Iterator it8 = arrayList5.iterator(); it8.hasNext();) {
                    VideoSegmentModel videoSegmentModel = (VideoSegmentModel) it8.next();
                    MediaSource abstractC0942aB3 = BbllMediaSources.source(X(), videoSegmentModel.getUrl());
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB3, "createMediaSource(...)");
                    arrayList6.add(BbllMediaSources.clipSegment(abstractC0942aB3, videoSegmentModel.getLength()));
                }
                MediaSource[] abstractC0942aArr = (MediaSource[]) arrayList6.toArray(new MediaSource[0]);
                MediaSource c0958q = BbllMediaSources.concatenate(Arrays.asList(abstractC0942aArr));
                ExoPlayer player = this.s0;
                if (player != null) {
                    player.setMediaSource(c0958q);
                    player.prepare();
                }
                MyPlayerView myPlayerView13 = this.r0;
                if (myPlayerView13 != null) {
                    myPlayerView13.setShowMultiWindowTimeBar(true);
                }
            }
            // The tier shown must describe the installed source, not the request: a DURL answer can
            // serve a lower tier than the one asked for (or than a stale menu item offered), and a
            // response without a usable tier names none. Reporting the request would claim a tier
            // that is not on screen, so nothing is shown until the response names one.
            boolean installed = plan.source != DashPlaybackFlow.Source.NONE && this.s0 != null;
            VideoQuality servedQuality = QualitySelection.qualityFor(info.getQuality());
            VideoQuality installedQuality = installed ? QualitySelection.displayedQuality(
                    plan.source, selection.quality, servedQuality) : null;
            if (installed) {
                eVar.playbackVideo.record(selection, servedQuality,
                        plan.source != DashPlaybackFlow.Source.SEGMENTS);
            }
            // A manual reload must not seek the old saved position first: its own
            // window+position is applied after the new source is installed, and d0
            // is left for the normal resume path instead of being rewritten here.
            if (reload == null && plan.resume) {
                ExoPlayer resumePlayer = this.s0;
                if (resumePlayer != null) {
                    resumePlayer.seekTo(eVar.d0);
                }
                eVar.d0 = 1L;
            }
            if (plan.earlyReturn) {
                if (reload != null) {
                    eVar.reloadSlot.fail(reloadSession);
                }
                return false;
            }
            if (plan.source != DashPlaybackFlow.Source.NONE) {
                ExoPlayer startedPlayer = this.s0;
                if (startedPlayer != null) {
                    if (reload != null) {
                        // Seek, speed and play/pause are restored in one step: calling
                        // play() first would briefly play a title the user left paused.
                        // The layout is the one this answer installs, so a different
                        // segmentation (or durl <-> DASH) still reaches the same title
                        // position.
                        applyReloadedPlayback(reload, installedLayout(plan.source, eVar.p));
                    } else {
                        startedPlayer.play();
                    }
                }
            }
            MyPlayerView myPlayerView4 = this.r0;
            if (myPlayerView4 != null) {
                myPlayerView4.setKeepScreenOn(true);
            }
            MyPlayerView myPlayerView5 = this.r0;
            if (myPlayerView5 != null) {
                myPlayerView5.requestFocus();
            }
            MyPlayerView myPlayerView6 = this.r0;
            if (myPlayerView6 != null) {
                myPlayerView6.setPlaySpeed(eVar.O);
            }
            // The rows describe the installed source even when it names no tier or codec: null
            // clears the previous episode's value (shown as unknown) instead of presenting the
            // request or the codec preference as applied. A failed install keeps the old rows.
            if (installed) {
                MyPlayerView installedView = this.r0;
                if (isAdded() && installedView != null) {
                    installedView.selectQuality(installedQuality);
                    installedView.selectVideoCodec(actualVideoCodec);
                    // Preview thumbnails may only follow a part this response really
                    // installed. The identity is the request-time snapshot: o5.e has
                    // already rewritten the mutable VideoModel by the time an answer
                    // arrives, and a failed or superseded answer must never bind it.
                    bindSeekPreview(installedView, seekPreviewRequest);
                }
            }
            d0(eVar.L);
            if (reload != null) {
                if (plan.source != DashPlaybackFlow.Source.NONE) {
                    if (eVar.reloadSlot.complete(reloadSession)) {
                        markPlaybackReload(true);
                    }
                } else {
                    eVar.reloadSlot.fail(reloadSession);
                }
            } else {
                // A fresh play starts the danmaku cursor and progress timer again; a
                // same-episode reload keeps both so it neither refetches segment one
                // at the current position nor drops the already loaded subtitles.
                eVar.U = 1;
                eVar.y0 = false;
                VideoModel videoModel = eVar.b;
                if (videoModel != null) {
                    eVar.f().getVideoCommentWbi(videoModel.getCid(), videoModel.getAid(), eVar.U, new o5.d(eVar, videoModel));
                }
                Handler handler = this.L0;
                Runnable cVar = this.M0;
                handler.removeCallbacks(cVar);
                handler.postDelayed(cVar, 100L);
            }
            if (eVar.n0) {
                DebugTextViewHelper debugTextViewHelper = this.I0;
                if (debugTextViewHelper != null) {
                    debugTextViewHelper.stop();
                    this.I0 = null;
                }
                DebugTextViewHelper debugTextViewHelper2 = new DebugTextViewHelper(this.s0, this.D0);
                this.I0 = debugTextViewHelper2;
                String videoHost = TextUtils.isEmpty(str) ? null : Uri.parse(str).getHost();
                if (videoHost != null) {
                    debugTextViewHelper2.setVideoUrl(videoHost);
                }
                String audioHost = TextUtils.isEmpty(strE) ? null : Uri.parse(strE).getHost();
                if (audioHost != null) {
                    debugTextViewHelper2.setAudioUrl(audioHost);
                }
                debugTextViewHelper2.start();
            }
            return installed;
        }
        return false;
    }

    public final void Z() {
        MyPlayerView myPlayerView;
        MyPlayerView myPlayerView2;
        OwnerModel owner;
        MyPlayerView myPlayerView3;
        MyPlayerView myPlayerView4;
        MyPlayerView myPlayerView5;
        MyPlayerView myPlayerView6;
        MyPlayerView myPlayerView7;
        MyPlayerView myPlayerView8;
        MyPlayerView myPlayerView9;
        MyPlayerView myPlayerView10;
        boolean z7 = false;
        MyPlayerView livePreviewView = this.r0;
        if (livePreviewView != null) {
            livePreviewView.clearSeekPreview();
        }
        if (isAdded()) {
            m0(false);
            if (isAdded() && (myPlayerView10 = this.r0) != null) {
                myPlayerView10.setShowHideOwnerInfo(false);
            }
            if (isAdded() && (myPlayerView9 = this.r0) != null) {
                myPlayerView9.showSettingButton(false);
            }
            if (isAdded() && (myPlayerView8 = this.r0) != null) {
                myPlayerView8.showHideEpisodeButton(false);
            }
            if (isAdded() && (myPlayerView7 = this.r0) != null) {
                myPlayerView7.showHideActionButton(false);
            }
            n0(false);
            if (isAdded() && (myPlayerView6 = this.r0) != null) {
                myPlayerView6.showHideFfRe(false);
            }
            if (isAdded() && (myPlayerView5 = this.r0) != null) {
                myPlayerView5.showHideNextPrevious(false);
            }
            m0(false);
            if (isAdded() && (myPlayerView4 = this.r0) != null) {
                myPlayerView4.showHideRepeatButton(false);
            }
            if (isAdded() && (myPlayerView3 = this.r0) != null) {
                myPlayerView3.showHideLiveSettingButton(true);
            }
            o5.e eVar = this.G0;
            VideoModel videoModel = eVar.b;
            h0(String.valueOf(videoModel != null ? videoModel.getTitle() : null));
            VideoModel videoModel2 = eVar.b;
            g0(String.valueOf((videoModel2 == null || (owner = videoModel2.getOwner()) == null) ? null : owner.getName()), getString(com.xx.blbl.R.string.living), null, null);
            eVar.f0 = false;
            ProgressBar progressBar = this.u0;
            if (progressBar != null) {
                progressBar.setVisibility(8);
            }
            if (this.s0 == null) {
                Map<String, String> map = PlaybackHeaders.live(eVar.b);
                ExoPlayer f7 = BbllMediaSources.createPlayer(AppController.a.a(), map);
                this.s0 = f7;
                DiagnosticsSession.attach(f7);
                MyPlayerView myPlayerView11 = this.r0;
                if (myPlayerView11 != null) {
                    myPlayerView11.setPlayer(f7);
                }
                if (eVar.n0) {
                    DebugTextViewHelper debugTextViewHelper = new DebugTextViewHelper(this.s0, this.D0);
                    this.I0 = debugTextViewHelper;
                    debugTextViewHelper.start();
                }
            }
            List list = eVar.y;
            if (list != null && !list.isEmpty()) {
                MediaSource abstractC0942aB = BbllMediaSources.source(X(), ((LiveDUrlModel) list.get(0)).getUrl());
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(abstractC0942aB, "createMediaSource(...)");
                ExoPlayer f8 = this.s0;
                if (f8 != null) {
                    f8.setMediaSource(abstractC0942aB);
                }
                ExoPlayer f9 = this.s0;
                if (f9 != null) {
                    f9.prepare();
                }
                ExoPlayer f10 = this.s0;
                if (f10 != null) {
                    f10.play();
                }
                MyPlayerView myPlayerView12 = this.r0;
                if (myPlayerView12 != null) {
                    myPlayerView12.setKeepScreenOn(true);
                }
            }
            TextClock textClock = this.t0;
            if (textClock != null) {
                textClock.setVisibility(8);
            }
            if (isAdded() && (myPlayerView2 = this.r0) != null) {
                myPlayerView2.initDmPlayer();
            }
            if (isAdded() && (myPlayerView = this.r0) != null) {
                myPlayerView.startDm();
            }
        }
    }

    public final void a0() {
        List list;
        o5.e eVar = this.G0;
        if (eVar.V == 1 && eVar.b != null && this.s0 != null && (list = eVar.e) != null && eVar.X < list.size()) {
            StringBuilder sb = new StringBuilder("playEpisode|");
            VideoModel videoModel = eVar.b;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel);
            sb.append(videoModel.getEpid());
            sb.append('|');
            ExoPlayer f7 = this.s0;
            kotlin.jvm.internal.Intrinsics.checkNotNull(f7);
            sb.append(f7.getCurrentPosition() + 1);
            sb.append('|');
            List list2 = eVar.e;
            kotlin.jvm.internal.Intrinsics.checkNotNull(list2);
            sb.append(((EpisodeModel) list2.get(eVar.X)).getTitle());
            EventBus.getDefault().post(sb.toString());
        }
        if (eVar.V == 0 && eVar.b != null && this.s0 != null) {
            StringBuilder sb2 = new StringBuilder("playUgc|");
            VideoModel videoModel2 = eVar.b;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel2);
            sb2.append(videoModel2.getAid());
            sb2.append('|');
            VideoModel videoModel3 = eVar.b;
            kotlin.jvm.internal.Intrinsics.checkNotNull(videoModel3);
            sb2.append(videoModel3.getCid());
            sb2.append('|');
            ExoPlayer f8 = this.s0;
            kotlin.jvm.internal.Intrinsics.checkNotNull(f8);
            sb2.append(f8.getCurrentPosition() + 1);
            EventBus.getDefault().post(sb2.toString());
        }
        c0(2);
    }

    public final boolean b0() {
        if (this.K0) {
            a0();
            return false;
        }
        long jCurrentTimeMillis = System.currentTimeMillis();
        o5.e eVar = this.G0;
        if (jCurrentTimeMillis - eVar.r0 < 3000 && eVar.d0 > 0) {
            eVar.d0 = 0L;
            ExoPlayer f7 = this.s0;
            if (f7 != null) {
                f7.seekTo(0L);
            }
            return true;
        }
        ConstraintLayout constraintLayout = this.x0;
        if (constraintLayout != null && constraintLayout.getVisibility() == 0) {
            l0(false);
            return true;
        }
        MyPlayerView myPlayerView = this.r0;
        if (myPlayerView == null || !myPlayerView.isControllerFullyVisible()) {
            a0();
            return false;
        }
        MyPlayerView myPlayerView2 = this.r0;
        if (myPlayerView2 != null) {
            myPlayerView2.hideController();
        }
        return true;
    }

    public final void c0(int i4) {
        VideoModel videoModel;
        ExoPlayer f7 = this.s0;
        if (f7 != null) {
            long jH = f7.getCurrentPosition() / ((long) 1000);
            o5.e eVar = this.G0;
            if (eVar.V == 2 || (videoModel = eVar.b) == null) {
                return;
            }
            eVar.f().playHeartbeat(videoModel, eVar.S.e, jH, i4, eVar.r0, eVar.W, new NetResultCallback<BaseResponse<String>>() {
                @Override // com.xx.blbl.network.NetResultCallback
                public void onFailure(Throwable th) {
                }

                @Override // com.xx.blbl.network.NetResultCallback
                public void onResponse(BaseResponse<String> baseResponse) {
                }
            });
        }
    }

    public final void d0(AudioQuality quality) {
        MyPlayerView myPlayerView;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(quality, "quality");
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.selectAudio(quality);
        }
    }

    public final void e0(List<DanmakuItemData> data) {
        MyPlayerView myPlayerView;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(data, "data");
        if (isAdded()) {
            MyPlayerView myPlayerView2 = this.r0;
            if (myPlayerView2 != null) {
                myPlayerView2.updateDmData(data);
            }
            MyPlayerView myPlayerView3 = this.r0;
            if (myPlayerView3 != null) {
                myPlayerView3.startDm();
            }
            ExoPlayer f7 = this.s0;
            if (f7 == null || (myPlayerView = this.r0) == null) {
                return;
            }
            myPlayerView.seekDmTo(f7.getCurrentPosition());
        }
    }

    public final void f0(String title, String str) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(title, "title");
        if (isAdded()) {
            AppCompatTextView appCompatTextView = this.A0;
            if (appCompatTextView != null) {
                appCompatTextView.setText(title);
            }
            AppCompatImageView appCompatImageView = this.B0;
            if (appCompatImageView != null) {
                if (TextUtils.isEmpty(str)) {
                    appCompatImageView.setVisibility(8);
                    return;
                }
                appCompatImageView.setVisibility(0);
                kotlin.jvm.internal.Intrinsics.checkNotNull(str);
                VideoThumbnail.load(str, appCompatImageView);
            }
        }
    }

    public final void g0(String str, String str2, Long l7, Long l8) {
        if (isAdded()) {
            String strH = "";
            if (str != null && !TextUtils.isEmpty(str)) {
                strH = str.concat(" · ");
            }
            if (l7 != null) {
                long jLongValue = l7.longValue();
                if (jLongValue > 0) {
                    StringBuilder sbK = new StringBuilder().append(strH);
                    sbK.append(getResources().getString(com.xx.blbl.R.string.view_, VideoTextFormat.playCount(jLongValue)));
                    strH = sbK.toString() + " · ";
                }
            }
            if (l8 != null) {
                long jLongValue2 = l8.longValue();
                if (jLongValue2 > 0) {
                    StringBuilder sbK2 = new StringBuilder().append(strH);
                    Date date = new Date(jLongValue2 * ((long) 1000));
                    String str3 = (date.getYear() == new Date().getYear() ? new SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA) : new SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA)).format(date);
                    kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(str3, "format(...)");
                    sbK2.append(getResources().getString(com.xx.blbl.R.string.publish_at, str3));
                    strH = sbK2.toString();
                }
            }
            if (str2 != null) {
                strH = strH + str2;
            }
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.setSubTitle(strH);
            }
        }
    }

    public final void h0(String str) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.setTitle(str);
        }
    }

    public final void i0(ArrayList arrayList) {
        if (isAdded()) {
            SubtitleInfoModel subtitleInfoModel = new SubtitleInfoModel();
            subtitleInfoModel.setId("-1");
            String strN = getString(com.xx.blbl.R.string.off);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN, "getString(...)");
            subtitleInfoModel.setLan_doc(strN);
            String strN2 = getString(com.xx.blbl.R.string.off);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(strN2, "getString(...)");
            subtitleInfoModel.setLan(strN2);
            arrayList.add(subtitleInfoModel);
            MyPlayerView myPlayerView = this.r0;
            if (myPlayerView != null) {
                myPlayerView.setSubtitles(arrayList);
            }
        }
    }

    public final void j0(String str) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.setCustomErrorMessage(str);
        }
    }

    public final void k0(boolean z7) {
        Context contextJ;
        if (isAdded() && (contextJ = getContext()) != null) {
            if (!z7) {
                Animation animationLoadAnimation = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_out_to_right);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation, "loadAnimation(...)");
                LinearLayoutCompat linearLayoutCompat = this.z0;
                if (linearLayoutCompat == null || linearLayoutCompat.getVisibility() != 0) {
                    return;
                }
                LinearLayoutCompat linearLayoutCompat2 = this.z0;
                if (linearLayoutCompat2 != null) {
                    linearLayoutCompat2.setVisibility(8);
                }
                LinearLayoutCompat linearLayoutCompat3 = this.z0;
                if (linearLayoutCompat3 != null) {
                    linearLayoutCompat3.startAnimation(animationLoadAnimation);
                    return;
                }
                return;
            }
            if (this.z0 == null) {
                return;
            }
            Animation animationLoadAnimation2 = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_in_to_right);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation2, "loadAnimation(...)");
            LinearLayoutCompat linearLayoutCompat4 = this.z0;
            if (linearLayoutCompat4 != null && linearLayoutCompat4.getVisibility() == 8) {
                LinearLayoutCompat linearLayoutCompat5 = this.z0;
                if (linearLayoutCompat5 != null) {
                    linearLayoutCompat5.setVisibility(0);
                }
                LinearLayoutCompat linearLayoutCompat6 = this.z0;
                if (linearLayoutCompat6 != null) {
                    linearLayoutCompat6.startAnimation(animationLoadAnimation2);
                }
            }
            new Handler(Looper.getMainLooper()).postDelayed(() -> k0(false), 5000L);
        }
    }

    public final void l0(boolean z7) {
        Context contextJ;
        List list;
        if (isAdded() && (contextJ = getContext()) != null) {
            if (!z7) {
                Animation animationLoadAnimation = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_down);
                kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation, "loadAnimation(...)");
                ConstraintLayout constraintLayout = this.x0;
                if (constraintLayout == null || constraintLayout.getVisibility() != 0) {
                    return;
                }
                ConstraintLayout constraintLayout2 = this.x0;
                if (constraintLayout2 != null) {
                    constraintLayout2.setVisibility(8);
                }
                ConstraintLayout constraintLayout3 = this.x0;
                if (constraintLayout3 != null) {
                    constraintLayout3.startAnimation(animationLoadAnimation);
                    return;
                }
                return;
            }
            if (this.x0 == null || (list = this.G0.P) == null || list.isEmpty()) {
                return;
            }
            Animation animationLoadAnimation2 = AnimationUtils.loadAnimation(contextJ, com.xx.blbl.R.anim.slide_up);
            kotlin.jvm.internal.Intrinsics.checkNotNullExpressionValue(animationLoadAnimation2, "loadAnimation(...)");
            animationLoadAnimation2.setAnimationListener(new t(this));
            ConstraintLayout constraintLayout4 = this.x0;
            if (constraintLayout4 == null || constraintLayout4.getVisibility() != 8) {
                return;
            }
            ConstraintLayout constraintLayout5 = this.x0;
            if (constraintLayout5 != null) {
                constraintLayout5.setVisibility(0);
            }
            ConstraintLayout constraintLayout6 = this.x0;
            if (constraintLayout6 != null) {
                constraintLayout6.startAnimation(animationLoadAnimation2);
            }
        }
    }

    public final void m0(boolean z7) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.showHideRelatedButton(z7);
        }
    }

    public final void n0(boolean z7) {
        MyPlayerView myPlayerView;
        if (isAdded() && (myPlayerView = this.r0) != null) {
            myPlayerView.showHideSubtitleButton(false);
        }
    }

    public final void o0() {
        boolean z7;
        VideoModel videoModel;
        o5.e eVar = this.G0;
        VideoModel videoModel2 = eVar.b;
        h0(String.valueOf(videoModel2 != null ? videoModel2.getTitle() : null));
        q0();
        List list = eVar.e;
        if (list != null) {
            if (list.isEmpty()) {
                z7 = false;
            } else {
                int size = list.size();
                z7 = false;
                for (int i4 = 0; i4 < size; i4++) {
                    VideoModel videoModel3 = eVar.b;
                    if (videoModel3 != null && ((EpisodeModel) list.get(i4)).getCid() == videoModel3.getCid()) {
                        if (!TextUtils.isEmpty(((EpisodeModel) list.get(i4)).getLong_title())) {
                            String long_title = ((EpisodeModel) list.get(i4)).getLong_title();
                            VideoModel videoModel4 = eVar.b;
                            h0(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{long_title, videoModel4 != null ? videoModel4.getTitle() : null}, 2)));
                        } else if (TextUtils.isEmpty(((EpisodeModel) list.get(i4)).getTitle())) {
                            Integer numValueOf = Integer.valueOf(i4 + 1);
                            VideoModel videoModel5 = eVar.b;
                            h0(String.format("%d ｜ %s", Arrays.copyOf(new Object[]{numValueOf, videoModel5 != null ? videoModel5.getTitle() : null}, 2)));
                        } else {
                            String title = ((EpisodeModel) list.get(i4)).getTitle();
                            VideoModel videoModel6 = eVar.b;
                            h0(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{title, videoModel6 != null ? videoModel6.getTitle() : null}, 2)));
                        }
                        eVar.X = i4;
                        z7 = true;
                    }
                }
            }
            if (z7 || (videoModel = eVar.b) == null) {
                return;
            }
            videoModel.setCid(((EpisodeModel) list.get(0)).getCid());
        }
    }

    public final void p0() {
        boolean z7;
        boolean z8;
        VideoModel videoModel;
        o5.e eVar = this.G0;
        VideoModel videoModel2 = eVar.b;
        h0(String.valueOf(videoModel2 != null ? videoModel2.getTitle() : null));
        q0();
        // Every non-empty section is part of the season, so the UGC index is
        // resolved against the flattened list, by the playing CID first.
        List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(eVar.d);
        z7 = true;
        if (!episodes.isEmpty()) {
            int current = UgcEpisodes.currentIndex(episodes, -1, eVar.b);
            if (current >= 0) {
                eVar.X = current;
                z7 = false;
            }
        }
        List list = eVar.c;
        if (list != null) {
            if (list.isEmpty()) {
                z8 = false;
            } else {
                int size2 = list.size();
                z8 = false;
                for (int i7 = 0; i7 < size2; i7++) {
                    VideoModel videoModel4 = eVar.b;
                    if (videoModel4 != null && ((VideoPvModel) list.get(i7)).getCid() == videoModel4.getCid()) {
                        if (!TextUtils.isEmpty(((VideoPvModel) list.get(i7)).getPart())) {
                            String part = ((VideoPvModel) list.get(i7)).getPart();
                            VideoModel videoModel5 = eVar.b;
                            if (!kotlin.jvm.internal.Intrinsics.areEqual(part, videoModel5 != null ? videoModel5.getTitle() : null)) {
                                String part2 = ((VideoPvModel) list.get(i7)).getPart();
                                VideoModel videoModel6 = eVar.b;
                                h0(String.format("%s ｜ %s", Arrays.copyOf(new Object[]{part2, videoModel6 != null ? videoModel6.getTitle() : null}, 2)));
                            }
                        }
                        if (z7) {
                            eVar.X = i7;
                        }
                        z8 = true;
                    }
                }
            }
            if (z8 || !z7 || (videoModel = eVar.b) == null) {
                return;
            }
            videoModel.setCid(((VideoPvModel) list.get(0)).getCid());
        }
    }

    /**
     * Called at the play-info request boundary ({@code o5.e.g()/k()}) with an
     * immutable snapshot of the part being requested.
     *
     * <p>Switching part or video hides the old frame and aborts its download
     * synchronously, before the request leaves. The same part (quality switch,
     * pause/resume) keeps both. PGC and live playback pass {@code normalUgc ==
     * false} (or an unusable identity) and disable previews instead of showing
     * the previous video's frames.</p>
     */
    /**
     * Called at the play-info request boundary ({@code o5.e.g()/k()}) with an
     * immutable snapshot of the part being requested.
     *
     * <p>Switching part or video hides the old frame and aborts its download
     * synchronously, before the request leaves. The same part (quality switch,
     * pause/resume) keeps both. PGC and live playback pass {@code normalUgc ==
     * false} (or an unusable identity) and disable previews instead of showing
     * the previous video's frames.</p>
     *
     * @return a fresh token for this request; the caller must hand it to the
     *         callbacks of exactly this request (and its ordinary fallback) so a
     *         superseded answer is recognisable when it lands late
     */
    public final SeekPreviewRequestToken beginSeekPreviewRequest(long aid, String bvid, long cid, boolean normalUgc) {
        SeekPreviewIdentity identity = SeekPreviewIdentity.ordinaryUgc(aid, bvid, cid, normalUgc);
        SeekPreviewRequestToken request = new SeekPreviewRequestToken(identity);
        this.seekPreviewRequested = request;
        if (identity == null) {
            if (this.seekPreviewBound != null) {
                this.seekPreviewBound = null;
                clearSeekPreviewNow();
            }
            return request;
        }
        if (!identity.equals(this.seekPreviewBound)) {
            this.seekPreviewBound = null;
            clearSeekPreviewNow();
        }
        return request;
    }

    /**
     * True while {@code request} is the one this page issued last.
     *
     * <p>Callback entries that can change playback state ask this before doing
     * anything, so a superseded answer neither swaps the stream nor reports its
     * error. A {@code null} request belongs to a manual reload/resume path and is
     * handled by that path's own session checks.</p>
     */
    public final boolean isSeekPreviewRequestCurrent(SeekPreviewRequestToken request) {
        return request != null && request == this.seekPreviewRequested;
    }

    /**
     * Records that one exact request failed before installing anything.
     *
     * <p>Only the request that is still current may be aborted: an older A that
     * fails after B was issued must not clear B's preview or let the persisted
     * A image stand in for B.</p>
     */
    public final void abortSeekPreviewRequest(SeekPreviewRequestToken request) {
        if (request == null || request != this.seekPreviewRequested) {
            return;
        }
        this.seekPreviewRequested = null;
    }

    /**
     * Called only after a play-info answer installed its source. Binds the
     * request-time snapshot, so an answer that arrives after the model moved on
     * cannot attach a newer part's frames to the old stream.
     */
    private void bindSeekPreview(MyPlayerView view, SeekPreviewRequestToken request) {
        if (request != null) {
            if (request != this.seekPreviewRequested) {
                // This answer belongs to a request that is no longer current:
                // its part's frames must not be attached to whatever stream the
                // player has now, and it must not disturb the current request.
                return;
            }
            SeekPreviewIdentity requested = request.identity();
            if (requested == null) {
                if (this.seekPreviewBound != null) {
                    this.seekPreviewBound = null;
                    view.clearSeekPreview();
                }
                return;
            }
            this.seekPreviewBound = requested;
            view.setSeekPreviewMedia(requested.aid(), requested.bvid(), requested.cid());
            return;
        }
        // A reload or resume rebuild has no request token of its own: it keeps
        // the part that was last installed and never revives an aborted request.
        SeekPreviewIdentity bound = this.seekPreviewBound;
        if (bound == null) {
            view.clearSeekPreview();
            return;
        }
        view.setSeekPreviewMedia(bound.aid(), bound.bvid(), bound.cid());
    }

    private void clearSeekPreviewNow() {
        MyPlayerView view = this.r0;
        if (view != null) {
            view.clearSeekPreview();
        }
    }


    /*
     * Port of the shipped A4.c case 19 runnable: progress bar, comment-segment
     * prefetch, continuation-play preview and subtitle rendering. Posted on
     * M0 every 500 ms from Y(...).
     */
    private void updatePlaybackProgress() {
        ExoPlayer player = this.s0;
        if (player == null || !player.isPlaying()) {
            this.L0.postDelayed(this.M0, 500L);
            return;
        }
        o5.e eVar = this.G0;
        if (eVar.f0) {
            ProgressBar progressBar = this.u0;
            if (progressBar != null) {
                progressBar.setMax((int) player.getDuration());
            }
            ProgressBar progressBar2 = this.u0;
            if (progressBar2 != null) {
                progressBar2.setProgress((int) player.getCurrentPosition());
            }
        }
        if (!eVar.y0) {
            long jH = (player.getCurrentPosition() + 1000L) / 360000L;
            int i8 = eVar.U;
            if (jH >= i8) {
                eVar.U = i8 + 1;
                VideoModel videoModel = eVar.b;
                if (videoModel != null) {
                    eVar.f().getVideoCommentWbi(videoModel.getCid(), videoModel.getAid(), eVar.U, new o5.d(eVar, videoModel));
                }
            }
        }
        long remaining = player.getDuration() - player.getCurrentPosition();
        if (remaining < 12000L && !eVar.Y && !eVar.t0) {
            if (this.H0.l == ContinuationPlayEnum.Disable.getOrder()) {
                return;
            }
            int continuationMode = eVar.V;
            WeakReference weakReference = eVar.T;
            if (continuationMode == 0) {
                // The preview shares its decision with the next-episode action:
                // a multipart page previews the next page instead of borrowing
                // the season index, and the last page does not jump through the
                // season either.
                List<UgcEpisodeModel> episodes = UgcEpisodes.flatten(eVar.d);
                UgcEpisodes.Next nextItem = UgcEpisodes.next(episodes, eVar.c, eVar.b, eVar.X);
                if (nextItem.kind == UgcEpisodes.Next.EPISODE) {
                    UgcEpisodeModel episode = episodes.get(nextItem.index);
                    VideoModel arc = episode.getArc();
                    boolean shown = false;
                    if (arc != null) {
                        u target = (u) weakReference.get();
                        if (target != null) {
                            target.f0(arc.getTitle(), arc.getPic());
                            shown = true;
                        }
                    }
                    if (!shown) {
                        u target = (u) weakReference.get();
                        if (target != null) {
                            target.f0(episode.getTitle(), null);
                        }
                    }
                    k0(true);
                } else if (nextItem.kind == UgcEpisodes.Next.PAGE) {
                    VideoPvModel page = (VideoPvModel) eVar.c.get(nextItem.index);
                    String part = page.getPart();
                    if (TextUtils.isEmpty(part)) {
                        part = String.valueOf(nextItem.index + 1);
                    }
                    u target = (u) weakReference.get();
                    if (target != null) {
                        target.f0(part, null);
                    }
                    k0(true);
                } else if (nextItem.kind == UgcEpisodes.Next.PAGE_END) {
                    continuePlaybackRecommendation(weakReference);
                } else {
                    continuePlaybackFallback(weakReference);
                }
            } else if (continuationMode == 1 && eVar.e != null && !eVar.e.isEmpty()) {
                List<EpisodeModel> episodes = eVar.e;
                kotlin.jvm.internal.Intrinsics.checkNotNull(episodes);
                int next = eVar.X + 1;
                if (next < episodes.size()) {
                    EpisodeModel episode = episodes.get(next);
                    String title = episode.getLong_title();
                    if (TextUtils.isEmpty(title)) {
                        title = episode.getTitle();
                    }
                    u target = (u) weakReference.get();
                    if (target != null) {
                        target.f0(title, null);
                    }
                    k0(true);
                }
            }
            eVar.Y = true;
        }
        long position = player.getCurrentPosition();
        if (isAdded()) {
            List<SubtitleModel> subtitles = eVar.x;
            if (subtitles != null) {
                ArrayList<SubtitleModel> active = new ArrayList<>();
                for (SubtitleModel subtitle : subtitles) {
                    if (subtitle.getFrom() * 1000.0d < position && subtitle.getTo() * 1000.0d >= position) {
                        active.add(subtitle);
                    }
                }
                if (active.isEmpty()) {
                    AppCompatTextView subtitleView = this.E0;
                    if (subtitleView != null) {
                        subtitleView.setVisibility(8);
                    }
                } else {
                    AppCompatTextView subtitleView = this.E0;
                    if (subtitleView != null) {
                        subtitleView.setVisibility(0);
                    }
                    AppCompatTextView subtitleView2 = this.E0;
                    if (!kotlin.jvm.internal.Intrinsics.areEqual(subtitleView2 != null ? subtitleView2.getText() : null, active.get(0).getContent())) {
                        AppCompatTextView target = this.E0;
                        if (target != null) {
                            target.setText(active.get(0).getContent());
                        }
                    }
                }
            } else {
                AppCompatTextView subtitleView = this.E0;
                if (subtitleView != null) {
                    subtitleView.setVisibility(8);
                }
            }
        }
        if (eVar.t0) {
            InteractionVideoHandleView handleView = this.F0;
            if (handleView != null) {
                handleView.f(player.getCurrentPosition());
            }
        }
        this.L0.postDelayed(this.M0, 500L);
    }

    private void continuePlaybackFallback(WeakReference weakReference) {
        o5.e eVar = this.G0;
        List list = eVar.c;
        // A season index is not a page index: when the playing CID is also a
        // page, the preview advances from that page's position.
        int page = UgcEpisodes.pageCursor(list, eVar.b, eVar.X);
        if (list != null && !list.isEmpty() && page >= 0 && page + 1 < list.size()) {
            String part = ((VideoPvModel) list.get(page + 1)).getPart();
            if (TextUtils.isEmpty(part)) {
                part = String.valueOf(page + 1);
            }
            u target = (u) weakReference.get();
            if (target != null) {
                target.f0(part, null);
            }
            k0(true);
            return;
        }
        continuePlaybackRecommendation(weakReference);
    }

    /** Playlist/recommended preview only, without the multipart page fallback. */
    private void continuePlaybackRecommendation(WeakReference weakReference) {
        o5.e eVar = this.G0;
        List list2 = eVar.Q;
        if (list2 != null && !list2.isEmpty() && eVar.Z) {
            VideoModel videoModel = (VideoModel) list2.get(0);
            u target = (u) weakReference.get();
            if (target != null) {
                target.f0(videoModel.getTitle(), videoModel.getPic());
            }
            k0(true);
            return;
        }
        List list3 = eVar.P;
        if (list3 != null && !list3.isEmpty() && eVar.Z) {
            VideoModel videoModel = (VideoModel) list3.get(0);
            u target = (u) weakReference.get();
            if (target != null) {
                target.f0(videoModel.getTitle(), videoModel.getPic());
            }
            k0(true);
        }
    }

    /* JADX WARN: Code duplicated, block: B:52:0x00bd  */
    public final void q0() {
        long pubdate;
        Long lValueOf;
        VideoStatModel stat;
        OwnerModel owner;
        long pubdate2;
        VideoStatModel stat2;
        OwnerModel owner2;
        o5.e eVar = this.G0;
        Long lValueOf2 = null;
        if (TextUtils.isEmpty(eVar.q0) || getContext() == null) {
            VideoModel videoModel = eVar.b;
            String name = (videoModel == null || (owner = videoModel.getOwner()) == null) ? null : owner.getName();
            VideoModel videoModel2 = eVar.b;
            Long lValueOf3 = (videoModel2 == null || (stat = videoModel2.getStat()) == null) ? null : Long.valueOf(stat.getView());
            VideoModel videoModel3 = eVar.b;
            if (videoModel3 == null || videoModel3.getPubdate() != 0) {
                VideoModel videoModel4 = eVar.b;
                if (videoModel4 != null) {
                    pubdate = videoModel4.getPubdate();
                    lValueOf = Long.valueOf(pubdate);
                } else {
                    lValueOf = null;
                }
            } else {
                VideoModel videoModel5 = eVar.b;
                if (videoModel5 != null) {
                    pubdate = videoModel5.getPub_time();
                    lValueOf = Long.valueOf(pubdate);
                } else {
                    lValueOf = null;
                }
            }
            g0(name, null, lValueOf3, lValueOf);
            return;
        }
        Context contextJ = getContext();
        if (contextJ != null) {
            VideoModel videoModel6 = eVar.b;
            String name2 = (videoModel6 == null || (owner2 = videoModel6.getOwner()) == null) ? null : owner2.getName();
            VideoModel videoModel7 = eVar.b;
            Long lValueOf4 = (videoModel7 == null || (stat2 = videoModel7.getStat()) == null) ? null : Long.valueOf(stat2.getView());
            VideoModel videoModel8 = eVar.b;
            if (videoModel8 == null || videoModel8.getPubdate() != 0) {
                VideoModel videoModel9 = eVar.b;
                if (videoModel9 != null) {
                    pubdate2 = videoModel9.getPubdate();
                    lValueOf2 = Long.valueOf(pubdate2);
                }
            } else {
                VideoModel videoModel10 = eVar.b;
                if (videoModel10 != null) {
                    pubdate2 = videoModel10.getPub_time();
                    lValueOf2 = Long.valueOf(pubdate2);
                }
            }
            g0(name2, String.format(" · %s", Arrays.copyOf(new Object[]{contextJ.getString(com.xx.blbl.R.string.watching_, eVar.q0)}, 1)), lValueOf4, lValueOf2);
        }
    }

    @Override // androidx.fragment.app.Fragment
    public final void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle bundle2 = getArguments();
        o5.e eVar = this.G0;
        if (bundle2 != null) {
            Serializable serializable = bundle2.getSerializable("model");
            kotlin.jvm.internal.Intrinsics.checkNotNull(serializable, "null cannot be cast to non-null type com.xx.blbl.model.video.VideoModel");
            eVar.b = (VideoModel) serializable;
            eVar.d0 = bundle2.getLong("progress", 0L);
            eVar.e0 = bundle2.getInt("startEpisode", 0);
            Serializable serializable2 = bundle2.getSerializable("list");
            List list = serializable2 instanceof List ? (List) serializable2 : null;
            if (list != null) {
                eVar.Q = list;
            }
            VideoModel videoModel = eVar.b;
            if (videoModel != null && videoModel.getProgress() != 0) {
                VideoModel videoModel2 = eVar.b;
                Long lValueOf = videoModel2 != null ? Long.valueOf(videoModel2.getProgress()) : null;
                kotlin.jvm.internal.Intrinsics.checkNotNull(lValueOf);
                eVar.d0 = lValueOf.longValue();
            }
        }
        eVar.a = getContext();
        VideoQuality videoQuality = this.H0.a ? VideoQuality.Q480P : VideoQuality.Q480P;
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(videoQuality, "<set-?>");
        eVar.K = videoQuality;
    }

    @Override // androidx.fragment.app.Fragment
    public final View onCreateView(LayoutInflater inflater, ViewGroup viewGroup, Bundle bundle) {
        kotlin.jvm.internal.Intrinsics.checkNotNullParameter(inflater, "inflater");
        return inflater.inflate(com.xx.blbl.R.layout.fragment_video_player, viewGroup, false);
    }

    @Override // androidx.fragment.app.Fragment
    public final void onDestroyView() {
        ExoPlayer f7;
        super.onDestroyView();
        o5.e eVar = this.G0;
        // A late play-url answer must not touch a destroyed view/player.
        eVar.reloadSlot.cancel();
        // The view is going away: answers for requests issued before this point
        // are no longer current and must not install a stream or a preview.
        this.seekPreviewRequested = null;
        // Nothing this view asked for is still owed: a later view creation starts
        // its own request instead of replaying an interrupted one.
        eVar.cancelInterruptedOrdinaryRequest();
        WebSocketEcho webSocketEcho = eVar.w0;
        if (webSocketEcho != null) {
            webSocketEcho.release();
        }
        eVar.w0 = null;
        o oVar = this.v0;
        if (oVar != null && (f7 = this.s0) != null) {
            f7.removeListener(oVar);
        }
        this.L0.removeCallbacks(this.M0);
        e5.h hVar = this.y0;
        if (hVar != null) {
            hVar.a.clear();
            hVar.notifyDataSetChanged();
        }
        LinearLayoutCompat linearLayoutCompat = this.z0;
        if (linearLayoutCompat != null) {
            linearLayoutCompat.removeAllViews();
        }
        ConstraintLayout constraintLayout = this.x0;
        if (constraintLayout != null) {
            constraintLayout.removeAllViews();
        }
        MyPlayerView myPlayerView = this.r0;
        if (myPlayerView != null) {
            myPlayerView.clearSeekPreview();
            myPlayerView.destroy();
        }
        ExoPlayer f8 = this.s0;
        if (f8 != null) {
            detachPlaybackDiagnostics(f8);
            f8.release();
        }
        this.w0 = null;
        this.A0 = null;
        this.B0 = null;
        this.y0 = null;
        this.z0 = null;
        this.x0 = null;
        this.r0 = null;
        this.s0 = null;
        this.E0 = null;
        this.u0 = null;
        EventBus.getDefault().post("exitVideoPlayer");
    }
}
