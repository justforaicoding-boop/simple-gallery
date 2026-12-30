package com.mendl.simplegallery;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

public class EditImageView extends View {

    public static final int MODE_NONE = 0;
    public static final int MODE_DRAW = 1;
    public static final int MODE_TEXT = 2;

    private static class Stroke {
        final List<float[]> points = new ArrayList<>();
        final int color;
        final float widthNorm;

        Stroke(int color, float widthNorm) {
            this.color = color;
            this.widthNorm = widthNorm;
        }
    }

    private static class TextItem {
        final String text;
        final int color;
        final float sizeNorm;
        float nx;
        float ny;

        TextItem(String text, int color, float sizeNorm, float nx, float ny) {
            this.text = text;
            this.color = color;
            this.sizeNorm = sizeNorm;
            this.nx = nx;
            this.ny = ny;
        }
    }

    private Bitmap bitmap;
    private final RectF imageRect = new RectF();
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private ColorMatrix colorMatrix = new ColorMatrix();
    private float vignetteStrength = 0f;

    private int touchMode = MODE_NONE;
    private int brushColor = Color.RED;
    private float brushWidthNorm = 0.015f;

    private final List<Stroke> strokes = new ArrayList<>();
    private Stroke currentStroke;

    private final List<TextItem> textItems = new ArrayList<>();
    private TextItem draggingText;

    public EditImageView(Context context) {
        super(context);
        init();
    }

