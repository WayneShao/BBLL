import com.google.gson.Gson;
import com.xx.blbl.network.response.Base2Response;
import com.xx.blbl.network.response.BaseBaseResponse;
import com.xx.blbl.network.response.BaseResponse;
import com.xx.blbl.network.response.ChatRoomWrapper;
import com.xx.blbl.network.response.FollowingResponse;
import com.xx.blbl.network.response.GetBiliTicketWrapper;
import com.xx.blbl.network.response.GetTimeLineWrapper;
import com.xx.blbl.network.response.GetVideoByChannelWrapper;
import com.xx.blbl.network.response.HotWordWrapper;
import com.xx.blbl.network.response.SubtitleResponse;
import com.xx.blbl.network.response.VideoShotResponse;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Offline contract check for the 12 non-null setters that the shipped Kotlin code
 * guarded with {@code Intrinsics.checkNotNullParameter(str, "<set-?>")}.
 *
 * <p>For every guarded setter this asserts: a non-null argument is stored by identity,
 * a null argument raises NullPointerException reporting the original parameter name,
 * and the rejected null leaves the previous value untouched.
 */
public final class ResponseContractCheck {
    private static int checks;

    public static void main(String[] args) throws Exception {
        guarded(BaseResponse.class, "setMessage", "getMessage");
        guarded(Base2Response.class, "setMessage", "getMessage");
        guarded(BaseBaseResponse.class, "setMessage", "getMessage");
        guarded(ChatRoomWrapper.class, "setGroup", "getGroup");
        guarded(ChatRoomWrapper.class, "setToken", "getToken");
        guarded(FollowingResponse.class, "setButton_statement", "getButton_statement");
        guarded(GetBiliTicketWrapper.class, "setTicket", "getTicket");
        guarded(GetTimeLineWrapper.class, "setMessage", "getMessage");
        guarded(GetVideoByChannelWrapper.class, "setOffset", "getOffset");
        guarded(HotWordWrapper.class, "setMessage", "getMessage");
        guarded(SubtitleResponse.class, "setBackground_color", "getBackground_color");
        guarded(SubtitleResponse.class, "setFont_color", "getFont_color");

        gsonMapping();

        System.out.println("OK " + checks + " checks, 12 guarded setters");
    }

    private static void guarded(Class<?> type, String setterName, String getterName) throws Exception {
        Object target = type.getDeclaredConstructor().newInstance();
        Method setter = type.getMethod(setterName, String.class);
        Method getter = type.getMethod(getterName);

        String label = type.getSimpleName() + "." + setterName;

        // Normal success: the exact argument object comes back out of the getter.
        String value = new String("value-" + type.getSimpleName());
        setter.invoke(target, value);
        Object stored = getter.invoke(target);
        if (stored != value) {
            throw new AssertionError(label + ": getter did not return the stored argument by identity");
        }
        if (!value.equals(stored)) {
            throw new AssertionError(label + ": stored value changed");
        }
        checks++;

        // Null contract: NPE, naming the original Kotlin parameter.
        try {
            setter.invoke(target, new Object[] {null});
            throw new AssertionError(label + ": null was accepted");
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (!(cause instanceof NullPointerException)) {
                throw new AssertionError(label + ": null raised " + cause);
            }
            String message = String.valueOf(cause.getMessage());
            if (!message.contains("<set-?>")) {
                throw new AssertionError(label + ": NPE message lost the parameter name: " + message);
            }
        }
        checks++;

        // Rejected null must not overwrite the previous value.
        if (getter.invoke(target) != value) {
            throw new AssertionError(label + ": value changed after a rejected null");
        }
        checks++;
    }

    private static void gsonMapping() {
        Gson gson = new Gson();

        BaseResponse<?> response = gson.fromJson("{\"code\":0,\"message\":\"ok\",\"data\":null}", BaseResponse.class);
        eq(0, response.getCode(), "BaseResponse.code");
        eq("ok", response.getMessage(), "BaseResponse.message");

        SubtitleResponse subtitle = gson.fromJson(
                "{\"font_size\":0.4,\"font_color\":\"#fff\",\"background_alpha\":0.5,"
                        + "\"background_color\":\"#000\",\"body\":[]}",
                SubtitleResponse.class);
        eq(0.4d, subtitle.getFont_size(), "SubtitleResponse.font_size");
        eq("#fff", subtitle.getFont_color(), "SubtitleResponse.font_color");
        eq(0.5d, subtitle.getBackground_alpha(), "SubtitleResponse.background_alpha");
        eq("#000", subtitle.getBackground_color(), "SubtitleResponse.background_color");
        if (subtitle.getBody() == null || subtitle.getBody().size() != 0) {
            throw new AssertionError("SubtitleResponse.body was not mapped");
        }
        checks++;

        VideoShotResponse shot = gson.fromJson(
                "{\"pvdata\":\"//i0.hdslb.com/bfs/videoshot/1.bin\",\"img_x_len\":10,"
                        + "\"img_y_len\":10,\"img_x_size\":160,\"img_y_size\":90,"
                        + "\"image\":[\"//i0.hdslb.com/bfs/videoshot/1.jpg\"],"
                        + "\"index\":[0,0,8]}",
                VideoShotResponse.class);
        eq("//i0.hdslb.com/bfs/videoshot/1.bin", shot.getPvdata(), "VideoShotResponse.pvdata");
        eq(10, shot.getImg_x_len(), "VideoShotResponse.img_x_len");
        eq(10, shot.getImg_y_len(), "VideoShotResponse.img_y_len");
        eq(160, shot.getImg_x_size(), "VideoShotResponse.img_x_size");
        eq(90, shot.getImg_y_size(), "VideoShotResponse.img_y_size");
        eq("//i0.hdslb.com/bfs/videoshot/1.jpg", shot.getImage().get(0), "VideoShotResponse.image");
        eq(3, shot.getIndex().size(), "VideoShotResponse.index");
        checks++;
    }

    private static void eq(Object expected, Object actual, String what) {
        if (!expected.equals(actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
