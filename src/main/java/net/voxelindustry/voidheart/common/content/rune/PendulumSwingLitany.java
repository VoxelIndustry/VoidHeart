package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Pendulum's Swing: Void as a Chain, Still and Deep. A chain binds to the ceiling or overhang above where the caster looks and swings them beneath it
 * ({@link SwingChain}), striking what they pass at the bottom of the arc. At the far end, or when they use the staff again, it lets go.
 */
public final class PendulumSwingLitany implements LitanyCast
{
    public static final PendulumSwingLitany INSTANCE = new PendulumSwingLitany();

    // The Chain under the Void, Still beside the Chain and Deep off the Void's far side
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(VOID, 1, 0, 0),
            new Placement(CHAIN, 1, 2, 0),
            new Placement(STILL, 0, 2, 1),
            new Placement(DEEP, 4, 0, 1)));

    public static final int    COST     = 80;
    public static final int    COOLDOWN = 40;
    public static final double REACH    = 16;
    /** How far over its caster's feet the chain must bind, how far up from where they look it searches for a ceiling, and how it lifts them first. */
    public static final double ABOVE    = 3;
    private static final int   SEARCH   = 6;
    private static final double LIFT    = 0.4;

    private PendulumSwingLitany()
    {
    }

    @Override
    public int cost(Level level)
    {
        return COST;
    }

    @Override
    public int demand()
    {
        return COST;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    /**
     * Where the chain binds: the underside of what the caster looks at, or failing that of the first ceiling over it.
     */
    static @Nullable Vec3 anchor(Level level, Player caster)
    {
        var eye = caster.getEyePosition();
        var hit = level.clip(new ClipContext(eye, eye.add(caster.getLookAngle().scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                caster));
        if (hit.getType() != HitResult.Type.BLOCK)
            return null;
        Vec3 anchor = null;
        if (hit.getDirection() == Direction.DOWN)
            anchor = hit.getLocation();
        else
        {
            var open = hit.getBlockPos().relative(hit.getDirection());
            for (int up = 1; up <= SEARCH && anchor == null; up++)
            {
                BlockPos ceiling = open.above(up);
                if (level.getBlockState(ceiling).isFaceSturdy(level, ceiling, Direction.DOWN))
                    anchor = new Vec3(open.getX() + 0.5, ceiling.getY(), open.getZ() + 0.5);
                else if (!level.getBlockState(ceiling).getCollisionShape(level, ceiling).isEmpty())
                    break;
            }
        }
        if (anchor == null || anchor.y < caster.getY() + ABOVE || anchor.distanceTo(eye) > REACH + 0.5)
            return null;
        return anchor;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return anchor(level, caster) == null ? "anchorless" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var anchor = anchor(level, caster);
        if (act == null || anchor == null)
            return;
        SwingChain.letGo(caster);
        SwingChain.bind(level, act, caster, anchor.add(0, -0.05, 0));
        BossLitanies.drawLine(level, RuneCasting.rgb(VOID), SwingChain.hand(caster), anchor, 0.8, 0.12F, 8);
        caster.setDeltaMovement(caster.getDeltaMovement().add(0, LIFT, 0));
        caster.syncVelocity = true;
        level.playSound(null, anchor.x, anchor.y, anchor.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1, 0.7F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.8F, 0.8F);
    }
}
