package com.example.falling;

import android.content.SharedPreferences;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.io.InputStream;
import java.util.Random;

public class FallingService extends WallpaperService {
    @Override public Engine onCreateEngine() { return new FallingEngine(); }

    private static class Particle { float x, y, scale, angle, spin, phase; int color; }

    private class FallingEngine extends Engine
            implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Random random = new Random();
        private final Particle[] items = new Particle[250];
        private final Path leaf = new Path();
        private final Runnable frame = this::draw;
        private SharedPreferences prefs;
        private Bitmap photo;
        private int width = 1, height = 1;
        private boolean visible;

        @Override public void onCreate(SurfaceHolder h) {
            super.onCreate(h);
            prefs = getSharedPreferences("s", MODE_PRIVATE);
            prefs.registerOnSharedPreferenceChangeListener(this);
            leaf.moveTo(0, -1);
            leaf.quadTo(0.9f, -0.3f, 0, 1);
            leaf.quadTo(-0.9f, -0.3f, 0, -1);
        }

        @Override public void onSurfaceChanged(SurfaceHolder h, int f, int w, int ht) {
            width = w; height = ht;
            for (int i = 0; i < items.length; i++) {
                items[i] = new Particle();
                reset(items[i]);
                items[i].y = random.nextFloat() * ht;
            }
            loadPhoto();
        }

        private void reset(Particle p) {
            p.x = random.nextFloat() * width;
            p.y = -80;
            p.scale = 0.5f + random.nextFloat();
            p.angle = random.nextFloat() * 360;
            p.spin = random.nextFloat() * 4 - 2;
            p.phase = random.nextFloat() * 6.28f;
            p.color = random.nextInt(4);
        }

        private void loadPhoto() {
            photo = null;
            String s = prefs.getString("photo", null);
            if (s == null) return;
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(Uri.parse(s))) {
                    BitmapFactory.decodeStream(in, null, o);
                }
                o.inSampleSize = 1;
                while (o.outWidth / (o.inSampleSize * 2) >= width
                        && o.outHeight / (o.inSampleSize * 2) >= height) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                try (InputStream in = getContentResolver().openInputStream(Uri.parse(s))) {
                    photo = BitmapFactory.decodeStream(in, null, o);
                }
            } catch (Exception e) {
                photo = null;
            }
        }

        private void draw() {
            handler.removeCallbacks(frame);
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) render(c);
            } finally {
                if (c != null) holder.unlockCanvasAndPost(c);
            }
            if (visible) handler.postDelayed(frame, 33);
        }

        private void render(Canvas c) {
            c.drawColor(Color.rgb(24, 36, 64));
            if (photo != null) {
                float k = Math.max((float) width / photo.getWidth(), (float) height / photo.getHeight());
                float w = photo.getWidth() * k, h = photo.getHeight() * k;
                paint.setColor(Color.WHITE);
                c.drawBitmap(photo, null,
                        new RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), paint);
            }
            int type = prefs.getInt("type", 0);
            int count = Math.min(prefs.getInt("count", 80), items.length);
            float speed = prefs.getInt("speed", 5);
            float size = prefs.getInt("size", 14);
            int[] leaves = {0xFFD9822B, 0xFFB5452B, 0xFFE0B23C, 0xFF8A9A3B};
            int[] flowers = {0xFFFFB7C5, 0xFFFFFFFF, 0xFFE98BC0, 0xFFC7A6F2};

            for (int i = 0; i < count; i++) {
                Particle p = items[i];
                p.phase += 0.04f;
                p.angle += p.spin;
                p.y += speed * p.scale * (type == 0 ? 0.6f : 0.8f);
                p.x += (float) Math.sin(p.phase) * (type == 0 ? 1f : 2.5f);
                if (p.y > height + 80) reset(p);
                float r = size * p.scale;

                c.save();
                c.translate(p.x, p.y);
                c.rotate(p.angle);
                if (type == 0) {
                    paint.setColor(0xDDFFFFFF);
                    c.drawCircle(0, 0, r * 0.45f, paint);
                } else if (type == 1) {
                    paint.setColor(leaves[p.color]);
                    c.scale(r, r);
                    c.drawPath(leaf, paint);
                } else {
                    paint.setColor(flowers[p.color]);
                    for (int k = 0; k < 5; k++) {
                        c.drawCircle(0, -r * 0.55f, r * 0.42f, paint);
                        c.rotate(72);
                    }
                    paint.setColor(0xFFFFD54F);
                    c.drawCircle(0, 0, r * 0.3f, paint);
                }
                c.restore();
            }
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if ("photo".equals(key)) loadPhoto();
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            handler.removeCallbacks(frame);
            if (v) draw();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder h) {
            visible = false;
            handler.removeCallbacks(frame);
        }

        @Override public void onDestroy() {
            handler.removeCallbacks(frame);
            prefs.unregisterOnSharedPreferenceChangeListener(this);
            super.onDestroy();
        }
    }
}