    public EditImageView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public EditImageView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);

        textStrokePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textStrokePaint.setTextAlign(Paint.Align.CENTER);
        textStrokePaint.setStyle(Paint.Style.STROKE);
        textStrokePaint.setColor(Color.BLACK);
    }

    public void setBitmap(Bitmap bitmap) {
        this.bitmap = bitmap;
        computeImageRect();
        invalidate();
    }

    public void setColorMatrix(ColorMatrix matrix) {
        this.colorMatrix = matrix != null ? new ColorMatrix(matrix) : new ColorMatrix();
        bitmapPaint.setColorFilter(new ColorMatrixColorFilter(this.colorMatrix));
        invalidate();
    }

    public void setVignetteStrength(float strength) {
        this.vignetteStrength = Math.max(0f, Math.min(1f, strength));
        invalidate();
    }

    public void setTouchMode(int mode) {
        this.touchMode = mode;
    }

    public void setBrushColor(int color) {
        this.brushColor = color;
    }

    public void setBrushWidthNorm(float widthNorm) {
        this.brushWidthNorm = Math.max(0.004f, Math.min(0.08f, widthNorm));
    }

    public boolean undoStroke() {
        if (!strokes.isEmpty()) {
            strokes.remove(strokes.size() - 1);
            invalidate();
            return true;
        }
        return false;
    }

    public void clearStrokes() {
        strokes.clear();
        invalidate();
    }

    public void addText(String text, int color) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        float offsetY = 0.5f + ((textItems.size() % 5) - 2) * 0.08f;
        textItems.add(new TextItem(text.trim(), color, 0.085f, 0.5f, Math.max(0.15f, Math.min(0.85f, offsetY))));
        invalidate();
    }

    public boolean undoText() {
        if (!textItems.isEmpty()) {
            textItems.remove(textItems.size() - 1);
            invalidate();
            return true;
        }
        return false;
    }

    public void clearText() {
        textItems.clear();
        invalidate();
    }

    public boolean hasOverlays() {
        return !strokes.isEmpty() || !textItems.isEmpty();
    }

    public void clearAllOverlays() {
        strokes.clear();
        textItems.clear();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeImageRect();
    }

    private void computeImageRect() {
        if (bitmap == null || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        float padL = getPaddingLeft();
        float padT = getPaddingTop();
        float padR = getPaddingRight();
        float padB = getPaddingBottom();
        float availW = getWidth() - padL - padR;
        float availH = getHeight() - padT - padB;
        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();
        float scale = Math.min(availW / bw, availH / bh);
        float drawW = bw * scale;
        float drawH = bh * scale;
        float left = padL + (availW - drawW) / 2f;
        float top = padT + (availH - drawH) / 2f;
        imageRect.set(left, top, left + drawW, top + drawH);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) {
            return;
        }
        if (imageRect.isEmpty()) {
            computeImageRect();
        }
        renderToCanvas(canvas, imageRect);
    }

    private void renderToCanvas(Canvas canvas, RectF rect) {
        canvas.drawBitmap(bitmap, null, rect, bitmapPaint);

        if (vignetteStrength > 0.01f) {
            float cx = rect.centerX();
            float cy = rect.centerY();
            float radius = Math.max(rect.width(), rect.height()) * 0.65f;
            int alpha = Math.round(vignetteStrength * 200f);
            RadialGradient grad = new RadialGradient(
                    cx, cy, radius,
                    new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)},
                    new float[]{0f, 0.45f, 1f},
                    Shader.TileMode.CLAMP
            );
            vignettePaint.setShader(grad);
            canvas.save();
            canvas.clipRect(rect);
            canvas.drawRect(rect, vignettePaint);
            canvas.restore();
        }

        float minDim = Math.min(rect.width(), rect.height());

        for (Stroke stroke : strokes) {
            if (stroke.points.isEmpty()) {
                continue;
            }
            strokePaint.setColor(stroke.color);
            strokePaint.setStrokeWidth(Math.max(2f, stroke.widthNorm * minDim));
            Path path = new Path();
            float[] first = stroke.points.get(0);
            path.moveTo(rect.left + first[0] * rect.width(), rect.top + first[1] * rect.height());
            if (stroke.points.size() == 1) {
                path.lineTo(rect.left + first[0] * rect.width() + 0.1f, rect.top + first[1] * rect.height());
            } else {
                for (int i = 1; i < stroke.points.size(); i++) {
                    float[] pt = stroke.points.get(i);
                    path.lineTo(rect.left + pt[0] * rect.width(), rect.top + pt[1] * rect.height());
                }
            }
            canvas.save();
            canvas.clipRect(rect);
            canvas.drawPath(path, strokePaint);
            canvas.restore();
        }

        for (TextItem item : textItems) {
            float x = rect.left + item.nx * rect.width();
            float y = rect.top + item.ny * rect.height();
            float textSize = Math.max(18f, item.sizeNorm * minDim);
            textPaint.setTextSize(textSize);
            textPaint.setColor(item.color);
            textStrokePaint.setTextSize(textSize);
            textStrokePaint.setStrokeWidth(Math.max(2f, textSize * 0.12f));
            textStrokePaint.setColor(item.color == Color.BLACK ? Color.WHITE : Color.BLACK);
            canvas.save();
            canvas.clipRect(rect);
            canvas.drawText(item.text, x, y, textStrokePaint);
            canvas.drawText(item.text, x, y, textPaint);
            canvas.restore();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (bitmap == null || imageRect.isEmpty()) {
            return super.onTouchEvent(event);
        }
        if (touchMode == MODE_NONE) {
            return false;
        }

        float x = event.getX();
        float y = event.getY();
        float nx = Math.max(0f, Math.min(1f, (x - imageRect.left) / imageRect.width()));
        float ny = Math.max(0f, Math.min(1f, (y - imageRect.top) / imageRect.height()));

        if (touchMode == MODE_DRAW) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    if (!imageRect.contains(x, y)) {
                        return false;
                    }
                    currentStroke = new Stroke(brushColor, brushWidthNorm);
                    currentStroke.points.add(new float[]{nx, ny});
                    strokes.add(currentStroke);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (currentStroke != null) {
                        currentStroke.points.add(new float[]{nx, ny});
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    currentStroke = null;
                    return true;
            }
        } else if (touchMode == MODE_TEXT && !textItems.isEmpty()) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    draggingText = findClosestText(nx, ny);
                    if (draggingText != null) {
                        draggingText.nx = nx;
                        draggingText.ny = ny;
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (draggingText != null) {
                        draggingText.nx = nx;
                        draggingText.ny = ny;
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    draggingText = null;
                    return true;
            }
        }
        return super.onTouchEvent(event);
    }

    private TextItem findClosestText(float nx, float ny) {
        TextItem best = textItems.get(textItems.size() - 1);
        float bestDist = Float.MAX_VALUE;
        for (TextItem item : textItems) {
            float dx = item.nx - nx;
            float dy = item.ny - ny;
            float d = dx * dx + dy * dy;
            if (d < bestDist) {
                bestDist = d;
                best = item;
            }
        }
        return best;
    }

    public Bitmap exportBitmap() {
        if (bitmap == null) {
            return null;
        }
        Bitmap out = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        RectF fullRect = new RectF(0, 0, out.getWidth(), out.getHeight());
        renderToCanvas(canvas, fullRect);
        return out;
    }
}
