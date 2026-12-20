package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyCairnBlock;
import net.voxelindustry.voidheart.common.content.shores.survey.SurveyStakeBlock;

/** Writes the survey's cairns and stakes into a chunk, each rag streaming toward its next station. */
final class ShoresSurveyBlocks
{
    private ShoresSurveyBlocks()
    {
    }

    static void write(ChunkAccess chunk, ShoresSurvey survey, int x, int y, int z)
    {
        var piece = survey.pieceAt(x, y, z);
        var mark = survey.markAt(x, z);
        if (piece == null || mark == null)
            return;
        var facing = Direction.from2DDataValue(switch (mark.facing())
        {
            case 0 -> 2;
            case 1 -> 3;
            case 2 -> 0;
            default -> 1;
        });
        var state = switch (piece)
        {
            case CAIRN -> ShoresContent.SURVEY_CAIRN.defaultBlockState().setValue(SurveyCairnBlock.FACING, facing)
                    .setValue(SurveyCairnBlock.HALF, DoubleBlockHalf.LOWER);
            case CAIRN_TOP -> ShoresContent.SURVEY_CAIRN.defaultBlockState().setValue(SurveyCairnBlock.FACING, facing)
                    .setValue(SurveyCairnBlock.HALF, DoubleBlockHalf.UPPER);
            case STAKE -> ShoresContent.SURVEY_STAKE.defaultBlockState().setValue(SurveyStakeBlock.FACING, facing);
        };
        chunk.getSections()[chunk.getSectionIndex(y)].setBlockState(x & 15, y & 15, z & 15, state, false);
    }
}
