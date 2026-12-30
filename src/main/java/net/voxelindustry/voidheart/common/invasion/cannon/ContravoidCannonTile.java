package net.voxelindustry.voidheart.common.invasion.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.DrawCredit;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachRibs;
import net.voxelindustry.voidheart.common.invasion.BreachShapes;
import net.voxelindustry.voidheart.common.invasion.BreachSkies;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.HarvestStage;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.RibPlan;
import net.voxelindustry.voidheart.common.invasion.SporeClumps;
import net.voxelindustry.voidheart.common.invasion.TentacleValve;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The Contravoid Cannon at work. It looks for the nearest target of the kind its owner chose within reach ({@link CannonBalance#RANGE}), turns its barrel
 * to it ({@link CannonAim}), and while redstone reaches any block of it, its barrel is on target, its relays have brought it Contravoid and the grid
 * meets its draw, it beams the target: a sky tear it draws shut a tick at a time, a valve or a rib it harms. A sky tear it beams answers it, dropping
 * gorgers and spores on it. Nothing of a breach it can't close but its sky tear; it does nothing to anything else.
 */
public class ContravoidCannonTile extends TileBase implements IEssenceReceiver
{
    private static final int SYNC_EVERY = 4;

    private final DrawCredit credit = new DrawCredit();
    private CannonTarget target = CannonTarget.TEAR;
    private int          contravoid;
    private @Nullable UUID owner;
    private MachinePower power = MachinePower.IDLE;
    private int          answer;

    // Synced to clients
    private float          yaw;
    private float          pitch = 30;
    private boolean        firing;
    private @Nullable Vec3 aim;

    // Server only: whether its barrel turned last tick, to sync where it comes to rest
    private boolean turning;

    // Client only, for its barrel's turn between syncs
    private float lastYaw;
    private float lastPitch = 30;
    private float shownYaw;
    private float shownPitch = 30;

    public ContravoidCannonTile(BlockPos pos, BlockState state)
    {
        super(CannonContent.CONTRAVOID_CANNON_TILE, pos, state);
    }

    /**
     * Where its barrel turns about, at the top of its yoke.
     */
    public Vec3 pivot()
    {
        return Vec3.atBottomCenterOf(getBlockPos()).add(0, 1.6, 0);
    }

    private record Shot(Vec3 at, Runnable hit)
    {
    }

    void tickServer(ServerLevel level)
    {
        var shot = aim(level);
        var pivot = pivot();
        float wantYaw = yaw, wantPitch = pitch;
        if (shot != null)
        {
            var toward = CannonAim.toward(shot.at().x - pivot.x, shot.at().y - pivot.y, shot.at().z - pivot.z);
            wantYaw = toward[0];
            wantPitch = toward[1];
        }
        var turned = CannonAim.slew(yaw, pitch, wantYaw, wantPitch, CannonBalance.SLEW_PER_TICK);
        boolean moved = turned[0] != yaw || turned[1] != pitch;
        // Come to rest between syncs, it still sends where it settled
        boolean settled = turning && !moved;
        turning = moved;
        yaw = turned[0];
        pitch = turned[1];

        boolean ready = shot != null && powered(level) && CannonAim.onTarget(yaw, pitch, wantYaw, wantPitch, CannonBalance.ON_TARGET)
                        && contravoid >= CannonBalance.CONTRAVOID_PER_TICK;
        boolean paid = ready && credit.pay(CannonBalance.ENERGY_PER_TICK, amount -> VoidEnergy.draw(level, getBlockPos(), amount));
        power = ready ? MachinePower.of(CannonBalance.ENERGY_PER_TICK, paid ? CannonBalance.ENERGY_PER_TICK : credit.lastDrawn()) : MachinePower.IDLE;
        boolean wasFiring = firing;
        firing = paid;
        if (firing)
        {
            contravoid -= CannonBalance.CONTRAVOID_PER_TICK;
            setChanged();
            shot.hit().run();
            if (level.getGameTime() % 10 == 0)
                level.playSound(null, getBlockPos(), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 2F, 0.5F);
        }
        if (firing != wasFiring)
            level.playSound(null, getBlockPos(), firing ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2F, 0.6F);
        var newAim = firing ? shot.at() : null;
        boolean aimChanged = (newAim == null) != (aim == null) || (newAim != null && newAim.distanceToSqr(aim) > 0.25);
        aim = newAim;
        if (firing != wasFiring || aimChanged || settled || (moved && level.getGameTime() % SYNC_EVERY == 0))
        {
            setChanged();
            sync();
        }
    }

    void tickClient()
    {
        lastYaw = shownYaw;
        lastPitch = shownPitch;
        var turned = CannonAim.slew(shownYaw, shownPitch, yaw, pitch, CannonBalance.SLEW_PER_TICK * 1.5F);
        shownYaw = turned[0];
        shownPitch = turned[1];
    }

    private boolean powered(ServerLevel level)
    {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (level.hasNeighborSignal(getBlockPos().offset(dx, 0, dz)))
                    return true;
        return false;
    }

    /**
     * The nearest target of its kind in reach, where to beam it and what beaming it does, or null for none.
     */
    private @Nullable Shot aim(ServerLevel level)
    {
        // Breaches open in the overworld alone: a cannon anywhere else has nothing to fire on
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD)
            return null;
        var state = BreachState.get(level);
        if (state.isEmpty())
            return null;
        var here = Vec3.atCenterOf(getBlockPos());
        double best = CannonBalance.RANGE * CannonBalance.RANGE;
        Shot shot = null;
        switch (target)
        {
            case TEAR ->
            {
                for (var breach : state.all())
                {
                    // Only a tear no tentacle hangs from, not yet closed
                    if (!breach.isFormed() || !breach.stage().atLeast(HarvestStage.CALL) || breach.isTearClosed()
                        || breach.hangsTentacle())
                        continue;
                    double dx = breach.x() + 0.5 - here.x, dz = breach.z() + 0.5 - here.z, distance = dx * dx + dz * dz;
                    var at = new Vec3(breach.x() + 0.5, InvasionBalance.SKY_TEAR_HEIGHT, breach.z() + 0.5);
                    if (distance <= best && reachable(at))
                    {
                        best = distance;
                        shot = new Shot(at, () -> beamTear(level, breach));
                    }
                }
            }
            case VALVES ->
            {
                for (var valve : level.getEntities(InvasionContent.TENTACLE_VALVE, valve -> valve.isAlive()))
                {
                    double distance = valve.distanceToSqr(here);
                    var at = bearing(valve);
                    if (distance <= best && reachable(at))
                    {
                        best = distance;
                        TentacleValve aimed = valve;
                        shot = new Shot(at,
                                () -> aimed.hurtServer(level, level.damageSources().magic(), CannonBalance.HARM_PER_TICK));
                    }
                }
            }
            case RIBS ->
            {
                // Measured from the core first, so the ribs of breaches out of reach are never laid out
                double near = CannonBalance.RANGE + RibPlan.TIP_REACH;
                for (var breach : state.all())
                {
                    if (!breach.isFormed() || breach.siege().isClosing() || Vec3.atCenterOf(breach.core()).distanceToSqr(here) > near * near)
                        continue;
                    for (int rib = 0; rib < breach.ribs(); rib++)
                    {
                        if (breach.siege().isBroken(rib))
                            continue;
                        var tip = BreachShapes.rib(breach, rib).getLast();
                        var at = Vec3.atCenterOf(breach.core().offset(tip.dx(), tip.dy(), tip.dz()));
                        double distance = at.distanceToSqr(here);
                        if (distance <= best && reachable(at))
                        {
                            best = distance;
                            int aimed = rib;
                            shot = new Shot(at, () -> BreachRibs.blast(level, breach, aimed, CannonBalance.HARM_PER_TICK, BlockPos.containing(at)));
                        }
                    }
                }
            }
        }
        return shot;
    }

    /**
     * Where to beam a valve: its middle, or, on one lying low on a slumped tentacle, as much further up it as brings it level with the barrel.
     */
    private Vec3 bearing(TentacleValve valve)
    {
        double middle = valve.getY() + valve.getBbHeight() / 2, top = valve.getY() + valve.getBbHeight() * 0.9;
        return new Vec3(valve.getX(), Math.clamp(pivot().y, middle, top), valve.getZ());
    }

    /**
     * Whether the barrel can be brought to bear on a spot: it never drops below level, so nothing under its pivot.
     */
    private boolean reachable(Vec3 at)
    {
        return at.y >= pivot().y;
    }

    /**
     * A tick of beam on a sky tear: it draws a tick nearer shut, answering now and then, and closes once it has taken all it can.
     */
    private void beamTear(ServerLevel level, Breach breach)
    {
        boolean closed = CannonBeams.beamTear(level, breach);
        if (closed)
            return;
        if (++answer % CannonBalance.ANSWER_TICKS == 0)
            answer(level, breach);
    }

    /**
     * The sky tear answers the beam: a gorger falls on the cannon out of the sky, slowly, and a clump of spores comes down beside it.
     */
    private void answer(ServerLevel level, Breach breach)
    {
        var random = level.getRandom();
        int spread = CannonBalance.ANSWER_SPREAD;
        var gorger = InvasionContent.GORGER.create(level, EntitySpawnReason.EVENT);
        if (gorger != null)
        {
            gorger.snapTo(getBlockPos().getX() + 0.5 + random.nextInt(spread * 2 + 1) - spread, getBlockPos().getY() + CannonBalance.ANSWER_HEIGHT,
                    getBlockPos().getZ() + 0.5 + random.nextInt(spread * 2 + 1) - spread, random.nextFloat() * 360, 0);
            gorger.bindTo(breach);
            gorger.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 20));
            level.addFreshEntity(gorger);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), gorger.getX(), gorger.getY(),
                    gorger.getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        }
        SporeClumps.dropAt(level, breach, getBlockPos().getX() + random.nextInt(spread * 2 + 1) - spread,
                getBlockPos().getZ() + random.nextInt(spread * 2 + 1) - spread);
    }

    /**
     * Whether a player may choose what it fires on: whoever set it down and their covenant, or anyone if nobody is recorded.
     */
    boolean answersTo(ServerLevel level, Player player)
    {
        return owner == null || net.voxelindustry.voidheart.common.content.covenant.Covenants.allied(level.getServer(), owner, player.getUUID());
    }

    CannonTarget cycleTarget()
    {
        target = target.next();
        setChanged();
        sync();
        return target;
    }

    void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
    }

    public CannonTarget target()
    {
        return target;
    }

    public int contravoid()
    {
        return contravoid;
    }

    public MachinePower power()
    {
        return power;
    }

    public boolean isFiring()
    {
        return firing;
    }

    public @Nullable Vec3 aimAt()
    {
        return aim;
    }

    /**
     * Where its barrel points on the server, {yaw, pitch}, for tests.
     */
    public float[] aiming()
    {
        return new float[] { yaw, pitch };
    }

    public float yaw(float partialTicks)
    {
        return lastYaw + CannonAim.wrap(shownYaw - lastYaw) * partialTicks;
    }

    public float pitch(float partialTicks)
    {
        return lastPitch + (shownPitch - lastPitch) * partialTicks;
    }

    // Essence: it takes Contravoid alone, into a tank of its own

    /** Only a relay brings Contravoid: a collector or store standing by does not feed it. */
    @Override
    public boolean directlyFed()
    {
        return false;
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return type == EssenceRegistry.CONTRAVOID ? CannonBalance.CONTRAVOID_TANK - contravoid : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken > 0)
        {
            contravoid += taken;
            setChanged();
        }
        return Math.max(0, taken);
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return type == EssenceRegistry.CONTRAVOID ? contravoid : 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        target = CannonTarget.byOrdinal(input.getIntOr("target", 0));
        contravoid = Math.clamp(input.getIntOr("contravoid", 0), 0, CannonBalance.CONTRAVOID_TANK);
        owner = input.read("owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        yaw = CannonAim.wrap(input.getFloatOr("yaw", 0));
        pitch = Math.clamp(input.getFloatOr("pitch", 30), CannonAim.LOWEST, CannonAim.HIGHEST);
        firing = input.getBooleanOr("firing", false);
        aim = input.getBooleanOr("aiming", false) ? new Vec3(input.getDoubleOr("aim_x", 0), input.getDoubleOr("aim_y", 0), input.getDoubleOr("aim_z", 0)) : null;
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putInt("target", target.ordinal());
        output.putInt("contravoid", contravoid);
        if (owner != null)
            output.store("owner", net.minecraft.core.UUIDUtil.CODEC, owner);
        output.putFloat("yaw", yaw);
        output.putFloat("pitch", pitch);
        output.putBoolean("firing", firing);
        output.putBoolean("aiming", aim != null);
        if (aim != null)
        {
            output.putDouble("aim_x", aim.x);
            output.putDouble("aim_y", aim.y);
            output.putDouble("aim_z", aim.z);
        }
    }
}
