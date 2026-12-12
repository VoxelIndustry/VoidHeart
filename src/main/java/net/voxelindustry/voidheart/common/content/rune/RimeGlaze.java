package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Rime Glaze's sheet of void-ice over the floor ahead of its caster. Its columns are {@link GlazeCells}' and each lies on the first floor found in its
 * column near the caster's feet, worked out alike by the server and every client from the same synced heading, so each side slides its own creatures on it
 * ({@code MixinLivingEntityRimeGlaze}). It holds a while, then cracks from its edges and is gone. No block changes. It is never saved and nothing can strike
 * it.
 */
public class RimeGlaze extends Entity
{
    private static final EntityDataAccessor<Float> DATA_HEADING = SynchedEntityData.defineId(RimeGlaze.class, EntityDataSerializers.FLOAT);
    /** The game time it was laid at, so every side ages it alike however late it starts tracking it. */
    private static final EntityDataAccessor<Long>  DATA_LAID    = SynchedEntityData.defineId(RimeGlaze.class, EntityDataSerializers.LONG);

    /** How long it holds whole, and how long it takes to crack away. */
    public static final int   HOLDS  = 200;
    public static final int   CRACKS = 20;
    /** How slippery it is: ice's own. */
    public static final float FRICTION = 0.98F;
    /** How far above and below its caster's feet a column looks for its floor. */
    private static final int  RISE = 1;
    private static final int  FALL = 3;

    /** The sheets in each level, on each side. */
    private static final Map<Level, List<RimeGlaze>> SHEETS = Collections.synchronizedMap(new WeakHashMap<>());

    public record Cell(BlockPos floor, float rank)
    {
    }

    private @Nullable List<Cell> cells;
    private boolean              filed;

    public RimeGlaze(EntityType<? extends RimeGlaze> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    public static RimeGlaze lay(ServerLevel level, BlockPos feet, float heading)
    {
        var glaze = new RimeGlaze(VoidHeartEntities.RIME_GLAZE, level);
        glaze.setPos(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        glaze.entityData.set(DATA_HEADING, heading);
        glaze.entityData.set(DATA_LAID, level.getGameTime());
        level.addFreshEntity(glaze);
        return glaze;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HEADING, 0F);
        builder.define(DATA_LAID, 0L);
    }

    /** The columns it covers, each on its floor block, worked out once it knows its heading. */
    public List<Cell> cells()
    {
        if (cells == null)
        {
            var feet = blockPosition();
            var laid = new ArrayList<Cell>();
            for (var column : GlazeCells.columns(entityData.get(DATA_HEADING)))
            {
                var floor = floor(level(), feet.offset(column.dx(), 0, column.dz()));
                if (floor != null)
                    laid.add(new Cell(floor, column.rank()));
            }
            cells = laid;
        }
        return cells;
    }

    private static @Nullable BlockPos floor(Level level, BlockPos column)
    {
        for (int dy = RISE; dy >= -FALL; dy--)
        {
            var pos = column.offset(0, dy - 1, 0);
            if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty())
                return pos;
        }
        return null;
    }

    /** How long ago it was laid, in ticks. */
    public float age(float partialTicks)
    {
        return Math.max(0, level().getGameTime() - entityData.get(DATA_LAID) + partialTicks);
    }

    /** How far through cracking it is, from 0 whole to 1 gone. */
    public float cracked(float partialTicks)
    {
        return Math.max(0, (age(partialTicks) - HOLDS) / CRACKS);
    }

    /** Whether a floor block lies under the glaze where it still holds. */
    public static boolean glazed(Level level, BlockPos floor)
    {
        var sheets = SHEETS.get(level);
        if (sheets == null || sheets.isEmpty())
            return false;
        for (var sheet : List.copyOf(sheets))
        {
            if (sheet.isRemoved() || sheet.distanceToSqr(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5) > (GlazeCells.LENGTH + 2) * (GlazeCells.LENGTH + 2))
                continue;
            float cracked = sheet.cracked(0);
            for (var cell : sheet.cells())
            {
                if (cell.floor().equals(floor) && GlazeCells.holds(cell.rank(), cracked))
                    return true;
            }
        }
        return false;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!filed)
        {
            SHEETS.computeIfAbsent(level(), key -> Collections.synchronizedList(new ArrayList<>())).add(this);
            filed = true;
        }
        if (!level().isClientSide() && age(0) >= HOLDS + CRACKS)
            discard();
    }

    @Override
    public void onRemoval(RemovalReason reason)
    {
        super.onRemoval(reason);
        var sheets = SHEETS.get(level());
        if (sheets != null)
            sheets.remove(this);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
