package net.voxelindustry.voidheart.common.content.armillary;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

/**
 * The ways an armillary holds open onto a place under every bubble, which never wear out on their own: one only closes once it is severed, a short while
 * after. The Daedalus lies under the bubbles, and the Shores under the Daedalus.
 */
public interface DeepWays
{
    /** The places the rings can hold a way onto. */
    enum Place
    {
        DAEDALUS,
        SHORES;

        public DeepWays ways(MinecraftServer server)
        {
            return this == SHORES ? ShoresConnections.get(server) : DaedalusConnections.get(server);
        }
    }

    interface Way
    {
        int id();

        ResourceKey<Level> dimension();

        BlockPos armillary();

        long decayAt();

        boolean isSevered();
    }

    @Nullable Way way(int id);

    /** Starts the end of a way. Nothing more happens to one already on its way out. */
    boolean sever(int id, long now);

    /** Moves the end of a way closer, severed or not, for commands. */
    boolean decayAt(int id, long decayAt);

    /** How long a severed way still lets its players out. */
    int severTicks();

    /** Through the rings onto the far side, with the way back beside where they land. False if they stay, with nowhere left there for it. */
    boolean enterBy(ServerPlayer player, int id);

    /** Back through a rift to the armillary it was opened by. False once nothing answers from there. */
    boolean leaveBy(ServerPlayer player, int id);

    /** The ways a rift in a level leads back by. */
    static DeepWays in(MinecraftServer server, ResourceKey<Level> dimension)
    {
        return dimension.equals(VoidShores.WORLD_KEY) ? ShoresConnections.get(server) : DaedalusConnections.get(server);
    }
}
