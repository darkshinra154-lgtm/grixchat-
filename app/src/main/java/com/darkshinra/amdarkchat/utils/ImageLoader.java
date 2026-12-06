package com.darkshinra.amdarkchat.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public final class ImageLoader {
    private static volatile ImageLoader instance;
    private final LruCache<String, Bitmap> memoryCache;
    private final File cacheDir;
    private final OkHttpClient httpClient;

    private ImageLoader(Context context) {
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheKb = Math.max(4096, maxKb / 8);
        this.memoryCache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap bitmap) {
                return bitmap.getByteCount() / 1024;
            }
        };
        this.cacheDir = new File(context.getCacheDir(), "img_cache");
        if (!this.cacheDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            this.cacheDir.mkdirs();
        }
        this.httpClient = new OkHttpClient();
    }

    public static ImageLoader getInstance(Context context) {
        if (instance == null) {
            synchronized (ImageLoader.class) {
                if (instance == null) {
                    instance = new ImageLoader(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public void load(final String url, final ImageView target, final int placeholderRes) {
        if (url == null || url.trim().isEmpty()) {
            target.setImageResource(placeholderRes);
            return;
        }
        target.setTag(url);
        Bitmap cached = memoryCache.get(url);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            return;
        }
        target.setImageResource(placeholderRes);

        AppExecutors.getInstance().networkIO().execute(() -> {
            Bitmap bmp = loadFromDisk(url);
            if (bmp == null) {
                bmp = downloadBitmap(url);
                if (bmp != null) {
                    saveToDisk(url, bmp);
                }
            }
            if (bmp != null) {
                memoryCache.put(url, bmp);
                final Bitmap finalBmp = bmp;
                AppExecutors.getInstance().postMain(() -> {
                    Object currentTag = target.getTag();
                    if (url.equals(currentTag)) {
                        target.setImageBitmap(finalBmp);
                    }
                });
            }
        });
    }

    private Bitmap downloadBitmap(String url) {
        Request req = new Request.Builder().url(url).build();
        try (Response resp = httpClient.newCall(req).execute()) {
            if (!resp.isSuccessful() || resp.body() == null) return null;
            try (InputStream is = resp.body().byteStream()) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeStream(is, null, opts);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private Bitmap loadFromDisk(String url) {
        File f = new File(cacheDir, sha256(url) + ".jpg");
        if (!f.exists()) return null;
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    private void saveToDisk(String url, Bitmap bmp) {
        File f = new File(cacheDir, sha256(url) + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(f)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, fos);
        } catch (Exception ignored) {}
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }
}
