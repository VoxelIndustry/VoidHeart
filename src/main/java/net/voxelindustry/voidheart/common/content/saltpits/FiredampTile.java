package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * A pocket of firedamp hanging in a low hollow of the Salt Pits, held by the seep in its floor. The gas is unseen but for a shimmer near the floor and the
 * blue of the lamps near it. A spark in it, from flint and steel, a fire charge, a burning creature, a torch placed or held, a fire aspect hit, an explosion or void fire, lights it,
 * and a wall of flame rolls through the pocket by {@link FiredampWave}, setting alight whatever it passes. Then the pocket is spent for good.
 */
public class FiredampTile extends TileBase
{
    public static final int BURN_SECONDS = 4;
    public static final float DAMAGE = 3;
    public static final long UNLIT = -1;
    /** How far from the pocket its lamps burn blue, and turn back once it is spent. */
    public static final int LAMP_REACH = 3;

    private static final int CHECK_INTERVAL = 4;
    private static final double LINE_STEP = 0.5;

    /** The lamp the Salt Pits hang everywhere, which burns blue near firedamp. */
    public static final net.minecraft.world.level.block.Block PLAIN_LAMP = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
            net.minecraft.resources.Identifier.withDefaultNamespace("waxed_exposed_copper_lantern"));

    private static final Set<FiredampTile> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    /** Cells of the pocket, relative to the seep, as x, y, z. */
    private List<int[]> cells = List.of();
    private long litAt = UNLIT;
    private int origin = -1;
    private boolean spent;

    private int[] distances;
    private Map<Long, Integer> index;
    private AABB bounds;
    private List<BlockPos> placed;
    private final Set<UUID> struck = new HashSet<>();
    /** On the client, its own game time when it first saw the gas lit, since its clock can trail the server's. */
    private long litSeen = UNLIT;

    public FiredampTile(BlockPos pos, BlockState state)
    {
        super(SaltPitsContent.FIREDAMP_TILE, pos, state);
    }

    /**
     * Set as the dungeon is written: the air cells the gas fills.
     */
    public void hold(List<BlockPos> pocket)
    {
        var relative = new ArrayList<int[]>(pocket.size());
        for (var cell : pocket)
            relative.add(new int[] { cell.getX() - getBlockPos().getX(), cell.getY() - getBlockPos().getY(), cell.getZ() - getBlockPos().getZ() });
        cells = relative;
        resetCache();
        setChanged();
    }

    public List<BlockPos> cells()
    {
        if (placed == null)
        {
            var out = new ArrayList<BlockPos>(cells.size());
            for (int[] cell : cells)
                out.add(getBlockPos().offset(cell[0], cell[1], cell[2]));
            placed = List.copyOf(out);
        }
        return placed;
    }

    public boolean isLit()
    {
        return litAt != UNLIT && !spent;
    }

    public boolean isSpent()
    {
        return spent;
    }

    public boolean isIdle()
    {
        return litAt == UNLIT && !spent && !cells.isEmpty();
    }

    private void resetCache()
    {
        distances = null;
        index = null;
        bounds = null;
        placed = null;
    }

    private Map<Long, Integer> index()
    {
        if (index == null)
        {
            index = new HashMap<>();
            for (int i = 0; i < cells.size(); i++)
            {
                int[] cell = cells.get(i);
                index.put(getBlockPos().offset(cell[0], cell[1], cell[2]).asLong(), i);
            }
        }
        return index;
    }

    private int[] distances()
    {
        if (distances == null)
            distances = FiredampWave.distances(cells, origin);
        return distances;
    }

    public AABB bounds()
    {
        if (bounds == null)
        {
            var pos = getBlockPos();
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (int[] cell : cells)
            {
                minX = Math.min(minX, cell[0]);
                minY = Math.min(minY, cell[1]);
                minZ = Math.min(minZ, cell[2]);
                maxX = Math.max(maxX, cell[0] + 1);
                maxY = Math.max(maxY, cell[1] + 1);
                maxZ = Math.max(maxZ, cell[2] + 1);
            }
            bounds = cells.isEmpty() ? new AABB(pos) : new AABB(minX, minY, minZ, maxX, maxY, maxZ).move(pos.getX(), pos.getY(), pos.getZ());
        }
        return bounds;
    }

    /** Whether a cell of the pocket is burning, given ticks since it was lit. */
    public boolean burning(int cell, double ticks)
    {
        return origin >= 0 && FiredampWave.burning(distances()[cell], ticks);
    }

    public int distanceOf(int cell)
    {
        return origin < 0 ? FiredampWave.UNREACHED : distances()[cell];
    }

    public int indexAt(BlockPos pos)
    {
        var found = index().get(pos.asLong());
        return found == null ? -1 : found;
    }

    void tickServer(ServerLevel level)
    {
        LOADED.add(this);
        if (spent || cells.isEmpty())
            return;
        long now = level.getGameTime();
        if (litAt == UNLIT)
        {
            if ((now + getBlockPos().asLong()) % CHECK_INTERVAL == 0)
                lookForSpark(level);
            return;
        }

        double ticks = now - litAt;
        burnThrough(level, ticks);
        if (FiredampWave.burntOut(distances(), ticks))
            burnOut(level);
    }

    private void lookForSpark(ServerLevel level)
    {
        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < cells.size(); i++)
        {
            int[] cell = cells.get(i);
            cursor.setWithOffset(getBlockPos(), cell[0], cell[1], cell[2]);
            if (sparks(level.getBlockState(cursor), level.getFluidState(cursor)))
            {
                ignite(level, i);
                return;
            }
        }
        for (var entity : level.getEntitiesOfClass(Entity.class, bounds(), FiredampTile::sparks))
        {
            int cell = cellOf(entity);
            if (cell >= 0)
            {
                ignite(level, cell);
                return;
            }
        }
    }

    /** Open flame lights it, a torch included, though not a lamp. */
    private static boolean sparks(BlockState state, FluidState fluid)
    {
        if (state.is(BlockTags.FIRE) || fluid.is(FluidTags.LAVA))
            return true;
        if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)
            || state.is(Blocks.COPPER_TORCH) || state.is(Blocks.COPPER_WALL_TORCH))
            return true;
        return state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT);
    }

    /** A burning creature lights it, though never a Penitent, whose lamp is a lamp and whose own burning was ruled no spark, and so does one holding a torch. */
    private static boolean sparks(Entity entity)
    {
        if (entity instanceof Fireball)
            return true;
        if (entity instanceof Penitent || entity.isSpectator() || !entity.isAlive())
            return false;
        return entity.isOnFire() || entity instanceof LivingEntity living && (heldTorch(living.getMainHandItem()) || heldTorch(living.getOffhandItem()));
    }

    private static boolean heldTorch(net.minecraft.world.item.ItemStack stack)
    {
        return stack.is(net.minecraft.world.item.Items.TORCH) || stack.is(net.minecraft.world.item.Items.SOUL_TORCH) || stack.is(net.minecraft.world.item.Items.COPPER_TORCH);
    }

    /** The pockets loaded in this level whose middle lies within reach of a point, whatever state their gas is in. */
    public static List<FiredampTile> near(Level level, Vec3 at, double reach)
    {
        var found = new ArrayList<FiredampTile>();
        for (var tile : LOADED)
        {
            if (tile.getLevel() == level && !tile.isRemoved() && !tile.cells.isEmpty() && tile.bounds().getCenter().distanceToSqr(at) <= reach * reach)
                found.add(tile);
        }
        return found;
    }

    private int cellOf(Entity entity)
    {
        var feet = indexAt(entity.blockPosition());
        if (feet >= 0)
            return feet;
        return indexAt(BlockPos.containing(entity.getEyePosition()));
    }

    void ignite(ServerLevel level, int cell)
    {
        if (litAt != UNLIT || spent)
            return;
        litAt = level.getGameTime();
        origin = cell;
        distances = null;
        int[] at = cells.get(cell);
        var pos = getBlockPos().offset(at[0], at[1], at[2]);
        level.playSound(null, pos, VoidHeartSounds.FIREDAMP_IGNITE, SoundSource.BLOCKS, 2, 0.9F + level.getRandom().nextFloat() * 0.2F);
        level.playSound(null, bounds().getCenter().x, bounds().getCenter().y, bounds().getCenter().z, VoidHeartSounds.FIREDAMP_ROAR, SoundSource.BLOCKS, 2.5F, 1);
        setChanged();
        sync();
    }

    private void burnThrough(ServerLevel level, double ticks)
    {
        DamageSource source = null;
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, bounds().inflate(0.3), entity -> entity.isAlive() && !entity.isSpectator()))
        {
            if (struck.contains(entity.getUUID()))
                continue;
            int cell = cellOf(entity);
            if (cell < 0 || !burning(cell, ticks))
                continue;
            struck.add(entity.getUUID());
            if (source == null)
                source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SaltPitsContent.FIREDAMP_DAMAGE));
            entity.igniteForSeconds(BURN_SECONDS);
            entity.hurtServer(level, source, DAMAGE);
        }
    }

    private void burnOut(ServerLevel level)
    {
        spent = true;
        struck.clear();
        quenchLamps(level);
        setChanged();
        sync();
    }

    /**
     * The lamps near a spent pocket burn as plain lamps again, the same reach the dungeon gave them, unless another pocket still full of gas lies as
     * near them.
     */
    private void quenchLamps(ServerLevel level)
    {
        var b = bounds();
        var from = BlockPos.containing(b.minX - LAMP_REACH, b.minY - LAMP_REACH, b.minZ - LAMP_REACH);
        var to = BlockPos.containing(b.maxX - 1 + LAMP_REACH, b.maxY - 1 + LAMP_REACH, b.maxZ - 1 + LAMP_REACH);
        var others = new ArrayList<FiredampTile>();
        for (var tile : LOADED)
        {
            if (tile != this && tile.getLevel() == level && tile.isIdle() && !tile.isRemoved())
                others.add(tile);
        }
        for (var pos : BlockPos.betweenClosed(from, to))
        {
            var state = level.getBlockState(pos);
            if (!state.is(Blocks.SOUL_LANTERN) || others.stream().anyMatch(other -> other.inLampReach(pos)))
                continue;
            level.setBlock(pos, PLAIN_LAMP.defaultBlockState()
                    .setValue(LanternBlock.HANGING, state.getValue(LanternBlock.HANGING))
                    .setValue(LanternBlock.WATERLOGGED, state.getValue(LanternBlock.WATERLOGGED)), Block.UPDATE_ALL);
        }
    }

    private boolean inLampReach(BlockPos pos)
    {
        var b = bounds();
        return pos.getX() >= b.minX - LAMP_REACH && pos.getX() < b.maxX + LAMP_REACH
               && pos.getY() >= b.minY - LAMP_REACH && pos.getY() < b.maxY + LAMP_REACH
               && pos.getZ() >= b.minZ - LAMP_REACH && pos.getZ() < b.maxZ + LAMP_REACH;
    }

    void tickClient(Level level)
    {
        if (cells.isEmpty())
            return;
        if (litAt == UNLIT || spent)
        {
            litSeen = UNLIT;
            if (!spent)
                SaltPitsEffects.firedampIdle(level, this);
            return;
        }
        long now = level.getGameTime();
        if (litSeen == UNLIT)
            litSeen = now;
        // From when it was seen lit, so a trailing clock still shows the start; from when it was lit, for a client arriving after the front set out
        SaltPitsEffects.firedampBurning(level, this, Math.max(now - litSeen, now - litAt));
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        LOADED.remove(this);
    }

    /**
     * An explosion lights any pocket it reaches.
     */
    public static void explosionAt(ServerLevel level, Vec3 center, float radius)
    {
        for (var tile : List.copyOf(LOADED))
        {
            if (tile.getLevel() != level || !tile.isIdle() || tile.isRemoved())
                continue;
            if (!tile.bounds().inflate(radius).contains(center))
                continue;
            int cell = FiredampWave.nearest(tile.cells, center.x - tile.getBlockPos().getX(), center.y - tile.getBlockPos().getY(), center.z - tile.getBlockPos().getZ());
            tile.ignite(level, cell);
        }
    }

    /**
     * Void fire lights any pocket its line passes through.
     */
    public static void lineThrough(ServerLevel level, Vec3 from, Vec3 to)
    {
        var line = new AABB(from, to);
        double length = from.distanceTo(to);
        for (var tile : List.copyOf(LOADED))
        {
            if (tile.getLevel() != level || !tile.isIdle() || tile.isRemoved() || !tile.bounds().intersects(line))
                continue;
            for (double along = 0; along <= length; along += LINE_STEP)
            {
                int cell = tile.indexAt(BlockPos.containing(from.lerp(to, along / Math.max(length, 1e-6))));
                if (cell >= 0)
                {
                    tile.ignite(level, cell);
                    break;
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        var packed = input.getIntArray("cells").orElse(new int[0]);
        var read = new ArrayList<int[]>(packed.length / 3);
        for (int i = 0; i + 2 < packed.length; i += 3)
            read.add(new int[] { packed[i], packed[i + 1], packed[i + 2] });
        cells = read;
        litAt = input.getLongOr("lit", UNLIT);
        origin = input.getIntOr("origin", -1);
        spent = input.getBooleanOr("spent", false);
        struck.clear();
        input.read("struck", UUIDUtil.CODEC.listOf()).ifPresent(struck::addAll);
        resetCache();
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        var packed = new int[cells.size() * 3];
        for (int i = 0; i < cells.size(); i++)
            System.arraycopy(cells.get(i), 0, packed, i * 3, 3);
        output.putIntArray("cells", packed);
        if (litAt != UNLIT)
        {
            output.putLong("lit", litAt);
            output.putInt("origin", origin);
            // Whom the front already burnt, so a burn resumed after a reload strikes nobody twice
            if (!spent && !struck.isEmpty())
                output.store("struck", UUIDUtil.CODEC.listOf(), List.copyOf(struck));
        }
        if (spent)
            output.putBoolean("spent", true);
    }
}
