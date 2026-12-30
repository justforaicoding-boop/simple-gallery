package com.mendl.simplegallery;

import android.content.ContentValues;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EditPhotoActivity extends AppCompatActivity {

    private static final int ADJ_BRIGHTNESS = 0;
    private static final int ADJ_CONTRAST = 1;
    private static final int ADJ_SATURATION = 2;
    private static final int ADJ_WARMTH = 3;
    private static final int ADJ_VIGNETTE = 4;

    private static final int FILTER_NONE = 0;
    private static final int FILTER_BW = 1;
    private static final int FILTER_SEPIA = 2;
    private static final int FILTER_WARM = 3;
    private static final int FILTER_COOL = 4;
    private static final int FILTER_VINTAGE = 5;
    private static final int FILTER_DRAMATIC = 6;
    private static final int FILTER_INVERT = 7;

    private static final int MAX_DIM = 1600;

    private EditImageView editImageView;
    private TextView tvAdjustLabel;
    private SeekBar seekAdjust;

    private View panelAdjust, panelFilter, panelRotate, panelCrop, panelDraw, panelText;
    private Button tabAdjust, tabFilter, tabRotate, tabCrop, tabDraw, tabText;
    private Button btnAdjBrightness, btnAdjContrast, btnAdjSaturation, btnAdjWarmth, btnAdjVignette;
    private Button[] filterButtons;

    private Bitmap originalBitmap;
    private Bitmap workingBitmap;

    private int activeAdjust = ADJ_BRIGHTNESS;
    private int activeFilter = FILTER_NONE;

    private int brightness = 0;    // -100 .. 100
    private int contrast = 100;    // 50 .. 200
    private int saturation = 100;  // 0 .. 200
    private int warmth = 0;        // -50 .. 50
    private int vignette = 0;      // 0 .. 100

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean updatingSeek = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_photo);

        editImageView = findViewById(R.id.editImageView);
        tvAdjustLabel = findViewById(R.id.tvAdjustLabel);
        seekAdjust = findViewById(R.id.seekAdjust);

        panelAdjust = findViewById(R.id.panelAdjust);
        panelFilter = findViewById(R.id.panelFilter);
        panelRotate = findViewById(R.id.panelRotate);
        panelCrop = findViewById(R.id.panelCrop);
        panelDraw = findViewById(R.id.panelDraw);
        panelText = findViewById(R.id.panelText);

        tabAdjust = findViewById(R.id.tabAdjust);
        tabFilter = findViewById(R.id.tabFilter);
        tabRotate = findViewById(R.id.tabRotate);
        tabCrop = findViewById(R.id.tabCrop);
        tabDraw = findViewById(R.id.tabDraw);
        tabText = findViewById(R.id.tabText);

        btnAdjBrightness = findViewById(R.id.btnAdjBrightness);
        btnAdjContrast = findViewById(R.id.btnAdjContrast);
        btnAdjSaturation = findViewById(R.id.btnAdjSaturation);
        btnAdjWarmth = findViewById(R.id.btnAdjWarmth);
        btnAdjVignette = findViewById(R.id.btnAdjVignette);

        filterButtons = new Button[]{
                findViewById(R.id.btnFilterNone),
                findViewById(R.id.btnFilterBW),
                findViewById(R.id.btnFilterSepia),
                findViewById(R.id.btnFilterWarm),
                findViewById(R.id.btnFilterCool),
                findViewById(R.id.btnFilterVintage),
                findViewById(R.id.btnFilterDramatic),
                findViewById(R.id.btnFilterInvert)
        };

        setupTopBar();
        setupTabs();
        setupAdjustPanel();
        setupFilterPanel();
        setupRotatePanel();
        setupCropPanel();
        setupDrawPanel();
        setupTextPanel();

        String uriString = getIntent().getStringExtra(FullImageActivity.EXTRA_URI);
        if (uriString != null) {
            loadBitmap(Uri.parse(uriString));
        } else {
            Toast.makeText(this, "No image selected", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void loadBitmap(Uri uri) {
        executor.execute(() -> {
            try (InputStream boundsStream = getContentResolver().openInputStream(uri)) {
                BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
                boundsOpts.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(boundsStream, null, boundsOpts);

                int sample = 1;
                while ((boundsOpts.outWidth / sample) > MAX_DIM || (boundsOpts.outHeight / sample) > MAX_DIM) {
                    sample *= 2;
                }

                try (InputStream decodeStream = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
                    decodeOpts.inSampleSize = sample;
                    Bitmap decoded = BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
                    if (decoded == null) {
                        runOnUiThread(() -> {
                            Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show();
                            finish();
                        });
                        return;
                    }
                    runOnUiThread(() -> {
                        originalBitmap = decoded;
                        workingBitmap = decoded.copy(Bitmap.Config.ARGB_8888, false);
                        editImageView.setBitmap(workingBitmap);
                        applyColorAndFilter();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Error loading photo", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }

    private void setupTopBar() {
        findViewById(R.id.btnCancel).setOnClickListener(v -> finish());
        findViewById(R.id.btnReset).setOnClickListener(v -> resetAll());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveEditedPhoto());
    }

    private void setupTabs() {
        tabAdjust.setOnClickListener(v -> selectTab(0));
        tabFilter.setOnClickListener(v -> selectTab(1));
        tabRotate.setOnClickListener(v -> selectTab(2));
        tabCrop.setOnClickListener(v -> selectTab(3));
        tabDraw.setOnClickListener(v -> selectTab(4));
        tabText.setOnClickListener(v -> selectTab(5));
        selectTab(0);
    }

    private void selectTab(int index) {
        panelAdjust.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        panelFilter.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        panelRotate.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        panelCrop.setVisibility(index == 3 ? View.VISIBLE : View.GONE);
        panelDraw.setVisibility(index == 4 ? View.VISIBLE : View.GONE);
        panelText.setVisibility(index == 5 ? View.VISIBLE : View.GONE);

        Button[] tabs = new Button[]{tabAdjust, tabFilter, tabRotate, tabCrop, tabDraw, tabText};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setBackgroundTintList(ColorStateList.valueOf(
                    i == index ? Color.parseColor("#2E7D32") : Color.parseColor("#222226")
            ));
        }

        if (index == 4) {
            editImageView.setTouchMode(EditImageView.MODE_DRAW);
        } else if (index == 5) {
            editImageView.setTouchMode(EditImageView.MODE_TEXT);
        } else {
            editImageView.setTouchMode(EditImageView.MODE_NONE);
        }
    }

    private void setupAdjustPanel() {
        btnAdjBrightness.setOnClickListener(v -> selectAdjust(ADJ_BRIGHTNESS));
        btnAdjContrast.setOnClickListener(v -> selectAdjust(ADJ_CONTRAST));
        btnAdjSaturation.setOnClickListener(v -> selectAdjust(ADJ_SATURATION));
        btnAdjWarmth.setOnClickListener(v -> selectAdjust(ADJ_WARMTH));
        btnAdjVignette.setOnClickListener(v -> selectAdjust(ADJ_VIGNETTE));

        seekAdjust.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (updatingSeek) {
                    return;
                }
                switch (activeAdjust) {
                    case ADJ_BRIGHTNESS:
                        brightness = progress - 100;
                        tvAdjustLabel.setText("Brightness: " + brightness);
                        break;
                    case ADJ_CONTRAST:
                        contrast = progress + 50;
                        tvAdjustLabel.setText("Contrast: " + contrast + "%");
                        break;
                    case ADJ_SATURATION:
                        saturation = progress;
                        tvAdjustLabel.setText("Saturation: " + saturation + "%");
                        break;
                    case ADJ_WARMTH:
                        warmth = progress - 50;
                        tvAdjustLabel.setText("Warmth: " + warmth);
                        break;
                    case ADJ_VIGNETTE:
                        vignette = progress;
                        tvAdjustLabel.setText("Vignette: " + vignette + "%");
                        break;
                }
                applyColorAndFilter();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        selectAdjust(ADJ_BRIGHTNESS);
    }

    private void selectAdjust(int type) {
        activeAdjust = type;
        Button[] btns = new Button[]{btnAdjBrightness, btnAdjContrast, btnAdjSaturation, btnAdjWarmth, btnAdjVignette};
        for (int i = 0; i < btns.length; i++) {
            btns[i].setBackgroundTintList(ColorStateList.valueOf(
                    i == type ? Color.parseColor("#37474F") : Color.parseColor("#2B2B30")
            ));
        }

        updatingSeek = true;
        switch (type) {
            case ADJ_BRIGHTNESS:
                seekAdjust.setMax(200);
                seekAdjust.setProgress(brightness + 100);
                tvAdjustLabel.setText("Brightness: " + brightness);
                break;
            case ADJ_CONTRAST:
                seekAdjust.setMax(150);
                seekAdjust.setProgress(contrast - 50);
                tvAdjustLabel.setText("Contrast: " + contrast + "%");
                break;
            case ADJ_SATURATION:
                seekAdjust.setMax(200);
                seekAdjust.setProgress(saturation);
                tvAdjustLabel.setText("Saturation: " + saturation + "%");
                break;
            case ADJ_WARMTH:
                seekAdjust.setMax(100);
                seekAdjust.setProgress(warmth + 50);
                tvAdjustLabel.setText("Warmth: " + warmth);
                break;
            case ADJ_VIGNETTE:
                seekAdjust.setMax(100);
                seekAdjust.setProgress(vignette);
                tvAdjustLabel.setText("Vignette: " + vignette + "%");
                break;
        }
        updatingSeek = false;
    }

    private void setupFilterPanel() {
        for (int i = 0; i < filterButtons.length; i++) {
            final int filterIdx = i;
            filterButtons[i].setOnClickListener(v -> {
                activeFilter = filterIdx;
                updateFilterButtonColors();
                applyColorAndFilter();
            });
        }
        updateFilterButtonColors();
    }

    private void updateFilterButtonColors() {
        for (int i = 0; i < filterButtons.length; i++) {
            filterButtons[i].setBackgroundTintList(ColorStateList.valueOf(
                    i == activeFilter ? Color.parseColor("#37474F") : Color.parseColor("#2B2B30")
            ));
        }
    }

    private void setupRotatePanel() {
        findViewById(R.id.btnRotateLeft).setOnClickListener(v -> transformBitmap(-90f, 1f, 1f));
        findViewById(R.id.btnRotateRight).setOnClickListener(v -> transformBitmap(90f, 1f, 1f));
        findViewById(R.id.btnFlipH).setOnClickListener(v -> transformBitmap(0f, -1f, 1f));
        findViewById(R.id.btnFlipV).setOnClickListener(v -> transformBitmap(0f, 1f, -1f));
    }

    private void transformBitmap(float degrees, float scaleX, float scaleY) {
        if (workingBitmap == null) {
            return;
        }
        if (editImageView.hasOverlays()) {
            editImageView.clearAllOverlays();
            Toast.makeText(this, "Drawings/text cleared on transform", Toast.LENGTH_SHORT).show();
        }
        Matrix m = new Matrix();
        if (degrees != 0f) {
            m.postRotate(degrees);
        }
        if (scaleX != 1f || scaleY != 1f) {
            m.postScale(scaleX, scaleY);
        }
        workingBitmap = Bitmap.createBitmap(
                workingBitmap, 0, 0, workingBitmap.getWidth(), workingBitmap.getHeight(), m, true
        );
        editImageView.setBitmap(workingBitmap);
    }

    private void setupCropPanel() {
        findViewById(R.id.btnCropSquare).setOnClickListener(v -> cropToAspect(1f, 1f));
        findViewById(R.id.btnCrop4x3).setOnClickListener(v -> cropToAspect(4f, 3f));
        findViewById(R.id.btnCrop3x4).setOnClickListener(v -> cropToAspect(3f, 4f));
        findViewById(R.id.btnCrop16x9).setOnClickListener(v -> cropToAspect(16f, 9f));
        findViewById(R.id.btnCrop9x16).setOnClickListener(v -> cropToAspect(9f, 16f));
        findViewById(R.id.btnCropTrim).setOnClickListener(v -> trimEdges(0.10f));
    }

    private void cropToAspect(float ratioW, float ratioH) {
        if (workingBitmap == null) {
            return;
        }
        int w = workingBitmap.getWidth();
        int h = workingBitmap.getHeight();
        float targetRatio = ratioW / ratioH;
        float currentRatio = (float) w / h;

        int cropW = w;
        int cropH = h;
        if (currentRatio > targetRatio) {
            cropW = Math.round(h * targetRatio);
        } else {
            cropH = Math.round(w / targetRatio);
        }
        if (cropW < 10 || cropH < 10) {
            return;
        }
        if (editImageView.hasOverlays()) {
            editImageView.clearAllOverlays();
            Toast.makeText(this, "Drawings/text cleared on crop", Toast.LENGTH_SHORT).show();
        }
        int x = (w - cropW) / 2;
        int y = (h - cropH) / 2;
        workingBitmap = Bitmap.createBitmap(workingBitmap, x, y, cropW, cropH);
        editImageView.setBitmap(workingBitmap);
    }

    private void trimEdges(float percent) {
        if (workingBitmap == null) {
            return;
        }
        int w = workingBitmap.getWidth();
        int h = workingBitmap.getHeight();
        int dx = Math.round(w * percent * 0.5f);
        int dy = Math.round(h * percent * 0.5f);
        int cropW = w - dx * 2;
        int cropH = h - dy * 2;
        if (cropW < 20 || cropH < 20) {
            Toast.makeText(this, "Photo too small to trim further", Toast.LENGTH_SHORT).show();
            return;
        }
        if (editImageView.hasOverlays()) {
            editImageView.clearAllOverlays();
            Toast.makeText(this, "Drawings/text cleared on crop", Toast.LENGTH_SHORT).show();
        }
        workingBitmap = Bitmap.createBitmap(workingBitmap, dx, dy, cropW, cropH);
        editImageView.setBitmap(workingBitmap);
    }

    private void setupDrawPanel() {
        SeekBar seekBrush = findViewById(R.id.seekBrushSize);
        seekBrush.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float norm = 0.005f + (progress / 40f) * 0.055f;
                editImageView.setBrushWidthNorm(norm);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        findViewById(R.id.btnUndoStroke).setOnClickListener(v -> editImageView.undoStroke());
        findViewById(R.id.btnClearDraw).setOnClickListener(v -> editImageView.clearStrokes());

        findViewById(R.id.btnColorRed).setOnClickListener(v -> editImageView.setBrushColor(Color.parseColor("#E53935")));
        findViewById(R.id.btnColorYellow).setOnClickListener(v -> editImageView.setBrushColor(Color.parseColor("#FDD835")));
        findViewById(R.id.btnColorGreen).setOnClickListener(v -> editImageView.setBrushColor(Color.parseColor("#43A047")));
        findViewById(R.id.btnColorBlue).setOnClickListener(v -> editImageView.setBrushColor(Color.parseColor("#1E88E5")));
        findViewById(R.id.btnColorWhite).setOnClickListener(v -> editImageView.setBrushColor(Color.WHITE));
        findViewById(R.id.btnColorBlack).setOnClickListener(v -> editImageView.setBrushColor(Color.BLACK));
    }

    private void setupTextPanel() {
        findViewById(R.id.btnAddText).setOnClickListener(v -> showAddTextDialog());
        findViewById(R.id.btnUndoText).setOnClickListener(v -> editImageView.undoText());
        findViewById(R.id.btnClearText).setOnClickListener(v -> editImageView.clearText());
    }

    private void showAddTextDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);

        final EditText input = new EditText(this);
        input.setHint("Type text to add...");
        layout.addView(input);

        final String[] colorNames = {"White", "Yellow", "Red", "Blue", "Green", "Black"};
        final int[] colorValues = {
                Color.WHITE,
                Color.parseColor("#FDD835"),
                Color.parseColor("#E53935"),
                Color.parseColor("#1E88E5"),
                Color.parseColor("#43A047"),
                Color.BLACK
        };
        final int[] chosen = {0};

        new AlertDialog.Builder(this)
                .setTitle("Add Text")
                .setView(layout)
                .setSingleChoiceItems(colorNames, 0, (d, which) -> chosen[0] = which)
                .setPositiveButton("Add", (d, w) -> {
                    String txt = input.getText().toString().trim();
                    if (!txt.isEmpty()) {
                        editImageView.addText(txt, colorValues[chosen[0]]);
                        Toast.makeText(this, "Drag text on the photo to move it", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyColorAndFilter() {
        ColorMatrix combined = new ColorMatrix();

        // Filter preset first
        switch (activeFilter) {
            case FILTER_BW:
                ColorMatrix bw = new ColorMatrix();
                bw.setSaturation(0f);
                combined.postConcat(bw);
                break;
            case FILTER_SEPIA:
                ColorMatrix sepia = new ColorMatrix(new float[]{
                        0.393f, 0.769f, 0.189f, 0, 0,
                        0.349f, 0.686f, 0.168f, 0, 0,
                        0.272f, 0.534f, 0.131f, 0, 0,
                        0,      0,      0,      1, 0
                });
                combined.postConcat(sepia);
                break;
            case FILTER_WARM:
                combined.postConcat(new ColorMatrix(new float[]{
                        1.15f, 0,     0,     0, 12,
                        0,     1.03f, 0,     0, 4,
                        0,     0,     0.85f, 0, -10,
                        0,     0,     0,     1, 0
                }));
                break;
            case FILTER_COOL:
                combined.postConcat(new ColorMatrix(new float[]{
                        0.88f, 0,     0,     0, -8,
                        0,     1.02f, 0,     0, 4,
                        0,     0,     1.18f, 0, 14,
                        0,     0,     0,     1, 0
                }));
                break;
            case FILTER_VINTAGE:
                ColorMatrix vintSat = new ColorMatrix();
                vintSat.setSaturation(0.65f);
                combined.postConcat(vintSat);
                combined.postConcat(new ColorMatrix(new float[]{
                        1.05f, 0,     0,     0, 16,
                        0,     0.98f, 0,     0, 10,
                        0,     0,     0.88f, 0, -4,
                        0,     0,     0,     1, 0
                }));
                break;
            case FILTER_DRAMATIC:
                ColorMatrix dramSat = new ColorMatrix();
                dramSat.setSaturation(1.25f);
                combined.postConcat(dramSat);
                combined.postConcat(new ColorMatrix(new float[]{
                        1.35f, 0,     0,     0, -40,
                        0,     1.35f, 0,     0, -40,
                        0,     0,     1.35f, 0, -40,
                        0,     0,     0,     1, 0
                }));
                break;
            case FILTER_INVERT:
                combined.postConcat(new ColorMatrix(new float[]{
                        -1, 0,  0,  0, 255,
                        0,  -1, 0,  0, 255,
                        0,  0,  -1, 0, 255,
                        0,  0,  0,  1, 0
                }));
                break;
            default:
                break;
        }

        // Saturation
        ColorMatrix satMatrix = new ColorMatrix();
        satMatrix.setSaturation(saturation / 100f);
        combined.postConcat(satMatrix);

        // Contrast & Brightness
        float c = contrast / 100f;
        float t = (1f - c) * 128f + brightness * 1.4f;
        combined.postConcat(new ColorMatrix(new float[]{
                c, 0, 0, 0, t,
                0, c, 0, 0, t,
                0, 0, c, 0, t,
                0, 0, 0, 1, 0
        }));

        // Warmth
        if (warmth != 0) {
            float w = warmth * 0.9f;
            combined.postConcat(new ColorMatrix(new float[]{
                    1, 0, 0, 0, w,
                    0, 1, 0, 0, w * 0.2f,
                    0, 0, 1, 0, -w,
                    0, 0, 0, 1, 0
            }));
        }

        editImageView.setColorMatrix(combined);
        editImageView.setVignetteStrength(vignette / 100f);
    }

    private void resetAll() {
        if (originalBitmap != null) {
            workingBitmap = originalBitmap.copy(Bitmap.Config.ARGB_8888, false);
            editImageView.setBitmap(workingBitmap);
        }
        brightness = 0;
        contrast = 100;
        saturation = 100;
        warmth = 0;
        vignette = 0;
        activeFilter = FILTER_NONE;
        updateFilterButtonColors();
        selectAdjust(activeAdjust);
        editImageView.clearAllOverlays();
        applyColorAndFilter();
        Toast.makeText(this, "Reset to original", Toast.LENGTH_SHORT).show();
    }

    private void saveEditedPhoto() {
        final Bitmap exported = editImageView.exportBitmap();
        if (exported == null) {
            Toast.makeText(this, "Nothing to save", Toast.LENGTH_SHORT).show();
            return;
        }
        findViewById(R.id.btnSave).setEnabled(false);

        executor.execute(() -> {
            String filename = "SimpleGallery_" + System.currentTimeMillis() + ".jpg";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SimpleGallery");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }

            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            boolean ok = false;
            if (uri != null) {
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out != null) {
                        ok = exported.compress(Bitmap.CompressFormat.JPEG, 92, out);
                    }
                } catch (Exception ignored) {
                    ok = false;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues done = new ContentValues();
                    done.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, done, null, null);
                }
            }

            final boolean saved = ok;
            runOnUiThread(() -> {
                findViewById(R.id.btnSave).setEnabled(true);
                if (saved) {
                    Toast.makeText(this, "Saved to Pictures/SimpleGallery", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, "Failed to save photo", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
