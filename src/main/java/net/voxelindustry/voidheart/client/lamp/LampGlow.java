package net.voxelindustry.voidheart.client.lamp;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.voxelindustry.voidheart.common.block.VoidLampBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.Arrays;

/**
 * Turns the lit Void Lamps near a working altar or forge violet, on each client alone: {@link VoidLampModel} draws a lamp by the machines listed here, so
 * nothing is sent, saved or ticked for a lamp. Only the sections holding a lamp that changes are drawn again, once as a machine starts and once as it stops.
 */
public final class LampGlow
{
    /** How far from a machine lamps turn, in blocks. */
    public static final int REACH = 16;

    private static final BlockPos[] NONE = {};

    /** The machines at work. Chunks are drawn on several threads at once, so it is replaced whole and never changed. */
    private static volatile BlockPos[] working = NONE;

    private LampGlow()
    {
    }

    public static void register()
    {
        // A machine broken or unloaded at work never ticks again to say it stopped
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((tile, level) ->
        {
            if (level == Minecraft.getInstance().level)
                set(level, tile.getBlockPos(), false);
        });
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> working = NONE);
    }

    /** Called on each of a machine's client ticks, and does nothing until it starts or stops. */
    public static void follow(BlockEntity machine, boolean works)
    {
        if (machine.getLevel() instanceof ClientLevel level && level == Minecraft.getInstance().level)
            set(level, machine.getBlockPos(), works);
    }

    /** Whether a lit lamp standing there is violet. */
    public static boolean reaches(BlockPos lamp)
    {
        return reached(working, lamp.getX(), lamp.getY(), lamp.getZ());
    }

    /** Whether a lamp has any teal to turn: one that is lit and not wholly corrupted. */
    static boolean turns(BlockState state)
    {
        return state.is(VoidHeartBlocks.VOID_LAMP) && state.getValue(BlockStateProperties.LIT)
                && state.getValue(VoidLampBlock.CORRUPTION) < VoidLampModel.SHEETS;
    }

    private static boolean reached(BlockPos[] machines, int x, int y, int z)
    {
        for (var machine : machines)
        {
            int dx = machine.getX() - x, dy = machine.getY() - y, dz = machine.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= REACH * REACH)
                return true;
        }
        return false;
    }

    private static int indexOf(BlockPos[] machines, BlockPos machine)
    {
        for (int i = 0; i < machines.length; i++)
        {
            if (machines[i].equals(machine))
                return i;
        }
        return -1;
    }

    private static void set(ClientLevel level, BlockPos machine, boolean works)
    {
        var before = working;
        int index = indexOf(before, machine);
        if (index >= 0 == works)
            return;

        BlockPos[] now;
        if (works)
        {
            now = Arrays.copyOf(before, before.length + 1);
            now[before.length] = machine.immutable();
        }
        else
        {
            now = Arrays.copyOf(before, before.length - 1);
            if (index < now.length)
                now[index] = before[before.length - 1];
        }
        working = now;
        redraw(level, machine, works ? before : now);
    }

    /** Has the sections redrawn that hold a lamp in reach of a machine and of none of the others. */
    private static void redraw(ClientLevel level, BlockPos machine, BlockPos[] others)
    {
        BlockPos[] own = {machine};
        int lowY = Math.max(SectionPos.blockToSectionCoord(machine.getY() - REACH), level.getMinSectionY());
        int highY = Math.min(SectionPos.blockToSectionCoord(machine.getY() + REACH), level.getMaxSectionY());
        for (int cx = SectionPos.blockToSectionCoord(machine.getX() - REACH); cx <= SectionPos.blockToSectionCoord(machine.getX() + REACH); cx++)
        {
            for (int cz = SectionPos.blockToSectionCoord(machine.getZ() - REACH); cz <= SectionPos.blockToSectionCoord(machine.getZ() + REACH); cz++)
            {
                // One not loaded yet is drawn right when it comes
                var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null)
                    continue;
                for (int sy = lowY; sy <= highY; sy++)
                {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (!section.hasOnlyAir() && section.maybeHas(LampGlow::turns) && changes(section, cx << 4, sy << 4, cz << 4, own, others))
                        level.setSectionRangeDirty(cx, sy, cz, cx, sy, cz);
                }
            }
        }
    }

    private static boolean changes(LevelChunkSection section, int minX, int minY, int minZ, BlockPos[] own, BlockPos[] others)
    {
        for (int y = 0; y < 16; y++)
        {
            for (int z = 0; z < 16; z++)
            {
                for (int x = 0; x < 16; x++)
                {
                    if (turns(section.getBlockState(x, y, z)) && reached(own, minX + x, minY + y, minZ + z) && !reached(others, minX + x, minY + y, minZ + z))
                        return true;
                }
            }
        }
        return false;
    }
}
