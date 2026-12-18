package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Builds one column (x, z) of a city. City grid: 24-block pitch, 7-block streets,
 * 17x17 lots (2-block sidewalk ring + 13x13 building footprint).
 */
final class CityGen {
    private CityGen() {}

    private static final int Y = WorldPlan.ROAD_Y;

    static final int SKY = 0, APT = 1, SHOP = 2, MARKET = 3, PARK = 4, POND = 5, PARKING = 6;

    private static final Block[] SKY_WALLS = {Blocks.GRAY_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA, Blocks.BLACK_CONCRETE};
    private static final Block[] SKY_GLASS = {Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.GLASS, Blocks.CYAN_STAINED_GLASS};
    private static final Block[] APT_WALLS = {Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.TERRACOTTA};
    private static final Block[] SHOP_WALLS = {Blocks.BRICKS, Blocks.WHITE_CONCRETE, Blocks.ORANGE_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.YELLOW_TERRACOTTA};
    private static final Block[] MARKET_WALLS = {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.BLUE_TERRACOTTA};

    private static final BlockState FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();
    private static final BlockState ROOF = Blocks.STONE_BRICKS.defaultBlockState();

    record Lot(int type, int floors, int hCut, BlockState wall, BlockState glass, long key, double dm, ResourceLocation loot) {}

    static Lot lotOf(WorldPlan.City c, int lotX, int lotZ) {
        long cs = c.seed();
        double t = Rng.d(cs, lotX, lotZ, 1);
        double r2 = Rng.d(cs, lotX, lotZ, 2);
        double mid = (c.n() - 1) / 2.0;
        double d = Math.max(Math.abs(lotX - mid), Math.abs(lotZ - mid)) / (c.n() / 2.0);
        int type;
        int floors = 0;
        if (d < 0.4) {
            if (t < 0.8) { type = SKY; floors = 12 + (int) (r2 * 10); } else type = PARK;
        } else if (d < 0.75) {
            if (t < 0.45) { type = APT; floors = 5 + (int) (r2 * 6); }
            else if (t < 0.65) { type = MARKET; floors = 2; }
            else if (t < 0.85) { type = SHOP; floors = 3 + (int) (r2 * 2); }
            else if (t < 0.93) type = PARK;
            else type = POND;
        } else {
            if (t < 0.35) { type = SHOP; floors = 2; }
            else if (t < 0.5) { type = MARKET; floors = 2; }
            else if (t < 0.68) type = PARKING;
            else if (t < 0.88) type = PARK;
            else type = POND;
        }
        int pick = (int) (Rng.d(cs, lotX, lotZ, 4) * 1000);
        Block wall = Blocks.STONE_BRICKS;
        Block glass = Blocks.GLASS;
        ResourceLocation loot = null;
        switch (type) {
            case SKY -> {
                wall = SKY_WALLS[pick % SKY_WALLS.length];
                glass = SKY_GLASS[(pick / 7) % SKY_GLASS.length];
                loot = Util.loot("chests/simple_dungeon");
            }
            case APT -> {
                wall = APT_WALLS[pick % APT_WALLS.length];
                loot = Util.loot("chests/village/village_plains_house");
            }
            case SHOP -> {
                wall = SHOP_WALLS[pick % SHOP_WALLS.length];
                loot = Util.loot("chests/village/village_toolsmith");
            }
            case MARKET -> {
                wall = MARKET_WALLS[pick % MARKET_WALLS.length];
                String[] shops = {"village_butcher", "village_fisher", "village_shepherd", "village_tannery"};
                loot = Util.loot("chests/village/" + shops[pick % shops.length]);
            }
            default -> { }
        }
        int totalH = floors * 4;
        int hCut = totalH + 10;
        if (floors > 0 && Rng.d(cs, lotX, lotZ, 5) < 0.6) {
            hCut = totalH - (int) (Rng.d(cs, lotX, lotZ, 6) * 0.4 * totalH);
        }
        double dm = 0.03 + Rng.d(cs, lotX, lotZ, 8) * 0.12;
        return new Lot(type, floors, hCut, wall.defaultBlockState(), glass.defaultBlockState(),
                Rng.h(cs, lotX, lotZ, 3), dm, loot);
    }

