package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/** The skull a squad is led by, cast on its perch and carried by nothing at the head of its column. Its squad says where it is, and it is never saved. */
public class CommandingSkull extends Entity
{
    private static final EntityDataAccessor<Integer>   DATA_SQUAD    = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte>      DATA_PIECES   = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean>   DATA_LIT      = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean>   DATA_TROUBLED = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long>      DATA_CARD     = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Component> DATA_TOLD     = SynchedEntityData.defineId(CommandingSkull.class, EntityDataSerializers.COMPONENT);

    public static final  float SIZE  = 0.72F;
    /** How many of a player's blows it takes, how far apart they must land and how long it takes to forget them. */
    private static final int   BLOWS = 3, APART = 8, FORGETS = 100;
    private static final int   LERPS = 3, UNHEARD = 60;
    /** How soon what hangs off it answers to how it moves. */
    private static final float HEEDS = 0.18F;

    private int blows, struckAt, unheard;
    /** On a client, how many ticks ago it lit up and was last struck. */
    private int litFor, shaken;
    /** On a client, how fast it has been going of late, in blocks a tick. */
    private Vec3 went = Vec3.ZERO, going = Vec3.ZERO;

    public CommandingSkull(EntityType<? extends CommandingSkull> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_SQUAD, 0);
        builder.define(DATA_PIECES, (byte) MusterBalance.PIECES);
        builder.define(DATA_LIT, false);
        builder.define(DATA_TROUBLED, false);
        builder.define(DATA_CARD, 0L);
        builder.define(DATA_TOLD, Component.empty());
    }

    void of(int squad)
    {
        entityData.set(DATA_SQUAD, squad);
    }

    void show(MusterSquad squad, Vec3 at, float yaw)
    {
        unheard = 0;
        entityData.set(DATA_PIECES, (byte) squad.pieces);
        boolean lights = squad.phase == MusterSquad.Phase.MARCHING || squad.phase == MusterSquad.Phase.LEAVING && Departure.lit(squad.since);
        if (lights && !lit() && squad.phase == MusterSquad.Phase.LEAVING)
            playSound(VoidHeartSounds.COMMANDING_SKULL_WAKE, 0.9F, 1);
        entityData.set(DATA_LIT, lights);
        entityData.set(DATA_TROUBLED, squad.wait.lacks());
        entityData.set(DATA_CARD, PunchCard.punch(squad.doctrine, squad.roll, squad.id));
        entityData.set(DATA_TOLD, MusterTelling.ofSkull(squad));
        setCustomName(MusterTelling.named(squad));
        setPos(at);
        setYRot(yaw);
    }

    /** Which squad it leads, which tells one skull from the next. */
    public int squad()
    {
        return entityData.get(DATA_SQUAD);
    }

    public int pieces()
    {
        return entityData.get(DATA_PIECES);
    }

    public boolean lit()
    {
        return entityData.get(DATA_LIT);
    }

    /** Whether it can't go on until somebody does something. */
    public boolean troubled()
    {
        return entityData.get(DATA_TROUBLED);
    }

    public long card()
    {
        return entityData.get(DATA_CARD);
    }

    /** What it says of itself to whoever looks at it. */
    public Component told()
    {
        return entityData.get(DATA_TOLD);
    }

    /** How far its eyes have come up, from 0 to 1. */
    public float glow(float partialTicks)
    {
        return Math.clamp((litFor + partialTicks) / (Departure.EYES - Departure.HOOD), 0, 1) * (lit() ? 1 : 0);
    }

    /** How hard it still shakes from the last blow. */
    public float shaken(float partialTicks)
    {
        return Math.max(0, shaken - partialTicks) / APART;
    }

    public Vec3 going(float partialTicks)
    {
        return went.lerp(going, partialTicks);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
        {
            litFor = lit() ? firstTick ? Departure.EYES : litFor + 1 : -1;
            shaken = Math.max(0, shaken - 1);
            went = going;
            going = going.lerp(position().subtract(oldPosition()), HEEDS);
        }
        else if (++unheard > UNHEARD)
            discard();
    }

    @Override
    protected InterpolationHandler createInterpolationHandler()
    {
        return LinearInterpolationHandler.create(this, LERPS);
    }

    @Override
    public boolean isPickable()
    {
        return !isRemoved();
    }

    @Override
    public boolean hurtClient(DamageSource source)
    {
        shaken = APART;
        return source.getEntity() instanceof Player;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (!(source.getEntity() instanceof Player player) || tickCount - struckAt < APART && blows > 0)
            return false;
        blows = tickCount - struckAt > FORGETS ? 1 : blows + 1;
        struckAt = tickCount;
        level.broadcastEntityEvent(this, SHAKES);
        chip(level, 8);
        playSound(VoidHeartSounds.COMMANDING_SKULL_CRACK, 0.8F, 1);
        if (blows >= BLOWS || player.hasInfiniteMaterials())
            Musters.struckDown(level, squad());
        return true;
    }

    private static final byte SHAKES = 60;

    @Override
    public void handleEntityEvent(byte id)
    {
        if (id == SHAKES)
            shaken = APART;
        else
            super.handleEntityEvent(id);
    }

    void crumble(ServerLevel level)
    {
        chip(level, 40);
        playSound(VoidHeartSounds.COMMANDING_SKULL_FALL, 0.8F, 1);
        discard();
    }

    private void chip(ServerLevel level, int count)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), getX(), getY() + SIZE / 2, getZ(), count, 0.2, 0.2, 0.2, 0.02);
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
