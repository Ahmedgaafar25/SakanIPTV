package com.sakan.iptv;

import android.app.Activity;
import android.content.Intent;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Camera QR scanner for local sync pairing (1.18.0). Camera2 preview + ZXing core decoding of YUV
 * frames; no extra scanning library. Returns the scanned text, or {@code manual=true} when the user
 * chooses manual code entry instead.
 */
public class QrScanActivity extends Activity {
  static final String EXTRA_QR = "qr";
  static final String EXTRA_MANUAL = "manual";

  private TextureView preview;
  private HandlerThread thread;
  private Handler handler;
  private CameraDevice camera;
  private CameraCaptureSession session;
  private ImageReader reader;
  private boolean finished = false;
  private long lastDecode = 0;
  private final MultiFormatReader decoder = new MultiFormatReader();

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
    hints.put(
        DecodeHintType.POSSIBLE_FORMATS,
        Collections.singletonList(com.google.zxing.BarcodeFormat.QR_CODE));
    hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
    decoder.setHints(hints);

    FrameLayout root = new FrameLayout(this);
    preview = new TextureView(this);
    root.addView(
        preview,
        new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    TextView hint = new TextView(this);
    boolean arabic = getSharedPreferences("options", 0).getString("language", "en").equals("ar");
    hint.setText(
        arabic
            ? "وجّه الكاميرا إلى رمز QR الظاهر على الشاشة"
            : "Point the camera at the QR code shown on the TV");
    hint.setTextColor(0xffffffff);
    hint.setTextSize(17);
    hint.setGravity(Gravity.CENTER);
    hint.setBackgroundColor(0x88000000);
    int pad = (int) (16 * getResources().getDisplayMetrics().density);
    hint.setPadding(pad, pad, pad, pad);
    FrameLayout.LayoutParams hintParams =
        new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
    hintParams.gravity = Gravity.TOP;
    root.addView(hint, hintParams);
    Button manual = new Button(this);
    manual.setText(arabic ? "إدخال الكود يدويًا" : "Enter code manually");
    manual.setOnClickListener(
        v -> {
          Intent data = new Intent().putExtra(EXTRA_MANUAL, true);
          setResult(RESULT_OK, data);
          finish();
        });
    FrameLayout.LayoutParams manualParams =
        new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
    manualParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
    manualParams.bottomMargin = pad * 2;
    root.addView(manual, manualParams);
    setContentView(root);
    preview.setSurfaceTextureListener(
        new TextureView.SurfaceTextureListener() {
          @Override
          public void onSurfaceTextureAvailable(SurfaceTexture surface, int w, int h) {
            openCamera();
          }

          @Override
          public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int w, int h) {}

          @Override
          public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            return true;
          }

          @Override
          public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
        });
  }

  private void openCamera() {
    try {
      CameraManager manager = (CameraManager) getSystemService(CAMERA_SERVICE);
      String chosen = null;
      for (String id : manager.getCameraIdList()) {
        Integer facing =
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
        if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
          chosen = id;
          break;
        }
        if (chosen == null) chosen = id;
      }
      if (chosen == null) {
        failToManual();
        return;
      }
      thread = new HandlerThread("sakan-qr-scan");
      thread.start();
      handler = new Handler(thread.getLooper());
      reader = ImageReader.newInstance(1280, 720, ImageFormat.YUV_420_888, 2);
      reader.setOnImageAvailableListener(this::onFrame, handler);
      manager.openCamera(
          chosen,
          new CameraDevice.StateCallback() {
            @Override
            public void onOpened(CameraDevice device) {
              camera = device;
              startPreview();
            }

            @Override
            public void onDisconnected(CameraDevice device) {
              device.close();
            }

            @Override
            public void onError(CameraDevice device, int error) {
              device.close();
              failToManual();
            }
          },
          handler);
    } catch (Exception e) {
      failToManual();
    }
  }

  private void startPreview() {
    try {
      SurfaceTexture texture = preview.getSurfaceTexture();
      texture.setDefaultBufferSize(1280, 720);
      Surface previewSurface = new Surface(texture);
      camera.createCaptureSession(
          Arrays.asList(previewSurface, reader.getSurface()),
          new CameraCaptureSession.StateCallback() {
            @Override
            public void onConfigured(CameraCaptureSession captureSession) {
              session = captureSession;
              try {
                CaptureRequest.Builder builder =
                    camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                builder.addTarget(previewSurface);
                builder.addTarget(reader.getSurface());
                builder.set(
                    CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                session.setRepeatingRequest(builder.build(), null, handler);
              } catch (Exception e) {
                failToManual();
              }
            }

            @Override
            public void onConfigureFailed(CameraCaptureSession captureSession) {
              failToManual();
            }
          },
          handler);
    } catch (Exception e) {
      failToManual();
    }
  }

  private void onFrame(ImageReader source) {
    Image image = null;
    try {
      image = source.acquireLatestImage();
      if (image == null || finished) return;
      long now = System.currentTimeMillis();
      if (now - lastDecode < 120) return;
      lastDecode = now;
      Image.Plane plane = image.getPlanes()[0];
      ByteBuffer buffer = plane.getBuffer();
      int rowStride = plane.getRowStride();
      int width = image.getWidth();
      int height = image.getHeight();
      byte[] data = new byte[buffer.remaining()];
      buffer.get(data);
      PlanarYUVLuminanceSource luminance =
          new PlanarYUVLuminanceSource(data, rowStride, height, 0, 0, width, height, false);
      String text = decode(luminance);
      if (text == null && luminance.isRotateSupported())
        text = decode((PlanarYUVLuminanceSource) luminance.rotateCounterClockwise());
      if (text != null && SyncPairing.parse(text) != null) {
        finished = true;
        String scanned = text;
        runOnUiThread(
            () -> {
              setResult(RESULT_OK, new Intent().putExtra(EXTRA_QR, scanned));
              finish();
            });
      }
    } catch (Exception ignored) {
    } finally {
      if (image != null) image.close();
    }
  }

  private String decode(PlanarYUVLuminanceSource source) {
    try {
      Result result = decoder.decodeWithState(new BinaryBitmap(new HybridBinarizer(source)));
      return result == null ? null : result.getText();
    } catch (Exception e) {
      return null;
    } finally {
      decoder.reset();
    }
  }

  private void failToManual() {
    if (finished) return;
    finished = true;
    runOnUiThread(
        () -> {
          setResult(RESULT_OK, new Intent().putExtra(EXTRA_MANUAL, true));
          finish();
        });
  }

  @Override
  protected void onDestroy() {
    finished = true;
    try {
      if (session != null) session.close();
    } catch (Exception ignored) {
    }
    try {
      if (camera != null) camera.close();
    } catch (Exception ignored) {
    }
    try {
      if (reader != null) reader.close();
    } catch (Exception ignored) {
    }
    if (thread != null) thread.quitSafely();
    super.onDestroy();
  }
}
