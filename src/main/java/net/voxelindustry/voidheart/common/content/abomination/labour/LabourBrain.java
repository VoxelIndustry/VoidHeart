package net.voxelindustry.voidheart.common.content.abomination.labour;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourPlan.Chore;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * A labourer's work around its chime: it looks over its ring now and then, chooses a chore by {@link LabourPlan}, walks to it and does it. What it carries
 * and the stumps of the trees it felled are saved with it, so they survive a jar; what it gave up on is forgotten.
 */
public final class LabourBrain
{
    private static final int    REPATH_TICKS  = 10;
    private static final int    SWING_TICKS   = 8;
    private static final int    MAX_STUMPS    = 32;
    private static final int    TREES_PER_LOOK = 4;
    private static final double PICK_UP_REACH = 1.6;

    /** Where a tree it felled stood, and the sapling that belongs there. */
    public record Stump(BlockPos pos, Item sapling)
    {
        public static final Codec<Stump> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Stump::pos),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("sapling").forGetter(Stump::sapling)
        ).apply(instance, Stump::new));
    }

    /** A piece of work found in its ring. */
    private record Work(Chore chore, BlockPos pos, @Nullable ItemEntity item, @Nullable Predicate<ItemStack> want, int amount,
                        TreeFelling.@Nullable Tree tree)
    {
    }

    private final Abomination      body;
    private       SimpleContainer  load;
    private final List<Stump>      stumps  = new ArrayList<>();
    private final Map<BlockPos, Long> shunned = new HashMap<>();
    private       long             depotRefusedUntil;
    private       boolean          overflowed;

    private @Nullable Work         job;
    private       Chore            chore   = Chore.IDLE;
    private       int              jobTicks;
    private       int              workTicks;
    private       int              repath;
    private       long             nextLook;

    public LabourBrain(Abomination body, int slots)
    {
        this.body = body;
        load = new SimpleContainer(slots);
    }

    public SimpleContainer load()
    {
        return load;
    }

    /** Gives it room for this many stacks, keeping what it carries; what no longer fits is returned. */
    public List<ItemStack> resize(int slots)
    {
        if (slots == load.getContainerSize())
            return List.of();
        var old = load;
        load = new SimpleContainer(slots);
        var spilled = new ArrayList<ItemStack>();
        for (var stack : old.getItems())
        {
            var left = Load.add(load, stack.copy());
            if (!left.isEmpty())
                spilled.add(left);
        }
        return spilled;
    }

    public boolean working()
    {
        return job != null || chore == Chore.DEPOSIT;
    }

    // Choosing --------------------------------------------------------------------------------------------------------

    /** Looks over its ring and takes a chore, when it is time to look; whether it has one. */
    public boolean choose(ServerLevel level)
    {
        if (working())
            return true;
        var chime = body.chime();
        var home = body.home();
        if (chime == null || home == null || level.getGameTime() < nextLook)
            return false;
        shunned.values().removeIf(until -> until <= level.getGameTime());

        var depot = Depot.around(level, chime);
        boolean hasDepot = depot.exists() && level.getGameTime() >= depotRefusedUntil;
        boolean arms = body.design().has(AbominationPart.ARMS);
        var works = survey(level, chime, home, depot, hasDepot, arms);
        var offers = new ArrayList<LabourPlan.Offer>();
        for (int id = 0; id < works.size(); id++)
            offers.add(offer(works.get(id), id, depot));
        var choice = LabourPlan.choose(new LabourPlan.Situation(!load.isEmpty(), overflowed || Load.brimming(load), hasDepot, arms, offers));

        chore = choice.chore();
        job = choice.id() >= 0 ? works.get(choice.id()) : null;
        jobTicks = 0;
        workTicks = 0;
        repath = 0;
        if (chore == Chore.IDLE)
        {
            nextLook = level.getGameTime() + AbominationBalance.SURVEY_INTERVAL;
            return false;
        }
        return true;
    }

    private LabourPlan.Offer offer(Work work, int id, Depot depot)
    {
        double distance = body.position().distanceTo(Vec3.atCenterOf(work.pos()));
        return switch (work.chore())
        {
            case FEED, PLANT -> new LabourPlan.Offer(work.chore(), id, distance, Load.has(load, work.want()), depot.has(work.want()), true);
            case COLLECT -> new LabourPlan.Offer(work.chore(), id, distance, false, false,
                    Load.fits(load, Furnaces.output(body.level().getBlockEntity(work.pos()))));
            case PICK_UP -> new LabourPlan.Offer(work.chore(), id, distance, false, false, Load.fits(load, work.item().getItem()));
            default -> LabourPlan.Offer.of(work.chore(), id, distance);
        };
    }

    private List<Work> survey(ServerLevel level, BlockPos chime, Vec3 home, Depot depot, boolean hasDepot, boolean arms)
    {
        var works = new ArrayList<Work>();
        double ring = body.ring();
        int reach = (int) Math.ceil(ring);
        var trees = new ArrayList<BlockPos>();
        var pos = new BlockPos.MutableBlockPos();
        if (arms)
            for (int dx = -reach; dx <= reach; dx++)
                for (int dz = -reach; dz <= reach; dz++)
                {
                    double x = Math.floor(home.x) + dx + 0.5 - home.x;
                    double z = Math.floor(home.z) + dz + 0.5 - home.z;
                    if (x * x + z * z > ring * ring)
                        continue;
                    for (int dy = -AbominationBalance.WORK_BELOW; dy <= AbominationBalance.WORK_ABOVE; dy++)
                    {
                        pos.set(Math.floor(home.x) + dx, chime.getY() + dy, Math.floor(home.z) + dz);
                        if (shunned.containsKey(pos))
                            continue;
                        var state = level.getBlockState(pos);
                        if (state.isAir())
                            continue;
                        if (state.hasBlockEntity() && hasDepot)
                            furnace(level, pos.immutable(), works);
                        else if (state.is(BlockTags.LOGS) && level.getBlockState(pos.below()).is(BlockTags.SUBSTRATE_OVERWORLD))
                            trees.add(pos.immutable());
                        else if (Harvests.ripe(level, pos, state))
                            works.add(new Work(Chore.REAP, pos.immutable(), null, null, 0, null));
                    }
                }

        trees.sort(Comparator.comparingDouble(base -> base.distToCenterSqr(body.position())));
        int looked = 0;
        var trunks = new java.util.HashSet<BlockPos>();
        for (var base : trees)
        {
            if (looked >= TREES_PER_LOOK)
                break;
            if (trunks.contains(base))
                continue;
            looked++;
            var tree = TreeFelling.find(ground(level), base);
            if (tree == null)
                shun(level, base);
            else
            {
                trunks.addAll(tree.stumps());
                works.add(new Work(Chore.FELL, base, null, null, 0, tree));
            }
        }

        if (arms)
        {
            stumps.removeIf(stump -> !plantable(level, stump));
            for (var stump : stumps)
                if (!shunned.containsKey(stump.pos()))
                {
                    int wanting = (int) stumps.stream().filter(other -> other.sapling() == stump.sapling()).count();
                    works.add(new Work(Chore.PLANT, stump.pos(), null, stack -> stack.is(stump.sapling()), wanting, null));
                }
        }

        if (hasDepot)
        {
            var box = new AABB(home, home).inflate(ring, AbominationBalance.WORK_ABOVE, ring);
            for (var item : level.getEntitiesOfClass(ItemEntity.class, box))
                if (item.isAlive() && !item.hasPickUpDelay() && horizontal(item.position(), home) <= ring * ring
                    && !shunned.containsKey(item.blockPosition()))
                    works.add(new Work(Chore.PICK_UP, item.blockPosition(), item, null, 0, null));
        }
        return works;
    }

    private void furnace(ServerLevel level, BlockPos pos, List<Work> works)
    {
        var entity = level.getBlockEntity(pos);
        if (!Furnaces.tended(entity))
            return;
        var needs = Furnaces.needs(entity);
        if (needs.output())
            works.add(new Work(Chore.COLLECT, pos, null, null, 0, null));
        if (needs.input() != null)
            works.add(new Work(Chore.FEED, pos, null, needs.input(), Furnaces.wanted(entity, false), null));
        if (needs.fuel() != null)
            works.add(new Work(Chore.FEED, pos, null, needs.fuel(), Furnaces.wanted(entity, true), null));
    }

    private static double horizontal(Vec3 a, Vec3 b)
    {
        double x = a.x - b.x;
        double z = a.z - b.z;
        return x * x + z * z;
    }

    private static TreeFelling.Ground ground(ServerLevel level)
    {
        return new TreeFelling.Ground()
        {
            @Override
            public boolean log(BlockPos pos)
            {
                return level.getBlockState(pos).is(BlockTags.LOGS);
            }

            @Override
            public boolean grownLeaves(BlockPos pos)
            {
                var state = level.getBlockState(pos);
                return state.getBlock() instanceof LeavesBlock && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT);
            }

            @Override
            public boolean soil(BlockPos pos)
            {
                return level.getBlockState(pos).is(BlockTags.SUBSTRATE_OVERWORLD);
            }

            @Override
            public boolean rests(BlockPos pos)
            {
                var below = level.getBlockState(pos.below());
                return !below.isAir() && !below.is(BlockTags.LOGS) && !below.is(BlockTags.LEAVES) && !below.canBeReplaced();
            }
        };
    }

    // Working ---------------------------------------------------------------------------------------------------------

    /** Walks to its chore and does it once in reach. */
    public void tick(ServerLevel level)
    {
        if (!working())
            return;
        var chime = body.chime();
        if (chime == null)
        {
            stop(level);
            return;
        }
        var at = chore == Chore.DEPOSIT || chore == Chore.FETCH ? chime : job.pos();
        if (job != null && job.item() != null)
        {
            if (!job.item().isAlive())
            {
                finish();
                return;
            }
            at = job.item().blockPosition();
        }

        if (!inReach(at))
        {
            // Patience runs out only on the way, never while it works
            if (++jobTicks > AbominationBalance.JOB_PATIENCE)
            {
                if (chore == Chore.DEPOSIT || chore == Chore.FETCH)
                    depotRefusedUntil = level.getGameTime() + AbominationBalance.SHUN_TICKS;
                else
                    shun(level, at);
                stop(level);
                return;
            }
            if (--repath <= 0)
            {
                repath = REPATH_TICKS;
                if (job != null && job.item() != null)
                    body.getNavigation().moveTo(job.item(), 1);
                else
                    body.getNavigation().moveTo(body.getNavigation().createPath(at, 1), 1);
            }
            return;
        }
        body.getNavigation().stop();
        body.getLookControl().setLookAt(Vec3.atCenterOf(at));
        work(level, chime, at);
    }

    private boolean inReach(BlockPos at)
    {
        var center = Vec3.atCenterOf(at);
        double reach = (job != null && job.item() != null ? PICK_UP_REACH : AbominationBalance.WORK_REACH) + body.getBbWidth() / 2;
        if (chore == Chore.DEPOSIT || chore == Chore.FETCH)
            reach += 1;
        return body.position().distanceTo(center) <= reach || body.getEyePosition().distanceTo(center) <= reach;
    }

    private void work(ServerLevel level, BlockPos chime, BlockPos at)
    {
        switch (chore)
        {
            case DEPOSIT ->
            {
                var depot = Depot.around(level, chime);
                swing();
                if (!depot.empty(load))
                    depotRefusedUntil = level.getGameTime() + AbominationBalance.SHUN_TICKS;
                else
                    level.playSound(null, chime, SoundEvents.BUNDLE_INSERT, SoundSource.NEUTRAL, 0.7F, 0.9F + body.getRandom().nextFloat() * 0.2F);
                overflowed = !load.isEmpty();
                finish();
            }
            case FETCH ->
            {
                var depot = Depot.around(level, chime);
                swing();
                depot.empty(load);
                overflowed = false;
                var taken = depot.extract(job.want(), Math.max(1, job.amount()));
                if (taken.isEmpty())
                    shun(level, job.pos());
                else
                {
                    var left = Load.add(load, taken);
                    if (!left.isEmpty())
                        depot.insert(left);
                }
                finish();
            }
            case COLLECT ->
            {
                var entity = level.getBlockEntity(at);
                swing();
                if (entity == null || !Furnaces.collect(entity, load))
                    shun(level, at);
                finish();
            }
            case FEED ->
            {
                var entity = level.getBlockEntity(at);
                swing();
                if (entity == null || !Furnaces.feed(entity, load))
                    shun(level, at);
                finish();
            }
            case REAP ->
            {
                if (workTicks++ % SWING_TICKS == 0)
                    swing();
                if (workTicks < AbominationBalance.REAP_TICKS)
                    return;
                var state = level.getBlockState(at);
                if (Harvests.ripe(level, at, state))
                    gather(level, at, Harvests.reap(level, at, state, body));
                finish();
            }
            case FELL -> fell(level, at);
            case PLANT ->
            {
                swing();
                var stump = stumps.stream().filter(each -> each.pos().equals(at)).findFirst().orElse(null);
                if (stump != null && plantable(level, stump))
                {
                    var sapling = Load.takeOne(load, stack -> stack.is(stump.sapling()));
                    if (!sapling.isEmpty() && sapling.getItem() instanceof BlockItem item)
                    {
                        var state = item.getBlock().defaultBlockState();
                        level.setBlock(at, state, Block.UPDATE_ALL);
                        level.playSound(null, at, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 0.8F);
                        stumps.remove(stump);
                    }
                }
                finish();
            }
            case PICK_UP ->
            {
                var item = job.item();
                if (item != null && item.isAlive() && !item.hasPickUpDelay())
                {
                    var stack = item.getItem();
                    var left = Load.add(load, stack.copy());
                    if (left.getCount() != stack.getCount())
                    {
                        body.take(item, stack.getCount() - left.getCount());
                        if (left.isEmpty())
                            item.discard();
                        else
                            item.setItem(left);
                        level.playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.2F, 0.8F + body.getRandom().nextFloat() * 0.4F);
                    }
                }
                finish();
            }
            default -> finish();
        }
    }

    private void fell(ServerLevel level, BlockPos base)
    {
        var tree = job.tree();
        int ticks = TreeFelling.chopTicks(tree.size());
        if (workTicks++ % SWING_TICKS == 0)
        {
            swing();
            var state = level.getBlockState(base);
            level.playSound(null, base, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.6F, 0.7F + body.getRandom().nextFloat() * 0.2F);
            level.destroyBlockProgress(body.getId(), base, Math.min(9, workTicks * 10 / ticks));
        }
        if (workTicks < ticks)
            return;
        level.destroyBlockProgress(body.getId(), base, -1);

        // The tree may have changed while it chopped: felled only if it is still one
        var standing = TreeFelling.find(ground(level), base);
        if (standing == null)
        {
            shun(level, base);
            finish();
            return;
        }
        var drops = new ArrayList<ItemStack>();
        var sapling = saplingFor(level.getBlockState(base));
        for (var log : standing.logs())
        {
            var state = level.getBlockState(log);
            drops.addAll(Block.getDrops(state, level, log, level.getBlockEntity(log), body, ItemStack.EMPTY));
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, log, Block.getId(state));
            level.removeBlock(log, false);
        }
        if (sapling != null)
            for (var stump : standing.stumps())
                if (stumps.size() < MAX_STUMPS)
                    stumps.add(new Stump(stump, sapling));
        gather(level, base, drops);
        finish();
    }

    /** The sapling that grows the tree of this log: its name with the log's family, or none for a log no sapling grows. */
    static @Nullable Item saplingFor(BlockState log)
    {
        var id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        var path = id.getPath();
        String family = path.endsWith("_log") ? path.substring(0, path.length() - 4) : path.endsWith("_wood") ? path.substring(0, path.length() - 5) : null;
        if (family == null)
            return null;
        var name = family.equals("mangrove") ? "mangrove_propagule" : family + "_sapling";
        return BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), name)).orElse(null);
    }

    private boolean plantable(ServerLevel level, Stump stump)
    {
        if (!level.isLoaded(stump.pos()))
            return true;
        return level.getBlockState(stump.pos()).isAir() && level.getBlockState(stump.pos().below()).is(BlockTags.SUBSTRATE_OVERWORLD);
    }

    /** Takes what it gathered: into its load with a depot, what does not fit left where it fell; without one, all of it left there. */
    private void gather(ServerLevel level, BlockPos at, List<ItemStack> drops)
    {
        boolean carry = Depot.around(level, body.chime()).exists();
        for (var stack : drops)
        {
            var left = carry ? Load.add(load, stack) : stack;
            if (left.isEmpty())
                continue;
            overflowed |= carry;
            Block.popResource(level, at, left);
        }
    }

    private void swing()
    {
        body.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
    }

    private void shun(ServerLevel level, BlockPos pos)
    {
        shunned.put(pos.immutable(), level.getGameTime() + AbominationBalance.SHUN_TICKS);
    }

    private void finish()
    {
        job = null;
        chore = Chore.IDLE;
        nextLook = 0;
    }

    /** Leaves its chore, as when something strikes it or it is jarred. */
    public void stop(ServerLevel level)
    {
        if (chore == Chore.FELL && job != null)
            level.destroyBlockProgress(body.getId(), job.pos(), -1);
        body.getNavigation().stop();
        finish();
    }

    /** Forgets its stumps, before it is let out somewhere else. */
    public void forget()
    {
        stumps.clear();
        shunned.clear();
        depotRefusedUntil = 0;
    }

    // Saving ----------------------------------------------------------------------------------------------------------

    public void save(ValueOutput output)
    {
        load.storeAsItemList(output.list("Load", ItemStack.CODEC));
        var list = output.list("Stumps", Stump.CODEC);
        stumps.forEach(list::add);
    }

    public void read(ValueInput input)
    {
        input.list("Load", ItemStack.CODEC).ifPresent(load::fromItemList);
        stumps.clear();
        input.list("Stumps", Stump.CODEC).ifPresent(list -> list.forEach(stumps::add));
    }
}
