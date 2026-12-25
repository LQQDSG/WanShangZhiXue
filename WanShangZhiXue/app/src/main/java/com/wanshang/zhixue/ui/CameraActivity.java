package com.wanshang.zhixue.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.util.ImageUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Watch camera viewfinder supporting multi-photo capture for long exam/English passages:
 * - Primary: Camera2 API with continuous auto-focus
 * - Automatic Fallback: Legacy Camera1 API for low-end watch chipsets
 * - Supports capturing multiple photos sequentially before sending to DeepSeek
 * - Strict camera release on onPause/onDestroy to save watch battery
 */
public class CameraActivity extends AppCompatActivity {

    public static final String EXTRA_RETURN_ONLY = "return_only";
    public static final String EXTRA_COLLECTED_PATHS = "collected_paths";
    private static final int REQ_CAMERA_PERM = 101;
    private static final int REQ_GALLERY_PERM = 102;
    private static final int REQ_PICK_GALLERY = 103;
    private static final int REQ_EDIT_IMAGE = 104;
    private static final int MAX_PHOTOS_PER_QUESTION = 20;

    private TextureView texturePreview;
    private TextView tvCameraHint;
    private TextView btnCamFinishMulti;
    private AppPreferences prefs;
    private boolean returnOnly = false;
    private boolean isCapturing = false;
    private final ArrayList<String> collectedPaths = new ArrayList<>();

    // Camera2 fields
    private boolean useLegacyCamera1 = false;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private CaptureRequest.Builder previewRequestBuilder;
    private ImageReader imageReader;
    private HandlerThread bgThread;
    private Handler bgHandler;
    private String selectedCameraId;

