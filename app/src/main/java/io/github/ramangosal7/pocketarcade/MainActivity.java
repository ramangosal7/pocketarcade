package io.github.ramangosal7.pocketarcade;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends Activity implements LudoView.TokenTapListener {

    private static final int[] COLOR_MAIN = {
        0xFF1E88E5, 0xFFE53935, 0xFF43A047, 0xFFFDD835
    };
    private static final int[] COLOR_DARK = {
        0xFF1565C0, 0xFFC62828, 0xFF2E7D32, 0xFFF9A825
    };
    private static final String[] COLOR_NAME = {"Blue", "Red", "Green", "Yellow"};

    // Ludo
    private Game game;
    private LudoView board;
    // Snake & Ladder
    private SnakeGame snakeGame;
    private SnakeView snakeView;

    private int[] colors;
    private boolean snakeMode = false;
    private DiceView diceView;
    private Button rollButton;
    private TextView statusText;
    private LinearLayout chipRow;
    private LinearLayout root;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pendingPass = false;
    // ROLL stays disabled after a roll until the player acts (moves a token),
    // except when there is no possible move (then the turn auto-passes).
    private boolean awaitingMove = false;    // ludo: rolled, waiting for a tap
    private boolean pendingSnakePass = false; // snake: overshoot, auto-passing

    // navigation state
    private static final int SCR_MENU = 0, SCR_PLAYERS = 1, SCR_STYLE = 2,
            SCR_GAME = 3, SCR_WIN = 4;
    private int screen = SCR_MENU;
    private int playersSel = 2;   // chosen player count (for style back)
    private int lastLayout = 0;   // for "Play Again" after win
    private boolean lastSnake = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        showMenu();
    }


    // ---------- shared helpers ----------

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }

    private GradientDrawable pill(int colorStart, int colorEnd, int radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{colorStart, colorEnd});
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private Button roundedButton(String text, int colorStart, int colorEnd) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(18);
        btn.setAllCaps(false);
        btn.setBackground(pill(colorStart, colorEnd, 28));
        btn.setElevation(dp(4));
        btn.setPadding(dp(24), dp(14), dp(24), dp(14));
        return btn;
    }

    private void animateIn(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(dp(12));
        v.animate().alpha(1f).translationY(0f)
                .setStartDelay(delayMs).setDuration(350)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .start();
    }

    private void fadeStatus(String text) {
        statusText.setText(text);
        statusText.setAlpha(0f);
        statusText.animate().alpha(1f).setDuration(250).start();
    }

    /** Small round "←" back button pinned top-left of the current screen. */
    private void addTopBack(Runnable onBack) {
        Button back = new Button(this);
        back.setText("←");
        back.setTextSize(18);
        back.setTextColor(Color.WHITE);
        back.setAllCaps(false);
        back.setMinWidth(0);
        back.setMinHeight(0);
        back.setPadding(dp(20), dp(6), dp(20), dp(6));
        back.setBackground(pill(0x33FFFFFF, 0x33FFFFFF, 24));
        back.setOnClickListener(v -> {
            SoundManager.of(this).click();
            onBack.run();
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.START);
        bar.setPadding(dp(6), 0, 0, 0);
        bar.addView(back);
        root.addView(bar);
    }

    /** "← Menu" bar shown at the top of an active game screen. */
    private void addGameBackBar() {
        Button back = new Button(this);
        back.setText("← Menu");
        back.setTextSize(14);
        back.setTextColor(Color.WHITE);
        back.setAllCaps(false);
        back.setMinWidth(0);
        back.setMinHeight(0);
        back.setPadding(dp(18), dp(6), dp(18), dp(6));
        back.setBackground(pill(0x55000000, 0x55000000, 22));
        back.setOnClickListener(v -> {
            SoundManager.of(this).click();
            showMenu();
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.START);
        bar.setPadding(dp(10), dp(4), 0, 0);
        bar.addView(back);
        root.addView(bar);
    }

    private void addChipRow() {
        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.CENTER);
        chipRow.setPadding(dp(12), dp(6), dp(12), dp(6));
        for (int i = 0; i < colors.length; i++) {
            TextView chip = new TextView(this);
            chip.setId(100 + i);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(14);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), dp(6), dp(16), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(6), dp(4), dp(6), dp(4));
            chip.setLayoutParams(lp);
            chipRow.addView(chip);
            animateIn(chip, i * 80);
        }
        root.addView(chipRow);
    }

    private void addStatus() {
        statusText = new TextView(this);
        statusText.setTextSize(14);
        statusText.setTextColor(0xFF546E7A);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(dp(16), 0, dp(16), dp(6));
        root.addView(statusText);
    }

    private void addBottomBar(View boardOrSnakeView) {
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(boardOrSnakeView, bl);
        animateIn(boardOrSnakeView, 150);

        diceView = new DiceView(this);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(84), dp(84));
        dl.setMargins(dp(16), dp(8), 0, dp(8));

        rollButton = roundedButton("ROLL", 0xFF26A69A, 0xFF00695C);
        rollButton.setTextSize(20);
        rollButton.setOnClickListener(v -> onRoll());
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rl.setMargins(dp(16), dp(8), dp(16), dp(8));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(diceView, dl);
        bottom.addView(rollButton, rl);
        root.addView(bottom);
    }

    private void prepScreen(int bgTop, int bgBottom) {
        pendingPass = false;
        awaitingMove = false;
        pendingSnakePass = false;
        if (root == null) {
            root = new LinearLayout(this);
        }
        root.removeAllViews();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.NO_GRAVITY);
        root.setPadding(0, dp(10), 0, 0);
        root.setBackground(pill(bgTop, bgBottom, 0));
        setContentView(root);
    }

    // ---------- menu ----------

    private void showMenu() {
        screen = SCR_MENU;
        if (root == null) root = new LinearLayout(this);
        root.removeAllViews();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.setBackground(pill(0xFF263238, 0xFF1A2327, 0));
        setContentView(root);

        TextView title = new TextView(this);
        title.setText("LOCAL GAMES");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.setLetterSpacing(0.15f);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        animateIn(title, 0);

        TextView sub = new TextView(this);
        sub.setText("Pick a game");
        sub.setTextColor(0xFF90A4AE);
        sub.setTextSize(16);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(40));
        root.addView(sub);
        animateIn(sub, 100);

        Button ludo = roundedButton("LUDO", 0xFFE53935, 0xFFC62828);
        ludo.setOnClickListener(v -> {
            SoundManager.of(this).click();
            showPlayerCount("LUDO", this::startLudoGame);
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.setMargins(0, dp(8), 0, dp(8));
        ludo.setLayoutParams(lp1);
        root.addView(ludo);
        animateIn(ludo, 200);

        Button sl = roundedButton("SNAKE & LADDER", 0xFF43A047, 0xFF2E7D32);
        sl.setOnClickListener(v -> {
            SoundManager.of(this).click();
            showPlayerCount("SNAKE & LADDER", this::showBoardStyle);
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(0, dp(8), 0, dp(8));
        sl.setLayoutParams(lp2);
        root.addView(sl);
        animateIn(sl, 320);
    }

    private void showPlayerCount(String titleText, java.util.function.IntConsumer onStart) {
        screen = SCR_PLAYERS;
        if (root == null) root = new LinearLayout(this);
        root.removeAllViews();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.setBackground(pill(0xFF263238, 0xFF1A2327, 0));
        setContentView(root);
        addTopBack(this::showMenu);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setLetterSpacing(0.12f);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        animateIn(title, 0);

        TextView sub = new TextView(this);
        sub.setText("Choose number of players");
        sub.setTextColor(0xFF90A4AE);
        sub.setTextSize(16);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(40));
        root.addView(sub);
        animateIn(sub, 100);

        int[] starts = {0xFFE53935, 0xFF43A047, 0xFF1E88E5};
        int[] ends = {0xFFC62828, 0xFF2E7D32, 0xFF1565C0};
        for (int i = 0; i < 3; i++) {
            Button btn = roundedButton((i + 2) + " Players", starts[i], ends[i]);
            final int n = i + 2;
            btn.setOnClickListener(v -> {
                SoundManager.of(this).click();
                playersSel = n;
                onStart.accept(n);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(8), 0, dp(8));
            btn.setLayoutParams(lp);
            root.addView(btn);
            animateIn(btn, 200 + i * 120);
        }
    }

    private void showBoardStyle(int numPlayers) {
        screen = SCR_STYLE;
        playersSel = numPlayers;
        if (root == null) root = new LinearLayout(this);
        root.removeAllViews();
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.setBackground(pill(0xFF263238, 0xFF1A2327, 0));
        setContentView(root);
        addTopBack(() -> showPlayerCount("SNAKE & LADDER", this::showBoardStyle));

        TextView title = new TextView(this);
        title.setText("BOARD STYLE");
        title.setTextColor(Color.WHITE);
        title.setTextSize(30);
        title.setLetterSpacing(0.12f);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        animateIn(title, 0);

        TextView sub = new TextView(this);
        sub.setText("Pick snake & ladder layout");
        sub.setTextColor(0xFF90A4AE);
        sub.setTextSize(16);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(30));
        root.addView(sub);
        animateIn(sub, 100);

        int[] starts = {0xFF43A047, 0xFF00897B, 0xFF8E24AA, 0xFFFB8C00};
        int[] ends = {0xFF2E7D32, 0xFF00695C, 0xFF6A1B9A, 0xFFEF6C00};
        for (int i = 0; i < SnakeGame.LAYOUT_NAMES.length; i++) {
            final int layout = i;
            Button btn = roundedButton(SnakeGame.LAYOUT_NAMES[i],
                    starts[i], ends[i]);
            btn.setOnClickListener(v -> {
                SoundManager.of(this).click();
                startSnakeGame(numPlayers, layout);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(8), 0, dp(8));
            btn.setLayoutParams(lp);
            root.addView(btn);
            animateIn(btn, 200 + i * 110);
        }
    }

    private void pickColors(int numPlayers) {
        if (numPlayers == 2) colors = new int[]{0, 2};
        else if (numPlayers == 3) colors = new int[]{0, 1, 2};
        else colors = new int[]{0, 1, 2, 3};
    }

    // ---------- Ludo ----------

    private void startLudoGame(int numPlayers) {
        pickColors(numPlayers);
        snakeMode = false;
        lastSnake = false;
        screen = SCR_GAME;
        game = new Game(colors);
        prepScreen(0xFFECEFF1, 0xFFCFD8DC);
        addGameBackBar();
        addChipRow();
        addStatus();
        board = new LudoView(this, game, colors);
        board.setOnTokenTapListener(this);
        addBottomBar(board);
        fadeStatus(COLOR_NAME[colors[0]] + "'s turn — tap ROLL");
        updateUI();
    }

    private void refreshLudoChips() {
        for (int i = 0; i < colors.length; i++) {
            TextView chip = (TextView) chipRow.getChildAt(i);
            boolean active = game.getCurrent() == i && !game.isFinished();
            int col = colors[i];
            chip.setBackground(pill(COLOR_MAIN[col], COLOR_DARK[col], 20));
            chip.setAlpha(active ? 1f : 0.45f);
            chip.setScaleX(active ? 1.1f : 1f);
            chip.setScaleY(active ? 1.1f : 1f);
            int done = 0;
            for (int t = 0; t < Game.TOKENS; t++)
                if (game.positionsOf(i)[t] == Game.HOME) done++;
            chip.setText(COLOR_NAME[col] + (done > 0 ? "  ★" + done : ""));
        }
    }

    private void onLudoRoll() {
        if (game.isFinished() || pendingPass || board.isAnimating()) return;
        SoundManager.of(this).click();
        SoundManager.of(this).dice();
        int d = game.roll();
        diceView.rollTo(d);
        if (game.sixCount() >= 3) {
            fadeStatus(COLOR_NAME[colors[game.getCurrent()]]
                    + " rolled three 6s in a row — turn forfeited!");
            game.passTurn();
            handler.postDelayed(this::updateUI, 900);
            return;
        }
        List<Integer> movable = game.movableTokens();
        if (movable.isEmpty()) {
            fadeStatus(COLOR_NAME[colors[game.getCurrent()]]
                    + " rolled " + d + " — no possible move.");
            pendingPass = true;
            rollButton.setEnabled(false);
            handler.postDelayed(() -> {
                pendingPass = false;
                game.passTurn();
                updateUI();
            }, 1200);
            return;
        }
        if (movable.size() == 1) {
            fadeStatus(COLOR_NAME[colors[game.getCurrent()]]
                    + " rolled " + d + " — auto moving…");
            final int token = movable.get(0);
            awaitingMove = true;
            rollButton.setEnabled(false);
            handler.postDelayed(() -> doLudoMove(token), 450);
            return;
        }
        awaitingMove = true;
        rollButton.setEnabled(false);
        fadeStatus(COLOR_NAME[colors[game.getCurrent()]]
                + " rolled " + d + " — tap a highlighted token.");
        updateUI();
    }

    @Override
    public void onTokenTap(int tokenIndex) {
        if (snakeMode) return;
        if (game.isFinished() || pendingPass || board.isAnimating()) return;
        doLudoMove(tokenIndex);
    }

    private void doLudoMove(int token) {
        int cur = game.getCurrent();
        int from = game.positionsOf(cur)[token];
        if (!game.move(token)) return;
        awaitingMove = false;
        int to = game.positionsOf(cur)[token];
        final List<int[]> captures = new java.util.ArrayList<>(game.lastCaptures);
        board.animateMove(cur, token, from, to, () -> {
            for (int[] cap : captures) {
                // cap = {col, row, colorOfCapturedPlayer, tokenIndex}
                int capturedColor = cap[2];
                int capturedSlot = 0;
                for (int s = 0; s < colors.length; s++)
                    if (colors[s] == capturedColor) { capturedSlot = s; break; }
                board.animateCaptureReturn(capturedSlot, cap[3],
                        cap[0], cap[1], capturedColor);
            }
            if (game.isFinished()) showWinner("ludo");
            else {
                boolean extraTurn = game.getCurrent() == cur;
                fadeStatus(COLOR_NAME[colors[game.getCurrent()]]
                        + (extraTurn ? " goes again — roll!" : "'s turn — tap ROLL"));
                updateUI();
            }
        });
        updateUI();
    }

    // ---------- Snake & Ladder ----------

    private void startSnakeGame(int numPlayers, int layout) {
        pickColors(numPlayers);
        snakeMode = true;
        lastSnake = true;
        lastLayout = layout;
        screen = SCR_GAME;
        snakeGame = new SnakeGame(numPlayers, layout);
        prepScreen(0xFFECEFF1, 0xFFCFD8DC);
        addGameBackBar();
        addChipRow();
        addStatus();
        snakeView = new SnakeView(this, snakeGame, colors);
        addBottomBar(snakeView);
        fadeStatus(COLOR_NAME[colors[0]] + "'s turn — tap ROLL");
        updateUI();
    }

    private void refreshSnakeChips() {
        for (int i = 0; i < colors.length; i++) {
            TextView chip = (TextView) chipRow.getChildAt(i);
            boolean active = snakeGame.getCurrent() == i && !snakeGame.isFinished();
            int col = colors[i];
            chip.setBackground(pill(COLOR_MAIN[col], COLOR_DARK[col], 20));
            chip.setAlpha(active ? 1f : 0.45f);
            chip.setScaleX(active ? 1.1f : 1f);
            chip.setScaleY(active ? 1.1f : 1f);
            int p = snakeGame.posOf(i);
            chip.setText(COLOR_NAME[col] + (p > 0 ? "  " + p : ""));
        }
    }

    private void onSnakeRoll() {
        if (snakeGame.isFinished() || snakeView.isAnimating()) return;
        SoundManager.of(this).click();
        SoundManager.of(this).dice();
        int d = snakeGame.roll();
        diceView.rollTo(d);
        int cur = snakeGame.getCurrent();
        int t = snakeGame.targetOf(d);
        if (t < 0) {
            fadeStatus(COLOR_NAME[colors[cur]] + " rolled " + d
                    + " — overshoot, stays put.");
            pendingSnakePass = true;
            rollButton.setEnabled(false);
            snakeGame.move();
            handler.postDelayed(() -> {
                pendingSnakePass = false;
                updateUI();
            }, 700);
            return;
        }
        snakeGame.move();
        fadeStatus(COLOR_NAME[colors[cur]] + " rolled " + d + " — moving…");
        snakeView.animateMove(cur, () -> {
            if (snakeGame.isFinished()) showWinner("snake");
            else {
                boolean extra = snakeGame.getCurrent() == cur;
                int land = snakeGame.lastJumpTo >= 0 ? snakeGame.lastJumpTo
                        : snakeGame.lastTo;
                String note = "";
                if (snakeGame.lastJumpTo >= 0)
                    note = snakeGame.lastJumpIsLadder ? " 🪜 ladder!" : " 🐍 snake!";
                fadeStatus(COLOR_NAME[colors[cur]] + " → " + land + note
                        + (extra ? " — goes again!" : " — "
                        + COLOR_NAME[colors[snakeGame.getCurrent()]] + "'s turn"));
                updateUI();
            }
        });
        updateUI();
    }

    // ---------- shared game UI ----------

    private void onRoll() {
        if (snakeMode) onSnakeRoll();
        else onLudoRoll();
    }

    private void showWinner(String mode) {
        updateUI();
        SoundManager.of(this).win();
        screen = SCR_WIN;
        int w = snakeMode ? snakeGame.getWinner() : game.getWinner();
        int col = colors[w];

        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackground(pill(0xFF1A2327, 0xFF0D1417, 0));

        ConfettiView confetti = new ConfettiView(this);
        wrap.addView(confetti, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(28), dp(28), dp(28), dp(28));

        TextView trophy = new TextView(this);
        trophy.setText("🏆");
        trophy.setTextSize(96);
        trophy.setGravity(Gravity.CENTER);
        content.addView(trophy);
        animateIn(trophy, 0);

        TextView title = new TextView(this);
        title.setText(COLOR_NAME[col].toUpperCase() + " WINS!");
        title.setTextColor(COLOR_MAIN[col]);
        title.setTextSize(36);
        title.setLetterSpacing(0.08f);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(10), 0, 0);
        content.addView(title);
        animateIn(title, 150);

        TextView sub = new TextView(this);
        sub.setText(snakeMode ? "Reached square 100 first!"
                : "All four tokens home!");
        sub.setTextColor(0xFFB0BEC5);
        sub.setTextSize(16);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(8), 0, dp(36));
        content.addView(sub);
        animateIn(sub, 300);

        Button again = roundedButton("PLAY AGAIN", 0xFF26A69A, 0xFF00695C);
        again.setOnClickListener(v -> {
            SoundManager.of(this).click();
            if (lastSnake) startSnakeGame(playersSel, lastLayout);
            else startLudoGame(playersSel);
        });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        al.setMargins(0, dp(6), 0, dp(6));
        again.setLayoutParams(al);
        content.addView(again);
        animateIn(again, 450);

        Button menu = roundedButton("MAIN MENU", 0xFF546E7A, 0xFF37474F);
        menu.setOnClickListener(v -> {
            SoundManager.of(this).click();
            showMenu();
        });
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ml.setMargins(0, dp(6), 0, dp(6));
        menu.setLayoutParams(ml);
        content.addView(menu);
        animateIn(menu, 550);

        wrap.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);
        confetti.start();
    }

    @Override
    public void onBackPressed() {
        switch (screen) {
            case SCR_GAME:
            case SCR_WIN:
                SoundManager.of(this).click();
                showMenu();
                break;
            case SCR_STYLE:
                showPlayerCount("SNAKE & LADDER", this::showBoardStyle);
                break;
            case SCR_PLAYERS:
                showMenu();
                break;
            default:
                super.onBackPressed();
        }
    }

    /** Simple falling-confetti animation for the win screen. */
    private class ConfettiView extends View {
        private static final int N = 90;
        private final android.graphics.Paint paint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final float[] x = new float[N], y = new float[N],
                fall = new float[N], sway = new float[N], size = new float[N];
        private final int[] col = new int[N];
        private final int[] palette = {
            0xFFE53935, 0xFF43A047, 0xFFFDD835, 0xFF1E88E5,
            0xFFAB47BC, 0xFFFF7043, 0xFF26C6DA
        };
        private boolean running = false;
        private float phase = 0f;

        ConfettiView(android.content.Context c) {
            super(c);
            java.util.Random r = new java.util.Random();
            for (int i = 0; i < N; i++) {
                x[i] = r.nextFloat();
                y[i] = r.nextFloat();
                fall[i] = 0.15f + r.nextFloat() * 0.3f;
                sway[i] = r.nextFloat() * 6.28f;
                size[i] = 0.8f + r.nextFloat() * 1.6f;
                col[i] = palette[r.nextInt(palette.length)];
            }
        }

        void start() {
            running = true;
            postInvalidateOnAnimation();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            if (!running) return;
            float w = getWidth(), h = getHeight();
            if (w == 0) return;
            phase += 0.05f;
            for (int i = 0; i < N; i++) {
                y[i] += fall[i] / h * 16f;
                if (y[i] > 1.05f) y[i] = -0.05f;
                float px = (x[i] + 0.04f * (float) Math.sin(phase + sway[i])) * w;
                float py = y[i] * h;
                float s = size[i] * dp(2) * 1.1f;
                paint.setColor(col[i]);
                c.save();
                c.translate(px, py);
                c.rotate((phase * 40f + sway[i] * 30f) % 360f);
                c.drawRect(-s, -s * 0.6f, s, s * 0.6f, paint);
                c.restore();
            }
            postInvalidateOnAnimation();
        }
    }

    private void updateUI() {
        if (snakeMode) {
            refreshSnakeChips();
            tintToPlayer(snakeGame.getCurrent());
            rollButton.setEnabled(!snakeGame.isFinished()
                    && !pendingSnakePass && !snakeView.isAnimating());
            rollButton.setAlpha(rollButton.isEnabled() ? 1f : 0.5f);
            snakeView.invalidate();
        } else {
            refreshLudoChips();
            tintToPlayer(game.getCurrent());
            rollButton.setEnabled(!game.isFinished() && !pendingPass
                    && !awaitingMove && !board.isAnimating());
            rollButton.setAlpha(rollButton.isEnabled() ? 1f : 0.5f);
            board.invalidate();
        }
    }

    /** Paint dice + ROLL button in the current player's colors. */
    private void tintToPlayer(int playerSlot) {
        int col = colors[playerSlot];
        diceView.setPlayerColor(COLOR_MAIN[col], COLOR_DARK[col]);
        rollButton.setBackground(pill(COLOR_MAIN[col], COLOR_DARK[col], 20));
    }
}