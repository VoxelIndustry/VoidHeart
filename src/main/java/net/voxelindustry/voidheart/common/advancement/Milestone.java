package net.voxelindustry.voidheart.common.advancement;

import com.mojang.serialization.Codec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.VoidHeart;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

/**
 * Moments the game reaches that no vanilla trigger sees. Each is fired once where it happens and
 * read by the advancements through {@link MilestoneTrigger}.
 */
public enum Milestone implements StringRepresentable
{
    RESEARCH,
    RECKONING,
    CRYSTAL_HABIT,
    SIN_INFUSION,
    SECOND_HEART,
    SHROUD_PASSAGE,
    HATCH_OPENED,
    SECTION_RESTORED,
    TEMPLE_FOUND,
    MOSAIC_PASSAGE,
    ATELIER_DOOR,
    ATELIER_DIARY,
    INFESTATION_CLEARED,
    ARMOR_FLIGHT,
    SUPERFLUID_DRAWN,
    ARMILLARY_ASSEMBLED,
    KLEIN_STAR,
    RUBICON,
    COVENANT,
    BREACH_CLOSED,
    KEEP_CHAMBER,
    KEEP_CLOSED,
    GARDEN_BUD_CUT,
    MONSTRANCE_SEEN,
    CHANGELING_FREED,
    ESPALIER_FELLED,
    DAUGHTER_GARDEN_CUT,
    LITANY_CAST,
    FACE_RUNE,
    RUNE_COMPLEX,
    RUIN_RUBBING,
    FOUGHT_LITANIES,
    ALLICIUM_FUSION,
    DAEDALUS_CARVING,
    BLAST_GATE,
    CONVOY_BANISHED,
    BACK_PORTAL,
    TRAWLER_FORMED,
    WORLD_HAULED,
    SHORES_MOSAIC,
    SHORES_FOLIOS,
    SHORES_VAULT,
    PILGRIM_RELIC,
    STAR_KINDLED,
    STAR_FAR,
    STELLAR_FANGS,
    FURIOUS_SUN_MOUTH,
    ABYSS_WELL,
    PALATINE_RELIQUARY,
    PALATINE_SCORPION,
    PALATINE_PYLON,
    PALATINE_SENESCHAL,
    PALATINE_FORGE,
    PALATINE_QUICKENING,
    CREATURE_MADE,
    CREATURE_LARGE,
    CREATURE_ICHOR,
    CREATURE_FLESH,
    CREATURE_EARTH,
    CREATURE_METAL,
    CREATURE_WRAITH,
    GRAVEN_HIDE,
    INDWELLING,
    IMPURE_REINCARNATION,
    CONQUEST_SOLDIER,
    CONQUEST_SQUAD,
    CONQUEST_LANDING,
    CONQUEST_RITE,
    CONQUEST_STORM,
    CONQUEST_GRAND,
    CONQUEST_FRONTS,
    CONQUEST_LAST,
    BODY_EXTENDED,
    BODY_WHOLE,
    STRAIN_RIPENED,
    STRAIN_GRAFTED,
    HARMONY,
    HEDGE_CROSS,
    SHAPED_SPORT,
    GREAT_HEAD,
    BOWER;

    public static final Codec<Milestone> CODEC = StringRepresentable.fromEnum(Milestone::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public void reach(@Nullable ServerPlayer player)
    {
        if (player != null && VoidHeart.MILESTONE_TRIGGER != null)
            VoidHeart.MILESTONE_TRIGGER.trigger(player, this);
    }

    public void reach(Iterable<? extends ServerPlayer> players)
    {
        for (var player : players)
            reach(player);
    }

    /** Credits a player known only by id, when they are online. */
    public void reach(MinecraftServer server, @Nullable UUID player)
    {
        if (player != null)
            reach(server.getPlayerList().getPlayer(player));
    }

    /** Credits the living players standing within range of where it happened, for moments no one player caused. */
    public void reachNear(ServerLevel level, Vec3 where, double range)
    {
        for (var player : level.players())
            if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(where) < range * range)
                reach(player);
    }
}