    static double decayAt(WorldPlan.City c, int lx, int lz) {
        double h = c.size() / 2.0;
        double d = Math.max(Math.abs(lx - h), Math.abs(lz - h)) / h;
        return 0.06 + 0.16 * d;
    }

    static void column(WorldGenLevel level, WorldPlan.City c, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        long cs = c.seed();
        int lx = x - c.x0(), lz = z - c.z0();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);

        // level the terrain: fill valleys/water up to the street level, cut hills down to it
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (int y = floor; y < Y; y++) Util.set(level, p, x, y, z, dirt);
        for (int y = Y + 1; y < top; y++) Util.set(level, p, x, y, z, Util.AIR);

        int ax = lx % 24, az = lz % 24, lotX = lx / 24, lotZ = lz / 24;
        boolean sx = ax < 7, sz = az < 7;
        double decay = decayAt(c, lx, lz);
        double r = Rng.d(cs, x, z, 11);

        if (lotX == c.riverLot()) {
            river(level, p, cs, x, z, lx, lz, ax, az, decay, r);
            return;
        }

        if (sx || sz) {
            BlockState s;
            if (sx && sz) {
                s = Util.asphalt(r, decay);
            } else {
                int u = sx ? lz : lx;
                int across = sx ? ax : az;
                if (across == 3 && (u % 8) < 5 && r > decay) s = Blocks.YELLOW_CONCRETE.defaultBlockState();
                else s = Util.asphalt(r, decay);
                streetCar(level, p, x, z, cs, sx ? lotX : 1000 + lotZ, u, across);
            }
            Util.set(level, p, x, Y, z, s);
            if (s.is(Blocks.GRASS_BLOCK)) weeds(level, p, x, z, cs);
            return;
        }

