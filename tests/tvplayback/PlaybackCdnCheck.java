import com.xx.blbl.model.player.*;
import com.xx.blbl.playback.PlaybackCdn;
import java.util.*;

public final class PlaybackCdnCheck {
    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }

    public static void main(String[] args) {
        String target = "upos-sz-mirrorhw.bilivideo.com";
        String unchanged = "https://mirror.bilivideo.com/v1/resource/test";
        String routed = "http://video.bilivideo.cn/proxy/v1/resource/id?part=2";
        DashMediaModel video = new DashMediaModel();
        video.setBase_url("https://video.bilivideo.cn/main");
        video.setBackup_url(new ArrayList<>(Arrays.asList(routed, "http://mirror.bilivideo.com/pre/upgcxcode/file?q=1")));
        DashMediaModel audio = new DashMediaModel();
        audio.setBase_url(unchanged);
        DashInfoModel dash = new DashInfoModel();
        dash.setVideo(Collections.singletonList(video));
        dash.setAudio(Collections.singletonList(audio));
        VideoSegmentModel segment = new VideoSegmentModel();
        segment.setUrl(routed);
        segment.setBackup_url(new ArrayList<>(Arrays.asList("https://other.example/video", unchanged)));
        PlayInfoModel info = new PlayInfoModel();
        info.setDash(dash);
        info.setDurl(new ArrayList<>(Collections.singletonList(segment)));

        PlaybackCdn.apply(null);
        PlaybackCdn.apply(new PlayInfoModel());
        PlaybackCdn.apply(info);
        eq("https://" + target + "/upgcxcode/file?q=1", video.getBase_url());
        eq(Arrays.asList("http://" + target + "/v1/resource/id?part=2", "http://mirror.bilivideo.com/pre/upgcxcode/file?q=1"), video.getBackup_url());
        eq(unchanged, audio.getBase_url());
        eq(null, audio.getBackup_url());
        eq("http://" + target + "/v1/resource/id?part=2", segment.getUrl());
        eq(Arrays.asList("https://other.example/video", unchanged), segment.getBackup_url());
        // The repaired TV baseline examines the FIRST matching backup only.
        video.setBackup_url(new ArrayList<>(Arrays.asList(unchanged, "https://mirror.bilivideo.com/upgcxcode/later")));
        video.setBase_url("https://video.bilivideo.cn/original?cid=1");
        PlaybackCdn.apply(info);
        eq("https://" + target + "/original?cid=1", video.getBase_url());
        System.out.println("PlaybackCdnCheck OK");
    }
}
