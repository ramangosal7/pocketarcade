package io.github.ramangosal7.pocketarcade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure Ludo game logic (no Android dependencies).
 *
 * Board: 15x15 grid. TRACK = 52 cells [col,row], clockwise.
 * Token relative position: -1 = yard, 0..50 = main track (relative to own
 * start), 51..55 = home column, 56 = center (home). Must land exactly on 56.
 */
public class Game {

    public static final int[][] TRACK = {
        {1,6},{2,6},{3,6},{4,6},{5,6},          // 0-4
        {6,5},{6,4},{6,3},{6,2},{6,1},{6,0},    // 5-10
        {7,0},{8,0},                            // 11-12
        {8,1},{8,2},{8,3},{8,4},{8,5},          // 13-17
        {9,6},{10,6},{11,6},{12,6},{13,6},{14,6}, // 18-23
        {14,7},{14,8},                         // 24-25
        {13,8},{12,8},{11,8},{10,8},{9,8},      // 26-30
        {8,9},{8,10},{8,11},{8,12},{8,13},{8,14}, // 31-36
        {7,14},{6,14},                          // 37-38
        {6,13},{6,12},{6,11},{6,10},{6,9},      // 39-43
        {5,8},{4,8},{3,8},{2,8},{1,8},{0,8},    // 44-49
        {0,7},{0,6}                             // 50-51
    };

    // Safe cells (star squares): player starts + stars 8 ahead.
    public static final int[] SAFE = {0, 8, 13, 21, 26, 34, 39, 47};

    // Home columns: 5 cells leading to center.
    public static final int[][][] HOME_PATHS = {
        {{1,7},{2,7},{3,7},{4,7},{5,7}},   // red   -> center {6,7}
        {{7,1},{7,2},{7,3},{7,4},{7,5}},   // green -> center {7,6}
        {{13,7},{12,7},{11,7},{10,7},{9,7}}, // yellow -> center {8,7}
        {{7,13},{7,12},{7,11},{7,10},{7,9}}  // blue  -> center {7,8}
    };

    public static final int[][] CENTERS = {{6,7},{7,6},{8,7},{7,8}};

    // Yard token spots (grid col,row) per color, inside the 6x6 corner box.
    public static final int[][][] YARD_SPOTS = {
        {{1,1},{4,1},{1,4},{4,4}},   // red (top-left)
        {{10,1},{13,1},{10,4},{13,4}}, // green (top-right)
        {{10,10},{13,10},{10,13},{13,13}}, // yellow (bottom-right)
        {{1,10},{4,10},{1,13},{4,13}}  // blue (bottom-left)
    };

    // Yard box origin (top-left grid cell) per color.
    public static final int[][] YARD_ORIGINS = {{0,0},{9,0},{9,9},{0,9}};

    public static final int HOME = 56;      // center, final position
    public static final int IN_YARD = -1;
    public static final int TOKENS = 4;

    private final int[] startIdx;      // track index of each player's start
    private final int numPlayers;
    // positions[player][token] = relative position
    private final int[][] positions;
    private final Random rnd = new Random();

    private int current;               // player whose turn it is
    private int dice = -1;             // last roll, -1 = not rolled yet
    private int consecutiveSixes = 0;
    private boolean finished = false;
    private int winner = -1;
    private int lastFrom = IN_YARD;    // relative pos before last move
    // cells captured on the last move: {col, row, color, token index}
    public final List<int[]> lastCaptures = new ArrayList<>();

    /** players: color indices (0=red,1=green,2=yellow,3=blue) in play order. */
    public Game(int[] playerColors) {
        numPlayers = playerColors.length;
        startIdx = new int[numPlayers];
        positions = new int[numPlayers][TOKENS];
        for (int p = 0; p < numPlayers; p++) {
            startIdx[p] = switch (playerColors[p]) {
                case 0 -> 0; case 1 -> 13; case 2 -> 26; default -> 39;
            };
            for (int t = 0; t < TOKENS; t++) positions[p][t] = IN_YARD;
        }
        current = 0;
    }

    public int getPlayerColor(int p) { return p; } // colors are 0..3 identity
    public int getCurrent() { return current; }
    public int getDice() { return dice; }
    public boolean isFinished() { return finished; }
    public int getWinner() { return winner; }
    public int numPlayers() { return numPlayers; }
    public int[] positionsOf(int p) { return positions[p]; }

    /** Absolute grid cell [col,row] for a token, or null if in yard. */
    public int[] cellOf(int p, int token) {
        return cellAt(p, positions[p][token]);
    }

