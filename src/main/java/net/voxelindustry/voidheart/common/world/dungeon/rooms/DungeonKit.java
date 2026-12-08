package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTemplate;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The rooms a theme is made of. Landmarks are placed first, near the middle of the largest dungeons.
 * The hand built pockets stand in every theme, redrawn in its materials when placed.
 */
public record DungeonKit(List<RoomKind> landmarks, List<RoomKind> rooms)
{
    private static final RoomKind SANCTUM = RoomKind.leaf("sanctum", 4, 5, 2, 3, 2, TempleRooms::sanctum);
    private static final RoomKind MONOLITH_COURT = RoomKind.leaf("monolith_court", 4, 5, 2, 3, 2, TempleRooms::monolithCourt);
    private static final RoomKind ATRIUM = RoomKind.of("atrium", 5, 8, 3, 7, 1, Architecture::atrium);

    private static final RoomKind TEMPLE = RoomKind.of(DungeonTemplate.TEMPLE, 1, Direction.EAST, Direction.NORTH, Direction.SOUTH);
    private static final RoomKind TOWER = RoomKind.of(DungeonTemplate.TOWER, 1, Direction.EAST);
    private static final RoomKind TEMPLE_FAVORED = RoomKind.of(DungeonTemplate.TEMPLE, 4, Direction.EAST, Direction.NORTH, Direction.SOUTH);
    private static final RoomKind TOWER_FAVORED = RoomKind.of(DungeonTemplate.TOWER, 4, Direction.EAST);
    private static final RoomKind KEEP = RoomKind.of(DungeonTemplate.KEEP, 1, Architecture::keepStairs, Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH);

