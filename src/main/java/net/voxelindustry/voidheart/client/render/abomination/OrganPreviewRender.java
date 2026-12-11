package net.voxelindustry.voidheart.client.render.abomination;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintKind;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganFontBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Ghosts of the pipes and font an organ lacks for the ranks a sneaking use asked it to show, drawn as the Shatter Forge draws its track: pale where the
 * place is free, and where something else stands in it, a pipe of too low a grade included, that block drawn red. Each lacking rank is named over its
 * highest ghost.
 */
final class OrganPreviewRender
{
    private OrganPreviewRender()
    {
    }

    static void collectHints(AmalgamationOrganTile organ, Direction facing, List<HintDraw> hints)
    {
        int shown = organ.previewRanks();
        var level = organ.getLevel();
        if (shown == 0 || level == null)
            return;
        var console = organ.getBlockPos();
        for (int rank = 1; rank <= shown; rank++)
        {
            int grade = rank;
            var pipe = AbominationContent.organPipe(grade);
            var middle = console.relative(facing.getOpposite(), rank);
            var lacking = OrganLayout.rank(console, facing, rank).stream()
                    .filter(place -> !(level.getBlockState(place).getBlock() instanceof OrganPipeBlock laid && laid.grade() >= grade))
                    .toList();
            var named = lacking.stream()
                    .max(Comparator.<BlockPos>comparingInt(place -> place.getY())
                            .thenComparingInt(place -> -Math.abs(place.getX() - middle.getX()) - Math.abs(place.getZ() - middle.getZ())))
                    .orElse(null);
            for (var place : lacking)
            {
                var ghost = pipe.defaultBlockState()
                        .setValue(OrganPipeBlock.AXIS, facing.getClockWise().getAxis())
                        .setValue(OrganPipeBlock.MOUTH, place.getY() - console.getY() == OrganLayout.mouthHeight(rank));
                hints.add(hint(console, place, ghost, level.getBlockState(place), place.equals(named) ? pipe.getName() : null));
            }
        }
        var font = OrganLayout.font(console, facing);
        var standing = level.getBlockState(font);
        if (!(standing.getBlock() instanceof OrganFontBlock))
            hints.add(hint(console, font, AbominationContent.ORGAN_FONT.defaultBlockState(), standing, AbominationContent.ORGAN_FONT.getName()));
    }

    private static HintDraw hint(BlockPos console, BlockPos place, BlockState ghost, BlockState standing, @Nullable Component name)
    {
        boolean free = standing.isAir() || !standing.getFluidState().isEmpty() && standing.canBeReplaced();
        var label = name == null ? null : name.getVisualOrderText();
        int width = label == null ? 0 : Minecraft.getInstance().font.width(label);
        return free ? new HintDraw(place.subtract(console), ghost, HintKind.MISSING, ghost.isSolidRender(), label, width)
                : new HintDraw(place.subtract(console), standing, HintKind.BLOCKED, false, label, width);
    }
}
