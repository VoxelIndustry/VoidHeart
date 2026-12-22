package net.voxelindustry.voidheart.common.content.atelier;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWaking;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;

/**
 * Whether a Core sits in the lock's socket, and since when, which sets its rings turning into line. The Core powers the atelier, so the lock
 * also plays the atelier's waking once the door has opened ({@link AtelierWaking}), and afterwards makes sure of every lamp it lit as their
 * chunks load.
 */
public class AtelierLockTile extends TileBase
{
    /** How far round the lock looks for its door. */
    private static final int DOOR_REACH = 12;
    private static final long EMPTY = -1;
    private static final int EMPTY_STEPS = -1;
    /** The air rushes in for this long after the door is open before the first lamp catches. */
    public static final int WAKE_DELAY = 20;
    /** Once the wave has passed, how often lamps in chunks that weren't loaded are seen to. */
    private static final int SWEEP_EVERY = 40;
    /** A ticket this far from full loads its chunk ticking entities and blocks, as a force-load does. */
    private static final int LOCK_TICKET_RADIUS = 2;
    /** A tick of the wave played this late, after the world was away, makes no spark or sound. */
    private static final int QUIET_AFTER = 5;
    private static final int SPARK = 0x8A3DF0;
    private static final float SPARK_SCALE = 0.8F;

    @Getter
    private long coreSince = EMPTY;
    /** When the wave started, or {@link #EMPTY} while the atelier is dark. */
    private long wakeSince = EMPTY;
    private int played = -1;
    private boolean settled;
    /** Whether the Mess has been stood in its place, which happens once, as the atelier first wakes. */
    private boolean messStood;
    /** Whether lamps of the vault and the study lit at the Mess's fall still wait for their chunks to load. */
    private boolean afterTheFightPending;
    /** Whether lamps and machines put out still wait for their chunks to load. */
    private boolean darkPending;
    /** Whether the vault's gate, opened at the Mess's fall, or the hall's gates, shut or opened as asked, still wait for their chunks. */
    private boolean vaultPending, hallPending, hallShut;
    /** Whether the lock holds its own chunk loaded while it retries, so the retries run however far off the player who loads their target is. */
    private boolean holdingChunk;
    private @Nullable AtelierSite site;
    /** How many of the grilles' steps are down and how many should be, and when the last one moved. */
    private int grillesDown, grillesWanted;
    private long grillesMoved = EMPTY;
    /** Whether the railing's grilles all still stand from an older save's lockdown while the steps are gone through again for the other ways out. */
    private boolean oldGrilles;