    private static final Map<DungeonTheme, DungeonKit> KITS = new EnumMap<>(Map.ofEntries(
            Map.entry(DungeonTheme.CATHEDRAL, new DungeonKit(
                    List.of(RoomKind.of("nave", 3, 8, 3, 6, 2, CathedralRooms::nave), ATRIUM, KEEP),
                    List.of(RoomKind.of("chapel", 2, 4, 2, 3, 4, CathedralRooms::chapel),
                            RoomKind.of("crypt", 2, 5, 1, 2, 4, CathedralRooms::crypt),
                            RoomKind.of("cloister", 3, 5, 2, 3, 2, CathedralRooms::cloister),
                            RoomKind.of("belfry", 2, 2, 3, 5, 2, CathedralRooms::belfry),
                            TEMPLE, TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.FOUNDRY, new DungeonKit(
                    List.of(RoomKind.of("boiler_hall", 4, 8, 3, 6, 2, FoundryRooms::boilerHall), ATRIUM, KEEP),
                    List.of(RoomKind.of("smelter", 2, 4, 2, 3, 4, FoundryRooms::smelter),
                            RoomKind.of("gantry", 2, 5, 2, 4, 3, FoundryRooms::gantry),
                            RoomKind.of("store", 2, 3, 1, 2, 4, FoundryRooms::store),
                            TEMPLE, TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.PALACE, new DungeonKit(
                    List.of(RoomKind.of("throne_hall", 3, 8, 3, 5, 2, PalaceRooms::throneHall), ATRIUM, KEEP),
                    List.of(RoomKind.of("courtyard", 3, 6, 2, 3, 3, PalaceRooms::courtyard),
                            RoomKind.of("bath", 2, 4, 2, 2, 3, PalaceRooms::bath),
                            RoomKind.of("tomb", 2, 3, 1, 2, 4, PalaceRooms::tomb),
                            TEMPLE, TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.TEMPLE, new DungeonKit(
                    List.of(KEEP, ATRIUM, RoomKind.of("great_hall", 4, 8, 3, 6, 1, TempleRooms::hall)),
                    List.of(RoomKind.of("hall", 2, 5, 2, 3, 4, TempleRooms::hall),
                            RoomKind.of("shrine", 3, 5, 2, 4, 4, TempleRooms::shrine),
                            TEMPLE_FAVORED, TOWER_FAVORED, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.FOREST, new DungeonKit(
                    List.of(RoomKind.of("grove", 4, 8, 3, 6, 3, ForestRooms::grove), ATRIUM, KEEP),
                    List.of(RoomKind.of("cabin", 3, 4, 3, 3, 3, ForestRooms::cabin),
                            RoomKind.of("pond", 2, 4, 1, 2, 3, ForestRooms::pond),
                            RoomKind.of("terraces", 3, 5, 2, 3, 3, ForestRooms::terraces),
                            RoomKind.of("glade", 3, 5, 3, 4, 2, ForestRooms::grove),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.MYCOSIS, new DungeonKit(
                    List.of(RoomKind.of("village", 4, 8, 3, 5, 3, MycosisRooms::village), ATRIUM, KEEP),
                    List.of(RoomKind.of("hut", 3, 4, 2, 3, 4, MycosisRooms::hut),
                            RoomKind.of("farm", 3, 5, 2, 3, 3, MycosisRooms::farm),
                            RoomKind.of("pit", 2, 4, 1, 2, 2, MycosisRooms::pit),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.DEPTHS, new DungeonKit(
                    List.of(RoomKind.of(DepthsRooms.TRENCH, 4, 8, 3, 6, 3, DepthsRooms::trench), ATRIUM, KEEP),
                    List.of(RoomKind.of(DepthsRooms.REEF, 3, 6, 2, 4, 4, DepthsRooms::reef),
                            RoomKind.of(DepthsRooms.KELP_FOREST, 3, 5, 3, 5, 3, DepthsRooms::kelpForest),
                            RoomKind.of(DepthsRooms.VENT_FIELD, 3, 6, 2, 3, 3, DepthsRooms::ventField),
                            RoomKind.of(DepthsRooms.GROTTO, 2, 4, 1, 2, 4, DepthsRooms::grotto),
                            RoomKind.of(DepthsRooms.WHALE_FALL, 4, 6, 2, 3, 2, DepthsRooms::whaleFall),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.RIME, new DungeonKit(
                    List.of(RoomKind.of("great_hall", 4, 8, 3, 6, 3, RimeRooms::greatHall), ATRIUM, KEEP),
                    List.of(RoomKind.of("gatehouse", 3, 5, 2, 3, 3, RimeRooms::gatehouse),
                            RoomKind.of("curtain_wall", 3, 6, 2, 3, 3, RimeRooms::curtainWall),
                            RoomKind.of("round_tower", 2, 3, 3, 5, 3, RimeRooms::roundTower),
                            RoomKind.of("barracks", 2, 4, 1, 2, 4, RimeRooms::barracks),
                            RoomKind.of("chapel", 2, 4, 2, 3, 2, CathedralRooms::chapel),
                            RoomKind.of("armoury", 2, 4, 1, 2, 3, RimeRooms::armoury),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.GLASSED, new DungeonKit(
                    List.of(RoomKind.of(GlassedRooms.MOSQUE, 4, 8, 4, 6, 3, GlassedRooms::mosque), ATRIUM, KEEP),
                    List.of(RoomKind.of(GlassedRooms.BAZAAR, 2, 6, 2, 3, 4, GlassedRooms::bazaar),
                            RoomKind.of(GlassedRooms.WALLED_GARDEN, 3, 5, 2, 3, 3, GlassedRooms::walledGarden),
                            RoomKind.of(GlassedRooms.BATHHOUSE, 2, 4, 2, 2, 3, GlassedRooms::bathhouse),
                            RoomKind.of(GlassedRooms.CARAVANSERAI, 3, 5, 2, 3, 3, GlassedRooms::caravanserai),
                            RoomKind.of(GlassedRooms.WIND_TOWER, 2, 2, 3, 5, 2, GlassedRooms::windTower),
                            RoomKind.leaf(GlassedRooms.TREASURY, 2, 3, 1, 2, 2, GlassedRooms::treasury),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            // Always buried, and close: a labyrinth of workings with no towers, courts or atriums open to the void
            Map.entry(DungeonTheme.SALT_PITS, new DungeonKit(
                    List.of(RoomKind.of(SaltPitsRooms.CHAPEL, 3, 5, 2, 3, 3, SaltPitsRooms::chapel)),
                    List.of(RoomKind.of(SaltPitsRooms.GALLERY, 2, 5, 1, 2, 4, SaltPitsRooms::gallery),
                            RoomKind.of(SaltPitsRooms.SHAFT, 2, 3, 3, 5, 3, SaltPitsRooms::shaft),
                            RoomKind.of(SaltPitsRooms.BRINE_CHAMBER, 3, 4, 2, 2, 3, SaltPitsRooms::brineChamber),
                            RoomKind.of(SaltPitsRooms.STAIR_HALL, 2, 4, 2, 3, 3, SaltPitsRooms::stairHall),
                            RoomKind.of(SaltPitsRooms.LAMP_ROOM, 2, 3, 1, 2, 3, SaltPitsRooms::lampRoom),
                            RoomKind.leaf(SaltPitsRooms.STRONGROOM, 2, 3, 1, 2, 2, SaltPitsRooms::strongroom)))),
            Map.entry(DungeonTheme.GEODE, new DungeonKit(
                    List.of(RoomKind.of(GeodeRooms.ARCADE, 4, 8, 3, 5, 3, GeodeRooms::arcade), ATRIUM, KEEP),
                    List.of(RoomKind.of(GeodeRooms.STORE_ATRIUM, 5, 6, 3, 5, 3, GeodeRooms::storeAtrium),
                            RoomKind.of(GeodeRooms.METRO_ENTRANCE, 3, 4, 2, 3, 3, GeodeRooms::metroEntrance),
                            RoomKind.of(GeodeRooms.CONSERVATORY, 3, 5, 2, 3, 3, GeodeRooms::conservatory),
                            RoomKind.of(GeodeRooms.SALON, 2, 4, 1, 2, 4, GeodeRooms::salon),
                            RoomKind.of(GeodeRooms.CLOCK_TOWER, 2, 3, 3, 5, 2, GeodeRooms::clockTower),
                            RoomKind.leaf(GeodeRooms.VAULT, 2, 3, 1, 2, 2, GeodeRooms::vault),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.THEATRE, new DungeonKit(
                    List.of(RoomKind.of(TheatreRooms.AUDITORIUM, 6, 8, 4, 6, 3, TheatreRooms::auditorium),
                            RoomKind.of(TheatreRooms.GRAND_FOYER, 4, 6, 3, 4, 2, TheatreRooms::grandFoyer), KEEP),
                    List.of(RoomKind.of(TheatreRooms.STAGE, 3, 5, 3, 4, 3, TheatreRooms::rehearsalStage),
                            RoomKind.of(TheatreRooms.FLY_TOWER, 2, 3, 4, 6, 2, TheatreRooms::flyTower),
                            RoomKind.of(TheatreRooms.DRESSING_ROOMS, 2, 4, 1, 2, 4, TheatreRooms::dressingRooms),
                            RoomKind.of(TheatreRooms.WARDROBE, 2, 4, 1, 2, 3, TheatreRooms::wardrobe),
                            RoomKind.leaf(TheatreRooms.ROYAL_BOX, 2, 3, 1, 2, 2, TheatreRooms::royalBox),
                            TOWER, SANCTUM, MONOLITH_COURT))),
            Map.entry(DungeonTheme.MONASTERY, new DungeonKit(
                    List.of(RoomKind.of(MonasteryRooms.KATHOLIKON, 4, 7, 3, 4, 3, MonasteryRooms::katholikon), ATRIUM, KEEP),
                    List.of(RoomKind.of(MonasteryRooms.REFECTORY, 3, 5, 2, 3, 4, MonasteryRooms::refectory),
                            RoomKind.of(MonasteryRooms.CELLS, 3, 5, 2, 2, 3, MonasteryRooms::cells),
                            RoomKind.of(MonasteryRooms.WINCH_HOUSE, 3, 4, 2, 2, 3, MonasteryRooms::winchHouse),
                            RoomKind.of(MonasteryRooms.BELL_TERRACE, 3, 5, 2, 2, 2, MonasteryRooms::bellTerrace),
                            RoomKind.of(MonasteryRooms.SCRIPTORIUM, 3, 4, 2, 3, 4, MonasteryRooms::scriptorium),
                            RoomKind.leaf(MonasteryRooms.TREASURY, 2, 3, 1, 2, 2, MonasteryRooms::treasury),
                            TOWER, SANCTUM, MONOLITH_COURT)))));

    public static DungeonKit of(DungeonTheme theme)
    {
        return KITS.get(theme);
    }
}
