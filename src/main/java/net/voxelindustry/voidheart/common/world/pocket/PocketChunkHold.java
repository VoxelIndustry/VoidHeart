package net.voxelindustry.voidheart.common.world.pocket;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Keeps a pocket ticking while its owner is online, wherever they are, so what grows or works in it, such as a cradle's crystal, does not wait for
 * them to step inside. The hold is let go when they leave the server and is not saved: it is taken again when they come back.
 */
public final class PocketChunkHold
{
    // A ticket's radius counts fully loaded chunks, and block entities and random ticks run one chunk further in, so 1 keeps just its own chunk ticking
    private static final int TICKET_RADIUS = 1;

    public static final TicketType TICKET = new TicketType(TicketType.NO_TIMEOUT,
            TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE);

    private PocketChunkHold()
    {
    }

    public static void register()
    {
        Registry.register(BuiltInRegistries.TICKET_TYPE, Identifier.fromNamespaceAndPath(MODID, "pocket_hold"), TICKET);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> hold(server, handler.getPlayer().getUUID()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> release(server, handler.getPlayer().getUUID()));
    }

    /**
     * Holds the owner's pocket, if they have one and are online. Holding it twice keeps one ticket, so this is safe to call again.
     */
    public static void hold(MinecraftServer server, UUID owner)
    {
        var level = server.getLevel(VoidHeart.VOID_WORLD_KEY);
        if (level == null || server.getPlayerList().getPlayer(owner) == null)
            return;
        var state = VoidPocketState.getVoidPocketState(level);
        if (!state.hasPocket(owner))
            return;
        chunksOf(state.getHeartData(owner).pocketPos()).forEach(chunk -> level.getChunkSource().addTicketWithRadius(TICKET, chunk, TICKET_RADIUS));
    }

    public static void release(MinecraftServer server, UUID owner)
    {
        var level = server.getLevel(VoidHeart.VOID_WORLD_KEY);
        if (level == null)
            return;
        var state = VoidPocketState.getVoidPocketState(level);
        if (state.hasPocket(owner))
            release(level, state.getHeartData(owner).pocketPos());
    }

    public static void release(ServerLevel level, BlockPos heart)
    {
        chunksOf(heart).forEach(chunk -> level.getChunkSource().removeTicketWithRadius(TICKET, chunk, TICKET_RADIUS));
    }

    /**
     * @return the chunks a pocket around this heart reaches into, wall included: one to four, as it may straddle chunk edges
     */
    public static List<ChunkPos> chunksOf(BlockPos heart)
    {
        var chunks = new ArrayList<ChunkPos>();
        for (int x = SectionPos.blockToSectionCoord(heart.getX() - PocketGrid.WALL_REACH); x <= SectionPos.blockToSectionCoord(heart.getX() + PocketGrid.WALL_REACH); x++)
            for (int z = SectionPos.blockToSectionCoord(heart.getZ() - PocketGrid.WALL_REACH); z <= SectionPos.blockToSectionCoord(heart.getZ() + PocketGrid.WALL_REACH); z++)
                chunks.add(new ChunkPos(x, z));
        return chunks;
    }
}
