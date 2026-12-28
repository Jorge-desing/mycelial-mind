package com.alex.mycelialmind.world;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;

/**
 * SimpleTiledModel Wave Function Collapse (mxgmn/WaveFunctionCollapse, MIT-style)
 * for generating deterministic modular mycelial cavern/outbreak floor layouts.
 */
public final class WfcCavernLayout {
    public enum Tile {
        STONE(0, 0, 0, 0),
        MYCELIUM_EDGE(0, 1, 1, 0),
        MYCELIUM_EDGE_NE(0, 0, 1, 1),
        MYCELIUM_EDGE_SE(1, 0, 0, 1),
        MYCELIUM_EDGE_SW(1, 1, 0, 0),
        MYCELIUM_BORDER_N(0, 1, 1, 1),
        MYCELIUM_BORDER_E(1, 0, 1, 1),
        MYCELIUM_BORDER_S(1, 1, 0, 1),
        MYCELIUM_BORDER_W(1, 1, 1, 0),
        MYCELIUM_CORE(1, 1, 1, 1),
        VENT_PATCH(1, 1, 1, 1);
        final int n, e, s, w;

        Tile(int n, int e, int s, int w) {
            this.n = n;
            this.e = e;
            this.s = s;
            this.w = w;
        }

        public int north() {
            return n;
        }

        public int east() {
            return e;
        }

        public int south() {
            return s;
        }

        public int west() {
            return w;
        }

        public boolean isMycelial() {
            return this != STONE;
        }
    }

    private WfcCavernLayout() {}

    public static Tile[][] generate(int width, int height, long seed) {
        if (width <= 0 || height <= 0) {
            return new Tile[0][0];
        }
        Tile[] all = Tile.values();
        int nTiles = all.length;
        int fullMask = (1 << nTiles) - 1;
        Random rng = new Random(seed);
        int[][] compat = buildCompatibilityTables(all);

        int[][] wave = new int[height][width];
        for (int attempt = 0; attempt < 16; attempt++) {
            if (trySolveWave(wave, width, height, fullMask, nTiles, compat, rng)) {
                return decodeSolvedWave(wave, width, height, all);
            }
        }
        return buildFallbackGrid(width, height);
    }

    public static boolean verifyAdjacency(Tile[][] grid) {
        if (grid == null || grid.length == 0 || grid[0] == null || grid[0].length == 0) {
            return false;
        }
        int height = grid.length;
        int width = grid[0].length;
        for (int y = 0; y < height; y++) {
            Tile[] row = grid[y];
            if (row == null || row.length != width) {
                return false;
            }
            for (int x = 0; x < width; x++) {
                if (!verifyCellAdjacency(grid, x, y, width, height)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean verifyCellAdjacency(Tile[][] grid, int x, int y, int width, int height) {
        Tile cell = grid[y][x];
        if (cell == null) {
            return false;
        }
        if (x + 1 < width && (grid[y][x + 1] == null || cell.east() != grid[y][x + 1].west())) {
            return false;
        }
        return y + 1 >= height
                || (grid[y + 1] != null && grid[y + 1][x] != null && cell.south() == grid[y + 1][x].north());
    }

    private static int[][] buildCompatibilityTables(Tile[] all) {
        int nTiles = all.length;
        int[][] compat = new int[4][nTiles];
        for (int i = 0; i < nTiles; i++) {
            populateTileCompatibility(all, compat, i, nTiles);
        }
        return compat;
    }

    private static void populateTileCompatibility(Tile[] all, int[][] compat, int i, int nTiles) {
        for (int j = 0; j < nTiles; j++) {
            if (all[i].n == all[j].s) compat[0][i] |= 1 << j;
            if (all[i].e == all[j].w) compat[1][i] |= 1 << j;
            if (all[i].s == all[j].n) compat[2][i] |= 1 << j;
            if (all[i].w == all[j].e) compat[3][i] |= 1 << j;
        }
    }

    private static boolean trySolveWave(
            int[][] wave, int width, int height, int fullMask, int nTiles, int[][] compat, Random rng) {
        for (int y = 0; y < height; y++) {
            Arrays.fill(wave[y], fullMask);
        }
        while (true) {
            int[] best = findLowestEntropyCell(wave, width, height, nTiles);
            if (best[0] == -2) {
                return false;
            }
            if (best[0] < 0) {
                return true;
            }
            int bx = best[0];
            int by = best[1];
            wave[by][bx] = pickRandomCollapsedMask(wave[by][bx], nTiles, rng);
            if (!propagateFromCell(wave, width, height, nTiles, compat, bx, by)) {
                return false;
            }
        }
    }

    private static int[] findLowestEntropyCell(int[][] wave, int width, int height, int nTiles) {
        int bestX = -1;
        int bestY = -1;
        int bestCount = nTiles + 1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int c = Integer.bitCount(wave[y][x]);
                if (c == 0) {
                    return new int[] {-2, -2};
                }
                if (c > 1 && c < bestCount) {
                    bestCount = c;
                    bestX = x;
                    bestY = y;
                }
            }
        }
        return new int[] {bestX, bestY};
    }

    private static int pickRandomCollapsedMask(int mask, int nTiles, Random rng) {
        int pickIdx = rng.nextInt(Integer.bitCount(mask));
        for (int t = 0; t < nTiles; t++) {
            if ((mask & (1 << t)) != 0) {
                if (pickIdx == 0) {
                    return 1 << t;
                }
                pickIdx--;
            }
        }
        return 0;
    }

    private static boolean propagateFromCell(
            int[][] wave, int width, int height, int nTiles, int[][] compat, int startX, int startY) {
        int[][] dirs = {{0, -1, 0}, {1, 0, 1}, {0, 1, 2}, {-1, 0, 3}};
        Deque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[] {startX, startY});
        while (!stack.isEmpty()) {
            int[] cur = stack.pop();
            int curMask = wave[cur[1]][cur[0]];
            for (int[] d : dirs) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                if (nx < 0 || nx >= width || ny < 0 || ny >= height) {
                    continue;
                }
                int after = wave[ny][nx] & computeAllowedNeighborMask(curMask, nTiles, compat[d[2]]);
                if (after == 0) {
                    return false;
                }
                if (after != wave[ny][nx]) {
                    wave[ny][nx] = after;
                    stack.push(new int[] {nx, ny});
                }
            }
        }
        return true;
    }

    private static int computeAllowedNeighborMask(int curMask, int nTiles, int[] table) {
        int allowed = 0;
        for (int t = 0; t < nTiles; t++) {
            if ((curMask & (1 << t)) != 0) {
                allowed |= table[t];
            }
        }
        return allowed;
    }

    private static Tile[][] decodeSolvedWave(int[][] wave, int width, int height, Tile[] all) {
        Tile[][] out = new Tile[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                out[y][x] = all[Integer.numberOfTrailingZeros(wave[y][x])];
            }
        }
        return out;
    }

    private static Tile[][] buildFallbackGrid(int width, int height) {
        Tile[][] fallback = new Tile[height][width];
        for (int y = 0; y < height; y++) {
            Arrays.fill(fallback[y], Tile.MYCELIUM_CORE);
        }
        return fallback;
    }
}
