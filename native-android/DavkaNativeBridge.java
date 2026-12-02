package com.davkatravel.admin;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class DavkaNativeBridge {
    private final Activity activity;

    public DavkaNativeBridge(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public void saveImage(final String src, final String fileName) {
        if (src == null || src.isEmpty()) {
            showToast("Gambar tidak ditemukan");
            return;
        }

        showToast("Menyimpan ke Galeri...");

        new Thread(() -> {
            try {
                byte[] imageBytes;
                String mimeType = "image/jpeg";
                String safeName = (fileName != null && !fileName.trim().isEmpty())
                        ? fileName.replaceAll("[^a-zA-Z0-9._-]", "_")
                        : ("Davka_Ticket_" + System.currentTimeMillis() + ".jpg");

                if (src.startsWith("data:")) {
                    int commaIdx = src.indexOf(',');
                    if (commaIdx == -1) throw new IllegalArgumentException("Format gambar tidak valid");
                    String header = src.substring(0, commaIdx);
                    if (header.contains("image/png")) {
                        mimeType = "image/png";
                        if (!safeName.toLowerCase().endsWith(".png")) safeName += ".png";
                    } else {
                        if (!safeName.toLowerCase().endsWith(".jpg") && !safeName.toLowerCase().endsWith(".jpeg")) {
                            safeName += ".jpg";
                        }
                    }
                    String base64Part = src.substring(commaIdx + 1);
                    imageBytes = Base64.decode(base64Part, Base64.DEFAULT);
                } else if (src.startsWith("http://") || src.startsWith("https://")) {
                    URL url = new URL(src);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    conn.connect();
                    String contentType = conn.getContentType();
                    if (contentType != null && contentType.contains("png")) {
                        mimeType = "image/png";
                    }
                    try (InputStream is = conn.getInputStream();
                         ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
                        byte[] buf = new byte[8192];
                        int len;
                        while ((len = is.read(buf)) != -1) {
                            baos.write(buf, 0, len);
                        }
                        imageBytes = baos.toByteArray();
                    } finally {
                        conn.disconnect();
                    }
                    if (!safeName.toLowerCase().endsWith(".jpg") && !safeName.toLowerCase().endsWith(".jpeg") && !safeName.toLowerCase().endsWith(".png")) {
                        safeName += mimeType.equals("image/png") ? ".png" : ".jpg";
                    }
                } else {
                    throw new IllegalArgumentException("Sumber gambar tidak didukung");
                }

                saveBytesToGallery(imageBytes, safeName, mimeType);
                showToast("Tersimpan di Galeri (Pictures/DavkaTravel)");
            } catch (Exception e) {
                e.printStackTrace();
                showToast("Gagal menyimpan: " + e.getMessage());
            }
        }).start();
    }

    private void saveBytesToGallery(byte[] bytes, String fileName, String mimeType) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = activity.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, mimeType);
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/DavkaTravel");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("Gagal membuat file di MediaStore");

            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new Exception("Gagal menulis file gambar");
                out.write(bytes);
                out.flush();
            }

            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "DavkaTravel");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new Exception("Gagal membuat folder DavkaTravel");
            }
            File outFile = new File(dir, fileName);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(bytes);
                fos.flush();
            }
            MediaScannerConnection.scanFile(activity, new String[]{outFile.getAbsolutePath()}, new String[]{mimeType}, null);
        }
    }

    private void showToast(final String message) {
        activity.runOnUiThread(() -> Toast.makeText(activity, message, Toast.LENGTH_SHORT).show());
    }
}
