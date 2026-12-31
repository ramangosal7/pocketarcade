package io.github.ramangosal7.pocketarcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Custom view that draws the 15x15 Ludo board and handles token taps. */
public class LudoView extends View {

    public interface TokenTapListener {
        void onTokenTap(int tokenIndex);
    }

    private static final int[] COLOR_MAIN = {
        0xFF1E88E5, // blue
        0xFFE53935, // red
        0xFF43A047, // green
        0xFFFDD835  // yellow
    };
    private static final int[] COLOR_DARK = {
        0xFF0D47A1, 0xFFB71C1C, 0xFF1B5E20, 0xFFF9A825
    };

    private final Game game;
    private final int[] colors;      // board colors in play, per player slot
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private TokenTapListener listener;

    // Screen rects of currently drawn tokens for hit testing.
    private final List<RectF> tokenRects = new ArrayList<>();
    private final List<int[]> tokenOwners = new ArrayList<>(); // [player, token]

    private float cell;   // size of one grid cell in px
    private float ox, oy; // board origin

    // --- move animation state ---
    private List<float[]> animPts;
    private int animSlot = -1, animToken = -1;
    private long animStartMs, animDurMs;
    private Runnable animDone;
    private int lastStep = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // --- capture pop effects: {x, y, startMs, color} ---
    private final List<Object[]> effects = new ArrayList<>();

    public void addCaptureEffect(int col, int row, int color) {
        effects.add(new Object[]{gx(col) + cell / 2f, gy(row) + cell / 2f,
                System.currentTimeMillis(), color});
        SoundManager.of(getContext()).capture();
        postInvalidateOnAnimation();
    }

    public boolean isAnimating() { return animPts != null; }

    /** Animate a token walking from `fromRel` to `toRel`; runs `done` at end. */
    public void animateMove(int slot, int token, int fromRel, int toRel, Runnable done) {
        List<float[]> pts = new ArrayList<>();
        if (fromRel == Game.IN_YARD) {
            int[] ys = Game.YARD_SPOTS[colors[slot]][token];
            pts.add(new float[]{gx(ys[0]) + cell / 2f, gy(ys[1]) + cell / 2f});
        } else {
            int[] c0 = game.cellAt(slot, fromRel);
            pts.add(new float[]{gx(c0[0]) + cell / 2f, gy(c0[1]) + cell / 2f});
        }
        for (int r = Math.max(fromRel, 0); r <= toRel; r++) {
            int[] c = game.cellAt(slot, r);
            pts.add(new float[]{gx(c[0]) + cell / 2f, gy(c[1]) + cell / 2f});
        }
        animPts = pts;
        animSlot = slot;
        animToken = token;
        animDone = done;
        lastStep = -1;
        animStartMs = System.currentTimeMillis();
        animDurMs = Math.max(300L, (pts.size() - 1) * 140L);
        postInvalidateOnAnimation();
    }

    public LudoView(Context ctx, Game game, int[] colors) {
        super(ctx);
        this.game = game;
        this.colors = colors;
    }

    public void setOnTokenTapListener(TokenTapListener l) { listener = l; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        cell = size / 15f;
        ox = (getWidth() - size) / 2f;
        oy = (getHeight() - size) / 2f;

        tokenRects.clear();
        tokenOwners.clear();

        drawBackground(canvas);
        drawYards(canvas);
        drawTrack(canvas);
        drawHomePaths(canvas);
        drawCenter(canvas);
        drawTokens(canvas);
        drawEffects(canvas);
    }

