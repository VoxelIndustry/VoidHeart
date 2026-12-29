package net.voxelindustry.voidheart.common.invasion.overgrowth;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalCodecs;
import org.jspecify.annotations.Nullable;

/**
 * How far a Monstrance is on its way to being closed, as whoever looks at it, its eye or the graft on it is told.
 *
 * @param founder the strain it came of, whose habit, spread and feed a graft has to show
 * @param paid    how much Contravoid has gone into its wound, of how much it takes
 */
public record OvergrowthStanding(Step step, Genome founder, int paid, int cost)
{
    public enum Step
    {
        /** Not looking about yet. */
        OPENING,
        /** With nothing on its stem. */
        WHOLE,
        /** With a graft newly set, half taken or nearly through. */
        SET, HALF, NEARLY,
        /** With a graft that can't take, as nothing could come at it. */
        SHUT_IN,
        /** Cut open for Contravoid. */
        WOUND,
        /** Paid in full, or already dying back. */
        CLOSING;

        private static final StreamCodec<ByteBuf, Step> SENT = ByteBufCodecs.idMapper(id -> values()[Math.clamp(id, 0, values().length - 1)], Step::ordinal);
    }

    public static final StreamCodec<ByteBuf, OvergrowthStanding> SENT = StreamCodec.composite(
            Step.SENT, OvergrowthStanding::step,
            HerbalCodecs.STRAIN_SENT, OvergrowthStanding::founder,
            ByteBufCodecs.VAR_INT, OvergrowthStanding::paid,
            ByteBufCodecs.VAR_INT, OvergrowthStanding::cost,
            OvergrowthStanding::new);

    /** Of the Monstrance something is or belongs to, or null where it belongs to none. */
    public static @Nullable OvergrowthStanding of(ServerLevel level, Entity looked)
    {
        var stem = looked instanceof BarrenGraft graft ? graft.stem() : partOf(looked);
        if (!(stem instanceof Monstrance monstrance))
            return null;
        var overgrowth = Monstrances.of(level, monstrance);
        return overgrowth == null ? null : new OvergrowthStanding(step(overgrowth), overgrowth.strains.getFirst(),
                overgrowth.graft == null ? 0 : overgrowth.graft.paid, SutureRules.cost(overgrowth.tally.stage()));
    }

    /** What an eye, a bud's head or a runner's tip belongs to, and anything else itself. */
    public static @Nullable Entity partOf(Entity looked)
    {
        return looked instanceof GardenBudHead head ? head.stem() : looked;
    }

    private static Step step(OvergrowthState.Overgrowth overgrowth)
    {
        var graft = overgrowth.graft;
        if (graft == null)
            return overgrowth.age < MonstranceOpening.ENDS ? Step.OPENING : Step.WHOLE;
        if (graft.taken())
            return graft.paid >= SutureRules.cost(overgrowth.tally.stage()) ? Step.CLOSING : Step.WOUND;
        if (graft.shut)
            return Step.SHUT_IN;
        float share = GraftRules.share(graft.held);
        return share < 0.4F ? Step.SET : share < 0.8F ? Step.HALF : Step.NEARLY;
    }
}
