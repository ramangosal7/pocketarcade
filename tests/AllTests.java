package io.github.ramangosal7.pocketarcade;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;

/**
 * Local-only rule tests + full-game simulations for Pocket Arcade engines.
 * Run: see tests/run.sh (compiles Game/SnakeGame + this file on the JVM).
 */
public class AllTests {

    static int passed = 0, failed = 0;

    static void check(boolean cond, String name) {
        if (cond) { passed++; System.out.println("  PASS  " + name); }
        else { failed++; System.out.println("  FAIL  " + name); }
    }

    // ---------- reflection helpers (fields are private) ----------

    static void setInt(Object o, String field, int v) {
        try {
            Field f = o.getClass().getDeclaredField(field);
            f.setAccessible(true); f.setInt(o, v);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static int getInt(Object o, String field) {
        try {
            Field f = o.getClass().getDeclaredField(field);
            f.setAccessible(true); return f.getInt(o);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static int[][] positions(Game g) {
        try {
            Field f = Game.class.getDeclaredField("positions");
            f.setAccessible(true); return (int[][]) f.get(g);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    static int[] pos(SnakeGame s) {
        try {
            Field f = SnakeGame.class.getDeclaredField("pos");
            f.setAccessible(true); return (int[]) f.get(s);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    // ---------- Ludo tests ----------

    static void ludoTests() {
        System.out.println("== Ludo ==");

        // L1: leaving the yard requires a 6
        Game g = new Game(new int[]{0, 2});
        setInt(g, "dice", 5);
        check(g.movableTokens().isEmpty(), "L1a yard stuck on non-6");
        check(!g.move(0), "L1b move from yard on non-6 rejected");
        setInt(g, "dice", 6);
        check(g.movableTokens().size() == 4, "L1c all four leave on 6");
        g.move(0);
        check(positions(g)[0][0] == 0, "L1d token enters track at rel 0");

        // L2: normal move advances exactly `dice`
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 3;
        setInt(g, "dice", 4);
        g.move(0);
        check(positions(g)[0][0] == 7, "L2 advance by dice");

        // L3: overshoot of the home column is illegal
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 54;
        setInt(g, "dice", 3);
        check(!g.movableTokens().contains(0), "L3a overshoot not movable");
        check(!g.move(0), "L3b overshoot move rejected");

        // L4: capture on a non-safe cell sends opponent to yard
        g = new Game(new int[]{0, 2}); // p0 start idx 0, p1 start idx 26
        // opponent on track idx 5 (NOT in SAFE), rel to p1 = (5-26+52)%52 = 31
        positions(g)[1][0] = 31;
        positions(g)[0][0] = 1;
        setInt(g, "dice", 4); // 1+4 = 5 -> track idx 5
        g.move(0);
        check(positions(g)[1][0] == Game.IN_YARD, "L4a opponent sent to yard");
        check(g.lastCaptures.size() == 1, "L4b capture recorded");
        check(g.lastCaptures.get(0).length == 4
                        && g.lastCaptures.get(0)[3] == 0,
                "L4c capture records the captured token index");

        // L4d: the right token index is recorded when several are stacked
        g = new Game(new int[]{0, 2});
        positions(g)[1][2] = 31; // opponent TOKEN 2 on unsafe track idx 5
        positions(g)[1][3] = 31; // and token 3 too (stacked)
        positions(g)[0][0] = 1;
        setInt(g, "dice", 4);
        g.move(0);
        boolean t2 = false, t3 = false;
        for (int[] cap : g.lastCaptures) {
            if (cap[3] == 2) t2 = true;
            if (cap[3] == 3) t3 = true;
        }
        check(t2 && t3 && g.lastCaptures.size() == 2,
                "L4d both stacked tokens captured, indices recorded");

        // L13: capturing an opponent grants a bonus roll (Ludo King rule)
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 19;
        positions(g)[1][0] = 46; // lands on abs idx 20 (non-safe)
        setInt(g, "dice", 1);
        g.move(0);
        check(positions(g)[0][0] == 20 && positions(g)[1][0] == Game.IN_YARD
                        && g.getCurrent() == 0,
                "L13 capture grants bonus roll");

        // L5: no capture on a safe (star) cell — track idx 8
        g = new Game(new int[]{0, 2});
        positions(g)[1][0] = (8 - 26 + 52) % 52; // rel 34 -> idx 8 (safe)
        positions(g)[0][0] = 3;
        setInt(g, "dice", 5); // 3+5 = 8
        g.move(0);
        check(positions(g)[1][0] != Game.IN_YARD, "L5a safe cell: no capture");
        check(g.lastCaptures.isEmpty(), "L5b no capture recorded");

        // L6: exact roll into center + bonus turn (the v1.1.0 fix)
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 54;
        setInt(g, "dice", 2);
        g.move(0);
        check(positions(g)[0][0] == Game.HOME, "L6a token reaches HOME");
        check(g.getCurrent() == 0, "L6b home grants extra roll");

        // L7: turn passes on an ordinary move
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 5;
        setInt(g, "dice", 2);
        g.move(0);
        check(g.getCurrent() == 1, "L7 turn passes");

        // L8: six counter persists across an extra-turn move
        // (after roll#1 was a 6 and moved; counter must still be 1 so
        //  a second 6 -> 2 and a third 6 -> forfeit in onLudoRoll)
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 5;
        setInt(g, "dice", 6);
        setInt(g, "consecutiveSixes", 1);
        g.move(0);
        check(g.getCurrent() == 0, "L8a six gives extra turn");
        check(g.sixCount() == 1, "L8b six counter survives the move");

        // L9: counter cleared when the turn passes
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 5;
        setInt(g, "dice", 2);
        setInt(g, "consecutiveSixes", 2);
        g.move(0);
        check(g.sixCount() == 0, "L9 counter cleared on turn pass");

        // L10: passTurn resets the counter
        g = new Game(new int[]{0, 2});
        setInt(g, "consecutiveSixes", 2);
        g.passTurn();
        check(g.sixCount() == 0 && g.getCurrent() == 1, "L10 passTurn resets");

        // L11: fourth token home wins
        g = new Game(new int[]{0, 2});
        int[][] p = positions(g);
        p[0][0] = 54; p[0][1] = 56; p[0][2] = 56; p[0][3] = 56;
        setInt(g, "dice", 2);
        g.move(0);
        check(g.isFinished() && g.getWinner() == 0, "L11 all-home wins");

        // L12: move() consumes the dice (no double-move)
        g = new Game(new int[]{0, 2});
        positions(g)[0][0] = 5;
        setInt(g, "dice", 2);
        g.move(0);
        check(g.getDice() == -1 && g.movableTokens().isEmpty(),
                "L12 dice consumed after move");
    }

    // ---------- Snake & Ladder tests ----------

    static void snakeTests() {
        System.out.println("== Snake & Ladder ==");

        // S1: ladder climb (classic 1 -> 38)
        SnakeGame s = new SnakeGame(2, 0);
        pos(s)[0] = 0;
        setInt(s, "dice", 1);
        s.move();
        check(pos(s)[0] == 38 && s.lastJumpIsLadder, "S1 ladder 1->38");

        // S2: snake slide (classic 16 -> 6)
        s = new SnakeGame(2, 0);
        pos(s)[0] = 10;
        setInt(s, "dice", 6);
        s.move();
        check(pos(s)[0] == 6 && !s.lastJumpIsLadder, "S2 snake 16->6");

        // S3: overshoot stays put and passes the turn
        s = new SnakeGame(2, 0);
        pos(s)[0] = 98;
        setInt(s, "dice", 5);
        check(s.targetOf(5) == -1, "S3a targetOf reports overshoot");
        s.move();
        check(pos(s)[0] == 98 && s.getCurrent() == 1, "S3b stays, turn passes");

        // S4: exact 100 wins
        s = new SnakeGame(2, 0);
        pos(s)[0] = 95;
        setInt(s, "dice", 5);
        s.move();
        check(s.isFinished() && s.getWinner() == 0, "S4 exact 100 wins");

        // S5: ladder into 100 wins (classic 80 -> 100)
        s = new SnakeGame(2, 0);
        pos(s)[0] = 75;
        setInt(s, "dice", 5);
        s.move();
        check(s.isFinished() && pos(s)[0] == 100, "S5 ladder to 100 wins");

        // S6: a 6 grants an extra turn
        s = new SnakeGame(2, 0);
        pos(s)[0] = 5;
        setInt(s, "dice", 6);
        s.move();
        check(pos(s)[0] == 11 && s.getCurrent() == 0, "S6 six goes again");

        // S7: move before roll is a no-op
        s = new SnakeGame(2, 0);
        s.move();
        check(pos(s)[0] == 0 && s.getCurrent() == 0, "S7 move before roll ignored");

        // S8: layout sanity for all four boards (incl. 20 random ones)
        boolean ok = true;
        for (int layout = 0; layout < 4; layout++) {
            for (int trial = 0; trial < (layout == 3 ? 20 : 1); trial++) {
                SnakeGame x = new SnakeGame(2, layout);
                ok &= saneLayout(x.ladders(), true);
                ok &= saneLayout(x.snakes(), false);
            }
        }
        check(ok, "S8 all layouts: endpoints in range, unique feet, correct direction");
    }

    static boolean saneLayout(int[][] pairs, boolean ladder) {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int[] pr : pairs) {
            int from = pr[0], to = pr[1];
            if (from < 1 || from > 99 || to < 2 || to > 100) return false;
            if (ladder ? to <= from : to >= from) return false;
            if (!seen.add(from)) return false;
        }
        return true;
    }

    // ---------- full-game simulations ----------

    static void ludoSimulation(int games, Random rnd) {
        System.out.println("== Ludo simulation (" + games + " games) ==");
        int completed = 0, violations = 0;
        for (int i = 0; i < games; i++) {
            int[] pool = {0, 1, 2, 3};
            int n = 2 + rnd.nextInt(3);
            int[] cols = new int[n];
            for (int k = 0; k < n; k++) cols[k] = pool[k];
            Game g = new Game(cols);
            int turns = 0;
            while (!g.isFinished() && turns++ < 30000) {
                g.roll();
                List<Integer> mv = g.movableTokens();
                if (mv.isEmpty()) { g.passTurn(); continue; }
                int t = mv.get(rnd.nextInt(mv.size()));
                g.move(t);
                for (int p = 0; p < g.numPlayers(); p++)
                    for (int tk = 0; tk < Game.TOKENS; tk++) {
                        int r = g.positionsOf(p)[tk];
                        if (r < -1 || r > 56) { violations++; }
                    }
            }
            if (g.isFinished()) {
                completed++;
                boolean allHome = true;
                for (int tk = 0; tk < Game.TOKENS; tk++)
                    if (g.positionsOf(g.getWinner())[tk] != Game.HOME) allHome = false;
                if (!allHome) violations++;
            }
        }
        check(violations == 0, "SIM-L no invariant violations");
        System.out.println("      completed " + completed + "/" + games
                + " games (random play; stalls are legal)");
    }

    static void snakeSimulation(int gamesPerLayout, Random rnd) {
        System.out.println("== Snake simulation (4 layouts x "
                + gamesPerLayout + ") ==");
        int violations = 0, completed = 0, total = 0;
        for (int layout = 0; layout < 4; layout++) {
            for (int i = 0; i < gamesPerLayout; i++) {
                total++;
                SnakeGame s = new SnakeGame(2 + rnd.nextInt(3), layout);
                int turns = 0;
                while (!s.isFinished() && turns++ < 5000) {
                    s.roll();
                    s.move();
                    for (int p = 0; p < s.numPlayers(); p++) {
                        int v = s.posOf(p);
                        if (v < 0 || v > 100) violations++;
                    }
                    // position may only drop via a snake bite
                    if (s.lastJumpTo < 0 && s.lastTo < s.lastFrom
                            && s.lastFrom > 0) violations++;
                }
                if (s.isFinished()) {
                    completed++;
                    if (s.posOf(s.getWinner()) != 100) violations++;
                }
            }
        }
        check(violations == 0, "SIM-S no invariant violations");
        System.out.println("      completed " + completed + "/" + total
                + " games");
    }

    public static void main(String[] args) {
        Random rnd = new Random(42);
        ludoTests();
        snakeTests();
        ludoSimulation(300, rnd);
        snakeSimulation(100, rnd);
        System.out.println("\nRESULT: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
