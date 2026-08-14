package com.example.carboncalculator;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class EcoScoreView extends View {

    private Paint bgRingPaint, greenArcPaint, blueArcPaint, textPaint, labelPaint;
    private RectF arcRect;
    private int score = 87;

    public EcoScoreView(Context context) { super(context); init(); }
    public EcoScoreView(Context context, AttributeSet attrs) { super(context, attrs); init(); }
    public EcoScoreView(Context context, AttributeSet attrs, int defStyle) { super(context, attrs, defStyle); init(); }

    private void init() {
        bgRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgRingPaint.setStyle(Paint.Style.STROKE);
        bgRingPaint.setColor(Color.parseColor("#F5E6D3"));
        bgRingPaint.setStrokeWidth(14f);

        greenArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        greenArcPaint.setStyle(Paint.Style.STROKE);
        greenArcPaint.setColor(Color.parseColor("#3DAB57"));
        greenArcPaint.setStrokeWidth(14f);
        greenArcPaint.setStrokeCap(Paint.Cap.ROUND);

        blueArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        blueArcPaint.setStyle(Paint.Style.STROKE);
        blueArcPaint.setColor(Color.parseColor("#3B82F6"));
        blueArcPaint.setStrokeWidth(14f);
        blueArcPaint.setStrokeCap(Paint.Cap.ROUND);

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#2D2010"));
        textPaint.setTextSize(52f);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setColor(Color.parseColor("#7C6652"));
        labelPaint.setTextSize(22f);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        arcRect = new RectF();
    }

    public void setScore(int score) {
        this.score = score;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float stroke = 14f;
        float pad = stroke / 2 + 4;
        arcRect.set(pad, pad, w - pad, h - pad);

        // Background ring
        canvas.drawArc(arcRect, -220f, 260f, false, bgRingPaint);

        // Green arc (main score)
        float greenSweep = (score / 100f) * 220f;
        canvas.drawArc(arcRect, -220f, greenSweep, false, greenArcPaint);

        // Blue small arc (top right gap)
        canvas.drawArc(arcRect, -220f + greenSweep + 10f, 20f, false, blueArcPaint);

        // Score number
        float cx = w / 2f, cy = h / 2f;
        canvas.drawText(String.valueOf(score), cx, cy + 18f, textPaint);

        // Label
        canvas.drawText("ECO SCORE", cx, cy + 46f, labelPaint);
    }
}
