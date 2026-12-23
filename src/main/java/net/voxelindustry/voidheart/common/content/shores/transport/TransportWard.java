package net.voxelindustry.voidheart.common.content.shores.transport;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTransport;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

/**
 * The reach round the transport wrecked in the sealed dominion that no creature of the void enters, at any height. It comes from the plan and is saved
 * nowhere, so it only holds where the wreck was really written: land made before there was one keeps nothing out.
 */
public final class TransportWard
{
    private TransportWard()
    {
    }

    /** The wreck whose reach covers a spot, or null. */
    public static @Nullable ShoresTransport at(Level level, double x, double z)
    {
        // Asked at every step of every creature of the void, so whatever is nowhere near the sealed dominion is let go first
        if (level.dimension() != VoidShores.WORLD_KEY || x < VoidShores.dominionWest(ShoresLanding.SEALED) || !(level instanceof ServerLevel server))
            return null;
        var transport = ShoresPlan.of(server.getSeed()).transport(ShoresLanding.SEALED);
        return transport.wards(x, z) && stands(server, transport) ? transport : null;
    }

    /** The wreck a path from a spot has to go round, or null where there is none or the spot lies in its reach already, which must be free to leave. */
    public static @Nullable ShoresTransport around(Level level, Vec3 from)
    {
        if (level.dimension() != VoidShores.WORLD_KEY || from.x < VoidShores.dominionWest(ShoresLanding.SEALED) || !(level instanceof ServerLevel server))
            return null;
        var transport = ShoresPlan.of(server.getSeed()).transport(ShoresLanding.SEALED);
        return !transport.wards(from.x, from.z) && stands(server, transport) ? transport : null;
    }

    /** Whether going from one spot to another crosses into its reach. */
    public static boolean enters(Level level, Vec3 from, Vec3 to)
    {
        var transport = at(level, to.x, to.z);
        return transport != null && !transport.wards(from.x, from.z);
    }

    /** Whether the wreck's vault stands in the world, taken to where its chunk isn't loaded to tell. */
    static boolean stands(ServerLevel level, ShoresTransport transport)
    {
        int[] cradle = transport.cradle();
        var pos = new BlockPos(cradle[0], cradle[1], cradle[2]);
        return !level.isLoaded(pos) || level.getBlockState(pos).is(AtelierContent.prop(AtelierProp.WEAPON_CRADLE_EMPTY));
    }
}
