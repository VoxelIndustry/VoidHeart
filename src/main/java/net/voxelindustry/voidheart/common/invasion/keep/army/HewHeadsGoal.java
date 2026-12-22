package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeHewing;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * A sortie's troop struck by a glebe's head hews at the heads near it, the nearest first, before it goes on with its orders. A head it can't come up to is
 * passed over, and once its time is up it leaves the rest standing, so a glebe slows a sortie but never holds it.
 */
final class HewHeadsGoal extends Goal
{
    private static final double SPEED = 1.1;

    private final KeepTroop     troop;
    private final Set<BlockPos> passed = new HashSet<>();
    private @Nullable BlockPos  striker;
    private @Nullable BlockPos  head;
    private long until;
    private int  blowIn;
    private boolean hewing;
    /** Whether it looked for its way to the head from the ground: thrown by the strike, it finds none until it lands. */
    private boolean sought;

    HewHeadsGoal(KeepTroop troop)
    {
        this.troop = troop;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Sets it on the head that struck it and those near, unless it is already at them. */
    void provoke(BlockPos striker, long now)
    {
        if (hewing || now < until)
            return;
        this.striker = striker.immutable();
        until = now + KeepBalance.HEW_TICKS;
    }

    private boolean pick(ServerLevel level)
    {
        head = GlebeHewing.nearestHead(level, troop.getBoundingBox().getCenter(), KeepBalance.HEW_RANGE, striker, passed);
        if (head != null)
            walk();
        return head != null;
    }

    private void walk()
    {
        sought = troop.onGround();
        troop.getNavigation().moveTo(head.getX() + 0.5, head.getY(), head.getZ() + 0.5, SPEED);
    }

    @Override
    public boolean canUse()
    {
        if (level() == null || level().getGameTime() >= until)
            return false;
        if (pick(level()))
            return true;
        until = 0;
        return false;
    }

    @Override
    public boolean canContinueToUse()
    {
        return level() != null && level().getGameTime() < until && head != null;
    }

    private @Nullable ServerLevel level()
    {
        return troop.level() instanceof ServerLevel level ? level : null;
    }

    @Override
    public void start()
    {
        hewing = true;
        blowIn = KeepBalance.HEW_BLOW / 2;
        // The goal this one took over from stopped the way set when the head was picked
        walk();
    }

    @Override
    public void stop()
    {
        hewing = false;
        // None left it can come up to, so it doesn't look again until another strikes it
        if (head == null)
            until = 0;
        head = null;
        striker = null;
        passed.clear();
        troop.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick()
    {
        return true;
    }

    @Override
    public void tick()
    {
        // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
        if (!canContinueToUse())
            return;
        var level = level();
        // Another's blow, or its own strike and a rival, may have had it first
        if (!GlebeHewing.stands(level, head) && !pick(level))
            return;
        troop.getLookControl().setLookAt(Vec3.atCenterOf(head));
        if (!GlebeHewing.within(level, troop.getEyePosition(), head, KeepBalance.HEW_REACH))
        {
            if (!troop.getNavigation().isDone())
                return;
            if (!sought)
            {
                walk();
                return;
            }
            passed.add(head);
            pick(level);
            return;
        }
        troop.getNavigation().stop();
        if (--blowIn > 0)
            return;
        blowIn = KeepBalance.HEW_BLOW;
        troop.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        GlebeHewing.hew(level, head);
        pick(level);
    }
}
