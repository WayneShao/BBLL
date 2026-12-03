package com.xx.blbl.ui.view.seekpreview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Pure rules of the request-time snapshot used by seek previews.
 *
 * <p>{@link SeekPreviewIdentity#ordinaryUgc} is the single gate that decides
 * whether a part may show thumbnails at all: PGC, live and unidentified titles
 * must produce {@code null} so no previous video's frames stay bound. Equality
 * is value based on aid + bvid + cid, because that is what decides "the stream
 * on screen still belongs to this part"; the request token itself is
 * deliberately identity based, because two requests for the same part must
 * still be told apart when one answers late.</p>
 */
public class SeekPreviewIdentityTest {

    private static final long AID = 7L;
    private static final long CID = 101L;
    private static final String BVID = "BV1xx411c7mD";

    @Test
    public void eligibleNormalUgcSnapshotKeepsItsPart() {
        SeekPreviewIdentity identity = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);

        assertTrue(identity != null);
        assertEquals(AID, identity.aid());
        assertEquals(BVID, identity.bvid());
        assertEquals(CID, identity.cid());
    }

    @Test
    public void pgcAndLiveAreNeverPreviewable() {
        // The play kind is settled before the request leaves; the identity gate
        // must refuse even a model that carries an aid/bvid/cid pair.
        assertNull(SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, false));
    }

    @Test
    public void unidentifiedPartsAreNeverPreviewable() {
        assertNull(SeekPreviewIdentity.ordinaryUgc(0L, BVID, CID, true));
        assertNull(SeekPreviewIdentity.ordinaryUgc(AID, BVID, 0L, true));
        assertNull(SeekPreviewIdentity.ordinaryUgc(AID, null, CID, true));
        assertNull(SeekPreviewIdentity.ordinaryUgc(AID, "", CID, true));
    }

    @Test
    public void samePartComparesEqualAndHashesAlike() {
        SeekPreviewIdentity first = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);
        SeekPreviewIdentity second = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);

        assertNotSame(first, second);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertEquals(first, first);
        assertFalse(first.equals(null));
        assertFalse(first.equals("BV1xx411c7mD"));
    }

    @Test
    public void anotherCidIsAnotherPartEvenForTheSameVideo() {
        SeekPreviewIdentity part = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);
        SeekPreviewIdentity otherPart = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID + 1, true);

        assertNotEquals(part, otherPart);
    }

    @Test
    public void anotherBvidIsAnotherPartEvenWithTheSameAidAndCid() {
        // o5.e rewrites the mutable VideoModel in place; the snapshot must not
        // treat "same numbers, different bvid" as the same previewable part.
        SeekPreviewIdentity part = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);
        SeekPreviewIdentity otherVideo = SeekPreviewIdentity.ordinaryUgc(AID, "BV1yy411c7mE", CID, true);

        assertNotEquals(part, otherVideo);
    }

    @Test
    public void requestTokensAreDistinctEvenForTheSamePart() {
        // Reference identity is the "still current" test: a second request for
        // the same cid must not be able to pass for the first one.
        SeekPreviewIdentity identity = SeekPreviewIdentity.ordinaryUgc(AID, BVID, CID, true);
        SeekPreviewRequestToken first = new SeekPreviewRequestToken(identity);
        SeekPreviewRequestToken second = new SeekPreviewRequestToken(identity);

        assertSame(identity, first.identity());
        assertSame(identity, second.identity());
        assertNotSame(first, second);
        assertNotEquals(first, second);
    }

    @Test
    public void disabledRequestTokenStillCarriesNoIdentity() {
        SeekPreviewRequestToken token = new SeekPreviewRequestToken(null);
        assertNull(token.identity());
    }
}
