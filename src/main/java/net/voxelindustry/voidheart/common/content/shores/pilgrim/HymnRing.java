package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A ring of false light the Thurifer's hymn sends out: it stands where it rose, on its hall's floor, and runs out along the floor at
 * {@link ThuriferPattern#SPEED}, over whatever stands on the floor, until it has crossed the whole hall. It burns each player it passes once, unless their
 * feet are clear of the floor under them as it does. It is clipped to its hall, which it keeps for the client, is never saved and nothing strikes it.
 */
public class HymnRing extends Entity
{
    private static final EntityDataAccessor<BlockPos> DATA_LOW  = SynchedEntityData.defineId(HymnRing.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> DATA_HIGH = SynchedEntityData.defineId(HymnRing.class, EntityDataSerializers.BLOCK_POS);

    /** How far down under a place the floor is looked for. */
    public static final int  FLOOR_DEPTH = 4;
    private static final int SPARKS      = 6;

    private @Nullable Pilgrim keeper;
    private final Set<UUID>    burned = new HashSet<>();
    /** Whether it throws back whoever it burns. */
    private boolean            throwsBack;

    public HymnRing(EntityType<? extends HymnRing> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Sends a ring out from a place on its hall's floor. */
    public static HymnRing send(ServerLevel level, Pilgrim keeper, Vec3 from, BlockPos low, BlockPos high)
    {
        var ring = new HymnRing(VoidHeartEntities.HYMN_RING, level);
        ring.keeper = keeper;
        ring.setPos(from);
        ring.bound(low, high);
        level.addFreshEntity(ring);
        return ring;
    }

    /** Has it throw back whoever it burns, as a peal's rings do. */
    public void throwsBack()
    {
        throwsBack = true;
    }

    /** Sets the box it is clipped to, corner to corner, both inclusive: the floor it runs on lies under the low corner's height. */
    protected void bound(BlockPos low, BlockPos high)
    {
        entityData.set(DATA_LOW, low);
        entityData.set(DATA_HIGH, high);
    }

    /** Its hall's open inside, corner to corner, both inclusive. */
    public BlockPos low()
    {
        return entityData.get(DATA_LOW);
    }

    public BlockPos high()
    {
        return entityData.get(DATA_HIGH);
    }

    /** How far it has run out, with the part of the next tick passed. */
    public double radius(float partialTicks)
    {
        return ThuriferPattern.radius(tickCount + partialTicks);
    }

    /** How far it runs before it has crossed its whole hall: to the hall's farthest corner from where it rose. */
    public double reach()
    {
        var low = low();
        var high = high();
        double dx = Math.max(Math.abs(getX() - low.getX()), Math.abs(high.getX() + 1 - getX()));
        double dz = Math.max(Math.abs(getZ() - low.getZ()), Math.abs(high.getZ() + 1 - getZ()));
        return Math.sqrt(dx * dx + dz * dz) + ThuriferPattern.BAND;
    }

    /** The top of the floor under a place, looked for from a height down, or NaN if there is none near. */
    public static double floorTop(BlockGetter level, double x, double y, double z)
    {
        var cursor = BlockPos.containing(x, y - 1.0E-3, z).mutable();
        for (int down = 0; down <= FLOOR_DEPTH; down++, cursor.move(Direction.DOWN))
        {
            double top = topAt(level, cursor, x, z);
            if (!Double.isNaN(top))
                return top;
        }
        return Double.NaN;
    }

    /** The top of what stands in a block right under a place in it, so a stair's lower tread counts as low as it is, or NaN if nothing stands there. */
    public static double topAt(BlockGetter level, BlockPos pos, double x, double z)
    {
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty())
            return Double.NaN;
        double top = shape.max(Direction.Axis.Y, z - pos.getZ(), x - pos.getX());
        return top == Double.NEGATIVE_INFINITY ? Double.NaN : pos.getY() + top;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_LOW, BlockPos.ZERO);
        builder.define(DATA_HIGH, BlockPos.ZERO);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        if (spent())
        {
            discard();
            return;
        }
        sweep(level);
    }

    /** Whether it has crossed all it runs over, or what sent it is gone. */
    protected boolean spent()
    {
        return keeper == null || !keeper.isAlive() || !keeper.isAwake() || ThuriferPattern.radius(tickCount - 1) > reach();
    }

    /** Strikes whatever its band passes over this tick: the players in its hall. */
    protected void sweep(ServerLevel level)
    {
        var low = low();
        var high = high();
        for (var player : level.players())
        {
            if (!player.isAlive() || player.isSpectator() || player.isCreative() || burned.contains(player.getUUID()))
                continue;
            if (player.getX() < low.getX() || player.getX() > high.getX() + 1 || player.getZ() < low.getZ() || player.getZ() > high.getZ() + 1
                || player.getY() < low.getY() - 1 || player.getY() > high.getY())
                continue;
            if (!ThuriferPattern.sweeps(tickCount, Math.hypot(player.getX() - getX(), player.getZ() - getZ())))
                continue;
            if (aloft(level, player))
                continue;
            burn(level, player);
        }
    }

    /** Whether something stands clear enough of the floor under it for a ring to pass under it. */
    protected static boolean aloft(ServerLevel level, Entity entity)
    {
        double top = floorTop(level, entity.getX(), entity.getY(), entity.getZ());
        return !Double.isNaN(top) && ThuriferPattern.clears(entity.getY() - top);
    }

    private void burn(ServerLevel level, Player player)
    {
        burned.add(player.getUUID());
        DamageSource source = keeper != null ? keeper.blow(this) : level.damageSources().magic();
        player.hurtServer(level, source, ThuriferPattern.DAMAGE);
        if (throwsBack)
        {
            double dx = player.getX() - getX(), dz = player.getZ() - getZ(), away = Math.max(0.01, Math.hypot(dx, dz));
            player.push(dx / away * ThuriferPattern.PEAL_THROW, ThuriferPattern.PEAL_UP, dz / away * ThuriferPattern.PEAL_THROW);
            player.syncVelocity = true;
        }
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.3, player.getZ(), SPARKS, 0.25, 0.15, 0.25, 0.04);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.HYMN_RING_BURN, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.2F);
    }

    /** A client that starts seeing it late starts at its age, so its front stands where it burns. */
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity)
    {
        return new ClientboundAddEntityPacket(this, serverEntity, tickCount);
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet)
    {
        super.recreateFromPacket(packet);
        tickCount = packet.getData();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        double seen = reach() + 64;
        return distance < seen * seen;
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
