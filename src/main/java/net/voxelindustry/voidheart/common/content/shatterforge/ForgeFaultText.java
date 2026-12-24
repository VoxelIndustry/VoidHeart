package net.voxelindustry.voidheart.common.content.shatterforge;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/**
 * What a forge tells of its fault, naming the block concerned.
 */
public final class ForgeFaultText
{
    /**
     * The most kinds of fault told one to a line, the rest summed up on one more.
     */
    public static final int MAX_LINES = 4;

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

    /**
     * Every fault of a build, those telling the same told once with the number of places, the first met first.
     */
    public static List<Component> lines(List<FormationFault> faults, ForgeFrame frame)
    {
        var counted = new LinkedHashMap<Component, Integer>();
        for (var fault : faults)
            counted.merge(message(fault, frame), 1, Integer::sum);

        var lines = new ArrayList<Component>();
        var told = 0;
        for (var entry : counted.entrySet())
        {
            if (told++ == MAX_LINES)
                break;
            lines.add(entry.getValue() == 1 ? entry.getKey() : Component.translatable("voidheart.beam.error.places", entry.getKey(), entry.getValue()));
        }
        if (counted.size() > MAX_LINES)
            lines.add(Component.translatable("voidheart.beam.error.more"));
        return lines;
    }

    /**
     * What a build lacks for a recipe, short enough for one line of a Reckoning.
     */
    public static Component message(ForgeLack lack)
    {
        var key = "voidheart.forge.lack." + lack.kind().name().toLowerCase(Locale.ROOT);
        return switch (lack.kind())
        {
            case PILLARS, PAIRS -> Component.translatable(key, lack.have(), lack.need());
            case ASPECTS -> Component.translatable(key, ComponentUtils.formatList(lack.aspects(), EssenceType::named));
            case BROKEN, ONE_INGREDIENT -> Component.translatable(key);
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
