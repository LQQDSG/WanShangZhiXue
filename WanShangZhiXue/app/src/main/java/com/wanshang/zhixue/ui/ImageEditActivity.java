package com.wanshang.zhixue.ui;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.wanshang.zhixue.R;
import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.util.ImageUtils;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Preview, crop, rotate, retake, and either add another photo ("+ 再拍一张")
 * or immediately send all captured photos to DeepSeek ("开始解答").
 */
public class ImageEditActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_PATH = "image_path";
    public static final String EXTRA_RETURN_ONLY = "return_only";
    public static final String EXTRA_EXISTING_COUNT = "existing_count";
    public static final String RESULT_PROCESSED_PATH = "processed_path";
    public static final String RESULT_PROCESSED_PATHS = "processed_paths";
    public static final String RESULT_ADD_MORE = "add_more";

    private ImageView ivPreview;
    private CropOverlayView cropOverlay;
    private ProgressBar progressImage;
    private TextView tvEditCount;
    private Button btnConfirmSolve;

    private String sourcePath;
    private boolean returnOnly;
    private int existingCount = 0;
    private int extraRotation = 0;
    private Bitmap previewBitmap;
    private AppPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_edit);

        prefs = new AppPreferences(this);
        sourcePath = getIntent().getStringExtra(EXTRA_IMAGE_PATH);
        returnOnly = getIntent().getBooleanExtra(EXTRA_RETURN_ONLY, false);
        existingCount = getIntent().getIntExtra(EXTRA_EXISTING_COUNT, 0);

        ivPreview = findViewById(R.id.ivPreview);
        cropOverlay = findViewById(R.id.cropOverlay);
        progressImage = findViewById(R.id.progressImage);
        tvEditCount = findViewById(R.id.tvEditCount);
        btnConfirmSolve = findViewById(R.id.btnConfirmSolve);

        int currentIdx = existingCount + 1;
        tvEditCount.setText("第 " + currentIdx + " 张 · 拖动蓝框裁剪");
        btnConfirmSolve.setText(returnOnly
                ? "添加(" + currentIdx + "张)"
                : "开始解答(" + currentIdx + "张)");

        findViewById(R.id.btnRetake).setOnClickListener(v -> finish());
        findViewById(R.id.btnRotate).setOnClickListener(v -> rotatePreview());
        findViewById(R.id.btnAddMorePhoto).setOnClickListener(v -> confirmAndProcess(true));
        btnConfirmSolve.setOnClickListener(v -> confirmAndProcess(false));

        if (sourcePath == null || !new File(sourcePath).exists()) {
            Toast.makeText(this, "图片不存在", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        loadPreview();
    }

    private void loadPreview() {
        progressImage.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                Bitmap bmp = ImageUtils.decodeSampledWithExif(sourcePath, 640);
                runOnUiThread(() -> {
                    progressImage.setVisibility(View.GONE);
                    previewBitmap = bmp;
                    ivPreview.setImageBitmap(previewBitmap);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressImage.setVisibility(View.GONE);
                    Toast.makeText(this, "图片加载失败", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }

    private void rotatePreview() {
        if (previewBitmap == null || previewBitmap.isRecycled()) return;
        extraRotation = (extraRotation + 90) % 360;
        Bitmap rotated = ImageUtils.rotateBitmap(previewBitmap, 90);
        if (rotated != previewBitmap) {
            previewBitmap.recycle();
        }
        previewBitmap = rotated;
        ivPreview.setImageBitmap(previewBitmap);
    }

    private void confirmAndProcess(boolean addMore) {
        progressImage.setVisibility(View.VISIBLE);
        RectF imgBounds = getDisplayedImageBounds();
        RectF normalizedCrop = cropOverlay.getNormalizedCropRelativeTo(imgBounds);

        executor.execute(() -> {
            try {
                File outFile = ImageUtils.processCropAndSave(
                        this,
                        sourcePath,
                        extraRotation,
                        normalizedCrop,
                        prefs.getImageMaxDimension(),
                        prefs.getImageJpegQuality()
                );
                ImageUtils.cleanTempImages(this);

                runOnUiThread(() -> {
                    progressImage.setVisibility(View.GONE);
                    Intent res = new Intent();
                    res.putExtra(RESULT_PROCESSED_PATH, outFile.getAbsolutePath());
                    res.putExtra(RESULT_ADD_MORE, addMore);
                    setResult(RESULT_OK, res);
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressImage.setVisibility(View.GONE);
                    Toast.makeText(this, "图片处理失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private RectF getDisplayedImageBounds() {
        Drawable d = ivPreview.getDrawable();
        if (d == null) return new RectF(0, 0, ivPreview.getWidth(), ivPreview.getHeight());
        RectF r = new RectF(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        Matrix m = ivPreview.getImageMatrix();
        m.mapRect(r);
        return r;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        if (previewBitmap != null && !previewBitmap.isRecycled()) {
            previewBitmap.recycle();
        }
        super.onDestroy();
    }
}
