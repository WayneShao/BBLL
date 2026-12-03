import com.xx.blbl.model.player.*;
import com.xx.blbl.playback.PlaybackCdn;
import java.util.*;

public final class PlaybackCdnCheck {
    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        String pcdnMcdn = "https://xy180x153x161x210xy.mcdn.bilivideo.cn/v1/resource/1?sign=a";
        String pcdnMountain = "https://b-baaa9hoa.edge.mountaintoys.cn/upgcxcode/v.m4s?sign=b";
        String pcdnIp = "https://114.114.114.114:443/upgcxcode/v.m4s?sign=c";
        String mirrorHw = "https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/v.m4s?sign=hw";
        String mirrorCos = "https://upos-sz-mirrorcoso1.bilivideo.com/upgcxcode/v.m4s?sign=cos";
        String mirrorEst = "https://upos-sz-estgoss.bilivideo.com/upgcxcode/v.m4s?sign=est";
        String cnOther = "https://cn-sh-ct-01-01.bilivideo.cn/upgcxcode/v.m4s?sign=cn";

        // Smart ranking: healthy official upos > mirrorhw > non-PCDN .cn > PCDN (mcdn/mountaintoys/szbdyd/IPv4)
        List<String> ranked = PlaybackCdn.rankUrls(
                pcdnMcdn,
                Arrays.asList(pcdnMountain, mirrorHw, cnOther, mirrorCos, pcdnIp, mirrorEst, mirrorCos));
        eq(Arrays.asList(mirrorCos, mirrorEst, mirrorHw, cnOther, pcdnMcdn, pcdnMountain, pcdnIp), ranked);

        // apply() ranks video, audio, and DURL without rewriting hosts or corrupting signed query strings
        DashMediaModel video = new DashMediaModel();
        video.setBase_url(pcdnMountain);
        video.setBackup_url(new ArrayList<>(Arrays.asList(mirrorHw, mirrorCos)));

        DashMediaModel audio = new DashMediaModel();
        audio.setBase_url(pcdnMcdn);
        audio.setBackup_url(new ArrayList<>(Arrays.asList(mirrorEst)));

        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(Collections.singletonList(video));
        dash.setAudio(Collections.singletonList(audio));

        VideoSegmentModel segment = new VideoSegmentModel();
        segment.setUrl(pcdnIp);
        segment.setBackup_url(new ArrayList<>(Arrays.asList(mirrorCos, pcdnMcdn)));

        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setDurl(new ArrayList<>(Collections.singletonList(segment)));

        PlaybackCdn.apply(null);
        PlaybackCdn.apply(new PlayInfoModel());
        PlaybackCdn.apply(info);

        eq(mirrorCos, video.getBase_url());
        eq(Arrays.asList(mirrorHw, pcdnMountain), video.getBackup_url());
        eq(Arrays.asList(mirrorCos, mirrorHw, pcdnMountain), PlaybackCdn.candidateUrls(video));

        eq(mirrorEst, audio.getBase_url());
        eq(Collections.singletonList(pcdnMcdn), audio.getBackup_url());

        eq(mirrorCos, segment.getUrl());
        eq(Arrays.asList(pcdnIp, pcdnMcdn), segment.getBackup_url());

        // When only mirrorhw or PCDN exists, it stays playable
        DashMediaModel hwOnly = new DashMediaModel();
        hwOnly.setBase_url(pcdnMcdn);
        hwOnly.setBackup_url(new ArrayList<>(Collections.singletonList(mirrorHw)));
        DashInfoModel dash2 = new DashInfoModel();
        dash2.setVideo(Collections.singletonList(hwOnly));
        PlayInfoModel info2 = new PlayInfoModel();
        info2.setDash(dash2);
        PlaybackCdn.apply(info2);
        eq(mirrorHw, hwOnly.getBase_url());
        eq(Collections.singletonList(pcdnMcdn), hwOnly.getBackup_url());

        // Legacy A_BASELINE helper still works for A/B profiling
        DashMediaModel legacyVideo = new DashMediaModel();
        legacyVideo.setBase_url("https://video.bilivideo.cn/main");
        legacyVideo.setBackup_url(new ArrayList<>(Collections.singletonList("http://mirror.bilivideo.com/pre/upgcxcode/file?q=1")));
        DashInfoModel dash3 = new DashInfoModel();
        dash3.setVideo(Collections.singletonList(legacyVideo));
        PlayInfoModel info3 = new PlayInfoModel();
        info3.setDash(dash3);
        PlaybackCdn.applyLegacyMirrorHw(info3);
        eq("https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/file?q=1", legacyVideo.getBase_url());

        System.out.println("PlaybackCdnCheck OK");
    }
}
