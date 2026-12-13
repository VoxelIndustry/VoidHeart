package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

/**
 * A floating sac of flesh trailing tentacles, out of a spreader's cocoon. It drifts some blocks above the ground away from its breach in search of
 * untainted land, and finding it, sinks and plants a flesh nexus there, which it becomes. Gone too long without finding any, it looks elsewhere. Over
 * the sea it makes for dry land where it can, and failing any plants its nexus on the water, a buoy ({@link FleshNexusTile}).
 */
public class Spreader extends VoidMonster
{
    private static final MobSounds SOUNDS = new MobSounds(net.minecraft.sounds.SoundEvents.PHANTOM_AMBIENT, SoundEvents.SLIME_HURT, SoundEvents.SLIME_DEATH,
            SoundEvents.SLIME_SQUISH_SMALL);
    // How near above the spot it must be to sink, and how near the ground to plant
    private static final double ARRIVE = 1.5;
    private static final double PLANT  = 1.2;

    private long          node;
    private @Nullable Vec3 target;
    private int           hover;
    private int           seeking;

    public Spreader(EntityType<? extends Spreader> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(InvasionBalance.SPREADER_HEALTH, 0, InvasionBalance.SPREADER_SPEED)
                .add(Attributes.FLYING_SPEED, InvasionBalance.SPREADER_SPEED);
    }

    /**
     * A spreader out of a cocoon, seeking for a breach.
     */
    public static @Nullable Spreader release(ServerLevel level, Vec3 at, long node)
    {
        var spreader = InvasionContent.SPREADER.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (spreader == null)
            return null;
        spreader.snapTo(at.x, at.y + 0.5, at.z, level.getRandom().nextFloat() * 360, 0);
        spreader.node = node;
        spreader.hover = InvasionBalance.SPREADER_HOVER_MIN + level.getRandom().nextInt(InvasionBalance.SPREADER_HOVER_MAX - InvasionBalance.SPREADER_HOVER_MIN + 1);
        level.addFreshEntity(spreader);
        return spreader;
    }

    @Override
    protected MobSounds sounds()
    {
        return SOUNDS;
    }

    @Override
    protected void registerGoals()
    {
    }

    public @Nullable Vec3 target()
    {
        return target;
    }

    /**
     * Sends it toward a spot, for review.
     */
    public void seek(Vec3 spot)
    {
        target = spot;
        seeking = 0;
    }

    public long node()
    {
        return node;
    }

    public int hover()
    {
        return hover;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (target == null || ++seeking > InvasionBalance.SPREADER_GIVE_UP)
            pickTarget(level);
        if (target == null)
            return;

        int ground = groundBelow(level, getX(), getZ());
        double dx = target.x - getX(), dz = target.z - getZ();
        double across = Math.sqrt(dx * dx + dz * dz);
        boolean above = across < ARRIVE;
        if (above && !Infestations.untainted(level, target.x, target.z))
        {
            target = null;
            return;
        }
        double wantY = above ? ground : ground + hover;
        if (above && getY() - ground < PLANT)
        {
            // It plants where it came down, which may lie a block off the spot it sought
            var at = BlockPos.containing(getX(), ground - 1, getZ());
            if (!Infestations.untainted(level, at.getX() + 0.5, at.getZ() + 0.5) || !plant(level, at))
                target = null;
            return;
        }
        double speed = InvasionBalance.SPREADER_SPEED;
        var flat = across < 1.0E-4 ? Vec3.ZERO : new Vec3(dx / across, 0, dz / across).scale(Math.min(speed, across));
        double rise = Math.max(-speed, Math.min(speed, (wantY - getY()) * 0.2));
        setDeltaMovement(flat.x, rise, flat.z);
        if (across > 0.1)
            setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
    }

    private void pickTarget(ServerLevel level)
    {
        seeking = 0;
        var breach = BreachState.get(level).breach(node);
        double fromX = breach == null ? getX() : breach.x() + 0.5, fromZ = breach == null ? getZ() : breach.z() + 0.5;
        double reach = breach == null ? 0 : BreachGrowth.reach(breach.ribs());
        int planted = Infestations.planted(level, node);
        // Dry land if any of the spots tried lies on it, and only failing that open water, where it plants a buoy
        var spots = new java.util.ArrayList<double[]>();
        for (int attempt = 0; attempt < 16; attempt++)
            spots.add(SpreaderSeek.spot(fromX, fromZ, reach, planted, random.nextDouble() * Math.PI * 2, random.nextDouble()));
        int picked = SpreaderSeek.pick(spots, spot -> Infestations.untainted(level, spot[0], spot[1]),
                spot -> Breaches.wetAt(level, (int) Math.floor(spot[0]), (int) Math.floor(spot[1])));
        target = picked < 0 ? null : new Vec3(Math.floor(spots.get(picked)[0]) + 0.5, 0, Math.floor(spots.get(picked)[1]) + 0.5);
    }

    private static int groundBelow(ServerLevel level, double x, double z)
    {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    /**
     * Plants its nexus, or withers where it lands if its breach filled or was closed since it was born.
     *
     * @return false if the ground wouldn't take a nexus, so it looks elsewhere
     */
    private boolean plant(ServerLevel level, BlockPos ground)
    {
        // One born before its breach was full but come down after it filled, or after its breach was closed, withers where it lands
        var breach = BreachState.get(level).breach(node);
        if (breach != null && Infestations.planted(level, node) < SporeRain.cap(breach.stage())
                && !Infestations.plant(level, ground, node))
            return false;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), getX(), getY() + 0.5, getZ(), 40,
                0.4, 0.4, 0.4, 0.2);
        discard();
        return true;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, net.minecraft.world.damagesource.DamageSource source)
    {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("Node", node);
        output.putInt("Hover", hover);
        if (target != null)
        {
            output.putDouble("TargetX", target.x);
            output.putDouble("TargetZ", target.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        node = input.getLongOr("Node", 0);
        hover = Math.clamp(input.getIntOr("Hover", InvasionBalance.SPREADER_HOVER_MIN), InvasionBalance.SPREADER_HOVER_MIN, InvasionBalance.SPREADER_HOVER_MAX);
        double x = input.getDoubleOr("TargetX", Double.NaN), z = input.getDoubleOr("TargetZ", Double.NaN);
        target = Double.isFinite(x) && Double.isFinite(z) ? new Vec3(x, 0, z) : null;
    }
}