        int ox = ax - 7, oz = az - 7;
        if (ox < 2 || ox > 14 || oz < 2 || oz > 14) {
            sidewalk(level, p, cs, x, z, ox, oz, lotX, lotZ, decay, r);
            return;
        }
        int ix = ox - 2, iz = oz - 2;
        Lot lot = lotOf(c, lotX, lotZ);
        switch (lot.type()) {
            case PARK -> park(level, p, cs, x, z, ix, iz);
            case POND -> pond(level, p, cs, x, z, ix, iz);
            case PARKING -> parking(level, p, cs, x, z, ix, iz, lotX, lotZ, decay, r);
            default -> buildingColumn(level, p, lot, x, z, ix, iz);
        }
    }

    private static void river(WorldGenLevel level, BlockPos.MutableBlockPos p, long cs, int x, int z,
                              int lx, int lz, int ax, int az, double decay, double r) {
        BlockState water = Blocks.WATER.defaultBlockState();
        if (az < 7) { // street crossing the river = bridge
            Util.set(level, p, x, Y - 5, z, Blocks.GRAVEL.defaultBlockState());
            for (int y = Y - 4; y < Y; y++) Util.set(level, p, x, y, z, water);
            BlockState s = (az == 3 && (lx % 8) < 5 && r > decay)
                    ? Blocks.YELLOW_CONCRETE.defaultBlockState() : Util.asphalt(r, decay);
            Util.set(level, p, x, Y, z, s);
            if ((az == 0 || az == 6) && Rng.d(cs, x, z, 12) < 0.75) {
                Util.set(level, p, x, Y + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
            return;
        }
        if (ax == 0 || ax == 23) { // embankment wall
            for (int y = Y - 5; y <= Y; y++) {
                BlockState w = Rng.d(cs, x, y, z) < 0.2
                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
                Util.set(level, p, x, y, z, w);
            }
            if (lz % 4 == 0 && Rng.d(cs, x, z, 13) < 0.7) {
                Util.set(level, p, x, Y + 1, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            }
            return;
        }
        Util.set(level, p, x, Y - 5, z, Blocks.GRAVEL.defaultBlockState());
        for (int y = Y - 4; y < Y; y++) Util.set(level, p, x, y, z, water);
        Util.set(level, p, x, Y, z, Util.AIR);
    }

    private static void streetCar(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, long cs,
                                  int streetId, int u, int across) {
        int off = u % 12;
        if (off < 8) return; // keeps cars out of intersections
        int lane, vv;
        if (across == 1 || across == 2) { lane = 0; vv = across - 1; }
        else if (across == 4 || across == 5) { lane = 1; vv = across - 4; }
        else return;
        int seg = u / 12;
        if (Rng.d(cs, streetId, seg * 2L + lane, 21) >= 0.15) return;
        long key = Rng.h(cs, streetId, seg * 2L + lane, 22);
        for (int dy = 1; dy <= 2; dy++) {
            BlockState s = Util.car(key, off - 8, vv, dy);
            if (s != null) Util.set(level, p, x, Y + dy, z, s);
        }
    }

    private static void weeds(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, long cs) {
        BlockState pl = Util.plant(Rng.d(cs, x, z, 14));
        if (pl != null) Util.set(level, p, x, Y + 1, z, pl);
    }

    private static void sidewalk(WorldGenLevel level, BlockPos.MutableBlockPos p, long cs, int x, int z,
                                 int ox, int oz, int lotX, int lotZ, double decay, double r) {
        BlockState s;
        if (r < decay * 0.5) s = Blocks.GRASS_BLOCK.defaultBlockState();
        else if (r < decay) s = Blocks.COARSE_DIRT.defaultBlockState();
        else s = Blocks.SMOOTH_STONE.defaultBlockState();
        Util.set(level, p, x, Y, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) weeds(level, p, x, z, cs);
        // street lamps (poles) in the lot corners
        if ((ox == 0 || ox == 16) && (oz == 0 || oz == 16)
                && Rng.d(cs, lotX * 17L + ox, lotZ * 17L + oz, 15) < 0.6) {
            for (int dy = 1; dy <= 4; dy++) Util.set(level, p, x, Y + dy, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
            if (Rng.d(cs, x, z, 16) < 0.25) Util.set(level, p, x, Y + 5, z, Blocks.LANTERN.defaultBlockState());
        }
    }

    private static void park(WorldGenLevel level, BlockPos.MutableBlockPos p, long cs, int x, int z, int ix, int iz) {
        Util.set(level, p, x, Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
        boolean trunk = ix == 6 && iz == 6;
        if (trunk) {
            for (int dy = 1; dy <= 5; dy++) Util.set(level, p, x, Y + dy, z, Blocks.OAK_LOG.defaultBlockState());
        } else {
            weeds(level, p, x, z, cs);
        }
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int dy = 3; dy <= 8; dy++) {
            double ddx = ix - 6, ddz = iz - 6, ddy = dy - 6;
            if (ddx * ddx + ddz * ddz + ddy * ddy <= 10.5 && !(trunk && dy <= 5) && Rng.d(cs, x, dy, z) < 0.85) {
                Util.set(level, p, x, Y + dy, z, leaf);
            }
        }
    }

    private static void pond(WorldGenLevel level, BlockPos.MutableBlockPos p, long cs, int x, int z, int ix, int iz) {
        double dd = Math.hypot(ix - 6, iz - 6);
        if (dd < 5.0) {
            Util.set(level, p, x, Y - 4, z, Blocks.CLAY.defaultBlockState());
            for (int y = Y - 3; y < Y; y++) Util.set(level, p, x, y, z, Blocks.WATER.defaultBlockState());
            Util.set(level, p, x, Y, z, Util.AIR);
        } else if (dd < 6.3) {
            Util.set(level, p, x, Y, z, Blocks.SAND.defaultBlockState());
        } else {
            Util.set(level, p, x, Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
            weeds(level, p, x, z, cs);
        }
    }

    private static void parking(WorldGenLevel level, BlockPos.MutableBlockPos p, long cs, int x, int z,
                                int ix, int iz, int lotX, int lotZ, double decay, double r) {
        BlockState s = (ix % 4 == 0 && iz >= 1 && iz <= 11 && r > decay)
                ? Blocks.WHITE_CONCRETE.defaultBlockState() : Util.asphalt(r, decay * 0.6);
        Util.set(level, p, x, Y, z, s);
        int colSlot = (ix >= 1 && ix <= 2) ? 0 : (ix >= 5 && ix <= 6) ? 1 : (ix >= 9 && ix <= 10) ? 2 : -1;
        int row = (iz >= 1 && iz <= 4) ? 0 : (iz >= 8 && iz <= 11) ? 1 : -1;
        if (colSlot < 0 || row < 0) return;
        long lotKey = lotX * 31L + lotZ;
        if (Rng.d(cs, lotKey, colSlot * 2L + row, 31) >= 0.45) return;
        long key = Rng.h(cs, lotKey, colSlot * 2L + row, 32);
        int uu = row == 0 ? iz - 1 : iz - 8;
        int vv = (ix - 1) % 4;
        for (int dy = 1; dy <= 2; dy++) {
            BlockState cst = Util.car(key, uu, vv, dy);
            if (cst != null) Util.set(level, p, x, Y + dy, z, cst);
        }
    }

    private static void buildingColumn(WorldGenLevel level, BlockPos.MutableBlockPos p, Lot lot,
                                       int x, int z, int ix, int iz) {
        Util.set(level, p, x, Y, z, FLOOR);
        int totalH = lot.floors() * 4;
        for (int dyl = 0; dyl < totalH && dyl < lot.hCut(); dyl++) {
            BlockState s = building(lot, ix, iz, dyl, x, z);
            if (s != null) Util.put(level, p, x, Y + 1 + dyl, z, s, lot.loot());
        }
    }

    /** State of the building block at footprint (fx, fz), height dyl above the ground floor. Null = air. */
    static BlockState building(Lot l, int fx, int fz, int dyl, int x, int z) {
        int totalH = l.floors() * 4;
        if (dyl >= totalH || dyl >= l.hCut()) return null;
        double rr = Rng.d(l.key(), x, dyl, z);
        if (dyl >= l.hCut() - 5) { // ragged collapsed top
            double f = (dyl - (l.hCut() - 5)) / 5.0;
            if (rr < f * 0.7) return null;
        }
        int lvl = dyl & 3;
        if (lvl == 3) { // floor slab / roof
            if (Rng.d(l.key(), x, dyl + 500, z) < 0.10 + l.dm()) return null;
            return dyl == totalH - 1 ? ROOF : FLOOR;
        }
        boolean wallPos = fx == 0 || fx == 12 || fz == 0 || fz == 12;
        if (wallPos) {
            if (fz == 12 && fx == 6 && dyl < 2) return null; // front door
            int pp = (fx == 0 || fx == 12) ? fz : fx;
            boolean store = (l.type() == SHOP || l.type() == MARKET) && dyl < 3;
            boolean window = store ? (pp >= 2 && pp <= 10) : ((lvl == 1 || lvl == 2) && (pp & 1) == 1);
            if (window) return rr < 0.45 + l.dm() ? null : l.glass();
            if (rr < l.dm()) return null;
            if (rr < l.dm() + 0.05) return Blocks.MOSS_BLOCK.defaultBlockState();
            if (l.wall().is(Blocks.STONE_BRICKS)) {
                if (rr < l.dm() + 0.12) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                if (rr < l.dm() + 0.20) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            }
            return l.wall();
        }
        return interior(l, fx, fz, dyl, lvl, x, z);
    }

    private static BlockState interior(Lot l, int fx, int fz, int dyl, int lvl, int x, int z) {
        double r = Rng.d(l.key(), x, dyl + 900, z);
        switch (l.type()) {
            case MARKET -> {
                if (dyl == 0) {
                    if ((fx == 3 || fx == 9) && fz >= 2 && fz <= 9 && r < 0.8) return Blocks.BARREL.defaultBlockState();
                    if (fx == 1 && fz == 1) return Blocks.CHEST.defaultBlockState();
                    if (fx == 11 && fz == 1) return Blocks.CHEST.defaultBlockState();
                }
            }
            case SHOP -> {
                if (dyl == 0) {
                    if (fz == 8 && fx >= 3 && fx <= 9) return Blocks.SPRUCE_PLANKS.defaultBlockState();
                    if (fx == 11 && fz == 1) return Blocks.CHEST.defaultBlockState();
                }
            }
            case APT -> {
                if (fz == 6 && !(fx >= 5 && fx <= 6) && lvl < 3 && r > l.dm()) return l.wall();
                if (lvl == 0 && fx == 1 && fz == 1 && r < 0.35) return Blocks.CHEST.defaultBlockState();
            }
            case SKY -> {
                if (lvl == 0 && fx == 1 && fz == 1 && r < 0.2) return Blocks.CHEST.defaultBlockState();
            }
            default -> { }
        }
        return null;
    }
}
