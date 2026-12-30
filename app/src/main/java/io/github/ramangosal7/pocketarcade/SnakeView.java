package io.github.ramangosal7.pocketarcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Draws the 10x10 serpentine Snake & Ladder board with snakes, ladders and
 *  animated player tokens. */
public class SnakeView extends View {

    private static final int[] COLOR_MAIN = {
        0xFFE53935, 0xFF43A047, 0xFFFDD835, 0xFF1E88E5
    };
    private static final int[] COLOR_DARK = {
        0xFFC62828, 0xFF2E7D32, 0xFFF9A825, 0xFF1565C0
    };

    private final SnakeGame game;
    private final int[] colors;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());

    // animation
    private List<float[]> animPts;
    private List<Integer> animSegType; // 0 walk, 1 ladder, 2 snake
    private int animSlot = -1;
    private long animStartMs, animDurMs;
    private int animLastStep = -1, animLastSeg = -1;
    private Runnable animDone;

    private float cell, ox, oy;

    public SnakeView(Context ctx, SnakeGame game, int[] colors) {
        super(ctx);
        this.game = game;
        this.colors = colors;
    }

    public boolean isAnimating() { return animPts != null; }

    private float cxOf(int n) {
        int row = (n - 1) / 10, col = (n - 1) % 10;
        if (row % 2 == 1) col = 9 - col;
        return ox + (col + 0.5f) * cell;
    }

    private float cyOf(int n) {
        int row = (n - 1) / 10;
        return oy + (9 - row + 0.5f) * cell;
    }

    /** Animate current move: walk lastFrom..lastTo, then ladder/snake slide. */
    public void animateMove(int slot, Runnable done) {
        List<float[]> pts = new ArrayList<>();
        List<Integer> types = new ArrayList<>();
        int from = Math.max(game.lastFrom, 1);
        for (int n = from; n <= game.lastTo; n++) {
            pts.add(new float[]{cxOf(n), cyOf(n)});
            types.add(0);
        }
        if (game.lastJumpTo >= 0) {
            pts.add(new float[]{cxOf(game.lastJumpTo), cyOf(game.lastJumpTo)});
            types.add(game.lastJumpIsLadder ? 1 : 2);
        }
        animPts = pts;
        animSegType = types;
        animSlot = slot;
        animDone = done;
        animLastStep = -1;
        animLastSeg = -1;
        animStartMs = System.currentTimeMillis();
        animDurMs = Math.max(400L, (pts.size() - 1) * 110L
                + (game.lastJumpTo >= 0 ? 350 : 0));
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float size = Math.min(getWidth(), getHeight());
        cell = size / 10f;
        ox = (getWidth() - size) / 2f;
        oy = (getHeight() - size) / 2f;

        drawBoard(c);
        drawLadders(c);
        drawSnakes(c);
        drawTokens(c);
        if (animPts != null) drawAnimToken(c);
    }

    // ---------- board ----------

    private void drawBoard(Canvas c) {
        // outer wooden frame
        float pad = cell * 0.18f;
        RectF frame = new RectF(ox - pad, oy - pad,
                ox + 10 * cell + pad, oy + 10 * cell + pad);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF4E342E);
        c.drawRoundRect(frame, cell * 0.25f, cell * 0.25f, paint);
        paint.setColor(0xFF6D4C41);
        c.drawRoundRect(new RectF(frame.left + pad * 0.3f, frame.top + pad * 0.3f,
                frame.right - pad * 0.3f, frame.bottom - pad * 0.3f),
                cell * 0.2f, cell * 0.2f, paint);

        // checkered squares with soft gradient tint
        for (int n = 1; n <= 100; n++) {
            int row = (n - 1) / 10, col = (n - 1) % 10;
            if (row % 2 == 1) col = 9 - col;
            float x = ox + col * cell, y = oy + (9 - row) * cell;
            int light = ((row + col) & 1) == 0 ? 0xFFFFF3E0 : 0xFFDCEDC8;
            int dark = ((row + col) & 1) == 0 ? 0xFFDCEDC8 : 0xFFFFF3E0;
            paint.setShader(new LinearGradient(x, y, x, y + cell, light, dark,
                    Shader.TileMode.CLAMP));
            c.drawRect(x, y, x + cell, y + cell, paint);
            paint.setShader(null);

            if (n == 1) {
                paint.setColor(0xFFEF9A9A);
                c.drawRect(x, y, x + cell, y + cell, paint);
            }
            if (n == 100) {
                paint.setShader(new LinearGradient(x, y, x + cell, y + cell,
                        0xFFFFF176, 0xFFFFB300, Shader.TileMode.CLAMP));
                c.drawRect(x, y, x + cell, y + cell, paint);
                paint.setShader(null);
            }
            // number
            paint.setColor(n == 100 ? 0xFF5D4037 : 0xFF8D6E63);
            paint.setTextSize(cell * 0.2f);
            paint.setTextAlign(Paint.Align.LEFT);
            c.drawText(String.valueOf(n), x + cell * 0.08f,
                    y + cell * 0.26f, paint);
            if (n == 1 || n == 100) {
                paint.setColor(n == 1 ? 0xFFC62828 : 0xFF5D4037);
                paint.setTextSize(cell * 0.14f);
                paint.setTextAlign(Paint.Align.CENTER);
                c.drawText(n == 1 ? "START" : "HOME",
                        x + cell * 0.5f, y + cell * 0.85f, paint);
            }
        }
        // grid lines
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, cell * 0.012f));
        paint.setColor(0x22000000);
        for (int i = 1; i < 10; i++) {
            c.drawLine(ox + i * cell, oy, ox + i * cell, oy + 10 * cell, paint);
            c.drawLine(ox, oy + i * cell, ox + 10 * cell, oy + i * cell, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    // ---------- ladders ----------

    private void drawLadders(Canvas c) {
        for (int[] l : game.ladders()) drawLadder(c, l[0], l[1]);
    }

    private void drawLadder(Canvas c, int from, int to) {
        float x1 = cxOf(from), y1 = cyOf(from), x2 = cxOf(to), y2 = cyOf(to);
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1) return;
        float ux = dx / len, uy = dy / len;
        float px = -uy, py = ux;
        float half = cell * 0.2f;

        // soft shadow pass
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(cell * 0.11f);
        paint.setColor(0x33000000);
        c.drawLine(x1 + px * half + 2, y1 + py * half + 3,
                x2 + px * half + 2, y2 + py * half + 3, paint);
        c.drawLine(x1 - px * half + 2, y1 - py * half + 3,
                x2 - px * half + 2, y2 - py * half + 3, paint);
        // dark outline then golden rails
        paint.setStrokeWidth(cell * 0.095f);
        paint.setColor(0xFF5D4037);
        c.drawLine(x1 + px * half, y1 + py * half, x2 + px * half, y2 + py * half, paint);
        c.drawLine(x1 - px * half, y1 - py * half, x2 - px * half, y2 - py * half, paint);
        paint.setStrokeWidth(cell * 0.055f);
        paint.setColor(0xFFBCAAA4);
        c.drawLine(x1 + px * half, y1 + py * half, x2 + px * half, y2 + py * half, paint);
        c.drawLine(x1 - px * half, y1 - py * half, x2 - px * half, y2 - py * half, paint);

        // rungs
        int rungs = Math.max(2, (int) (len / (cell * 0.5f)));
        paint.setStrokeWidth(cell * 0.07f);
        paint.setColor(0xFF5D4037);
        for (int i = 1; i < rungs; i++) {
            float t = i / (float) rungs;
            float mx = x1 + dx * t, my = y1 + dy * t;
            c.drawLine(mx + px * half, my + py * half, mx - px * half, my - py * half, paint);
        }
        paint.setStrokeWidth(cell * 0.035f);
        paint.setColor(0xFFD7CCC8);
        for (int i = 1; i < rungs; i++) {
            float t = i / (float) rungs;
            float mx = x1 + dx * t, my = y1 + dy * t;
            c.drawLine(mx + px * half, my + py * half, mx - px * half, my - py * half, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    // ---------- snakes ----------

    private void drawSnakes(Canvas c) {
        for (int[] s : game.snakes()) drawSnake(c, s[0], s[1]);
    }

    /** Points along the wavy snake body from head to tail. */
    private List<float[]> snakePts(float x1, float y1, float x2, float y2, float len) {
        float px = -(y2 - y1) / len, py = (x2 - x1) / len;
        List<float[]> pts = new ArrayList<>();
        int waves = Math.max(3, (int) (len / (cell * 0.55f)));
        int steps = waves * 8;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            // taper: wide near head, thin near tail
            float taper = 1f - 0.55f * t;
            float amp = cell * 0.28f * (float) Math.sin(t * Math.PI * 2 * waves / 2f)
                    * (0.4f + 0.6f * taper);
            float mx = x1 + (x2 - x1) * t + px * amp;
            float my = y1 + (y2 - y1) * t + py * amp;
            pts.add(new float[]{mx, my, taper});
        }
        return pts;
    }

    private void drawSnake(Canvas c, int head, int tail) {
        float x1 = cxOf(head), y1 = cyOf(head), x2 = cxOf(tail), y2 = cyOf(tail);
        float len = (float) Math.hypot(x2 - x1, y2 - y1);
        if (len < 1) return;
        List<float[]> pts = snakePts(x1, y1, x2, y2, len);

        // body: dark outline pass then main pass (tapered via segments)
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < pts.size() - 1; i++) {
                float[] a = pts.get(i), b = pts.get(i + 1);
                float w = cell * (pass == 0 ? 0.3f : 0.2f) * a[2];
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, w));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setColor(pass == 0 ? 0xFF1B5E20 : 0xFF43A047);
                c.drawLine(a[0], a[1], b[0], b[1], paint);
            }
        }
        // belly stripe
        paint.setStrokeWidth(cell * 0.06f);
        paint.setColor(0xFFA5D6A7);
        for (int i = 2; i < pts.size() - 1; i += 2) {
            float[] a = pts.get(i), b = pts.get(i + 1);
            c.drawLine(a[0], a[1], b[0], b[1], paint);
        }
        // scale spots
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF2E7D32);
        for (int i = 3; i < pts.size() - 1; i += 4) {
            float[] a = pts.get(i);
            c.drawCircle(a[0], a[1], cell * 0.05f * a[2], paint);
        }

        // head
        float hr = cell * 0.17f;
        paint.setColor(0xFF1B5E20);
        c.drawCircle(x1, y1, hr, paint);
        paint.setColor(0xFF43A047);
        c.drawCircle(x1, y1, hr * 0.8f, paint);
        // eyes
        float dx = (x2 - x1) / len, dy = (y2 - y1) / len;
        float ex = -dy, ey = dx; // perpendicular
        paint.setColor(Color.WHITE);
        c.drawCircle(x1 + ex * hr * 0.4f + dx * hr * 0.2f,
                y1 + ey * hr * 0.4f + dy * hr * 0.2f, hr * 0.28f, paint);
        c.drawCircle(x1 - ex * hr * 0.4f + dx * hr * 0.2f,
                y1 - ey * hr * 0.4f + dy * hr * 0.2f, hr * 0.28f, paint);
        paint.setColor(0xFF212121);
        c.drawCircle(x1 + ex * hr * 0.45f + dx * hr * 0.3f,
                y1 + ey * hr * 0.45f + dy * hr * 0.3f, hr * 0.13f, paint);
        c.drawCircle(x1 - ex * hr * 0.45f + dx * hr * 0.3f,
                y1 - ey * hr * 0.45f + dy * hr * 0.3f, hr * 0.13f, paint);
        // tongue
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, cell * 0.025f));
        paint.setColor(0xFFE53935);
        float tx = x1 + dx * hr * 1.3f, ty = y1 + dy * hr * 1.3f;
        c.drawLine(x1 + dx * hr * 0.8f, y1 + dy * hr * 0.8f, tx, ty, paint);
        c.drawLine(tx, ty, tx + (dx + ex) * hr * 0.3f, ty + (dy + ey) * hr * 0.3f, paint);
        c.drawLine(tx, ty, tx + (dx - ex) * hr * 0.3f, ty + (dy - ey) * hr * 0.3f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    // ---------- tokens ----------

    private void drawTokens(Canvas c) {
        for (int slot = 0; slot < colors.length; slot++) {
            if (animPts != null && slot == animSlot) continue;
            drawTokenAt(c, slot, game.posOf(slot), slot);
        }
    }

    private void drawTokenAt(Canvas c, int slot, int square, int stackIdx) {
        if (square < 1) return; // off board
        float x = cxOf(square), y = cyOf(square);
        // stack offset so overlapping players stay visible
        float off = (stackIdx % 4) * cell * 0.13f;
        float up = (stackIdx / 4) * cell * 0.13f;
        x += off; y -= up;
        float r = cell * 0.26f;

        // glow for the active player
        if (slot == game.getCurrent() && !game.isFinished()) {
            paint.setColor(0x33FFFFFF);
            c.drawCircle(x, y, r * 1.45f, paint);
        }
        paint.setColor(0x55000000);
        c.drawCircle(x + r * 0.1f, y + r * 0.18f, r, paint);
        paint.setColor(COLOR_DARK[colors[slot]]);
        c.drawCircle(x, y, r, paint);
        paint.setColor(COLOR_MAIN[colors[slot]]);
        c.drawCircle(x, y, r * 0.82f, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, r * 0.32f, paint);
        // gloss
        paint.setColor(0x66FFFFFF);
        c.drawCircle(x - r * 0.25f, y - r * 0.3f, r * 0.14f, paint);
    }

    // ---------- animation ----------

    private void drawAnimToken(Canvas c) {
        long el = System.currentTimeMillis() - animStartMs;
        float t = Math.min(1f, el / (float) animDurMs);
        float f = t * (animPts.size() - 1);
        int i = (int) Math.floor(f);
        if (i >= animPts.size() - 1) i = animPts.size() - 2;
        if (i < 0) i = 0;
        float frac = f - i;
        // sound per step / per jump segment
        if (i != animLastStep) {
            animLastStep = i;
            SoundManager.of(getContext()).move();
        }
        int seg = animSegType.get(Math.min(i + 1, animSegType.size() - 1));
        if (frac > 0.05f && seg != animLastSeg) {
            animLastSeg = seg;
            if (seg == 1) SoundManager.of(getContext()).ladder();
            else if (seg == 2) SoundManager.of(getContext()).snake();
        }
        float[] a = animPts.get(i), b = animPts.get(i + 1);
        float e = frac * frac * (3 - 2 * frac); // smoothstep
        float x = a[0] + (b[0] - a[0]) * e, y = a[1] + (b[1] - a[1]) * e;
        float r = cell * 0.3f;

        paint.setColor(0x55000000);
        c.drawCircle(x + r * 0.1f, y + r * 0.18f, r, paint);
        paint.setColor(COLOR_DARK[colors[animSlot]]);
        c.drawCircle(x, y, r, paint);
        paint.setColor(COLOR_MAIN[colors[animSlot]]);
        c.drawCircle(x, y, r * 0.82f, paint);
        paint.setColor(0xFFFFFFFF);
        c.drawCircle(x, y, r * 0.32f, paint);
        paint.setColor(0x66FFFFFF);
        c.drawCircle(x - r * 0.25f, y - r * 0.3f, r * 0.14f, paint);

        if (t >= 1f) {
            Runnable done = animDone;
            animPts = null;
            animDone = null;
            if (done != null) handler.post(done);
        } else {
            postInvalidateOnAnimation();
        }
    }
}