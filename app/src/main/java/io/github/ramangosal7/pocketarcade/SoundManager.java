package io.github.ramangosal7.pocketarcade;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** Tiny sound-effect helper backed by SoundPool. */
public class SoundManager {

    private static SoundManager instance;

    private final SoundPool pool;
    private final int click, dice, move, capture, win, ladder, snake;

    public static SoundManager of(Context ctx) {
        if (instance == null) instance = new SoundManager(ctx.getApplicationContext());
        return instance;
    }

    private SoundManager(Context ctx) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build();
        click = pool.load(ctx, R.raw.click, 1);
        dice = pool.load(ctx, R.raw.dice, 1);
        move = pool.load(ctx, R.raw.move, 1);
        capture = pool.load(ctx, R.raw.capture, 1);
        win = pool.load(ctx, R.raw.win, 1);
        ladder = pool.load(ctx, R.raw.ladder, 1);
        snake = pool.load(ctx, R.raw.snake, 1);
    }

    private void play(int id) {
        if (id > 0) pool.play(id, 1f, 1f, 1, 0, 1f);
    }

    public void click() { play(click); }
    public void dice() { play(dice); }
    public void move() { play(move); }
    public void capture() { play(capture); }
    public void win() { play(win); }
    public void ladder() { play(ladder); }
    public void snake() { play(snake); }
}