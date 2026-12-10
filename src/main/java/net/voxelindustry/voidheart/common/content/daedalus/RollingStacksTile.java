package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusStacks;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusStacks.Bay;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusStacks.Roll;
import net.voxelindustry.voidheart.common.world.daedalus.StackCycle;
import net.voxelindustry.voidheart.common.world.daedalus.StackCycle.Phase;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Keeps a bay of rolling stacks' clock from its lead rail, and which of its aisles stands open. While a player is near it warns, dust sifting from
 * its carriages and its ratchet clicking, then rolls the carriages between the open aisle and the next across a block at a time, as pistons move
 * blocks. Each block is a block event, so the clients near enough to see it roll the same blocks themselves and draw them moving. Whatever is left in
 * the closing aisle without room for its body is crushed and pushed out at the aisle's nearer end. A block wedged in the aisle jams the roll until it
 * is taken out; a roll jammed before it moved gives up at the end of its cycle.
 */
public class RollingStacksTile extends BlockEntity
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "rolling_stacks"));

    /** How near a player must be for the stacks to roll: no one hears the rest. */
    static final double REACH = 48;
    private static final int RATCHET_EVERY_TICKS = 4;
    private static final int GRIND_EVERY_TICKS = 20;
    private static final float RATCHET_PITCH_LOW = 0.8F;
    private static final float RATCHET_PITCH_RISE = 0.5F;
    /** How hard a crushed body is pushed on out of the aisle. */
    private static final double SPIT = 0.35;
    private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.CONCRETE_POWDER.lightGray().defaultBlockState());

    private StackCycle cycle;
    /** How far its clock was moved on for review. */
    private long shift;

    private boolean alongX;
    private int length;
    private int carriages;
    private int aisle;

    private int rollFrom = -1;
    private int rollTo = -1;
    /** How many blocks the carriages have rolled, or -1 when they stand still. */
    private int rolled = -1;
    private long rollCycle = Long.MIN_VALUE;
    private long warnedCycle = Long.MIN_VALUE;
    /** When its last block of roll started; far enough back at first that the time since can't overflow. */
    private long lastStep = -StackCycle.STEP_TICKS;
    private boolean pending;
    /** When a roll run past its cycle goes on, once it has warned again. */
    private long resumeAt = Long.MIN_VALUE;
    /** On a client, how many blocks of roll it has rolled itself. */
    private int stepsSeen;

    public RollingStacksTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.ROLLING_STACKS, pos, state);
    }

    /** Sets the bay it leads, as the generator lays it. */
    public void lead(Bay bay)
    {
        alongX = bay.alongX();
        length = bay.length();
        carriages = bay.carriages();
        aisle = bay.aisle();
        setChanged();
    }

    public boolean hasBay()
    {
        return carriages >= 3 && length > 0;
    }

    public Bay bay()
    {
        return new Bay(worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), alongX, length, carriages, aisle);
    }

    /** The aisle open now, or about to close if a roll is under way. */
    public int aisle()
    {
        return aisle;
    }

    public boolean isRolling()
    {
        return rolled >= 0;
    }

    /** On a client, how many blocks of roll it has rolled itself, drawing them moving. */
    public int stepsSeen()
    {
        return stepsSeen;
    }

    /** Its state in words, for review. */
    public String describe(Level level)
    {
        long time = level.getGameTime() + shift;
        return "aisle " + aisle + (isRolling() ? ", rolling " + rollFrom + " to " + rollTo + " after " + rolled + (pending ? ", a block pending" : "") : ", standing")
               + ", " + cycle().phase(time).getSerializedName() + " in cycle " + cycle().cycle(time) + " (warned " + warnedCycle + ")";
    }

    private StackCycle cycle()
    {
        if (cycle == null)
            cycle = new StackCycle(StackCycle.seed(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()));
        return cycle;
    }

    /** Moves the clock on so the warning starts now, for review. */
    public void warnNow(Level level)
    {
        shift += cycle().shiftTo(level.getGameTime() + shift, Phase.WARN);
        setChanged();
    }

    void tick(Level level)
    {
        if (!(level instanceof ServerLevel server) || !hasBay())
            return;
        long now = level.getGameTime();
        long time = now + shift;
        var phase = cycle().phase(time);
        long cycleIndex = cycle().cycle(time);

        if (!isRolling())
        {
            if (phase == Phase.REST || warnedCycle == cycleIndex)
                return;
            // Never rolls without its warning: a bay come upon mid-roll waits for the next cycle
            warnedCycle = cycleIndex;
            if (phase != Phase.WARN || !server.hasNearbyAlivePlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, REACH))
                return;
            int next = cycle().next(cycleIndex, aisle, carriages);
            if (next == aisle)
                return;
            rollFrom = aisle;
            rollTo = next;
            rolled = 0;
            rollCycle = cycleIndex;
            resumeAt = Long.MIN_VALUE;
            setChanged();
        }

        boolean current = rollCycle == cycleIndex && phase != Phase.REST;
        if (current && phase == Phase.WARN)
        {
            warn(server, cycle().warning(time));
            return;
        }
        if (!current && rolled == 0 && !pending)
        {
            // Jammed before it moved: it gives the roll up
            rolled = -1;
            setChanged();
            return;
        }
        if (!current && !pending)
        {
            // Run past its cycle, by a wedge or a lagging server, it warns again before it goes on, and again whenever a wedge has held it since,
            // so no one who came in since is caught unwarned
            var held = DaedalusStacks.roll(rollFrom, rollTo, rolled);
            if (jammed(level, bay(), held))
            {
                resumeAt = Long.MIN_VALUE;
                if (now % GRIND_EVERY_TICKS == 0)
                    sound(server, middle(bay(), held), VoidHeartSounds.ROLLING_STACKS_JAM, 0.9F, 1);
                return;
            }
            if (resumeAt == Long.MIN_VALUE)
                resumeAt = now + StackCycle.WARN_TICKS;
            if (now < resumeAt)
            {
                warn(server, 1 - (resumeAt - now) / (float) StackCycle.WARN_TICKS);
                return;
            }
        }
        int due = current ? cycle().stepsDue(time) : DaedalusStacks.AISLE;
        if (pending || rolled >= due || now >= lastStep && now - lastStep < StackCycle.STEP_TICKS)
            return;
        var roll = DaedalusStacks.roll(rollFrom, rollTo, rolled);
        var bay = bay();
        if (jammed(level, bay, roll))
        {
            if (now % GRIND_EVERY_TICKS == 0)
                sound(server, middle(bay, roll), VoidHeartSounds.ROLLING_STACKS_JAM, 0.9F, 1);
            return;
        }
        pending = true;
        lastStep = now;
        level.blockEvent(worldPosition, getBlockState().getBlock(), StackRailBlock.ROLL_EVENT + rolled, StackRailBlock.encode(rollFrom, rollTo));
    }

    /**
     * Rolls the carriages a block, on the server as the block event comes round and then on each client it reaches.
     *
     * @return whether the event is to reach the clients
     */
    boolean rollEvent(Level level, int done, int from, int to)
    {
        if (!hasBay() || done < 0 || done >= DaedalusStacks.AISLE || from == to || !bay().isAisle(from) || !bay().isAisle(to))
            return false;
        var bay = bay();
        var roll = DaedalusStacks.roll(from, to, done);
        if (!(level instanceof ServerLevel server))
        {
            move(level, bay, roll);
            stepsSeen++;
            return true;
        }
        if (!pending || from != rollFrom || to != rollTo || done != rolled)
            return false;
        pending = false;
        if (jammed(level, bay, roll))
            return false;
        crush(server, bay, roll);
        move(level, bay, roll);
        sound(server, middle(bay, roll), VoidHeartSounds.ROLLING_STACKS_ROLL, 1, 1);
        rolled++;
        if (rolled >= DaedalusStacks.AISLE)
        {
            aisle = rollTo;
            rolled = -1;
        }
        setChanged();
        return true;
    }

    private static Direction across(Bay bay, int step)
    {
        if (bay.alongX())
            return step < 0 ? Direction.NORTH : Direction.SOUTH;
        return step < 0 ? Direction.WEST : Direction.EAST;
    }

    /**
     * Whether something the carriages can't push aside stands anywhere in what is left of the closing aisle, or something they can't carry is in them. The
     * whole of the aisle counts, so a wedge stops a roll before it starts rather than halfway.
     */
    static boolean jammed(Level level, Bay bay, Roll roll)
    {
        var at = new BlockPos.MutableBlockPos();
        for (int along = 0; along < bay.length(); along++)
        {
            for (int up = 0; up < DaedalusStacks.HEIGHT; up++)
            {
                for (int across = roll.gapLow(); across <= roll.gapHigh(); across++)
                {
                    var ahead = level.getBlockState(at.set(bay.worldX(across, along), bay.y() + up, bay.worldZ(across, along)));
                    if (!ahead.isAir() && ahead.getPistonPushReaction() != PushReaction.POPPED)
                        return true;
                }
                for (int across = roll.low(); across <= roll.high(); across++)
                {
                    if (level.getBlockState(at.set(bay.worldX(across, along), bay.y() + up, bay.worldZ(across, along))).hasBlockEntity())
                        return true;
                }
            }
        }
        return false;
    }

    /** Rolls the carriages a block across, as a piston would push them: each block is moving for two ticks, then set where it lands. */
    static void move(Level level, Bay bay, Roll roll)
    {
        var direction = across(bay, roll.step());
        var at = new BlockPos.MutableBlockPos();
        if (!level.isClientSide())
        {
            // What the carriages can push aside breaks before them, as before a piston
            for (int along = 0; along < bay.length(); along++)
            {
                for (int up = 0; up < DaedalusStacks.HEIGHT; up++)
                {
                    at.set(bay.worldX(roll.leading(), along), bay.y() + up, bay.worldZ(roll.leading(), along));
                    if (!level.getBlockState(at).isAir())
                        level.destroyBlock(at.immutable(), true);
                }
            }
        }
        var from = new ArrayList<BlockPos>();
        var states = new ArrayList<BlockState>();
        for (int along = 0; along < bay.length(); along++)
        {
            for (int up = 0; up < DaedalusStacks.HEIGHT; up++)
            {
                for (int across = roll.low(); across <= roll.high(); across++)
                {
                    var pos = new BlockPos(bay.worldX(across, along), bay.y() + up, bay.worldZ(across, along));
                    var state = level.getBlockState(pos);
                    if (state.isAir() || state.is(Blocks.MOVING_PISTON))
                        continue;
                    from.add(pos);
                    states.add(state);
                }
            }
        }
        var air = Blocks.AIR.defaultBlockState();
        for (var pos : from)
            level.setBlock(pos, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON);
        var moving = Blocks.MOVING_PISTON.defaultBlockState().setValue(MovingPistonBlock.FACING, direction);
        for (int index = 0; index < from.size(); index++)
        {
            var to = from.get(index).relative(direction);
            level.setBlock(to, moving, Block.UPDATE_INVISIBLE | Block.UPDATE_MOVE_BY_PISTON | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
            level.setBlockEntity(MovingPistonBlock.newMovingBlockEntity(to, moving, states.get(index), direction, true, false));
        }
    }

    /** What is left of the closing aisle before this block of the roll, from the floor to the carriages' caps. */
    static AABB gap(Bay bay, Roll roll)
    {
        double x0 = bay.worldX(roll.gapLow(), 0), z0 = bay.worldZ(roll.gapLow(), 0);
        double x1 = bay.worldX(roll.gapHigh(), bay.length() - 1) + 1, z1 = bay.worldZ(roll.gapHigh(), bay.length() - 1) + 1;
        return new AABB(x0, bay.y(), z0, x1, bay.y() + DaedalusStacks.HEIGHT, z1);
    }

    /** Crushes whatever in the closing aisle no longer fits it, and pushes it out at the aisle's nearer end. */
    private void crush(ServerLevel level, Bay bay, Roll roll)
    {
        var gap = gap(bay, roll);
        for (var entity : level.getEntities((Entity) null, gap, entity -> !entity.isSpectator() && entity.isAlive() && !entity.isPassenger()))
        {
            if (!DaedalusStacks.crushes(roll, entity.getBbWidth()))
                continue;
            if (entity instanceof LivingEntity living && !(entity instanceof Player player && player.isCreative()))
                living.hurtServer(level, level.damageSources().source(DAMAGE), StackCycle.CRUSH_DAMAGE);
            double[] landing = DaedalusStacks.pushedOut(bay, roll, entity.getX(), entity.getZ());
            var out = new Vec3(landing[0], bay.y(), landing[1]);
            double outward = bay.alongOf((int) Math.floor(out.x), (int) Math.floor(out.z)) < 0 ? -SPIT : SPIT;
            var push = bay.alongX() ? new Vec3(outward, 0.1, 0) : new Vec3(0, 0.1, outward);
            if (entity instanceof ServerPlayer player)
                player.teleportTo(out.x, bay.y(), out.z);
            else
                entity.teleportTo(out.x, bay.y(), out.z);
            if (entity instanceof Mob mob)
                mob.getNavigation().stop();
            entity.setDeltaMovement(push);
            entity.syncVelocity = true;
            entity.needsSync = true;
            sound(level, out, VoidHeartSounds.ROLLING_STACKS_CRUSH, 1, 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), out.x, bay.y() + entity.getBbHeight() * 0.5, out.z, 12,
                    0.3, entity.getBbHeight() * 0.3, 0.3, 0.05);
        }
    }

    private static Vec3 middle(Bay bay, Roll roll)
    {
        double across = (roll.low() + roll.high() + 1) / 2.0;
        double along = bay.length() / 2.0;
        return bay.alongX() ? new Vec3(bay.x() + along, bay.y() + 2, bay.z() + across) : new Vec3(bay.x() + across, bay.y() + 2, bay.z() + along);
    }

    /** Dust sifting from the caps over the closing aisle, and the ratchet clicking faster as the roll draws near. */
    private void warn(ServerLevel level, float warning)
    {
        var bay = bay();
        var roll = DaedalusStacks.roll(rollFrom, rollTo, 0);
        var random = level.getRandom();
        double top = bay.y() + DaedalusStacks.HEIGHT - 0.05;
        int sifts = 1 + (int) (warning * 3);
        for (int sift = 0; sift < sifts; sift++)
        {
            double along = random.nextDouble() * bay.length();
            // From the cap's edge over either side of the closing aisle
            double across = random.nextBoolean() ? roll.gapLow() + 0.1 : roll.gapHigh() + 0.9;
            double x = bay.alongX() ? bay.x() + along : bay.x() + across;
            double z = bay.alongX() ? bay.z() + across : bay.z() + along;
            level.sendParticles(DUST, x, top, z, 1, 0.05, 0, 0.05, 0);
        }
        if (level.getGameTime() % RATCHET_EVERY_TICKS == 0)
            sound(level, middle(bay, roll), VoidHeartSounds.ROLLING_STACKS_RATCHET, 0.8F, RATCHET_PITCH_LOW + RATCHET_PITCH_RISE * warning);
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch * (0.92F + level.getRandom().nextFloat() * 0.12F));
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        saveBay(output);
        output.putInt("aisle", aisle);
        output.putLong("shift", shift);
        output.putInt("rollFrom", rollFrom);
        output.putInt("rollTo", rollTo);
        output.putInt("rolled", rolled);
        output.putLong("rollCycle", rollCycle);
        output.putLong("warnedCycle", warnedCycle);
    }

    private void saveBay(ValueOutput output)
    {
        output.putBoolean("alongX", alongX);
        output.putInt("length", length);
        output.putInt("carriages", carriages);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        alongX = input.getBooleanOr("alongX", false);
        length = input.getIntOr("length", 0);
        carriages = input.getIntOr("carriages", 0);
        aisle = input.getIntOr("aisle", 1);
        shift = input.getLongOr("shift", 0);
        rollFrom = input.getIntOr("rollFrom", -1);
        rollTo = input.getIntOr("rollTo", -1);
        rolled = input.getIntOr("rolled", -1);
        rollCycle = input.getLongOr("rollCycle", Long.MIN_VALUE);
        warnedCycle = input.getLongOr("warnedCycle", Long.MIN_VALUE);
        // A roll is only ever half done between its blocks
        if (rolled >= DaedalusStacks.AISLE || rolled >= 0 && (rollFrom == rollTo || rollFrom < 1 || rollTo < 1))
            rolled = -1;
        pending = false;
    }

    /** The clients only need the bay's shape, to roll its blocks themselves. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        var tag = new CompoundTag();
        tag.putBoolean("alongX", alongX);
        tag.putInt("length", length);
        tag.putInt("carriages", carriages);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
