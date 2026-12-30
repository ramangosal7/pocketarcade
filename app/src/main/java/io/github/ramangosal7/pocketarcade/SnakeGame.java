package io.github.ramangosal7.pocketarcade;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Pure Snake & Ladder logic on a 100-square serpentine board.
 * Positions: 0 = off board (start), 1..100 squares. Land exactly on 100 to win.
 * Supports multiple board layouts (classic presets + random generation).
 */
public class SnakeGame {

    public static final String[] LAYOUT_NAMES =
            {"Classic", "Fast Track", "Snake Nest", "Random"};

    // Classic layout
    private static final int[][] LADDERS_CLASSIC = {
        {1, 38}, {4, 14}, {9, 31}, {21, 42}, {28, 84},
        {36, 44}, {51, 67}, {71, 91}, {80, 100}
    };
    private static final int[][] SNAKES_CLASSIC = {
        {16, 6}, {47, 26}, {49, 11}, {56, 53}, {62, 19},
        {87, 24}, {93, 73}, {95, 75}, {98, 78}
    };

    // Fast Track: more ladders, gentle snakes — quick games
    private static final int[][] LADDERS_FAST = {
        {3, 34}, {8, 26}, {12, 45}, {18, 52}, {25, 58},
        {32, 66}, {40, 74}, {48, 82}, {55, 88}, {63, 92},
        {70, 95}, {78, 99}
    };
    private static final int[][] SNAKES_FAST = {
        {30, 7}, {50, 22}, {68, 41}, {85, 60}, {96, 70}
    };

    // Snake Nest: nasty snakes, few ladders — tough games
    private static final int[][] LADDERS_NEST = {
        {6, 20}, {22, 40}, {44, 58}, {64, 80}, {86, 97}
    };
    private static final int[][] SNAKES_NEST = {
        {11, 2}, {17, 5}, {29, 9}, {37, 14}, {45, 19},
        {53, 27}, {61, 33}, {69, 39}, {77, 46}, {84, 52},
        {91, 59}, {95, 66}, {99, 88}
    };

    private final int numPlayers;
    private final int[] pos;      // 0..100 per player
    private final Random rnd = new Random();

    private final int[][] ladders;
    private final int[][] snakes;

    private int current;
    private int dice = -1;
    private boolean finished = false;
    private int winner = -1;

    // info about the last applied move, for animation
    public int lastFrom, lastTo = -1;   // walked squares
    public int lastJumpTo = -1;         // ladder/snake destination (-1 = none)
    public boolean lastJumpIsLadder;

    public SnakeGame(int numPlayers, int layout) {
        this.numPlayers = numPlayers;
        pos = new int[numPlayers];
        switch (layout) {
            case 1:
                ladders = LADDERS_FAST; snakes = SNAKES_FAST; break;
            case 2:
                ladders = LADDERS_NEST; snakes = SNAKES_NEST; break;
            case 3: {
                Random r = new Random(rnd.nextLong());
                ladders = genLadders(r);
                snakes = genSnakes(r);
                break;
            }
            default:
                ladders = LADDERS_CLASSIC; snakes = SNAKES_CLASSIC;
        }
    }

    public int[][] ladders() { return ladders; }
    public int[][] snakes() { return snakes; }
    public int numPlayers() { return numPlayers; }
    public int getCurrent() { return current; }
    public int getDice() { return dice; }
    public boolean isFinished() { return finished; }
    public int getWinner() { return winner; }
    public int posOf(int p) { return pos[p]; }

    public int roll() {
        dice = 1 + rnd.nextInt(6);
        return dice;
    }

    /** Target square before snakes/ladders, or -1 if overshoot (stay). */
    public int targetOf(int d) {
        int t = pos[current] + d;
        return t > 100 ? -1 : t;
    }

    /** Apply the rolled dice: walk, then snake/ladder, then win/turn logic. */
    public void move() {
        if (dice < 0 || finished) return;
        int cur = current;
        lastFrom = pos[cur];
        int t = targetOf(dice);
        if (t < 0) {
            // overshoot: stay put
            lastTo = lastFrom;
            lastJumpTo = -1;
        } else {
            lastTo = t;
            lastJumpTo = -1;
            for (int[] l : ladders) if (l[0] == t) {
                lastJumpTo = l[1]; lastJumpIsLadder = true; break;
            }
            if (lastJumpTo < 0) for (int[] s : snakes) if (s[0] == t) {
                lastJumpTo = s[1]; lastJumpIsLadder = false; break;
            }
            int finalPos = lastJumpTo >= 0 ? lastJumpTo : lastTo;
            pos[cur] = finalPos;
            if (finalPos == 100) {
                finished = true;
                winner = cur;
            }
        }
        // extra turn on 6, otherwise next player
        if (dice != 6 || finished) current = (current + 1) % numPlayers;
        dice = -1;
    }

    // ---------- random layout generation ----------

    /** 8-12 ladders climbing 8..45 squares, no square used twice. */
    private static int[][] genLadders(Random r) {
        Set<Integer> used = new HashSet<>();
        used.add(1); used.add(100);
        List<int[]> out = new ArrayList<>();
        int want = 8 + r.nextInt(5);
        int guard = 0;
        while (out.size() < want && guard++ < 400) {
            int from = 2 + r.nextInt(90);
            if (used.contains(from)) continue;
            int to = from + 8 + r.nextInt(38);
            if (to > 99) continue;
            used.add(from); used.add(to);
            out.add(new int[]{from, to});
        }
        return out.toArray(new int[0][]);
    }

    /** 5-9 snakes sliding down 8..45 squares, no square used twice. */
    private static int[][] genSnakes(Random r) {
        Set<Integer> used = new HashSet<>();
        used.add(1); used.add(100);
        List<int[]> out = new ArrayList<>();
        int want = 5 + r.nextInt(5);
        int guard = 0;
        while (out.size() < want && guard++ < 400) {
            int head = 12 + r.nextInt(86);
            if (used.contains(head)) continue;
            int tail = head - (8 + r.nextInt(38));
            if (tail < 2) continue;
            used.add(head); used.add(tail);
            out.add(new int[]{head, tail});
        }
        return out.toArray(new int[0][]);
    }
}