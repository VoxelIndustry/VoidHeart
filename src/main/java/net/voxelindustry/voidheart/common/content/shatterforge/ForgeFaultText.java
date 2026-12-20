package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

/**
 * What a forge tells of its fault, naming the block concerned.
 */
public final class ForgeFaultText
{
    private ForgeFaultText()
    {
    }

    public static Component message(FormationFault fault, ForgeFrame frame)
    {
        var key = fault.error().translationKey();
        return switch (fault.error())
        {
            case END_TOO_FAR, END_TOO_CLOSE, END_BESIDE, END_TOO_HIGH, END_TOO_LOW -> Component.translatable(key, name(fault.subject()));
            case WRONG_PITCH -> Component.translatable(key, frame.pitch());
            case TOO_SHORT -> Component.translatable(key, fault.need(), fault.have());
            default -> Component.translatable(key);
        };
    }

    private static Component name(BeamNodeKind kind)
    {
        var block = block(kind);
        return block == null ? Component.translatable("voidheart.beam.error.end") : block.getName();
    }

    public static @Nullable Block block(BeamNodeKind kind)
    {
        return switch (kind)
        {
            case PILLAR -> VoidHeartBlocks.VOID_PILLAR;
            case FOCUS -> VoidHeartBlocks.BEAM_FOCUS;
            case COLLECTOR -> VoidHeartBlocks.RAVENOUS_COLLECTOR;
            case CONDUIT -> VoidHeartBlocks.VOID_CONDUIT;
            case MONOLITH -> VoidHeartBlocks.VOID_MONOLITH;
            default -> null;
        };
    }
}
