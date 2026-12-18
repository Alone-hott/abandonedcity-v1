package com.abandonedcities.worldgen;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic layout of the whole world: one city per 800x800 cell, highways between
 * neighbouring cities and one village next to every highway. Everything is a pure function of
 * the world seed, so every chunk can compute what it needs without looking at its neighbours.
 */
final class WorldPlan {
    private WorldPlan() {}

    static final int CELL = 800;
    static final int ROAD_Y = 70;
    static final int HALF_W = 6;
    static final int VILLAGE_R = 24;

    record City(int cx, int cz, int n, int x0, int z0, int size, long seed, int riverLot) {
        int midStreet() { return n / 2; }
        int streetX() { return x0 + 24 * midStreet() + 3; }
        int streetZ() { return z0 + 24 * midStreet() + 3; }

        boolean contains(int x, int z, int margin) {
            return x >= x0 - margin && x < x0 + size + margin && z >= z0 - margin && z < z0 + size + margin;
        }
    }

    record Seg(boolean horiz, int fixed, int from, int to) {
        int offset(int x, int z) { return horiz ? z - fixed : x - fixed; }
        int along(int x, int z) { return horiz ? x : z; }

        boolean covers(int x, int z, int hw) {
            if (Math.abs(offset(x, z)) > hw) return false;
            int a = along(x, z);
            return a >= from - hw && a <= to + hw;
        }
    }

    record Village(int cx, int cz, Seg path, long seed) {}

    record Edge(City a, City b, Seg[] segs, Village village) {}

    record ChunkPlan(City city, List<Edge> edges) {
        static ChunkPlan of(long ws, int chunkX, int chunkZ) {
            int ci = Math.floorDiv(chunkX * 16 + 8 + CELL / 2, CELL);
            int cj = Math.floorDiv(chunkZ * 16 + 8 + CELL / 2, CELL);
            List<Edge> edges = new ArrayList<>(4);
            edges.add(edge(ws, ci - 1, cj, true));
            edges.add(edge(ws, ci, cj, true));
            edges.add(edge(ws, ci, cj - 1, false));
            edges.add(edge(ws, ci, cj, false));
            return new ChunkPlan(WorldPlan.city(ws, ci, cj), edges);
        }
    }

    static Seg seg(boolean horiz, int fixed, int p, int q) {
        return new Seg(horiz, fixed, Math.min(p, q), Math.max(p, q));
    }

    static City city(long ws, int cellX, int cellZ) {
        long s = Rng.h(ws, cellX, cellZ, 0xC17L);
        boolean spawnCell = cellX == 0 && cellZ == 0; // a city always sits on the world origin (spawn)
        int jx = spawnCell ? 0 : (int) (Rng.d(s, 1, 0, 0) * 300) - 150;
        int jz = spawnCell ? 0 : (int) (Rng.d(s, 2, 0, 0) * 300) - 150;
        int n = 8 + (int) (Rng.d(s, 3, 0, 0) * 5); // 8..12 lots per side
        int size = n * 24 + 7;
        int cx = cellX * CELL + jx;
        int cz = cellZ * CELL + jz;
        int riverLot = Rng.d(s, 4, 0, 0) < 0.7 ? 1 + (int) (Rng.d(s, 5, 0, 0) * (n - 2)) : -1;
        return new City(cx, cz, n, cx - size / 2, cz - size / 2, size, s, riverLot);
    }

    static Edge edge(long ws, int cellX, int cellZ, boolean east) {
        City a = city(ws, cellX, cellZ);
        City b = east ? city(ws, cellX + 1, cellZ) : city(ws, cellX, cellZ + 1);
        Seg s1, s2, s3;
        if (east) {
            int az = a.streetZ(), bz = b.streetZ(), mid = (a.cx() + b.cx()) / 2;
            s1 = seg(true, az, a.cx(), mid);
            s2 = seg(false, mid, az, bz);
            s3 = seg(true, bz, mid, b.cx());
        } else {
            int ax = a.streetX(), bx = b.streetX(), mid = (a.cz() + b.cz()) / 2;
            s1 = seg(false, ax, a.cz(), mid);
            s2 = seg(true, mid, ax, bx);
            s3 = seg(false, bx, mid, b.cz());
        }
        Seg[] segs = {s1, s2, s3};
        return new Edge(a, b, segs, village(ws, a, b, segs, cellX, cellZ, east));
    }

    private static Village village(long ws, City a, City b, Seg[] segs, int cellX, int cellZ, boolean east) {
        Seg best = segs[0];
        for (Seg s : segs) {
            if (s.to() - s.from() > best.to() - best.from()) best = s;
        }
        if (best.to() - best.from() < 160) return null;
        long vs = Rng.h(ws, cellX, cellZ, east ? 77 : 78);
        int side = Rng.d(vs, 1, 0, 0) < 0.5 ? -1 : 1;
        int along = (best.from() + best.to()) / 2 + (int) (Rng.d(vs, 2, 0, 0) * 60) - 30;
        int off = side * 44;
        int hw = HALF_W + 1;
        int vx, vz;
        Seg path;
        if (best.horiz()) {
            vx = along;
            vz = best.fixed() + off;
            path = seg(false, vx, best.fixed() + side * hw, vz);
        } else {
            vz = along;
            vx = best.fixed() + off;
            path = seg(true, vz, best.fixed() + side * hw, vx);
        }
        int m = VILLAGE_R + 12;
        if (a.contains(vx, vz, m) || b.contains(vx, vz, m)) return null;
        return new Village(vx, vz, path, vs);
    }
}
