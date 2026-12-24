package net.voxelindustry.voidheart.client.palatine;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.stele.SteleLeaf;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Shows a stele's line over the hotbar once the player has looked at its script a moment, and again only after they look away. Of the high stele of a field, whose
 * bands are lit, it says that there is more to be read there. Client only: the line depends on nothing but where the stele stands.
 */
public final class SteleReading
{
    public static final int STARE_TICKS = 20;
    /** Far enough to read a tall one from its foot, and the ones round it. */
    private static final double REACH = 48;

    private static @Nullable String line;
    private static int stare;

    private SteleReading()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(SteleReading::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var looked = looked(minecraft);
        if (looked == null || !looked.equals(line))
        {
            line = looked;
            stare = 0;
            return;
        }
        if (++stare == STARE_TICKS)
            minecraft.player.sendOverlayMessage(Component.translatable(line));
    }

    /** The key of the line of the stele looked at, or null. */
    private static @Nullable String looked(Minecraft minecraft)
    {
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null || level.dimension() != VoidPalatine.WORLD_KEY || minecraft.gui.screen() != null)
            return null;
        var hit = player.pick(REACH, 1, false);
        if (hit.getType() != HitResult.Type.BLOCK)
            return null;
        var pos = ((BlockHitResult) hit).getBlockPos();
        if (!isScript(level.getBlockState(pos)))
            return null;
        return footLit(level, pos) ? MODID + ".stele.high" : SteleLeaf.line(pos.getX(), pos.getZ());
    }

    private static boolean isScript(BlockState state)
    {
        return state.is(PalatineContent.GLYPH) && state.getValue(GlyphBlock.SCROLL) > 0;
    }

    private static boolean footLit(Level level, BlockPos script)
    {
        var foot = script.mutable();
        while (isScript(level.getBlockState(foot)))
            foot.move(0, -1, 0);
        return level.getBlockState(foot).is(PalatineContent.CARVED);
    }
}