    // Legacy Camera1 fallback
    @SuppressWarnings("deprecation")
    private Camera legacyCamera;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera);

        prefs = new AppPreferences(this);
        returnOnly = getIntent().getBooleanExtra(EXTRA_RETURN_ONLY, false);
        ArrayList<String> incoming = getIntent().getStringArrayListExtra(EXTRA_COLLECTED_PATHS);
        if (incoming != null) {
            collectedPaths.addAll(incoming);
        }

        texturePreview = findViewById(R.id.texturePreview);
        tvCameraHint = findViewById(R.id.tvCameraHint);
        btnCamFinishMulti = findViewById(R.id.btnCamFinishMulti);
        ImageButton btnShutter = findViewById(R.id.btnShutter);

        findViewById(R.id.btnCamBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnPickGallery).setOnClickListener(v -> requestGalleryPick());
        findViewById(R.id.btnFocus).setOnClickListener(v -> triggerAutoFocus());
        btnShutter.setOnClickListener(v -> takePicture());
        btnCamFinishMulti.setOnClickListener(v -> finishWithCollectedPhotos());

        updateMultiPhotoHeader();
        texturePreview.setSurfaceTextureListener(surfaceTextureListener);

        if (!prefs.hasUploadConsent()) {
            showPrivacyDialog();
        }
    }

    private void updateMultiPhotoHeader() {
        if (collectedPaths.isEmpty()) {
            tvCameraHint.setText(useLegacyCamera1 ? "兼容模式 · 对准题目拍照" : "对准题目点击拍照");
            btnCamFinishMulti.setVisibility(View.GONE);
        } else {
            tvCameraHint.setText("已拍 " + collectedPaths.size() + " 张 · 续拍下一段");
            btnCamFinishMulti.setText(returnOnly
                    ? "完成(" + collectedPaths.size() + ")"
                    : "解答(" + collectedPaths.size() + ")");
            btnCamFinishMulti.setVisibility(View.VISIBLE);
        }
    }

    private void finishWithCollectedPhotos() {
        if (collectedPaths.isEmpty()) return;
        if (returnOnly) {
            Intent res = new Intent();
            res.putStringArrayListExtra(ImageEditActivity.RESULT_PROCESSED_PATHS, collectedPaths);
            setResult(RESULT_OK, res);
            finish();
        } else {
            Intent chat = new Intent(this, ChatActivity.class);
            chat.putStringArrayListExtra(ChatActivity.EXTRA_INITIAL_IMAGES, collectedPaths);
            startActivity(chat);
            finish();
        }
    }

    private void showPrivacyDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.privacy_upload_title)
                .setMessage(R.string.privacy_upload_msg)
                .setCancelable(false)
                .setPositiveButton("同意并继续", (d, w) -> prefs.setUploadConsent(true))
                .setNegativeButton("取消", (d, w) -> finish())
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateMultiPhotoHeader();
        startBackgroundThread();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
        } else if (texturePreview.isAvailable()) {
            openCamera();
        }
    }

    @Override
    protected void onPause() {
        closeCamera();
        stopBackgroundThread();
        super.onPause();
    }

    private final TextureView.SurfaceTextureListener surfaceTextureListener =
            new TextureView.SurfaceTextureListener() {
                @Override
                public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int w, int h) {
                    if (ContextCompat.checkSelfPermission(CameraActivity.this, Manifest.permission.CAMERA)
                            == PackageManager.PERMISSION_GRANTED) {
                        openCamera();
                    }
                }

                @Override
                public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int w, int h) {}

                @Override
                public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                    closeCamera();
                    return true;
                }

                @Override
                public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {}
            };

    private void startBackgroundThread() {
        bgThread = new HandlerThread("WatchCameraBg");
        bgThread.start();
        bgHandler = new Handler(bgThread.getLooper());
    }

    private void stopBackgroundThread() {
        if (bgThread != null) {
            bgThread.quitSafely();
            try {
                bgThread.join(500);
            } catch (InterruptedException ignored) {
            }
            bgThread = null;
            bgHandler = null;
        }
    }

    private void openCamera() {
        if (useLegacyCamera1) {
            openLegacyCamera1();
            return;
        }
        try {
            CameraManager manager = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (manager == null) {
                fallbackToLegacyCamera1();
                return;
            }
            String[] ids = manager.getCameraIdList();
            if (ids.length == 0) {
                Toast.makeText(this, "未检测到可用摄像头，可点击相册选图", Toast.LENGTH_SHORT).show();
                return;
            }
            selectedCameraId = ids[0];
            for (String id : ids) {
                CameraCharacteristics cc = manager.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    selectedCameraId = id;
                    break;
                }
            }

            CameraCharacteristics chars = manager.getCameraCharacteristics(selectedCameraId);
            StreamConfigurationMap map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size captureSize = chooseOptimalSize(map);

            imageReader = ImageReader.newInstance(
                    captureSize.getWidth(), captureSize.getHeight(), ImageFormat.JPEG, 2);
            imageReader.setOnImageAvailableListener(reader -> {
                Image img = null;
                try {
                    img = reader.acquireLatestImage();
                    if (img == null) return;
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    byte[] bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    saveCapturedBytesAndEdit(bytes);
                } catch (Exception e) {
                    runOnUiThread(() -> Toast.makeText(this, "保存照片失败", Toast.LENGTH_SHORT).show());
                } finally {
                    isCapturing = false;
                    if (img != null) img.close();
                }
            }, bgHandler);

            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            manager.openCamera(selectedCameraId, camera2StateCallback, bgHandler);
        } catch (Exception e) {
            fallbackToLegacyCamera1();
        }
    }

    private Size chooseOptimalSize(StreamConfigurationMap map) {
        if (map == null) return new Size(1280, 960);
        Size[] sizes = map.getOutputSizes(ImageFormat.JPEG);
        if (sizes == null || sizes.length == 0) return new Size(1280, 960);
        Size best = sizes[0];
        for (Size s : sizes) {
            int maxDim = Math.max(s.getWidth(), s.getHeight());
            int bestMax = Math.max(best.getWidth(), best.getHeight());
            if (maxDim <= 2048 && maxDim > bestMax) {
                best = s;
            }
        }
        return best;
    }

    private final CameraDevice.StateCallback camera2StateCallback = new CameraDevice.StateCallback() {
        @Override
        public void onOpened(@NonNull CameraDevice camera) {
            cameraDevice = camera;
            createCamera2PreviewSession();
        }

        @Override
        public void onDisconnected(@NonNull CameraDevice camera) {
            camera.close();
            cameraDevice = null;
        }

        @Override
        public void onError(@NonNull CameraDevice camera, int error) {
            camera.close();
            cameraDevice = null;
            runOnUiThread(() -> fallbackToLegacyCamera1());
        }
    };

    private void createCamera2PreviewSession() {
        try {
            SurfaceTexture texture = texturePreview.getSurfaceTexture();
            if (texture == null || cameraDevice == null || imageReader == null) return;
            texture.setDefaultBufferSize(640, 480);
            Surface previewSurface = new Surface(texture);

            previewRequestBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewRequestBuilder.addTarget(previewSurface);
            previewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);

            cameraDevice.createCaptureSession(
                    Arrays.asList(previewSurface, imageReader.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(@NonNull CameraCaptureSession session) {
                            if (cameraDevice == null) return;
                            captureSession = session;
                            try {
                                captureSession.setRepeatingRequest(
                                        previewRequestBuilder.build(), null, bgHandler);
                            } catch (CameraAccessException e) {
                                fallbackToLegacyCamera1();
                            }
                        }

                        @Override
                        public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                            runOnUiThread(() -> fallbackToLegacyCamera1());
                        }
                    }, bgHandler);
        } catch (Exception e) {
            fallbackToLegacyCamera1();
        }
    }

    private void fallbackToLegacyCamera1() {
        closeCamera();
        useLegacyCamera1 = true;
        openLegacyCamera1();
    }

    @SuppressWarnings("deprecation")
    private void openLegacyCamera1() {
        try {
            legacyCamera = Camera.open();
            if (legacyCamera == null && Camera.getNumberOfCameras() > 0) {
                legacyCamera = Camera.open(0);
            }
            if (legacyCamera == null) {
                runOnUiThread(() -> Toast.makeText(this, "无法打开摄像头，请使用相册选图", Toast.LENGTH_SHORT).show());
                return;
            }
            Camera.Parameters params = legacyCamera.getParameters();
            List<String> focusModes = params.getSupportedFocusModes();
            if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            } else if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            }
            legacyCamera.setParameters(params);
            legacyCamera.setDisplayOrientation(90);
            SurfaceTexture st = texturePreview.getSurfaceTexture();
            if (st != null) {
                legacyCamera.setPreviewTexture(st);
                legacyCamera.startPreview();
            }
            runOnUiThread(this::updateMultiPhotoHeader);
        } catch (Exception e) {
            runOnUiThread(() -> Toast.makeText(this, "摄像头启动失败，可改用相册选图", Toast.LENGTH_SHORT).show());
        }
    }

    @SuppressWarnings("deprecation")
    private void triggerAutoFocus() {
        if (useLegacyCamera1 && legacyCamera != null) {
            try {
                legacyCamera.autoFocus((success, cam) ->
                        runOnUiThread(() -> Toast.makeText(this,
                                success ? "对焦成功" : "已尝试对焦", Toast.LENGTH_SHORT).show()));
            } catch (Exception ignored) {
            }
            return;
        }
        if (captureSession != null && previewRequestBuilder != null) {
            try {
                previewRequestBuilder.set(CaptureRequest.CONTROL_AF_TRIGGER,
                        CameraMetadata.CONTROL_AF_TRIGGER_START);
                captureSession.capture(previewRequestBuilder.build(), null, bgHandler);
                previewRequestBuilder.set(CaptureRequest.CONTROL_AF_TRIGGER,
                        CameraMetadata.CONTROL_AF_TRIGGER_IDLE);
                Toast.makeText(this, "正在对焦…", Toast.LENGTH_SHORT).show();
            } catch (Exception ignored) {
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void takePicture() {
        if (collectedPaths.size() >= MAX_PHOTOS_PER_QUESTION) {
            Toast.makeText(this, "单题最多支持 " + MAX_PHOTOS_PER_QUESTION + " 张，请点击右上角解答", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isCapturing) return;
        isCapturing = true;

        if (useLegacyCamera1) {
            if (legacyCamera == null) {
                isCapturing = false;
                return;
            }
            try {
                legacyCamera.takePicture(null, null, (data, camera) -> {
                    isCapturing = false;
                    saveCapturedBytesAndEdit(data);
                });
            } catch (Exception e) {
                isCapturing = false;
                Toast.makeText(this, "拍照失败，请重试", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if (cameraDevice == null || captureSession == null || imageReader == null) {
            isCapturing = false;
            Toast.makeText(this, "摄像头尚未就绪", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            CaptureRequest.Builder captureBuilder =
                    cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            captureBuilder.addTarget(imageReader.getSurface());
            captureBuilder.set(CaptureRequest.CONTROL_AF_MODE,
                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            captureBuilder.set(CaptureRequest.JPEG_QUALITY, (byte) 92);
            captureSession.capture(captureBuilder.build(), null, bgHandler);
        } catch (Exception e) {
            isCapturing = false;
            Toast.makeText(this, "拍摄失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveCapturedBytesAndEdit(byte[] bytes) {
        try {
            File file = ImageUtils.createTempImageFile(this);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(bytes);
            }
            runOnUiThread(() -> launchImageEdit(file.getAbsolutePath()));
        } catch (Exception e) {
            runOnUiThread(() -> Toast.makeText(this, "写入临时照片失败", Toast.LENGTH_SHORT).show());
        }
    }

    private void launchImageEdit(String path) {
        Intent intent = new Intent(this, ImageEditActivity.class);
        intent.putExtra(ImageEditActivity.EXTRA_IMAGE_PATH, path);
        intent.putExtra(ImageEditActivity.EXTRA_RETURN_ONLY, returnOnly);
        intent.putExtra(ImageEditActivity.EXTRA_EXISTING_COUNT, collectedPaths.size());
        startActivityForResult(intent, REQ_EDIT_IMAGE);
    }

    private void requestGalleryPick() {
        if (collectedPaths.size() >= MAX_PHOTOS_PER_QUESTION) {
            Toast.makeText(this, "单题最多支持 " + MAX_PHOTOS_PER_QUESTION + " 张", Toast.LENGTH_SHORT).show();
            return;
        }
        String perm = (Build.VERSION.SDK_INT >= 33)
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{perm}, REQ_GALLERY_PERM);
        } else {
            openGallery();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        startActivityForResult(Intent.createChooser(intent, "选择题目图片"), REQ_PICK_GALLERY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_GALLERY && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    File f = ImageUtils.copyUriToTempFile(this, uri);
                    launchImageEdit(f.getAbsolutePath());
                } catch (Exception e) {
                    Toast.makeText(this, "读取相册图片失败", Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == REQ_EDIT_IMAGE && resultCode == RESULT_OK && data != null) {
            String processed = data.getStringExtra(ImageEditActivity.RESULT_PROCESSED_PATH);
            boolean addMore = data.getBooleanExtra(ImageEditActivity.RESULT_ADD_MORE, false);
            if (processed != null && new File(processed).exists()) {
                collectedPaths.add(processed);
            }
            if (addMore) {
                updateMultiPhotoHeader();
                Toast.makeText(this, "已保存第 " + collectedPaths.size() + " 张，请继续拍摄", Toast.LENGTH_SHORT).show();
            } else {
                finishWithCollectedPhotos();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (texturePreview.isAvailable()) openCamera();
            } else {
                Toast.makeText(this, "未授予摄像头权限，可点击相册选取图片", Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQ_GALLERY_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openGallery();
            } else {
                Toast.makeText(this, "未授予相册读取权限", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void closeCamera() {
        try {
            if (captureSession != null) {
                captureSession.close();
                captureSession = null;
            }
            if (cameraDevice != null) {
                cameraDevice.close();
                cameraDevice = null;
            }
            if (imageReader != null) {
                imageReader.close();
                imageReader = null;
            }
            if (legacyCamera != null) {
                legacyCamera.stopPreview();
                legacyCamera.release();
                legacyCamera = null;
            }
        } catch (Exception ignored) {
        }
    }
}
