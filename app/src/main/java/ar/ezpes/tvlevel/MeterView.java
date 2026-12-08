package ar.ezpes.tvlevel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** A plain level bar for the output mix: filled to RMS, a lighter tick for the peak. */
public class MeterView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float rmsDb = -70f;
    private float peakDb = -70f;

    public MeterView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setLevels(float rms, float peak) {
        rmsDb = rms;
        peakDb = peak;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        paint.setColor(0xFF1B1D21);
        canvas.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, paint);

        float rmsFrac = fraction(rmsDb);
        paint.setColor(0xFF58D7B3);
        canvas.drawRoundRect(0, 0, Math.max(h, w * rmsFrac), h, h / 2f, h / 2f, paint);

        float peakFrac = fraction(peakDb);
        paint.setColor(0xFFF2F6FA);
        float x = w * peakFrac;
        canvas.drawRect(Math.max(0, x - h / 4f), 0, Math.min(w, x + h / 4f), h, paint);
    }

    /** -60 dBFS at the left edge, 0 dBFS at the right, with a curve that reads well on a TV. */
    private static float fraction(float db) {
        float clamped = Math.max(-60f, Math.min(0f, db));
        return (clamped + 60f) / 60f;
    }
}
