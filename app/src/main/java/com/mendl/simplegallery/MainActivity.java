package com.mendl.simplegallery;

import android.Manifest;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_MEDIA_PERMISSION = 1001;
    private RecyclerView recyclerView;
    private TextView emptyView;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private List<Uri> lastPhotos = new ArrayList<>();
    private boolean hasLoadedOnce = false;
    private boolean observerRegistered = false;

    private final ContentObserver mediaObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            if (hasMediaPermission()) {
                loadPhotos();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Simple Gallery");
        }

        recyclerView = findViewById(R.id.recyclerView);
        emptyView = findViewById(R.id.emptyView);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 3));

        if (!hasMediaPermission()) {
            requestMediaPermission();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasMediaPermission()) {
            registerMediaObserver();
            loadPhotos();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterMediaObserver();
    }

    private void registerMediaObserver() {
        if (!observerRegistered) {
            getContentResolver().registerContentObserver(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    true,
                    mediaObserver
            );
            observerRegistered = true;
        }
    }

    private void unregisterMediaObserver() {
        if (observerRegistered) {
            getContentResolver().unregisterContentObserver(mediaObserver);
            observerRegistered = false;
        }
    }

    private boolean hasMediaPermission() {
        String perm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestMediaPermission() {
        String perm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        ActivityCompat.requestPermissions(this, new String[]{perm}, REQUEST_MEDIA_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MEDIA_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                registerMediaObserver();
                loadPhotos();
            } else {
                emptyView.setText("Permission needed to show photos.");
                emptyView.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Photo permission denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void loadPhotos() {
        executor.execute(() -> {
            List<Uri> photos = new ArrayList<>();
            String[] projection = new String[]{MediaStore.Images.Media._ID};
            String sortOrder = MediaStore.Images.Media.DATE_ADDED + " DESC";

            try (Cursor cursor = getContentResolver().query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    null,
                    null,
                    sortOrder
            )) {
                if (cursor != null) {
                    int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                    while (cursor.moveToNext()) {
                        long id = cursor.getLong(idColumn);
                        Uri uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                        photos.add(uri);
                    }
                }
            } catch (Exception ignored) {
            }

            runOnUiThread(() -> {
                if (hasLoadedOnce && photos.equals(lastPhotos)) {
                    return;
                }
                hasLoadedOnce = true;
                lastPhotos = new ArrayList<>(photos);
                if (photos.isEmpty()) {
                    emptyView.setText("No photos found on this device yet.");
                    emptyView.setVisibility(View.VISIBLE);
                    recyclerView.setVisibility(View.GONE);
                } else {
                    emptyView.setVisibility(View.GONE);
                    recyclerView.setVisibility(View.VISIBLE);
                    recyclerView.setAdapter(new PhotoAdapter(this, photos));
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterMediaObserver();
        executor.shutdownNow();
    }
}
