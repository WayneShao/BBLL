package com.xx.blbl.network;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.xx.blbl.model.player.PlayInfoModel;
import com.xx.blbl.network.response.Base2Response;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * Offline checks for the PGC v2 envelope unwrapping performed by
 * {@link NetworkManager}: the stream lives in {@code result.video_info}, the
 * outer business code/message survive, and a challenge voucher is preserved.
 */
public class PgcPlayResponseDecodeTest {

    private final Gson gson = new Gson();

    @Test
    public void extractsVideoInfoAndKeepsEnvelopeFields() {
        JsonObject body = JsonParser.parseString("{"
                + "\"code\":0,\"message\":\"success\","
                + "\"result\":{"
                + "\"video_info\":{\"quality\":80,\"timelength\":120000,\"format\":\"flv720\","
                + "\"accept_quality\":[80,64,32]}"
                + "}}").getAsJsonObject();

        Base2Response<PlayInfoModel> decoded = NetworkManager.decodePgcPlayResponse(body, gson);
        assertNotNull(decoded);
        assertEquals(0, decoded.getCode());
        assertEquals("success", decoded.getMessage());
        assertNotNull(decoded.getResult());
        assertEquals(80, decoded.getResult().getQuality());
        assertEquals(120000L, decoded.getResult().getTimelength());
        assertEquals("flv720", decoded.getResult().getFormat());
        assertEquals(Integer.valueOf(80), decoded.getResult().getAccept_quality().get(0));
        assertFalse(decoded.getResult().requiresVerification());
    }

    @Test
    public void keepsChallengeVoucherFromResultAndVideoInfo() {
        JsonObject atResult = JsonParser.parseString(
                "{\"code\":0,\"result\":{\"v_voucher\":\"top\"}}").getAsJsonObject();
        Base2Response<PlayInfoModel> top =
                NetworkManager.decodePgcPlayResponse(atResult, gson);
        assertNotNull(top.getResult());
        assertTrue(top.getResult().requiresVerification());
        assertEquals("top", top.getResult().getVerificationVoucher());

        JsonObject atInfo = JsonParser.parseString(
                "{\"code\":0,\"result\":{\"video_info\":{\"v_voucher\":\"inner\"}}}").getAsJsonObject();
        Base2Response<PlayInfoModel> inner =
                NetworkManager.decodePgcPlayResponse(atInfo, gson);
        assertNotNull(inner.getResult());
        assertTrue(inner.getResult().requiresVerification());
        assertEquals("inner", inner.getResult().getVerificationVoucher());
    }

    @Test
    public void surfacesInnerBusinessError() {
        JsonObject body = JsonParser.parseString("{"
                + "\"code\":0,\"message\":\"ok\","
                + "\"result\":{\"video_info\":{\"code\":-10403,\"message\":\"area limited\"}}"
                + "}").getAsJsonObject();

        Base2Response<PlayInfoModel> decoded = NetworkManager.decodePgcPlayResponse(body, gson);
        assertEquals(-10403, decoded.getCode());
        assertEquals("area limited", decoded.getMessage());
    }

    @Test
    public void acceptsLegacyResultShape() {
        JsonObject body = JsonParser.parseString("{"
                + "\"code\":0,\"message\":\"success\","
                + "\"result\":{\"quality\":80,\"accept_quality\":[80],"
                + "\"dash\":{\"video\":[],\"audio\":[]}}"
                + "}").getAsJsonObject();

        Base2Response<PlayInfoModel> decoded = NetworkManager.decodePgcPlayResponse(body, gson);
        assertNotNull(decoded.getResult());
        assertEquals(80, decoded.getResult().getQuality());
        assertFalse(decoded.getResult().requiresVerification());
    }

    @Test
    public void emptyResultStaysEmpty() {
        JsonObject body = JsonParser.parseString(
                "{\"code\":-10403,\"message\":\"area limited\",\"result\":{}}").getAsJsonObject();
        Base2Response<PlayInfoModel> decoded = NetworkManager.decodePgcPlayResponse(body, gson);
        assertEquals(-10403, decoded.getCode());
        assertNull(decoded.getResult());
    }

    @Test
    public void nullEnvelopeStaysNull() {
        assertNull(NetworkManager.decodePgcPlayResponse(null, gson));
    }
}
