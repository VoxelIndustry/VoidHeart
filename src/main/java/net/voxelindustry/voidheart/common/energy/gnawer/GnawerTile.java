package net.voxelindustry.voidheart.common.energy.gnawer;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.machine.PowerMeter;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Eats the box its two stakes mark, from the top layer down, paying void energy for each block by its hardness. Kept blocks go into a container beside
 * it, or pile on top of it once that is full. Erased blocks cost half and leave a trickle of Suffering for an essence storage beside it.
 * <p>
 * A stake placed within reach of an idle Gnawer becomes its first corner, and the next one its opposite corner ({@link GnawingStakeBlock}).
 * Pulling either stake drops the box.
 * <p>
 * It breaks as a fake player named for whoever placed it, so claim protection applies, and never takes block entities, unbreakable blocks or its own
 * stakes. It refuses to run in the dungeons and the Daedalus, and pauses while any block it reaches next is unloaded.
 * <p>
 * What a breach grew, its flesh, ribs, veins, raft, arteries and bile, it can't stomach: reaching it, it chokes, spitting up flesh, and drops its box as
 * if a stake were pulled, giving both back. It runs again only on a box staked anew, so clearing an invasion stays work for players' own hands.
 */
public class GnawerTile extends TileBase
{
    /**
     * Ticks between syncs of the block being eaten, for the tether.
     */
    private static final int TARGET_SYNC_TICKS = 4;

    @Nullable
    private GnawerBox box;
    /**
     * The first stake placed for a box not yet closed by a second.
     */
    @Nullable
    private BlockPos pending;
    private final List<BlockPos> stakes = new ArrayList<>();
    private long      cursor;
    private boolean   finished;
    // Choked on what a breach grew, until a new box is staked
    private boolean   choked;
    private long      credit;
    private double    essence;
    private ItemStack pickaxe = ItemStack.EMPTY;
    @Nullable
    private UUID      owner;
    private String    ownerName = "";

    // Server only
    private final PowerMeter meter = new PowerMeter();
    private int bite;
    @Nullable
    private BlockPos bitten;
    @Nullable
    private BlockState bittenState;
    private long lastTargetSync;

    // Synced to clients
    @Nullable
    private BlockPos target;
    private MachinePower power = MachinePower.IDLE;

    ////////////
    // CLIENT //
    ////////////

    private float spin;
    private float previousSpin;
    private float spinSpeed;

    public GnawerTile(BlockPos pos, BlockState state)
    {
        super(GnawerContent.GNAWER_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, GnawerTile gnawer)
    {
        if (level instanceof ServerLevel serverLevel)
            gnawer.gnaw(serverLevel);
        else
            gnawer.animate();
    }

    public static boolean refusesToRun(Level level)
    {
        return level.dimension().equals(VoidDungeons.WORLD_KEY) || level.dimension().equals(VoidDaedalus.WORLD_KEY);
    }

    private void gnaw(ServerLevel level)
    {
        // A stake pulled while this Gnawer was unloaded never told it, so its corners are looked at here too
        if (pending != null && level.isLoaded(pending) && !level.getBlockState(pending).is(GnawerContent.GNAWING_STAKE))
            stakeRemoved(level, pending);
        for (var stake : stakes)
        {
            if (level.isLoaded(stake) && !level.getBlockState(stake).is(GnawerContent.GNAWING_STAKE))
            {
                finish(level, false);
                break;
            }
        }

        if (box == null || refusesToRun(level))
        {
            record(level, 0, 0, null);
            return;
        }

        // Past what it can't eat to the next block it can, a bounded number of positions a tick
        var volume = box.volume();
        var scanned = 0;
        BlockState state = null;
        BlockPos pos = null;
        while (cursor < volume && scanned < GnawerBalance.SCAN_PER_TICK)
        {
            pos = box.at(cursor);
            if (!level.isLoaded(pos))
            {
                record(level, 0, 0, null);
                return;
            }
            state = level.getBlockState(pos);
            if (InvasionContent.isWork(state))
            {
                choke(level, pos, state);
                record(level, 0, 0, null);
                return;
            }
            if (edible(level, pos, state))
                break;
            stopBiting(level);
            cursor++;
            scanned++;
            state = null;
        }

        if (cursor >= volume)
        {
            finish(level, true);
            record(level, 0, 0, null);
            return;
        }
        if (state == null)
        {
            setChanged();
            record(level, 0, 0, null);
            return;
        }

        // A new bite, or the block under it changed: protection is asked before anything is paid
        if (!pos.equals(bitten) || state != bittenState)
        {
            // Credit saved from a bite cut short by unloading is kept for this one
            if (bitten != null)
                stopBiting(level);
            if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, breaker(level), pos, state, null))
            {
                cursor++;
                setChanged();
                record(level, 0, 0, null);
                return;
            }
            bitten = pos.immutable();
            bittenState = state;
        }

