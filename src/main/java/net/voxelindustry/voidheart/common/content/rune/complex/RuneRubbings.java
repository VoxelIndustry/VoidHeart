package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Rubbings of laid complexes: a blank Graven Tablet used on a rune of a ruin's complex, or of one the player's covenant laid, takes down its runes and how
 * they are joined, and the Graving Table then offers that as a pattern. It graves nothing by itself, and what each rune was keyed to is not taken.
 */
public final class RuneRubbings
{
    private RuneRubbings()
    {
    }

    /** @return what came of it, or null where no rune lies on this face */
    public static @Nullable InteractionResult take(ServerLevel level, ServerPlayer player, ItemStack tablet, RuneFace face)
    {
        var laid = LaidComplexes.get(level);
        var graved = laid.gravedOn(face);
        if (graved == null)
            return null;
        var power = laid.power(graved.complex().id());
        boolean open = player.isCreative() || power != null && (power.ruined() || Covenants.allied(level.getServer(), power.owner(), player.getUUID()));
        if (!open)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".rune_key.foreign"));
            return InteractionResult.FAIL;
        }
        var design = design(graved.complex());
        tablet.set(VoidHeartDataComponents.RUNE_RUBBING, design);
        if (power != null && power.ruined())
            Milestone.RUIN_RUBBING.reach(player);
        LaidComplexes.fire(level, graved.complex(), graved.node());
        level.playSound(null, face.block(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.9F, 0.8F);
        player.sendOverlayMessage(Component.translatable(MODID + ".rubbing.taken", describe(design)));
        return InteractionResult.SUCCESS;
    }

    /** The complex as a tablet would hold it. */
    public static ComplexDesign design(LaidComplex complex)
    {
        return new ComplexDesign(complex.nodes().stream().map(LaidComplex.Node::rune).toList(),
                complex.lines().stream().map(line -> new ComplexGraph.Edge(line.from(), line.to())).toList());
    }

    /** What the Graving Table offers for a rubbing: the pattern it turns out to be, or one of its own. */
    public static ComplexPattern pattern(ComplexDesign design)
    {
        var known = ComplexPatterns.matching(design);
        return known != null ? known : ComplexPattern.rubbing(design);
    }

    public static Component describe(ComplexDesign design)
    {
        var known = ComplexPatterns.matching(design);
        return known != null ? known.name() : Component.translatable(MODID + ".rubbing.runes", design.size());
    }
}
