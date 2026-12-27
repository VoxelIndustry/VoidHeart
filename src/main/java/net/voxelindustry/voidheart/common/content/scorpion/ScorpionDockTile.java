package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/** The middle of a Scorpion Dock: fills the scorpion on it from the void energy field it lies in, and has those lost whose home it is stand up on it. */
public class ScorpionDockTile extends TileBase
{
    /** How often it looks for what stands on it, and how near its middle that must be. */
    private static final int    LOOK_EVERY = 10;
    private static final double ON_IT = 1.2, OVER_IT = 0.8;

    private @Nullable KernacianScorpion docked;
    private long         drawn, wanted;
    private MachinePower power = MachinePower.IDLE;
    private @Nullable UUID asked;
    private long         askedAt;

    public ScorpionDockTile(BlockPos pos, BlockState state)
    {
        super(ScorpionContent.DOCK_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ScorpionDockTile dock)
    {
        if (level instanceof ServerLevel server)
            dock.tick(server);
    }

    private void tick(ServerLevel level)
    {
        if (level.getGameTime() % LOOK_EVERY == 0)
        {
            power = MachinePower.of(wanted, drawn);
            wanted = drawn = 0;
            ScorpionDockBlock.light(level, worldPosition, power == MachinePower.POWERED || power == MachinePower.WEAK);
            look(level);
        }
        if (docked == null || docked.isRemoved())
            return;
        int lacks = (int) Math.min(DOCK_INTAKE, CAPACITY - docked.charge());
        if (lacks <= 0)
            return;
        wanted += lacks;
        // Never from a frame walking as a pylon, so what is worn doesn't fill what is driven
        int got = (int) VoidEnergy.drawStanding(level, worldPosition, lacks);
        drawn += got;
        docked.fill(got);
    }

    private void look(ServerLevel level)
    {
        var at = ScorpionDockBlock.standAt(worldPosition);
        docked = level.getEntitiesOfClass(KernacianScorpion.class, new AABB(at, at).inflate(ON_IT, OVER_IT, ON_IT),
                        scorpion -> scorpion.wall() == null && scorpion.position().subtract(at).horizontalDistance() < ON_IT && Math.abs(scorpion.getY() - at.y) < OVER_IT)
                .stream().min(Comparator.comparingDouble(scorpion -> scorpion.distanceToSqr(at))).orElse(null);
        var scorpions = Scorpions.get(level.getServer());
        var here = GlobalPos.of(level.dimension(), worldPosition);
        if (docked != null)
        {
            var owner = docked.owner();
            if (owner != null && !docked.isVehicle() && scorpions.book().settle(owner, docked.getUUID(), here))
            {
                scorpions.setDirty();
                Scorpions.tell(level, owner, "home");
            }
            return;
        }
        var awaited = scorpions.book().awaited(here);
        if (!awaited.isEmpty() && !Scorpions.barred(level, at) && Scorpions.hasRoom(level, at))
            docked = Scorpions.bringHome(level, worldPosition, awaited.getFirst());
    }

    /** Asked twice in a row it calls its scorpion home, which comes with its core dark. */
    void call(ServerPlayer caller)
    {
        if (!(level instanceof ServerLevel server))
            return;
        var call = Scorpions.mayCall(server, worldPosition, caller);
        if (call.refusal() != null || call.kept() == null)
        {
            caller.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion." + call.refusal()));
            return;
        }
        long now = server.getGameTime();
        if (!caller.getUUID().equals(asked) || now - askedAt > CALL_AGAIN)
        {
            asked = caller.getUUID();
            askedAt = now;
            caller.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion.call_again"));
            return;
        }
        asked = null;
        docked = Scorpions.bringHome(server, worldPosition, call.kept());
        server.playSound(null, worldPosition, VoidHeartSounds.SCORPION_DOCK_CALL, SoundSource.BLOCKS, 1, 1);
        caller.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion.called"));
    }

    public @Nullable KernacianScorpion docked()
    {
        return docked == null || docked.isRemoved() ? null : docked;
    }

    public MachinePower power()
    {
        return power;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel server)
        {
            ScorpionDockBlock.takeUp(server, pos);
            Scorpions.undocked(server, pos);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
