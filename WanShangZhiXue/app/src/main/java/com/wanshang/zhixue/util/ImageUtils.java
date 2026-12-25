package com.wanshang.zhixue.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.net.Uri;
import android.util.Base64;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Memory-safe image utilities for low-RAM Android 9 smartwatches:
 * - Subsampled decoding to prevent OOM
 * - EXIF orientation auto-correction
 * - Cropping & 90-degree rotation
 * - Smart JPEG compression preserving small text & math formula clarity
 * - Automatic temporary file cleanup
 */
public final class ImageUtils {

    private ImageUtils() {}

    public static File getTempImageDir(Context context) {
        File dir = new File(context.getCacheDir(), "temp_images");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File getSavedImageDir(Context context) {
        File dir = new File(context.getFilesDir(), "saved_images");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    public static File createTempImageFile(Context context) {
        return new File(getTempImageDir(context), "cam_" + System.currentTimeMillis() + ".jpg");
    }

    public static File copyUriToTempFile(Context context, Uri uri) throws IOException {
        File out = createTempImageFile(context);
        try (InputStream is = context.getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(out)) {
            if (is == null) {
                throw new IOException("无法读取所选图片");
            }
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) > 0) {
                fos.write(buf, 0, len);
            }
        }
        return out;
    }

    public static Bitmap decodeSampledWithExif(String path, int maxSide) throws IOException {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);

        int inSampleSize = 1;
        int longest = Math.max(opts.outWidth, opts.outHeight);
        while (longest / inSampleSize > maxSide * 2) {
            inSampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = inSampleSize;
        decodeOpts.inPreferredConfig = Bitmap.Config.RGB_565; // Half memory vs ARGB_8888
        Bitmap bmp = BitmapFactory.decodeFile(path, decodeOpts);
        if (bmp == null) {
            throw new IOException("图片解码失败");
        }

        int rotation = readExifRotation(path);
        if (rotation != 0) {
            Bitmap rotated = rotateBitmap(bmp, rotation);
            if (rotated != bmp) {
                bmp.recycle();
            }
            bmp = rotated;
        }
        return bmp;
    }

    public static int readExifRotation(String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException e) {
            return 0;
        }
    }

    public static Bitmap rotateBitmap(Bitmap src, int degrees) {
        if (degrees % 360 == 0) {
            return src;
        }
        Matrix m = new Matrix();
        m.postRotate(degrees);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
    }

    /**
     * Crops using normalized coordinates [0..1], resizes to maxDimension keeping aspect ratio,
     * and saves a sharp JPEG suitable for DeepSeek Vision / OCR.
     */
    public static File processCropAndSave(Context context,
                                          String sourcePath,
                                          int extraRotation,
                                          RectF normalizedCrop,
                                          int maxDimension,
                                          int jpegQuality) throws IOException {
        Bitmap bmp = decodeSampledWithExif(sourcePath, maxDimension);
        try {
            if (extraRotation % 360 != 0) {
                Bitmap rotated = rotateBitmap(bmp, extraRotation);
                if (rotated != bmp) bmp.recycle();
                bmp = rotated;
            }

            if (normalizedCrop != null) {
                int x = Math.max(0, Math.round(normalizedCrop.left * bmp.getWidth()));
                int y = Math.max(0, Math.round(normalizedCrop.top * bmp.getHeight()));
                int w = Math.min(bmp.getWidth() - x, Math.round(normalizedCrop.width() * bmp.getWidth()));
                int h = Math.min(bmp.getHeight() - y, Math.round(normalizedCrop.height() * bmp.getHeight()));
                if (w > 20 && h > 20) {
                    Bitmap cropped = Bitmap.createBitmap(bmp, x, y, w, h);
                    if (cropped != bmp) bmp.recycle();
                    bmp = cropped;
                }
            }

            // Resize down if still larger than maxDimension
            int longest = Math.max(bmp.getWidth(), bmp.getHeight());
            if (longest > maxDimension) {
                float scale = (float) maxDimension / longest;
                int newW = Math.max(1, Math.round(bmp.getWidth() * scale));
                int newH = Math.max(1, Math.round(bmp.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(bmp, newW, newH, true);
                if (scaled != bmp) bmp.recycle();
                bmp = scaled;
            }

            File outFile = new File(getSavedImageDir(context), "q_" + System.currentTimeMillis() + ".jpg");
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, fos);
            }
            return outFile;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }

    public static String fileToBase64(File file) {
        if (file == null || !file.exists()) {
            return null;
        }
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) > 0) {
                bos.write(buf, 0, len);
            }
            return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
        } catch (IOException e) {
            return null;
        }
    }

    public static long cleanTempImages(Context context) {
        File dir = getTempImageDir(context);
        long freedBytes = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                freedBytes += f.length();
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
        return freedBytes;
    }
}
