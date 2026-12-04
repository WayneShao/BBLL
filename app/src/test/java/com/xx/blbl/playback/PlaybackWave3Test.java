package com.xx.blbl.playback;

import android.app.Application;
import com.xx.blbl.model.video.HistoryModel;
import com.xx.blbl.model.video.HistoryVideoModel;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PlaybackWave3Test {

    @Test
    public void historyDeleteKeyUsesBusinessAndRootKidVerbatim() {
        HistoryVideoModel archive = new HistoryVideoModel();
        HistoryModel h1 = new HistoryModel();
        h1.setBusiness("archive");
        h1.setOid(12345L);
        archive.setHistory(h1);
        archive.setKid(12345L);
        assertEquals("archive_12345", HistoryDeleteKey.format(archive));

        // PGC row where root kid differs from epid/oid must use root kid verbatim.
        HistoryVideoModel pgc = new HistoryVideoModel();
        HistoryModel h2 = new HistoryModel();
        h2.setBusiness("pgc");
        h2.setOid(999L);
        h2.setEpid(888L);
        pgc.setHistory(h2);
        pgc.setKid(777666L);
        assertEquals("pgc_777666", HistoryDeleteKey.format(pgc));

        HistoryVideoModel live = new HistoryVideoModel();
        HistoryModel h3 = new HistoryModel();
        h3.setBusiness("live");
        live.setHistory(h3);
        live.setKid(554433L);
        assertEquals("live_554433", HistoryDeleteKey.format(live));

        // Missing business or non-positive kid must return null (disables single-delete).
        HistoryVideoModel invalid = new HistoryVideoModel();
        HistoryModel h4 = new HistoryModel();
        h4.setBusiness("");
        invalid.setHistory(h4);
        invalid.setKid(123L);
        assertNull(HistoryDeleteKey.format(invalid));
        assertNull(HistoryDeleteKey.format("archive", 0L));
        assertNull(HistoryDeleteKey.format(null));
    }
}
