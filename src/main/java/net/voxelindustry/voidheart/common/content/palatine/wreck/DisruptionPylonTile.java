package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runs a disruption pylon the machines left: files its field while it stands, and winds down once somebody shuts it, its rings slowing until its core
 * drops out dark. Then the field is gone for good, and the halls' servants come in.
 */
public class DisruptionPylonTile extends TileBase implements Sinks
{
    /** How long it takes to wind down. */
    public static final int WIND_TICKS = 80;
    /** How far its rings turn a tick at full speed, in degrees, before each takes its own share of it. */
    private static final float TURN = 3.2F;
    private static final int   HUM_EVERY = 46;
    /** How far off those outside are who come in as it goes out. */
    private static final double COME_IN = 72, FELT = 128;

    private int  winding = -1;
    private long sinksFrom;
    private UUID by;

    // Client
    private double turn, turnBefore;
    private int    ticks;

    public DisruptionPylonTile(BlockPos pos, BlockState state)
    {
        super(WreckContent.PYLON_TILE, pos, state);
    }

    public Vec3 core()
    {
        return Vec3.atCenterOf(getBlockPos()).add(0, WreckSite.Pylon.CORE, 0);
    }

    public boolean isRunning()
    {
        return getBlockState().getValue(DisruptionPylonBlock.RUNNING);
    }

    /** How fast it turns, 1 whole to 0 stopped. */
    public float speed(float partialTicks)
    {
        if (!isRunning())
            return 0;
        if (winding < 0)
            return 1;
        float left = Mth.clamp(1 - (winding + partialTicks) / WIND_TICKS, 0, 1);
        // It labours as it stops
        return left * (0.8F + 0.2F * Mth.cos(winding * 0.9F));
    }

    public double turn(float partialTicks)
    {
        return Mth.lerp(partialTicks, turnBefore, turn);
    }

    public int ticks()
    {
        return ticks;
    }

    InteractionResult use(Player player)
    {
        if (!isRunning() || winding >= 0 || player.isSpectator())
            return InteractionResult.PASS;
        if (getLevel() instanceof ServerLevel level)
            shutDown(level, player);
        return InteractionResult.SUCCESS;
    }

    /** Sets it winding down. */
    public void shutDown(ServerLevel level, Player player)
    {
        if (!isRunning() || winding >= 0)
            return;
        winding = 0;
        by = player.getUUID();
        setChanged();
        sync();
        level.playSound(null, BlockPos.containing(core()), VoidHeartSounds.DISRUPTION_PYLON_WIND, SoundSource.BLOCKS, 4, 1);
    }

    public static void tickServer(Level level, BlockPos pos, BlockState state, DisruptionPylonTile pylon)
    {
        if (!state.getValue(DisruptionPylonBlock.RUNNING) || !(level instanceof ServerLevel server))
            return;
        DisruptionFields.file(level, pos, pylon.core(), WreckSite.Pylon.REACH);
        if (pylon.winding >= 0 && ++pylon.winding >= WIND_TICKS)
            pylon.goOut(server);
    }

    private void goOut(ServerLevel level)
    {
        var pos = getBlockPos();
        DisruptionFields.drop(level, pos);
        level.setBlock(pos, getBlockState().setValue(DisruptionPylonBlock.RUNNING, false), Block.UPDATE_ALL);
        var core = core();
        level.playSound(null, core.x, core.y, core.z, VoidHeartSounds.DISRUPTION_PYLON_OUT, SoundSource.BLOCKS, 5, 1);
        level.sendParticles(ParticleTypes.SMOKE, core.x, core.y, core.z, 40, 0.5, 0.5, 0.5, 0.03);
        Block.popResource(level, pos.above(2).relative(net.minecraft.core.Direction.EAST), new ItemStack(WreckContent.DISRUPTION_CORE));
        WreckMending.shut(level, pos);
        var player = by == null ? null : level.getPlayerByUUID(by);
        Milestone.PALATINE_PYLON.reach(level.getServer(), by);
        // Whoever stood in its field as it went out sees what held it up
        for (var near : level.getPlayers(near -> !near.isSpectator() && near.position().closerThan(core, WreckSite.Pylon.REACH)))
        {
            Milestone.PALATINE_PYLON.reach(near);
            if (BlessedContraptionItem.learn(near, Blueprints.DISRUPTION_SPIKE))
                near.sendSystemMessage(Component.translatable(MODID + ".disruption_core.understood"));
        }
        if (!(player instanceof ServerPlayer) || player.isCreative())
            return;
        // Nothing holds them off any more, and all of them know who let them in
        for (var footman : level.getEntitiesOfClass(Footman.class, new net.minecraft.world.phys.AABB(core, core).inflate(COME_IN), footman -> footman.isAlive()))
            footman.lookAt(player);
        for (var keeper : level.getEntitiesOfClass(PalatineKeeper.class, new net.minecraft.world.phys.AABB(core, core).inflate(FELT), keeper -> keeper.isAlive() && !keeper.isDormant()))
            keeper.robbed(player);
    }

    public static void tickClient(Level level, BlockPos pos, BlockState state, DisruptionPylonTile pylon)
    {
        pylon.ticks++;
        pylon.turnBefore = pylon.turn;
        if (!state.getValue(DisruptionPylonBlock.RUNNING))
        {
            DisruptionFields.drop(level, pos);
            return;
        }
        DisruptionFields.file(level, pos, pylon.core(), WreckSite.Pylon.REACH);
        if (pylon.winding >= 0)
            pylon.winding++;
        pylon.turn += TURN * pylon.speed(0);
        if (pylon.winding < 0 && (pylon.ticks + pos.hashCode() & 0x7FFFFFFF) % HUM_EVERY == 0)
        {
            var core = pylon.core();
            level.playLocalSound(core.x, core.y, core.z, VoidHeartSounds.DISRUPTION_PYLON_HUM, SoundSource.BLOCKS, 2.2F, 0.95F + level.getRandom().nextFloat() * 0.1F, false);
        }
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        if (sinksFrom > 0 && level instanceof ServerLevel server)
            WreckMending.sinksOn(server, worldPosition, sinksFrom);
    }

    @Override
    public void sinkFrom(long time)
    {
        sinksFrom = time;
        setChanged();
        sync();
    }

    @Override
    public long sinksFrom()
    {
        return sinksFrom;
    }

    @Override
    public void setRemoved()
    {
        super.setRemoved();
        if (getLevel() != null)
            DisruptionFields.drop(getLevel(), getBlockPos());
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        winding = input.getIntOr("winding", -1);
        sinksFrom = input.getLongOr("sinks_from", 0);
        by = input.read("by", net.minecraft.core.UUIDUtil.STRING_CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putInt("winding", winding);
        output.putLong("sinks_from", sinksFrom);
        output.storeNullable("by", net.minecraft.core.UUIDUtil.STRING_CODEC, by);
    }
}