    public AtelierLockTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.ATELIER_LOCK_TILE, pos, state);
    }

    public boolean hasCore()
    {
        return coreSince != EMPTY;
    }

    /** @return whether the Core went in, which it only does while a shut door stands near to open */
    public boolean setCore(long now)
    {
        if (hasCore() || level == null)
            return false;
        var door = AtelierLattices.find(level, worldPosition, DOOR_REACH, (TubeLatticeBlock) AtelierContent.ATELIER_DOOR);
        if (door == null || !(level.getBlockEntity(door) instanceof TubeLatticeTile tile) || !tile.open(now))
            return false;
        coreSince = now;
        startWave(now + TubeLattice.DOOR.duration() + WAKE_DELAY);
        level.playSound(null, worldPosition, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.BLOCKS, 1, 0.6F);
        setChanged();
        sync();
        return true;
    }

    /** Takes the Core back out and darkens the atelier, for review. */
    public void clearCore()
    {
        coreSince = EMPTY;
        darken();
        setChanged();
        sync();
    }

    /** Puts every lamp out, darkens the star chart and stills the machines, then plays the waking again from now, for review. */
    public void replay(long now)
    {
        darken();
        startWave(now);
    }

    /** Lights everything at once, the vault and the study too, for review. */
    public void lightAll(long now)
    {
        if (!(level instanceof ServerLevel server) || site(server) == null)
            return;
        var waking = AtelierWaking.get();
        startWave(now - waking.duration() - 1);
        played = waking.duration();
        darkPending = false;
        for (var event : waking.settled())
            apply(server, event, false);
        boolean all = true;
        for (var event : waking.afterTheFight())
            all &= apply(server, event, false);
        afterTheFightPending = !all;
    }

    /** Lights the vault and the study, each lamp with its spark, once the Mess has fallen. */
    public void lightAfterTheFight(ServerLevel server)
    {
        if (site(server) == null)
            return;
        darkPending = false;
        boolean all = true;
        for (var event : AtelierWaking.get().afterTheFight())
            all &= apply(server, event, true);
        afterTheFightPending = !all;
        vaultPending = !AtelierArena.gatesSettled(server, site, false, false);
        setChanged();
        holdChunk(server);
    }

    /** Asks the hall's gates to shut or open, and keeps asking those whose chunks weren't loaded until they have. */
    public void hallGates(ServerLevel server, boolean shut)
    {
        if (site(server) == null)
            return;
        hallShut = shut;
        hallPending = !AtelierArena.gatesSettled(server, site, true, shut);
        setChanged();
        holdChunk(server);
    }

    /** Drops what was left to do after a fall, for the fight laid out again. */
    public void forgetTheFall()
    {
        afterTheFightPending = vaultPending = false;
        setChanged();
        if (level instanceof ServerLevel server)
            holdChunk(server);
    }

    /** Taken away, as by a command, it lets go of its chunk; unloading and saving don't come through here. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (holdingChunk && level instanceof ServerLevel server)
        {
            server.getChunkSource().removeTicketWithRadius(AtelierContent.LOCK_TICKET, ChunkPos.containing(pos), LOCK_TICKET_RADIUS);
            holdingChunk = false;
        }
    }

    private void holdChunk(ServerLevel server)
    {
        boolean pending = darkPending || afterTheFightPending || vaultPending || hallPending || grillesDown != grillesWanted;
        if (pending == holdingChunk)
            return;
        var chunk = ChunkPos.containing(worldPosition);
        if (pending)
            server.getChunkSource().addTicketWithRadius(AtelierContent.LOCK_TICKET, chunk, LOCK_TICKET_RADIUS);
        else
            server.getChunkSource().removeTicketWithRadius(AtelierContent.LOCK_TICKET, chunk, LOCK_TICKET_RADIUS);
        holdingChunk = pending;
        setChanged();
    }

    /** Puts every lamp of the atelier out but those before its door, darkens the star chart and stills the machines. */
    public void darken()
    {
        wakeSince = EMPTY;
        settled = false;
        afterTheFightPending = false;
        setChanged();
        if (!(level instanceof ServerLevel server) || site(server) == null)
            return;
        darkPending = !putOut(server, -1);
    }

    /**
     * Puts out every lamp and machine of the atelier but those before its door and those a running wave has lit by a tick of it.
     *
     * @return whether every one of them was loaded, so is now out
     */
    private boolean putOut(ServerLevel server, int litUpTo)
    {
        var waking = AtelierWaking.get();
        var lit = new HashSet<Long>();
        for (int tick = 0; tick <= litUpTo; tick++)
            for (var event : waking.at(tick))
                if (event.on())
                    lit.add(BlockPos.asLong(event.x(), event.y(), event.z()));
                else
                    lit.remove(BlockPos.asLong(event.x(), event.y(), event.z()));
        boolean all = true;
        for (var events : List.of(waking.settled(), waking.afterTheFight()))
            for (var event : events)
                if (!lit.contains(BlockPos.asLong(event.x(), event.y(), event.z())))
                    all &= apply(server, new AtelierWaking.Event(event.kind(), event.x(), event.y(), event.z(), false), false);
        return all;
    }

    private void startWave(long from)
    {
        wakeSince = from;
        played = -1;
        settled = false;
        setChanged();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AtelierLockTile tile)
    {
        if (level instanceof ServerLevel server)
        {
            tile.moveGrilles(server);
            tile.tick(server);
        }
    }

    /** Brings the hall's grilles down to so many of their steps, or back up to it, one step every few ticks. */
    public void grilles(int steps)
    {
        if (grillesWanted == steps)
            return;
        // Lifted before every step was gone through again, all of them are raised, or the old ones past there would stay
        if (oldGrilles && steps < grillesWanted)
        {
            grillesDown = AtelierPlan.GRILLE_STEPS;
            oldGrilles = false;
        }
        grillesWanted = steps;
        setChanged();
        if (level instanceof ServerLevel server)
            holdChunk(server);
    }

    private void moveGrilles(ServerLevel server)
    {
        if (grillesDown == grillesWanted || site(server) == null || Math.abs(server.getGameTime() - grillesMoved) < AtelierArena.GRILLE_STEP_TICKS)
            return;
        boolean shut = grillesDown < grillesWanted;
        // A step with grilles in unloaded chunks waits, and the steps after it, until all of it is there
        if (!AtelierArena.grilleStep(server, site, shut ? grillesDown : grillesDown - 1, shut))
            return;
        grillesDown += shut ? 1 : -1;
        if (grillesDown == grillesWanted)
            oldGrilles = false;
        grillesMoved = server.getGameTime();
        setChanged();
    }

    private void tick(ServerLevel server)
    {
        if (site(server) == null)
            return;
        if (darkPending && server.getGameTime() % SWEEP_EVERY == 0 && putOut(server, wakeSince == EMPTY ? -1 : played))
        {
            darkPending = false;
            setChanged();
        }
        if (vaultPending && server.getGameTime() % SWEEP_EVERY == 0)
        {
            AtelierArena.gates(server, site, false, false);
            vaultPending = !AtelierArena.gatesSettled(server, site, false, false);
            setChanged();
        }
        if (hallPending && server.getGameTime() % SWEEP_EVERY == 0)
        {
            AtelierArena.gates(server, site, true, hallShut);
            hallPending = !AtelierArena.gatesSettled(server, site, true, hallShut);
            setChanged();
        }
        if (afterTheFightPending && server.getGameTime() % SWEEP_EVERY == 0)
        {
            boolean all = true;
            for (var event : AtelierWaking.get().afterTheFight())
                all &= apply(server, event, false);
            if (all)
            {
                afterTheFightPending = false;
                setChanged();
            }
        }
        holdChunk(server);
        if (wakeSince == EMPTY || settled)
            return;
        long elapsed = server.getGameTime() - wakeSince;
        if (elapsed < 0)
            return;
        // Stood once, as soon as the star chart's chunk is there to hold it
        if (!messStood && server.isLoaded(BlockPos.containing(messCentre(site))))
        {
            messStood = standMess(server, site) != null || hasMess(server, messCentre(site));
            if (messStood)
                setChanged();
        }
        var waking = AtelierWaking.get();
        int until = (int) Math.min(elapsed, waking.duration());
        for (int tick = played + 1; tick <= until; tick++)
        {
            boolean effects = elapsed - tick <= QUIET_AFTER;
            for (var event : waking.at(tick))
                apply(server, event, effects);
        }
        if (until > played)
        {
            played = until;
            setChanged();
        }
        if (elapsed > waking.duration() && server.getGameTime() % SWEEP_EVERY == 0)
        {
            boolean all = true;
            for (var event : waking.settled())
                all &= apply(server, event, false);
            if (all && messStood)
            {
                settled = true;
                setChanged();
            }
        }
    }

    /** Stands a dormant Kernacian Mess over the middle of the star chart, facing the Grand Stair, unless one is there. */
    public static @Nullable KernacianMess standMess(ServerLevel server, AtelierSite site)
    {
        var centre = messCentre(site);
        if (!server.isLoaded(BlockPos.containing(centre)) || hasMess(server, centre))
            return null;
        var mess = VoidHeartEntities.KERNACIAN_MESS.create(server, EntitySpawnReason.STRUCTURE);
        if (mess == null)
            return null;
        mess.standDormant(centre, UnderwayLevels.MIN_Y + AtelierPlan.FOUNDRY_FLOOR, Compass.yaw(site.toWorld(Compass.SOUTH)));
        return server.addFreshEntity(mess) ? mess : null;
    }

    private static boolean hasMess(ServerLevel server, Vec3 centre)
    {
        return !server.getEntitiesOfClass(KernacianMess.class, new AABB(centre, centre).inflate(AtelierPlan.ARENA_RADIUS, 8, AtelierPlan.ARENA_RADIUS)).isEmpty();
    }

    private static Vec3 messCentre(AtelierSite site)
    {
        return new Vec3(site.worldX(AtelierPlan.MESS_X, AtelierPlan.MESS_Z) + 0.5, UnderwayLevels.MIN_Y + AtelierPlan.MESS_Y,
                site.worldZ(AtelierPlan.MESS_X, AtelierPlan.MESS_Z) + 0.5);
    }

    /** @return whether the place was loaded, so the event could happen there */
    private boolean apply(ServerLevel server, AtelierWaking.Event event, boolean effects)
    {
        var site = this.site;
        var pos = new BlockPos(site.worldX(event.x(), event.z()), UnderwayLevels.MIN_Y + event.y(), site.worldZ(event.x(), event.z()));
        if (!server.isLoaded(pos))
            return false;
        var state = server.getBlockState(pos);
        switch (event.kind())
        {
            case LAMP ->
            {
                if (state.getBlock() instanceof AtelierPropBlock && state.hasProperty(AtelierPropBlock.LIT) && state.getValue(AtelierPropBlock.LIT) != event.on())
                {
                    server.setBlock(pos, state.setValue(AtelierPropBlock.LIT, event.on()), Block.UPDATE_CLIENTS);
                    if (effects && event.on())
                        server.sendParticles(new DustParticleOptions(SPARK, SPARK_SCALE), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.15, 0.15, 0.15, 0);
                }
            }
            case STAR ->
            {
                if (state.getBlock() instanceof AtelierStarFloorBlock && state.getValue(AtelierStarFloorBlock.LIT) != event.on())
                    server.setBlock(pos, state.setValue(AtelierStarFloorBlock.LIT, event.on()), Block.UPDATE_CLIENTS);
            }
            case ORRERY, FLYWHEEL ->
            {
                if (server.getBlockEntity(pos) instanceof AtelierMachineTile machine)
                {
                    if (event.on())
                        machine.wake(server.getGameTime());
                    else
                        machine.sleep();
                }
            }
            case HISS ->
            {
                if (effects)
                {
                    server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 0.55F);
                    server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0.02);
                }
            }
        }
        return true;
    }

    private @Nullable AtelierSite site(ServerLevel server)
    {
        if (site == null)
            site = Ateliers.at(server.getSeed(), DistrictPos.at(worldPosition.getX(), worldPosition.getZ()));
        return site;
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        coreSince = tag.getLongOr("core_since", EMPTY);
        wakeSince = tag.getLongOr("wake_since", EMPTY);
        played = tag.getIntOr("played", -1);
        settled = tag.getBooleanOr("settled", false);
        messStood = tag.getBooleanOr("mess_stood", false);
        grillesDown = tag.getIntOr("grilles_down", EMPTY_STEPS);
        grillesWanted = tag.getIntOr("grilles_wanted", 0);
        oldGrilles = tag.getBooleanOr("old_grilles", false);
        if (grillesDown == EMPTY_STEPS)
        {
            // Saved when only the balcony's railing had grilles: a hall shut then shuts all of its ways now, one still opening goes on
            boolean shut = tag.getBooleanOr("grilles_shut", false);
            oldGrilles = shut;
            grillesWanted = shut ? AtelierPlan.GRILLE_STEPS : 0;
            grillesDown = !shut && tag.getLongOr("grilles_since", EMPTY) != EMPTY ? AtelierPlan.GRILLE_STEPS : 0;
        }
        afterTheFightPending = tag.getBooleanOr("after_the_fight_pending", false);
        darkPending = tag.getBooleanOr("dark_pending", false);
        vaultPending = tag.getBooleanOr("vault_pending", false);
        hallPending = tag.getBooleanOr("hall_pending", false);
        hallShut = tag.getBooleanOr("hall_shut", false);
        holdingChunk = tag.getBooleanOr("holding_chunk", false);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putLong("core_since", coreSince);
        tag.putLong("wake_since", wakeSince);
        tag.putInt("played", played);
        tag.putBoolean("settled", settled);
        tag.putBoolean("mess_stood", messStood);
        tag.putInt("grilles_down", grillesDown);
        tag.putInt("grilles_wanted", grillesWanted);
        tag.putBoolean("old_grilles", oldGrilles);
        tag.putBoolean("after_the_fight_pending", afterTheFightPending);
        tag.putBoolean("dark_pending", darkPending);
        tag.putBoolean("vault_pending", vaultPending);
        tag.putBoolean("hall_pending", hallPending);
        tag.putBoolean("hall_shut", hallShut);
        tag.putBoolean("holding_chunk", holdingChunk);
        super.saveAdditional(tag);
    }
}