    private void drawEffects(Canvas c) {
        if (effects.isEmpty()) return;
        long now = System.currentTimeMillis();
        boolean any = false;
        for (Object[] e : effects) {
            float x = (float) e[0], y = (float) e[1];
            long el = now - (long) e[2];
            int color = (int) e[3];
            float t = el / 450f;
            if (t >= 1f) continue;
            any = true;
            float r = cell * (0.3f + t * 0.9f);
            int alpha = (int) (200 * (1 - t));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * 0.12f * (1 - t) + 1f);
            paint.setColor(((alpha & 0xFF) << 24) | (color & 0x00FFFFFF));
            c.drawCircle(x, y, r, paint);
        }
        if (any) {
            effects.removeIf(e -> now - (long) e[2] >= 450L);
            postInvalidateOnAnimation();
        } else {
            effects.clear();
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private float gx(float col) { return ox + col * cell; }
    private float gy(float row) { return oy + row * cell; }

    private void cellRect(Canvas c, int col, int row, Paint p) {
        c.drawRect(gx(col), gy(row), gx(col + 1), gy(row + 1), p);
    }

    private void drawBackground(Canvas c) {
        // soft shadow + rounded white board
        float rad = cell * 0.4f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33000000);
        c.drawRoundRect(new RectF(ox + 4, oy + 6, ox + 15 * cell + 4,
                oy + 15 * cell + 6), rad, rad, paint);
        paint.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(ox, oy, ox + 15 * cell, oy + 15 * cell),
                rad, rad, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xFF37474F);
        paint.setStrokeWidth(Math.max(1f, cell * 0.05f));
        c.drawRoundRect(new RectF(ox, oy, ox + 15 * cell, oy + 15 * cell),
                rad, rad, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawYards(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        boolean[] inPlay = new boolean[4];
        for (int col : colors) inPlay[col] = true;
        for (int col = 0; col < 4; col++) {
            int[] o = Game.YARD_ORIGINS[col];
            if (inPlay[col]) {
                paint.setColor(COLOR_MAIN[col]);
            } else {
                paint.setColor(0xFFB0BEC5); // empty yard: gray
            }
            c.drawRect(gx(o[0]), gy(o[1]), gx(o[0] + 6), gy(o[1] + 6), paint);
            // inner white box
            paint.setColor(Color.WHITE);
            float pad = cell * 0.8f;
            c.drawRect(gx(o[0]) + pad, gy(o[1]) + pad,
                    gx(o[0] + 6) - pad, gy(o[1] + 6) - pad, paint);
            paint.setColor(0xFFBDBDBD);
            paint.setStrokeWidth(Math.max(1f, cell * 0.03f));
            paint.setStyle(Paint.Style.STROKE);
            c.drawRect(gx(o[0]) + pad, gy(o[1]) + pad,
                    gx(o[0] + 6) - pad, gy(o[1] + 6) - pad, paint);
            paint.setStyle(Paint.Style.FILL);
            // parking-spot markers under the tokens
            if (inPlay[col]) {
                paint.setColor(0x33000000);
                for (int[] ys : Game.YARD_SPOTS[col]) {
                    c.drawCircle(gx(ys[0]) + cell / 2f, gy(ys[1]) + cell / 2f,
                            cell * 0.30f, paint);
                }
            }
        }
    }

    private void drawTrack(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < Game.TRACK.length; i++) {
            int[] tc = Game.TRACK[i];
            boolean isStart = false;
            int startColor = -1;
            for (int slot = 0; slot < colors.length; slot++) {
                int s = game.startIndexOf(colors[slot]);
                if (s == i) { isStart = true; startColor = colors[slot]; break; }
            }
            if (isStart) {
                paint.setColor(COLOR_MAIN[startColor]);
            } else {
                paint.setColor(Color.WHITE);
            }
            cellRect(c, tc[0], tc[1], paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFF424242);
            paint.setStrokeWidth(Math.max(1f, cell * 0.03f));
            cellRect(c, tc[0], tc[1], paint);
            paint.setStyle(Paint.Style.FILL);
            // star on safe cells (non-start)
            if (!isStart && isSafe(i)) drawStar(c, tc[0], tc[1]);
            // white arrow on start cells showing direction of travel
            if (isStart) drawStartArrow(c, i, tc, startColor);
        }
    }

    private void drawStartArrow(Canvas c, int i, int[] tc, int col) {
        int[] next = Game.TRACK[(i + 1) % 52];
        float dx = next[0] - tc[0], dy = next[1] - tc[1];
        float cx = gx(tc[0]) + cell / 2f, cy = gy(tc[1]) + cell / 2f;
        float s = cell * 0.30f;
        // normalize (always axis-aligned)
        float ux = dx == 0 ? 0 : dx / Math.abs(dx);
        float uy = dy == 0 ? 0 : dy / Math.abs(dy);
        Path p = new Path();
        p.moveTo(cx + ux * s, cy + uy * s);                       // tip
        p.lineTo(cx - ux * s - uy * s * 0.8f, cy - uy * s - ux * s * 0.8f);
        p.lineTo(cx - ux * s + uy * s * 0.8f, cy - uy * s + ux * s * 0.8f);
        p.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        c.drawPath(p, paint);
    }