        var erase = getBlockState().getValue(GnawerBlock.ERASE);
        var fluid = state.getBlock() instanceof LiquidBlock;
        var hardness = state.getDestroySpeed(level, pos);
        var ticks = GnawerBalance.biteTicks(hardness, fluid);
        // Each tick of the bite needs its share of the block's whole cost paid, and waits on void energy until it is, MAX_DRAW at most a tick
        var cost = GnawerBalance.cost(hardness, fluid, erase);
        var due = Math.ceilDiv(cost * (bite + 1), ticks);
        var want = Math.clamp(due - credit, 0, GnawerBalance.MAX_DRAW);
        var got = want <= 0 ? 0 : VoidEnergy.draw(level, worldPosition, want);
        credit += got;
        if (credit >= due)
            bite++;

        if (bite >= ticks)
        {
            stopBiting(level);
            cursor++;
            eat(level, pos, state, erase);
        }
        else if (!fluid)
            level.destroyBlockProgress(breakerId(), pos, bite * 10 / ticks);
        setChanged();
        record(level, want, got, pos);
    }

    /**
     * It reached what a breach grew and can't stomach it: it gags, spits up flesh, and gives up its box.
     */
    private void choke(ServerLevel level, BlockPos pos, BlockState state)
    {
        finish(level, false);
        choked = true;
        var mouth = Vec3.atCenterOf(worldPosition);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()),
                mouth.x, mouth.y + 0.6, mouth.z, 30, 0.25, 0.2, 0.25, 0.15);
        var at = Vec3.atCenterOf(pos);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 1F, 0.35F);
        level.playSound(null, worldPosition, SoundEvents.PLAYER_HURT_DROWN, SoundSource.BLOCKS, 1F, 0.5F);
        level.playSound(null, worldPosition, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 1F, 0.6F);
        setChanged();
        sync();
    }

    /**
     * Whether it choked on what a breach grew and waits for a new box.
     */
    public boolean isChoked()
    {
        return choked;
    }

    /**
     * Clears the cracks of a bite left unfinished, or finished.
     */
    private void stopBiting(ServerLevel level)
    {
        bite = 0;
        credit = 0;
        bittenState = null;
        if (bitten != null)
        {
            level.destroyBlockProgress(breakerId(), bitten, -1);
            bitten = null;
        }
    }

    /**
     * Names this Gnawer's cracks apart from every entity's, whose ids are positive.
     */
    private int breakerId()
    {
        return -1 - (worldPosition.hashCode() & 0x7FFFFFFF);
    }

    private boolean edible(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (state.isAir() || state.hasBlockEntity() || state.is(GnawerContent.GNAWING_STAKE) || pos.equals(worldPosition))
            return false;
        if (state.getBlock() instanceof LiquidBlock)
            return true;
        return state.getDestroySpeed(level, pos) >= 0;
    }

    /**
     * @return whether the block was eaten, false when protection refused it
     */
    private boolean eat(ServerLevel level, BlockPos pos, BlockState state, boolean erase)
    {
        var breaker = breaker(level);
        if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, breaker, pos, state, null))
            return false;

        if (!erase && !(state.getBlock() instanceof LiquidBlock))
        {
            var tool = tool();
            var harvested = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
            if (harvested)
            {
                for (var drop : Block.getDrops(state, level, pos, null, breaker, tool))
                    store(level, drop);
                state.spawnAfterBreak(level, pos, tool, false);
            }
        }
        else if (erase)
            feed(level, GnawerBalance.ERASE_ESSENCE);

        // A block breaks as a player's would, with its crumbs and sound, and a little dark ink
        if (!(state.getBlock() instanceof LiquidBlock))
            level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(state));
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        var center = Vec3.atCenterOf(pos);
        level.sendParticles(ParticleTypes.SQUID_INK, center.x, center.y, center.z, 1, 0.15, 0.15, 0.15, 0.01);
        return true;
    }

    private FakePlayer breaker(ServerLevel level)
    {
        if (owner == null)
            return FakePlayer.get(level);
        return FakePlayer.get(level, new GameProfile(owner, ownerName.isEmpty() ? "Gnawer" : ownerName));
    }

    /**
     * The lent pickaxe, whose tier and enchantments decide the drops without wearing it, or a plain diamond one. What its tier can't harvest is eaten for nothing.
     */
    private ItemStack tool()
    {
        return pickaxe.isEmpty() ? new ItemStack(Items.DIAMOND_PICKAXE) : pickaxe;
    }

    /**
     * Into the first container beside the Gnawer that takes it, the rest piled on top of it.
     */
    private void store(ServerLevel level, ItemStack stack)
    {
        if (stack.isEmpty())
            return;

        var left = stack.getCount();
        for (var direction : Direction.values())
        {
            if (left <= 0)
                break;
            var storage = ItemStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
            if (storage == null || !storage.supportsInsertion())
                continue;
            try (var transaction = Transaction.openOuter())
            {
                left -= (int) storage.insert(ItemVariant.of(stack), left, transaction);
                transaction.commit();
            }
        }
        if (left > 0)
            Block.popResource(level, worldPosition.above(), stack.copyWithCount(left));
    }

    /**
     * Suffering for an essence storage beside the Gnawer, kept in fractions until a whole point is ready. Lost when none has room.
     */
    private void feed(ServerLevel level, double amount)
    {
        essence += amount;
        var whole = (int) essence;
        if (whole <= 0)
            return;
        essence -= whole;
        for (var direction : Direction.values())
        {
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof IEssenceReceiver receiver
                    && receiver.receive(EssenceRegistry.SUFFERING, whole) > 0)
                return;
        }
    }

    private void record(ServerLevel level, long wanted, long got, @Nullable BlockPos eaten)
    {
        var changed = meter.record(wanted, got);
        var newPower = meter.state();
        var newTarget = eaten != null ? eaten : (box == null || newPower == MachinePower.UNPOWERED ? null : target);
        var targetDue = level.getGameTime() - lastTargetSync >= TARGET_SYNC_TICKS;

        if (changed || newPower != power || (newTarget == null) != (target == null) || (targetDue && newTarget != null && !newTarget.equals(target)))
        {
            power = newPower;
            target = newTarget == null ? null : newTarget.immutable();
            lastTargetSync = level.getGameTime();
            setChanged();
            sync();
        }
    }

    private void finish(ServerLevel level, boolean done)
    {
        // Forgotten before they're taken up, so taking them up doesn't tell this Gnawer again
        stopBiting(level);
        var taken = List.copyOf(stakes);
        stakes.clear();
        box = null;
        for (var stake : taken)
        {
            if (level.isLoaded(stake) && level.getBlockState(stake).is(GnawerContent.GNAWING_STAKE))
            {
                level.setBlock(stake, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                store(level, new ItemStack(GnawerContent.GNAWING_STAKE));
            }
        }
        cursor = 0;
        finished = done;
        target = null;
        if (done)
            level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
        setChanged();
        sync();
    }

    /**
     * Takes a stake as the first corner of its next box.
     */
    public void stakeFirst(BlockPos stake)
    {
        pending = stake.immutable();
        setChanged();
        sync();
    }

    /**
     * Closes the box between the pending stake and a second one. It is eaten as the player who placed the second, so protection is asked about them.
     */
    public void link(BlockPos second, Player marker)
    {
        if (box != null || pending == null)
            return;
        owner = marker.getUUID();
        ownerName = marker.getGameProfile().name();
        box = GnawerBox.of(pending, second);
        stakes.clear();
        stakes.add(pending);
        stakes.add(second.immutable());
        pending = null;
        cursor = 0;
        finished = false;
        choked = false;
        setChanged();
        sync();
    }

    /**
     * A stake of this Gnawer is gone: a pending one is forgotten, and one of its box drops the box unfinished, giving the other back.
     */
    public void stakeRemoved(ServerLevel level, BlockPos stake)
    {
        if (stake.equals(pending))
        {
            pending = null;
            setChanged();
            sync();
        }
        else if (stakes.contains(stake))
            finish(level, false);
    }

    public boolean owns(BlockPos stake)
    {
        return stake.equals(pending) || stakes.contains(stake);
    }

    /**
     * The Gnawers in loaded chunks within a distance of a position on every axis, nearest first.
     */
    public static List<GnawerTile> near(ServerLevel level, BlockPos center, int radius)
    {
        var found = new ArrayList<GnawerTile>();
        for (var cx = (center.getX() - radius) >> 4; cx <= (center.getX() + radius) >> 4; cx++)
        {
            for (var cz = (center.getZ() - radius) >> 4; cz <= (center.getZ() + radius) >> 4; cz++)
            {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (entity instanceof GnawerTile gnawer && !gnawer.isRemoved() && chebyshev(center, gnawer.getBlockPos()) <= radius)
                        found.add(gnawer);
                }
            }
        }
        found.sort(java.util.Comparator.comparingDouble(gnawer -> gnawer.getBlockPos().distSqr(center)));
        return found;
    }

    private static int chebyshev(BlockPos a, BlockPos b)
    {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ())));
    }

    public void setOwner(UUID owner, String name)
    {
        this.owner = owner;
        this.ownerName = name;
        setChanged();
    }

    /**
     * Lends a pickaxe, and gives back the one it held.
     */
    public ItemStack swapPickaxe(ItemStack offered)
    {
        var held = pickaxe;
        pickaxe = offered;
        setChanged();
        return held;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !pickaxe.isEmpty())
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, pickaxe);
    }

    /**
     * Broken or unloaded, it leaves no crack behind on the block it was biting.
     */
    @Override
    public void setRemoved()
    {
        if (level instanceof ServerLevel serverLevel)
            stopBiting(serverLevel);
        super.setRemoved();
    }

    private void animate()
    {
        var eating = target != null && power != MachinePower.UNPOWERED;
        spinSpeed += ((eating ? 1 : 0) - spinSpeed) * 0.1F;
        previousSpin = spin;
        spin += spinSpeed * 0.15F;
    }

    public float spin(float partialTicks)
    {
        return previousSpin + (spin - previousSpin) * partialTicks;
    }

    @Nullable
    public GnawerBox box()
    {
        return box;
    }

    @Nullable
    public BlockPos pending()
    {
        return pending;
    }

    @Nullable
    public BlockPos target()
    {
        return target;
    }

    public MachinePower power()
    {
        return power;
    }

    public boolean isFinished()
    {
        return finished;
    }

    public ItemStack pickaxe()
    {
        return pickaxe;
    }

    /**
     * How much of the box is behind it, from 0 to 1.
     */
    public float progress()
    {
        return box == null ? (finished ? 1 : 0) : (float) cursor / box.volume();
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        box = nbt.read("box", GnawerBox.CODEC).orElse(null);
        pending = nbt.read("pending", BlockPos.CODEC).orElse(null);
        stakes.clear();
        nbt.read("stakes", BlockPos.CODEC.listOf()).ifPresent(stakes::addAll);
        cursor = Math.max(0, nbt.getLongOr("cursor", 0));
        if (box != null && cursor > box.volume())
            cursor = box.volume();
        finished = nbt.getBooleanOr("finished", false);
        choked = nbt.getBooleanOr("choked", false);
        credit = Math.max(0, nbt.getLongOr("credit", 0));
        essence = Math.clamp(nbt.getDoubleOr("essence", 0), 0, 1);
        pickaxe = nbt.read("pickaxe", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        owner = nbt.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = nbt.getStringOr("ownerName", "");

        target = nbt.read("target", BlockPos.CODEC).orElse(null);
        power = MachinePower.byOrdinal(nbt.getIntOr("power", 0));
        meter.restore(power);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        if (box != null)
            nbt.store("box", GnawerBox.CODEC, box);
        if (pending != null)
            nbt.store("pending", BlockPos.CODEC, pending);
        nbt.store("stakes", BlockPos.CODEC.listOf(), List.copyOf(stakes));
        nbt.putLong("cursor", cursor);
        nbt.putBoolean("finished", finished);
        nbt.putBoolean("choked", choked);
        nbt.putLong("credit", credit);
        nbt.putDouble("essence", essence);
        if (!pickaxe.isEmpty())
            nbt.store("pickaxe", ItemStack.OPTIONAL_CODEC, pickaxe);
        if (owner != null)
            nbt.store("owner", UUIDUtil.CODEC, owner);
        nbt.putString("ownerName", ownerName);

        if (target != null)
            nbt.store("target", BlockPos.CODEC, target);
        nbt.putInt("power", power.ordinal());
    }
}
