package com.xx.blbl.ui.fragment.user;

import android.graphics.Bitmap;
import android.text.TextUtils;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.xx.blbl.model.user.ScanQrModel;
import com.xx.blbl.network.NetResultCallback;
import com.xx.blbl.network.response.BaseResponse;
import java.util.Hashtable;
import kotlin.jvm.internal.Intrinsics;

/**
 * QR-code generation callback for the sign-in page {@link i}.
 *
 * <p>Replaces the R8-merged synthetic {@code androidx.core.view.t(page, 20)}.
 * The shipped branch (recovered from {@code C0217t} case 20) does three
 * things: render the returned URL as a 500x500 QR bitmap, remember the
 * {@code qrcode_key} used by the poll loop, and start that loop. A null
 * payload is an error and writes the response message into the result
 * label. Failure replaces the code with the sad-face drawable and prints the
 * throwable.</p>
 */
public final class SignInQrCallback
        implements NetResultCallback<BaseResponse<ScanQrModel>> {

    /** Side length of the shipped QR bitmap, in pixels. */
    private static final int QR_SIZE = 500;

    private final QrSignInFragment page;

    public SignInQrCallback(QrSignInFragment page) {
        this.page = page;
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onResponse(BaseResponse<ScanQrModel> response) {
        ScanQrModel qr = response != null ? response.getData() : null;
        if (qr == null) {
            setResultText(response != null ? response.getMessage() : null);
            return;
        }
        if (!TextUtils.isEmpty(qr.getUrl())) {
            Bitmap bitmap = encodeQrCode(qr.getUrl());
            if (this.page.qrImageView == null) {
                Intrinsics.throwUninitializedPropertyAccessException("imageView");
                return;
            }
            this.page.qrImageView.setImageBitmap(bitmap);
        }
        this.page.authKey = qr.getQrcode_key();
        QrSignInFragment.schedulePoll(this.page);
    }

    @Override // com.xx.blbl.network.NetResultCallback
    public void onFailure(Throwable th) {
        if (this.page.qrImageView == null) {
            Intrinsics.throwUninitializedPropertyAccessException("imageView");
            return;
        }
        this.page.qrImageView.setImageResource(com.xx.blbl.R.drawable.icon_sad_face);
        setResultText(String.valueOf(th));
    }

    private void setResultText(String text) {
        if (this.page.statusTextView == null) {
            Intrinsics.throwUninitializedPropertyAccessException("textResult");
            return;
        }
        this.page.statusTextView.setText(text);
    }

    /**
     * Encodes {@code url} with ZXing's QR writer, then expands the module
     * matrix to the shipped 500x500 ARGB bitmap (black modules
     * {@code 0xFF000000}, white {@code 0xFFFFFFFF}).
     */
    private static Bitmap encodeQrCode(String url) {
        Hashtable<EncodeHintType, Object> hints = new Hashtable<>();
        hints.put(EncodeHintType.CHARACTER_SET, "utf-8");
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(url, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE, hints);
            int[] pixels = new int[QR_SIZE * QR_SIZE];
            for (int y = 0; y < QR_SIZE; y++) {
                int row = y * QR_SIZE;
                for (int x = 0; x < QR_SIZE; x++) {
                    pixels[row + x] = matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
                }
            }
            Bitmap bitmap = Bitmap.createBitmap(QR_SIZE, QR_SIZE, Bitmap.Config.ARGB_8888);
            bitmap.setPixels(pixels, 0, QR_SIZE, 0, 0, QR_SIZE, QR_SIZE);
            return bitmap;
        } catch (WriterException e) {
            e.printStackTrace();
            return null;
        }
    }
}
