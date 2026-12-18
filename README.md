# Abandoned Cities (Forge 1.20.1)

Adds the world type **Abandoned City** (Заброшенный город) to the Create World screen
(World Type button).

## What it generates
- Cities (every ~800 blocks; one always at spawn): street grid with markings, sidewalks, lamps,
  skyscrapers, apartment blocks, shops, supermarkets (shelves + loot chests), parks, ponds,
  parking lots, rusty cars, an optional river with bridges. Everything is cracked, overgrown
  and partly collapsed (more decay toward the outskirts).
- Highways between neighbouring cities (13 wide, lane markings, guard rails, wrecks):
  embankments, bridges with pillars over valleys/water, trenches and lit tunnels through hills.
- A ruined village beside every highway: unpaved cross paths, wooden houses, and a dirt road
  (terrain-following, no asphalt) down to the highway.
- Between all of that: normal vanilla terrain (forests, hills, mountains, lakes, rivers).

## Build / run
    ./gradlew runClient      # test in dev
    ./gradlew build          # jar -> build/libs/
Needs JDK 17. Then: Singleplayer -> Create New World -> World Type: "Abandoned City".

## Layout
- `worldgen/WorldPlan`   - deterministic map of cities / highways / villages (pure function of seed)
- `worldgen/CityGen`     - city columns, buildings, lots
- `worldgen/HighwayGen`  - highways
- `worldgen/VillageGen`  - villages and dirt roads
- `worldgen/AbandonedWorldFeature` - the feature that runs per chunk (only in this world type)
- `data/.../world_preset`, `dimension_type`, `forge/biome_modifier` - registration of the world type

## Tuning
Constants: `WorldPlan.CELL` (city spacing), `WorldPlan.ROAD_Y` (street/highway level),
`CityGen.lotOf` (what gets built where), `CityGen.decayAt` (amount of decay).
