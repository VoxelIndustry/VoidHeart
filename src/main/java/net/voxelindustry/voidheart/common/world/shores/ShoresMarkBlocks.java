package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsTableBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueOarBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.BellRopeBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile;
import net.voxelindustry.voidheart.common.content.shores.mark.LampPostBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.LedgerStoneBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyStelaBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.WeepingMenhirBlock;

/**
 * Turns the pilgrims' marks into blocks: each menhir course with its face and what is cut on it, each barque's stair and oars, each avenue's lamp-posts
 * and their cold lamps, each stela's course with its shoulder and notches and each piece of its field's ledger stone, each alms table and its heaped bowls, each censer court's stair and its censer hung on its
 * chain, each bell frame's steps, its great bell and the bell's rope, and each urn with its pilgrim's table to roll from and, in a barque, the barque's hold, or in a court, its smoke.
 */
public final class ShoresMarkBlocks
{
    private ShoresMarkBlocks()
    {
    }

    public static void write(ChunkAccess chunk, ShoresMarks marks, ShoresBuild build, int x, int y, int z, long seed)
    {
        var mark = marks.at(x, z);
        if (mark == null)
            return;
        var section = chunk.getSection(chunk.getSectionIndex(y));
        switch (build)
        {
            case MENHIR ->
            {
                if (mark instanceof WeepingStones stones && stones.menhir(x, y, z) >= 0)
                    section.setBlockState(x & 15, y & 15, z & 15, ((WeepingMenhirBlock) ShoresContent.WEEPING_MENHIR).of(stones.menhir(x, y, z)), false);
            }
            case CRUST -> section.setBlockState(x & 15, y & 15, z & 15, ShoresContent.TARN_CRUST.defaultBlockState(), false);
            case URN ->
            {
                var state = ShoresContent.PALE_URN.defaultBlockState();
                section.setBlockState(x & 15, y & 15, z & 15, state, false);
                var pos = new BlockPos(x, y, z);
                var tile = new PaleUrnTile(pos, state);
                tile.fill(PaleUrnTile.table(mark.pilgrim()), seed ^ pos.asLong());
                if (mark instanceof StoneBarque barque)
                    tile.hold(barque.holdCells(), barque.feet(), barque.stern());
                if (mark instanceof AlmsShrine)
                    tile.alms();
                if (mark instanceof CenserCourt court)
                    tile.smoke(court.half(), court.court(), court.feet());
                chunk.setBlockEntity(tile);
            }
            case BARQUE ->
            {
                if (!(mark instanceof StoneBarque barque) || barque.piece(x, y, z) < 0)
                    return;
                int code = barque.piece(x, y, z);
                int kind = code >> 2;
                var state = kind == StoneBarque.STAIR || kind == StoneBarque.HOOK
                        ? ShoresContent.PALE_ASHLAR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(code & 3))
                                .setValue(StairBlock.HALF, kind == StoneBarque.HOOK ? Half.TOP : Half.BOTTOM)
                        : ((BarqueOarBlock) ShoresContent.BARQUE_OAR).of(code);
                section.setBlockState(x & 15, y & 15, z & 15, state, false);
            }
            case AVENUE ->
            {
                if (!(mark instanceof LampAvenue avenue))
                    return;
                int piece = avenue.piece(x, y, z);
                var state = piece == LampAvenue.LAMP ? ShoresContent.AVENUE_LAMP.defaultBlockState()
                        : ShoresContent.LAMP_POST.defaultBlockState().setValue(LampPostBlock.HEAD, piece == LampAvenue.HEAD);
                section.setBlockState(x & 15, y & 15, z & 15, state, false);
            }
            case STELA ->
            {
                if (!(mark instanceof TallyField field))
                    return;
                int stela = field.stela(x, y, z);
                int ledger = field.ledger(x, y, z);
                if (stela >= 0)
                    section.setBlockState(x & 15, y & 15, z & 15, ((TallyStelaBlock) ShoresContent.TALLY_STELA).of(stela), false);
                else if (ledger >= 0)
                    section.setBlockState(x & 15, y & 15, z & 15, ((LedgerStoneBlock) ShoresContent.LEDGER_STONE).of(ledger), false);
            }
            case ALMS ->
            {
                if (!(mark instanceof AlmsShrine shrine) || shrine.piece(x, y, z) < 0)
                    return;
                int code = shrine.piece(x, y, z);
                var facing = Direction.from2DDataValue(code & 3);
                var state = AlmsShrine.kind(code) == AlmsShrine.BOWL ? ShoresContent.ALMS_BOWL.defaultBlockState()
                        : ShoresContent.ALMS_TABLE.defaultBlockState().setValue(AlmsTableBlock.FACING, facing);
                section.setBlockState(x & 15, y & 15, z & 15, state, false);
            }
            case CENSER ->
            {
                if (!(mark instanceof CenserCourt court) || court.piece(x, y, z) < 0)
                    return;
                int code = court.piece(x, y, z);
                var state = switch (CenserCourt.kind(code))
                {
                    case CenserCourt.STAIR -> ShoresContent.PALE_ASHLAR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue(code & 3));
                    case CenserCourt.CENSE -> ShoresContent.HUNG_CENSER.defaultBlockState();
                    default -> Blocks.IRON_CHAIN.defaultBlockState();
                };
                section.setBlockState(x & 15, y & 15, z & 15, state, false);
            }
            case BELL ->
            {
                if (!(mark instanceof BellFrame frame) || frame.piece(x, y, z) < 0)
                    return;
                int code = frame.piece(x, y, z);
                var facing = Direction.from2DDataValue(code & 3);
                switch (BellFrame.kind(code))
                {
                    case BellFrame.STAIR -> section.setBlockState(x & 15, y & 15, z & 15,
                            ShoresContent.PALE_ASHLAR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing), false);
                    case BellFrame.RING ->
                    {
                        var state = ((GreatBellBlock) ShoresContent.GREAT_BELL).facing(facing);
                        section.setBlockState(x & 15, y & 15, z & 15, state, false);
                        chunk.setBlockEntity(new GreatBellTile(new BlockPos(x, y, z), state));
                    }
                    default -> section.setBlockState(x & 15, y & 15, z & 15,
                            ShoresContent.BELL_ROPE.defaultBlockState().setValue(BellRopeBlock.KNOT, BellFrame.kind(code) == BellFrame.KNOT), false);
                }
            }
            default ->
            {
            }
        }
    }
}