    private boolean isSafe(int trackIdx) {
        for (int s : Game.SAFE) if (s == trackIdx) return true;
        return false;
    }

    private void drawStar(Canvas c, int col, int row) {
        float cx = gx(col) + cell / 2f, cy = gy(row) + cell / 2f;
        float r = cell * 0.32f;
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double ang = Math.PI / 5 * i - Math.PI / 2;
            float rr = (i % 2 == 0) ? r : r * 0.45f;
            float x = (float) (cx + rr * Math.cos(ang));
            float y = (float) (cy + rr * Math.sin(ang));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF9E9E9E);
        c.drawPath(p, paint);
    }

    private void drawHomePaths(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        for (int slot = 0; slot < colors.length; slot++) {
            int col = colors[slot];
            for (int[] hc : Game.HOME_PATHS[col]) cellRect(c, hc[0], hc[1], paint);
            // recolor with player color
            paint.setColor(COLOR_MAIN[col]);
            for (int[] hc : Game.HOME_PATHS[col]) cellRect(c, hc[0], hc[1], paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(0xFF424242);
            for (int[] hc : Game.HOME_PATHS[col]) cellRect(c, hc[0], hc[1], paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawCenter(Canvas c) {
        // 3x3 center with four triangles
        float cx = gx(7.5f), cy = gy(7.5f);
        float x0 = gx(6), y0 = gy(6), x1 = gx(9), y1 = gy(9);
        paint.setStyle(Paint.Style.FILL);
        // top triangle -> green, right -> yellow, bottom -> blue, left -> red
        drawTri(c, x0, y0, x1, y0, cx, cy, COLOR_MAIN[1]);
        drawTri(c, x1, y0, x1, y1, cx, cy, COLOR_MAIN[2]);
        drawTri(c, x1, y1, x0, y1, cx, cy, COLOR_MAIN[3]);
        drawTri(c, x0, y1, x0, y0, cx, cy, COLOR_MAIN[0]);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xFF424242);
        c.drawRect(x0, y0, x1, y1, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawTri(Canvas c, float ax, float ay, float bx, float by,
                         float cx2, float cy2, int color) {
        Path p = new Path();
        p.moveTo(ax, ay); p.lineTo(bx, by); p.lineTo(cx2, cy2); p.close();
        paint.setColor(color);
        c.drawPath(p, paint);
    }

    private void drawTokens(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        List<Integer> movable = game.movableTokens();
        boolean anim = animPts != null;
        for (int slot = 0; slot < colors.length; slot++) {
            int col = colors[slot];
            for (int t = 0; t < Game.TOKENS; t++) {
                if (anim && slot == animSlot && t == animToken) continue; // drawn by anim
                int[] cellPos = game.cellOf(slot, t);
                float cx, cy;
                if (cellPos == null) {
                    int[] ys = Game.YARD_SPOTS[col][t];
                    cx = gx(ys[0]) + cell / 2f;
                    cy = gy(ys[1]) + cell / 2f;
                } else {
                    cx = gx(cellPos[0]) + cell / 2f;
                    cy = gy(cellPos[1]) + cell / 2f;
                }
                boolean canMove = !anim && slot == game.getCurrent() && movable.contains(t);
                drawToken(c, cx, cy, col, canMove);
                tokenRects.add(new RectF(cx - cell * 0.5f, cy - cell * 0.5f,
                        cx + cell * 0.5f, cy + cell * 0.5f));
                tokenOwners.add(new int[]{slot, t});
            }
        }
        if (anim) drawAnimToken(c);
    }

    /** Ludo King–style pawn token: shadow, base, stem, collar, head. */
    private void drawToken(Canvas c, float cx, float cy, int col, boolean highlight) {
        float r = cell * 0.42f;
        if (highlight) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x33000000);
            c.drawCircle(cx, cy, r * 1.35f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(cell * 0.09f);
            paint.setColor(COLOR_DARK[col]);
            c.drawCircle(cx, cy, r * 1.2f, paint);
        }
        // drop shadow under base
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x44000000);
        c.drawOval(new RectF(cx - r * 0.75f, cy + r * 0.62f,
                cx + r * 0.75f, cy + r * 0.95f), paint);
        // stem (tapered body)
        Path p = new Path();
        p.moveTo(cx - r * 0.5f, cy + r * 0.7f);
        p.quadTo(cx - r * 0.3f, cy + r * 0.05f, cx - r * 0.22f, cy - r * 0.25f);
        p.lineTo(cx + r * 0.22f, cy - r * 0.25f);
        p.quadTo(cx + r * 0.3f, cy + r * 0.05f, cx + r * 0.5f, cy + r * 0.7f);
        p.close();
        paint.setColor(COLOR_MAIN[col]);
        c.drawPath(p, paint);
        // base ellipse
        c.drawOval(new RectF(cx - r * 0.62f, cy + r * 0.5f,
                cx + r * 0.62f, cy + r * 0.82f), paint);
        // collar
        c.drawOval(new RectF(cx - r * 0.34f, cy - r * 0.38f,
                cx + r * 0.34f, cy - r * 0.12f), paint);
        // head
        c.drawCircle(cx, cy - r * 0.62f, r * 0.42f, paint);
        // outlines
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, cell * 0.045f));
        paint.setColor(0xFF212121);
        c.drawPath(p, paint);
        c.drawOval(new RectF(cx - r * 0.62f, cy + r * 0.5f,
                cx + r * 0.62f, cy + r * 0.82f), paint);
        c.drawOval(new RectF(cx - r * 0.34f, cy - r * 0.38f,
                cx + r * 0.34f, cy - r * 0.12f), paint);
        c.drawCircle(cx, cy - r * 0.62f, r * 0.42f, paint);
        // gloss on head
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x66FFFFFF);
        c.drawCircle(cx - r * 0.14f, cy - r * 0.74f, r * 0.12f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawAnimToken(Canvas c) {
        long el = System.currentTimeMillis() - animStartMs;
        float t = Math.min(1f, el / (float) animDurMs);
        // ease in-out
        float e = t < 0.5f ? 2 * t * t : 1 - (2 - 2 * t) * (2 - 2 * t) / 2f;
        float f = e * (animPts.size() - 1);
        int i = (int) Math.floor(f);
        if (i != lastStep) {
            lastStep = i;
            SoundManager.of(getContext()).move();
        }
        if (i >= animPts.size() - 1) {
            float[] last = animPts.get(animPts.size() - 1);
            drawToken(c, last[0], last[1], colors[animSlot], false);
        } else {
            float[] a = animPts.get(i), b = animPts.get(i + 1);
            float frac = f - i;
            drawToken(c, a[0] + (b[0] - a[0]) * frac, a[1] + (b[1] - a[1]) * frac,
                    colors[animSlot], false);
        }
        if (t >= 1f) {
            List<float[]> donePts = animPts;
            Runnable done = animDone;
            animPts = null;
            animDone = null;
            if (done != null) handler.post(done);
        } else {
            postInvalidateOnAnimation();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        if (animPts != null) return true; // ignore taps while animating
        float tx = e.getX(), ty = e.getY();
        // Collect every token within tap radius; prefer the current player's
        // movable tokens so an opponent (or own) token stacked under/over
        // them never swallows the tap (e.g. opponent on a safe cell).
        int movable = -1, anyCurrent = -1, other = -1;
        float dMovable = Float.MAX_VALUE, dAny = Float.MAX_VALUE,
                dOther = Float.MAX_VALUE;
        for (int i = 0; i < tokenRects.size(); i++) {
            RectF r = tokenRects.get(i);
            float cx = r.left + r.width() / 2f, cy = r.top + r.height() / 2f;
            float d = (float) Math.hypot(tx - cx, ty - cy);
            if (d >= cell * 0.9f) continue;
            int owner = tokenOwners.get(i)[0], token = tokenOwners.get(i)[1];
            if (owner == game.getCurrent()) {
                if (game.movableTokens().contains(token)) {
                    if (d < dMovable) { dMovable = d; movable = i; }
                } else if (d < dAny) { dAny = d; anyCurrent = i; }
            } else if (d < dOther) { dOther = d; other = i; }
        }
        int best = movable >= 0 ? movable : (anyCurrent >= 0 ? anyCurrent : other);
        if (best >= 0) {
            int[] owner = tokenOwners.get(best);
            if (owner[0] == game.getCurrent() && listener != null) {
                listener.onTokenTap(owner[1]);
            }
        }
        return true;
    }
}