    /** Absolute grid cell [col,row] for an explicit relative position. */
    public int[] cellAt(int p, int rel) {
        int r = rel;
        int c = playerColor(p);
        if (r == IN_YARD) return null;
        if (r <= 50) return TRACK[(startIdx[p] + r) % 52];
        if (r <= 55) return HOME_PATHS[c][r - 51];
        return CENTERS[c];
    }

    public int playerColor(int p) {
        // map player slot -> board color via start offset
        int s = startIdx[p];
        return s == 0 ? 0 : s == 13 ? 1 : s == 26 ? 2 : 3;
    }

    /** Track index where the given board color starts. */
    public int startIndexOf(int color) {
        return color == 0 ? 0 : color == 1 ? 13 : color == 2 ? 26 : 39;
    }

    private boolean isSafeCell(int p, int r) {
        if (r > 50) return true; // home column is private/safe
        int idx = (startIdx[p] + r) % 52;
        for (int s : SAFE) if (s == idx) return true;
        return false;
    }

    /** Roll the dice. Returns the value. */
    public int roll() {
        dice = 1 + rnd.nextInt(6);
        if (dice == 6) consecutiveSixes++; else consecutiveSixes = 0;
        return dice;
    }

    public int sixCount() { return consecutiveSixes; }
    public int lastFrom() { return lastFrom; }

    /** Grid cells a token walks from `from` to `to` (for animation). */
    public java.util.List<int[]> movePath(int p, int from, int to) {
        java.util.List<int[]> out = new ArrayList<>();
        if (from == IN_YARD) {
            out.add(cellAt(p, 0));
            return out;
        }
        for (int r = from; r <= to; r++) out.add(cellAt(p, r));
        return out;
    }

    /** Tokens of the current player that can legally move with current dice. */
    public List<Integer> movableTokens() {
        List<Integer> out = new ArrayList<>();
        if (dice < 0 || finished) return out;
        for (int t = 0; t < TOKENS; t++) {
            int r = positions[current][t];
            if (r == HOME) continue;
            if (r == IN_YARD) {
                if (dice == 6) out.add(t);
            } else if (r + dice <= HOME) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * Move token t of the current player by the current dice value.
     * Applies captures. Returns true if the move was legal and applied.
     */
    public boolean move(int token) {
        if (dice < 0 || finished) return false;
        if (!movableTokens().contains(token)) return false;

        int r = positions[current][token];
        int nr = (r == IN_YARD) ? 0 : r + dice;
        lastFrom = r;
        lastCaptures.clear();
        positions[current][token] = nr;

        // Capture: landing on an opponent token on a non-safe track cell.
        if (nr <= 50) {
            int landed = (startIdx[current] + nr) % 52;
            boolean safe = false;
            for (int s : SAFE) if (s == landed) { safe = true; break; }
            if (!safe) {
                for (int p = 0; p < numPlayers; p++) {
                    if (p == current) continue;
                    for (int t = 0; t < TOKENS; t++) {
                        int pr = positions[p][t];
                        if (pr >= 0 && pr <= 50
                                && (startIdx[p] + pr) % 52 == landed) {
                            positions[p][t] = IN_YARD; // send home to yard
                            int[] cell = TRACK[landed];
                            // {col, row, color, captured token index}
                            lastCaptures.add(new int[]{cell[0], cell[1],
                                    playerColor(p), t});
                        }
                    }
                }
            }
        }

        // Win check
        boolean allHome = true;
        for (int t = 0; t < TOKENS; t++)
            if (positions[current][t] != HOME) { allHome = false; break; }
        if (allHome) {
            finished = true;
            winner = current;
        }

        // Turn bookkeeping: extra turn on a 6, when a token reaches the
        // center (home), OR when an opponent token is captured (Ludo King
        // rule); three sixes in a row forfeit. Stacking triggers still
        // earn only one extra roll.
        boolean captured = !lastCaptures.isEmpty();
        boolean extraTurn = !finished && consecutiveSixes < 3
                && (dice == 6 || nr == HOME || captured);
        if (!extraTurn) {
            nextPlayer();
            consecutiveSixes = 0;
        }
        // Note: on an extra turn after a 6 the counter must SURVIVE, or the
        // three-6s forfeit (checked in MainActivity.onLudoRoll) never fires.
        dice = -1;
        return true;
    }

    /** Pass turn without moving (used when no legal move exists). */
    public void passTurn() {
        if (finished) return;
        nextPlayer();
        dice = -1;
        consecutiveSixes = 0;
    }

    private void nextPlayer() {
        current = (current + 1) % numPlayers;
    }
}