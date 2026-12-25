package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBossState;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.world.palatine.ForgeHall;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Keeps the forge: its master at the anvil and its hearth burning while somebody is in it, unless he fell a while ago, when it lies cold. */
public final class Forges
{
    private static final int CHECK_TICKS = 10;

    private static final Map<ServerLevel, ForgeMaster> HELD = new WeakHashMap<>();

    private Forges()
    {
    }

    static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(Forges::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            HELD.clear();
            ForgeWays.clear();
        });
    }

    /** The forge master, if he is at work or at his foes in these halls' forge. */
    public static @Nullable ForgeMaster held(ServerLevel level)
    {
        var master = HELD.get(level);
        return master == null || master.isRemoved() ? null : master;
    }

    private static void tick(ServerLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return;
        ForgeWays.tick(level);
        if (level.getGameTime() % CHECK_TICKS == 0 && PalatineBosses.isLeftBehind(level, held(level)))
            held(level).leftBehind(CHECK_TICKS);
        if (level.getGameTime() % CHECK_TICKS == 0 && level.players().stream().anyMatch(player -> !player.isSpectator() && ForgeHall.holds(player.getX(), player.getY(), player.getZ())))
            keep(level);
    }

    private static void keep(ServerLevel level)
    {
        if (!level.isLoaded(BlockPos.containing(ForgeMaster.anvilSpot())))
            return;
        boolean away = PalatineBossState.get(level.getServer()).awayFor(PalatineBoss.FORGE_MASTER, level.getServer().overworld().getGameTime(), ForgeBalance.RETURN_TICKS) > 0;
        if (!away && held(level) == null)
        {
            var master = new ForgeMaster(ForgeContent.MASTER, level);
            master.setPos(ForgeMaster.anvilSpot());
            level.addFreshEntity(master);
            HELD.put(level, master);
        }
        light(level, !away);
    }

    /** Has the hearth burn or lie cold, and its glow with it. */
    private static void light(ServerLevel level, boolean lit)
    {
        KnittingWalls.hush(() ->
        {
            for (var pos : BlockPos.betweenClosed(ForgeHall.middleX() - ForgeHall.HEARTH_HALF, ForgeHall.FLOOR, ForgeHall.middleZ() - ForgeHall.HALF - ForgeHall.HEARTH_DEEP,
                    ForgeHall.middleX() + ForgeHall.HEARTH_HALF, ForgeHall.FLOOR + 1, ForgeHall.middleZ() - ForgeHall.HALF))
            {
                var state = level.getBlockState(pos);
                if ((state.is(ForgeContent.COALS) || state.is(ForgeContent.FIRE)) && state.getValue(ForgeFireBlock.LIT) != lit)
                    level.setBlock(pos, state.setValue(ForgeFireBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
            for (var at : ForgeHall.glow())
            {
                var pos = new BlockPos(ForgeHall.middleX() + at[0], ForgeHall.FLOOR + at[1], ForgeHall.middleZ() + at[2]);
                var state = level.getBlockState(pos);
                if (lit && state.isAir())
                    level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, at[3]), Block.UPDATE_CLIENTS);
                else if (!lit && state.is(Blocks.LIGHT))
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        });
    }
}
