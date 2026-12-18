package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * A Fallen Novice gone out with a sortie carrying a charge on its back. When whoever it fights is walled away from it, it finds the wall between them, sets
 * its charge against it and runs back from it, then fights on with its knife. Slain before it sets it, the charge goes with it.
 */
public class KeepSapper extends KeepTroop
{
    /** Its pose bit while it still carries its charge. */
    public static final int CARRYING = 16;

    private static final int    EXPERIENCE  = 6;
    /** How often it looks again whether its foe is walled away. */
    private static final int    LOOK_EVERY  = 10;
    /** How near the foot of the wall it sets its charge from. */
    private static final double SET_REACH   = 2.2;
    /** How far it runs back from its charge, and how long it keeps away. */
    private static final int    RUN_BACK    = 8;
    private static final int    KEEP_AWAY   = 80;
    /** How long it walks to a wall before it gives it up and looks again. */
    private static final int    GIVE_UP     = 20 * 15;

    public KeepSapper(EntityType<? extends KeepSapper> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setPose(CARRYING, true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return VoidMonster.attributes(20, 4, 0.3);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new SetChargeGoal());
        addTroopGoals();
    }

    public boolean carrying()
    {
        return hasPose(CARRYING);
    }

    @Override
    protected double marchSpeed()
    {
        return 1.05;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FALLEN_NOVICE;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("carrying", carrying());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setPose(CARRYING, input.getBooleanOr("carrying", true));
    }

    /** The wall walling in a foe it can't walk to, on its own side, or null where none of it may be blown. */
    @Nullable BlockHitResult wallToward(ServerLevel level, LivingEntity foe, BlockPos keep)
    {
        return KeepBreaching.wallOut(level, foe, position(), pos -> KeepBreaching.blown(level, pos, keep));
    }

    /** Whether a foe can be walked to from here. */
    private boolean walledAway(LivingEntity foe)
    {
        var path = getNavigation().createPath(foe, 0);
        return path == null || !path.canReach();
    }

    /** To the wall between it and its foe, the charge set against it, and back away. */
    private final class SetChargeGoal extends Goal
    {
        private @Nullable BlockHitResult wall;
        private int  looked;
        private long walkingSince;
        private long runUntil;

        SetChargeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (!carrying() || orders() == null || !(level() instanceof ServerLevel level))
                return false;
            var foe = getTarget();
            if (foe == null || ++looked < LOOK_EVERY)
                return false;
            looked = 0;
            if (!walledAway(foe))
                return false;
            wall = wallToward(level, foe, orders().keep());
            return wall != null;
        }

        @Override
        public void start()
        {
            walkingSince = level().getGameTime();
            runUntil = 0;
            walkTo(stand());
        }

        @Override
        public boolean canContinueToUse()
        {
            long now = level().getGameTime();
            if (runUntil > 0)
                return now < runUntil;
            return carrying() && wall != null && now - walkingSince < GIVE_UP;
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
            if (runUntil > 0 || wall == null || !(level() instanceof ServerLevel level))
                return;
            var stand = stand();
            getLookControl().setLookAt(Vec3.atCenterOf(wall.getBlockPos()));
            double dx = stand.x - getX();
            double dz = stand.z - getZ();
            if (dx * dx + dz * dz > SET_REACH * SET_REACH || Math.abs(stand.y - getY()) > 1.5)
            {
                if (getNavigation().isDone())
                    walkTo(stand);
                return;
            }
            set(level);
        }

        private void set(ServerLevel level)
        {
            var charge = VoidHeartEntities.SAPPER_CHARGE.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (charge == null)
                return;
            charge.plant(wall.getBlockPos(), wall.getDirection(), orders().keep(), KeepSapper.this);
            level.addFreshEntity(charge);
            setPose(CARRYING, false);
            level.playSound(null, charge.getX(), charge.getY(), charge.getZ(), VoidHeartSounds.SAPPER_CHARGE_PLANT, SoundSource.HOSTILE, 1.2F, 1);
            var away = Vec3.atBottomCenterOf(wall.getBlockPos()).add(wall.getDirection().getStepX() * RUN_BACK, 0, wall.getDirection().getStepZ() * RUN_BACK);
            getNavigation().moveTo(away.x, away.y, away.z, 1.3);
            runUntil = level.getGameTime() + KEEP_AWAY;
            setTarget(null);
        }

        private Vec3 stand()
        {
            var face = wall.getDirection();
            return Vec3.atBottomCenterOf(wall.getBlockPos().relative(face));
        }

        private void walkTo(Vec3 at)
        {
            getNavigation().moveTo(at.x, at.y, at.z, 1.15);
        }

        @Override
        public void stop()
        {
            wall = null;
            runUntil = 0;
        }
    }
}
