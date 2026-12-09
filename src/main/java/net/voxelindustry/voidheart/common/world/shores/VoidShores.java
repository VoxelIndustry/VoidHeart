package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shores: one finite coast running east to west on the sea of nothing, eight dominions of 512 blocks, the sea to the south. Its land is shaped by
 * {@link ShoresTerrain} and each dominion's pilgrim picked by {@link ShoresPlan}.
 */
public final class VoidShores
{
    public static final ResourceKey<Level> WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "shores"));

    public static final int DOMINIONS      = ShoresLanding.DOMINIONS;
    public static final int DOMINION_WIDTH = 512;
    /** What a player stands on along the strand. */
    public static final int STRAND_Y       = 64;
    /** How far inland of the surf, at z 0, an opening lands. */
    static final int        LANDING_INLAND = 24;
    /** The way back stands this far east of where the opener lands. */
    static final int        RIFT_BESIDE    = 2;
    /** North, away from the sea. */
    private static final float FACING_INLAND = 180;

    private VoidShores()
    {
    }

    public static @Nullable ServerLevel level(MinecraftServer server)
    {
        return server.getLevel(WORLD_KEY);
    }

    /** The westmost block of a dominion. The coast is centred on 0. */
    public static int dominionWest(int dominion)
    {
        return (dominion - DOMINIONS / 2) * DOMINION_WIDTH;
    }

    /** Where an opening onto a dominion lands: the middle of its strand. */
    public static BlockPos landing(int dominion)
    {
        return new BlockPos(dominionWest(dominion) + DOMINION_WIDTH / 2, STRAND_Y, -LANDING_INLAND);
    }

    public static BlockPos riftBeside(int dominion)
    {
        return landing(dominion).east(RIFT_BESIDE);
    }

    /**
     * The dominion a column of the coast lies in, or -1 past its ends.
     */
    public static int dominionAt(int x)
    {
        int dominion = Math.floorDiv(x - dominionWest(0), DOMINION_WIDTH);
        return dominion < 0 || dominion >= DOMINIONS ? -1 : dominion;
    }

    /**
     * Back to the overworld's spawn, for whoever reached the Shores without an armillary.
     */
    public static void leave(ServerPlayer player)
    {
        var overworld = player.level().getServer().overworld();
        var spawn = overworld.getRespawnData().pos();
        TeleportUtil.teleport(player, overworld, Vec3.atBottomCenterOf(spawn), player.getYHeadRot(), player.getViewXRot(0));
    }

    /** Onto a dominion's strand, facing inland with the sea behind. */
    public static void arrive(ServerPlayer player, int dominion)
    {
        var level = level(player.level().getServer());
        if (level == null)
            return;
        var at = landing(dominion);
        TeleportUtil.teleport(player, level, Vec3.atBottomCenterOf(at), FACING_INLAND, 0);
    }
}
