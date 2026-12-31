package io.github.ramangosal7.pocketarcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/** A dice face with pips; shuffles briefly then settles on the rolled value. */
public class DiceView extends View {

    private int value = 0; // 0 = blank face before first roll
    private int target = 6;
    private long animUntil = 0;
    private int playerMain = 0xFF26A69A; // teal defaults
    private int playerDark = 0xFF00695C;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Tint border (main) and pips (dark) to the current player. */
    public void setPlayerColor(int main, int dark) {
        if (playerMain == main && playerDark == dark) return;
        playerMain = main;
        playerDark = dark;
        invalidate();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (System.currentTimeMillis() < animUntil) {
                value = 1 + (int) (Math.random() * 6);
                invalidate();
                h.postDelayed(this, 60);
            } else {
                value = target;
                invalidate();
            }
        }
    };

    public DiceView(Context ctx) {
        super(ctx);
    }

    public void rollTo(int v) {
        value = v;
        target = v;
        animUntil = System.currentTimeMillis() + 550;
        h.removeCallbacks(tick);
        h.post(tick);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), ht = getHeight();
        float side = Math.min(w, ht) * 0.9f;
        float x = (w - side) / 2f, y = (ht - side) / 2f;
        float r = side * 0.18f;

        // shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33000000);
        c.drawRoundRect(new RectF(x + 3, y + 4, x + side + 3, y + side + 4), r, r, paint);
        // face
        paint.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(x, y, x + side, y + side), r, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(side * 0.06f);
        paint.setColor(playerMain);
        c.drawRoundRect(new RectF(x, y, x + side, y + side), r, r, paint);
        paint.setStyle(Paint.Style.FILL);

        // pips
        if (value > 0) {
            paint.setColor(playerDark);
            float pr = side * 0.09f;
            float l = x + side * 0.28f, m = x + side * 0.5f, rt = x + side * 0.72f;
            float t = y + side * 0.28f, b = y + side * 0.72f, mm = y + side * 0.5f;
            switch (value) {
                case 1: pip(c, m, mm, pr); break;
                case 2: pip(c, l, t, pr); pip(c, rt, b, pr); break;
                case 3: pip(c, l, t, pr); pip(c, m, mm, pr); pip(c, rt, b, pr); break;
                case 4: pip(c, l, t, pr); pip(c, rt, t, pr); pip(c, l, b, pr); pip(c, rt, b, pr); break;
                case 5: pip(c, l, t, pr); pip(c, rt, t, pr); pip(c, m, mm, pr); pip(c, l, b, pr); pip(c, rt, b, pr); break;
                default: pip(c, l, t, pr); pip(c, rt, t, pr); pip(c, l, mm, pr); pip(c, rt, mm, pr); pip(c, l, b, pr); pip(c, rt, b, pr); break;
            }
        }
    }

    private void pip(Canvas c, float x, float y, float r) {
        c.drawCircle(x, y, r, paint);
    }
}