package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchors;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import net.voxelindustry.voidheart.common.world.underway.UnderwayTemple;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The kinds of place a player stands in, named as the visit discoveries name them. Asked about each player once a second, so each answer is arithmetic on the
 * position or a cached plan.
 */
public final class DiscoveryPlaces
{
    public static final Identifier DAEDALUS        = place("daedalus");
    public static final Identifier UNDERWAY        = place("underway");
    public static final Identifier SECURED_SECTION = place("underway_section");
    public static final Identifier TEMPLE_BAY      = place("underway_temple");
    public static final Identifier ATELIER         = place("kernacian_atelier");
    public static final Identifier SANCTUM         = place("sanctum");
    public static final Identifier MAUSOLEUM       = place("mausoleum");
    public static final Identifier VOID_FISSURE    = place("void_fissure");
    public static final Identifier OLD_ANCHOR      = place("old_anchor");
    public static final Identifier OVERWORLD_RUIN  = place("overworld_ruin");
    public static final Identifier SHORES          = place("shores");

    private static final double FISSURE_SEEN = 16;

    private DiscoveryPlaces()
    {
    }

    private static Identifier place(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static Identifier dungeonTheme(String theme)
    {
        return place("dungeon_theme/" + theme);
    }

    public static Identifier dungeonSize(String size)
    {
        return place("dungeon_size/" + size);
    }

    public static Identifier districtTheme(String theme)
    {
        return place("daedalus_theme/" + theme);
    }

    public static List<Identifier> at(ServerPlayer player)
    {
        var places = new ArrayList<Identifier>();
        var level = player.level();
        var pos = player.blockPosition();
        var dimension = level.dimension();

        if (dimension == VoidDungeons.WORLD_KEY)
        {
            var address = DungeonAddress.at(pos.getX(), pos.getZ());
            if (address != null)
            {
                places.add(dungeonTheme(address.theme().getSerializedName()));
                places.add(dungeonSize(address.size().getSerializedName()));
            }
            if (Sanctums.indexAt(pos) >= 0 && Sanctums.state(level.getServer()).get(Sanctums.indexAt(pos)) != null)
                places.add(SANCTUM);
            if (Mausoleums.inMausoleum(level, pos))
                places.add(MAUSOLEUM);
        }
        else if (dimension == VoidDaedalus.WORLD_KEY)
        {
            if (pos.getY() >= 0)
            {
                places.add(DAEDALUS);
                if (DistrictPos.isInsideDistrict(pos.getX(), pos.getZ()))
                    places.add(districtTheme(DaedalusTheme.at(DistrictPos.at(pos.getX(), pos.getZ())).getSerializedName()));
            }
            else if (pos.getY() <= UnderwayLevels.TOP_Y)
            {
                var section = UnderwaySecurity.Key.at(pos);
                if (section != null)
                {
                    places.add(UNDERWAY);
                    // Silenced by this player or by others before them, a section stood in is remembered either way
                    var security = UnderwaySecurity.of(level);
                    if (security != null && security.isSilenced(level, section))
                        places.add(SECURED_SECTION);
                    if (inTemple(level, pos.getX(), pos.getY(), pos.getZ()))
                        places.add(TEMPLE_BAY);
                }
                if (inAtelier(level, pos.getX(), pos.getZ()))
                    places.add(ATELIER);
            }
        }
        else if (dimension == VoidShores.WORLD_KEY)
            places.add(SHORES);
        else if (dimension == Level.OVERWORLD)
        {
            if (VoidFissures.loaded(level).stream().anyMatch(fissure -> !fissure.isWound() && fissure.getBlockPos().closerToCenterThan(player.position(), FISSURE_SEEN)))
                places.add(VOID_FISSURE);
            if (OldAnchors.get(level).flatMap(anchors -> anchors.anchorNear(player.position())).isPresent())
                places.add(OLD_ANCHOR);
            if (level.structureManager().getStructureWithPieceAt(pos, VoidHeartTags.OVERWORLD_RUINS).isValid())
                places.add(OVERWORLD_RUIN);
        }
        return places;
    }

    /** Whether the feet stand inside the walls of the atelier under this district, if it has one. */
    public static boolean inAtelier(ServerLevel level, int x, int z)
    {
        var site = Ateliers.at(level.getSeed(), DistrictPos.at(x, z));
        if (site == null)
            return false;
        int planX = site.planX(x, z);
        int planZ = site.planZ(x, z);
        return planX >= 0 && planX < AtelierPlan.WIDTH && planZ >= 0 && planZ < AtelierPlan.LENGTH;
    }

    /** Whether the feet stand in the bay the fort's cult took, its corners turned out of the fort's frame into the world. */
    private static boolean inTemple(ServerLevel level, int x, int y, int z)
    {
        var fort = UnderwayPlans.fort(level.getSeed(), DistrictPos.at(x, z));
        UnderwayTemple temple = fort.temple();
        if (temple == null)
            return false;
        var room = temple.room();
        var frame = fort.frame();
        int x0 = frame.x(room.a0(), room.c0());
        int x1 = frame.x(room.a1(), room.c1());
        int z0 = frame.z(room.a0(), room.c0());
        int z1 = frame.z(room.a1(), room.c1());
        return x >= Math.min(x0, x1) && x <= Math.max(x0, x1) && z >= Math.min(z0, z1) && z <= Math.max(z0, z1)
               && y > room.floorY() && y <= room.floorY() + room.height();
    }
}
