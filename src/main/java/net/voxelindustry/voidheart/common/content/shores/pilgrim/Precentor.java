package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern.Echo;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Precentor, who led the pilgrims. It holds a tall staff, and it takes up the other pilgrims' moves, its echoes ({@link PrecentorPattern}): it lifts
 * its staff and strikes it down to cue one, then does it itself, the gift of the one it calls in its hand as a pale echo. Two alternate at first, more
 * join as its pattern grows, and at its last it does two at once. It answers only the blows of those its grille lifts for ({@link PrecentorGate}), so the
 * lancets of its hall are no way round the gate. Its fall opens the vision over the sea ({@link net.voxelindustry.voidheart.common.world.shores.ThroneVision}).
 */
public class Precentor extends Pilgrim
{
    public static final double HEALTH = 2600;

    /** How far into a move's telegraph its staff comes down, cueing the echo. */
    public static final int CUE = 14;
    /** How long its staff rests where it struck before the echo shows in its place. */
    public static final int STRIKE_HOLD = 3;
    /** How long the echo of a gift takes to show in its hand once cued, and to fade once done. */
    public static final int SHOW_TICKS = 6;
    public static final int FADE_TICKS = 10;
    /** How often someone it does not know is told their blows pass through it. */
    private static final int TELL_EVERY = 10 * 20;
    /** How many times it looks again for an echo when its oar alone could not reach whom it fights. */
    private static final int REPICKS = 4;
    private static final int LONG_AGO = 100000;

    private long                 echoSeed;
    private @Nullable List<Echo> order;
    private byte                 lastMove = RESTING;
    private final boolean[]      echoDone = new boolean[2];
    private double               sweepFromZ;
    private boolean              sweepSouth;
    private final OarSweep       oar   = new OarSweep();
    private final List<BitingCoin> coins = new ArrayList<>();
    private final List<HymnRing>   rings = new ArrayList<>();
    private final Map<UUID, Long>  told  = new HashMap<>();

    /** On the client, the move whose echo it shows or last showed, and when in its own ticks it started and ended. */
    private byte seenMove  = RESTING;
    private byte shownMove = RESTING;
    private int  shownAt   = -LONG_AGO;
    private int  endedAt   = -LONG_AGO;

    public Precentor(EntityType<? extends Precentor> type, Level level)
    {
        super(type, level);
    }

    @Override
    public ShoresPilgrim kind()
    {
        return ShoresPilgrim.PRECENTOR;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PILGRIM;
    }

    /** The order it calls its echoes in this fight. */
    public List<Echo> order()
    {
        if (order == null)
            order = PrecentorPattern.order(echoSeed);
        return order;
    }

    /** The coins and rings its echoes have sent that are still lying or running. */
    public List<BitingCoin> coins()
    {
        coins.removeIf(BitingCoin::isRemoved);
        return coins;
    }

    public List<HymnRing> rings()
    {
        rings.removeIf(HymnRing::isRemoved);
        return rings;
    }

    @Override
    protected byte chooseMove(ServerLevel level, int step, LivingEntity target)
    {
        byte move = PrecentorPattern.pick(order(), step, lastMove, random.nextLong());
        // Its oar only reaches so far, so alone it calls another for whoever stands off
        for (int tries = 0; tries < REPICKS && alone(move, Echo.OAR) && distanceTo(target) > FerrymanPattern.REACH + 4; tries++)
            move = PrecentorPattern.pick(order(), step, move, random.nextLong());
        prepare(move, target);
        return move;
    }

    @Override
    protected double health()
    {
        return HEALTH;
    }

    /** Whoever keeps to its side is thrown off with the oar. */
    @Override
    protected byte chooseClose(ServerLevel level, LivingEntity target)
    {
        byte move = PrecentorPattern.encode(Echo.OAR, null);
        prepare(move, target);
        return move;
    }

    private static boolean alone(byte move, Echo echo)
    {
        return PrecentorPattern.first(move) == echo && PrecentorPattern.second(move) == null;
    }

    private void prepare(byte move, LivingEntity target)
    {
        lastMove = move;
        echoDone[0] = false;
        echoDone[1] = false;
        // A veil sweeps from where it hangs down the hall toward whoever it fights
        sweepFromZ = getZ();
        sweepSouth = target.getZ() >= getZ();
        oar.reset();
    }

    /** Cues one echo or two at once on a target now, as a review command does. */
    public void echo(Echo first, @Nullable Echo second, LivingEntity target)
    {
        byte move = PrecentorPattern.encode(first, second);
        prepare(move, target);
        startMove(move, target);
    }

    /** Its oar shows itself, as the Ferryman's does; every other echo is cued with its raised hand. */
    @Override
    public boolean pointsWhile(byte move)
    {
        return !alone(move, Echo.OAR);
    }

    @Override
    protected boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target)
    {
        var first = PrecentorPattern.first(move);
        if (first == null)
            return true;
        if (ticks == CUE)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.PRECENTOR_CUE, SoundSource.HOSTILE, 3, 0.9F + random.nextFloat() * 0.2F);
        int step = PrecentorPattern.echoStep(move, PilgrimRunes.step(broken()));
        var second = PrecentorPattern.second(move);
        if (!echoDone[0])
            echoDone[0] = echo(level, first, ticks, target, step);
        if (second != null && !echoDone[1])
            echoDone[1] = echo(level, second, ticks, target, step);
        return echoDone[0] && (second == null || echoDone[1]);
    }

    /** Works an echo a tick as its own pilgrim works it; whether it is done. */
    private boolean echo(ServerLevel level, Echo echo, int ticks, @Nullable LivingEntity target, int step)
    {
        return switch (echo)
        {
            case WEEP -> Weeper.weepTick(this, level, ticks, target, step);
            case VEIL -> Weeper.sweepTick(this, level, ticks, sweepFromZ, sweepSouth, step);
            case OAR -> oar.tick(this, level, ticks, Ferryman.swingsAt(step));
            case CURRENT -> Ferryman.currentTick(this, level, ticks, target, step);
            case FLING -> Almoner.flingTick(this, level, ticks, target, step, coins);
            case HYMN -> Thurifer.hymnTick(this, level, ticks, step, rings);
        };
    }

    /** It answers only the blows of those its grille lifts for, and tells the rest so. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.getEntity() instanceof ServerPlayer player && !player.isSpectator() && !PrecentorGate.passes(level.getServer(), player.getUUID()))
        {
            long now = level.getGameTime();
            var last = told.get(player.getUUID());
            if (last == null || now - last >= TELL_EVERY || now < last)
            {
                told.put(player.getUUID(), now);
                player.sendOverlayMessage(Component.translatable("gui.voidheart.shores.precentor_untouched"));
            }
            return false;
        }
        return super.hurtServer(level, source, damage);
    }

    /** Woken, it orders its echoes afresh for the fight. */
    @Override
    public void wake(ServerLevel level)
    {
        if (!isAwake())
        {
            echoSeed = random.nextLong();
            order = null;
            lastMove = RESTING;
        }
        super.wake(level);
    }

    /** Its fall opens the vision over the sea, seen by everyone on the coast. */
    @Override
    public void die(DamageSource source)
    {
        boolean falls = !dead;
        super.die(source);
        if (falls && level() instanceof ServerLevel level)
            ShoresClocks.get(level.getServer()).showVision(level.getServer(), level.getGameTime());
    }

    /** As the fight lays itself out or it falls, what its echoes left in its hall is gone. */
    @Override
    protected void clearMoves(ServerLevel level)
    {
        for (var coin : coins)
            coin.discard();
        coins.clear();
        for (var ring : rings)
            ring.discard();
        rings.clear();
        var citadel = citadel();
        if (citadel != null)
        {
            Weeper.clearTears(level, citadel);
            Ferryman.clearCurrents(level, citadel);
        }
        lastMove = RESTING;
        oar.reset();
    }

    @Override
    protected void moveSeen(byte move)
    {
        if (move != RESTING)
        {
            shownMove = move;
            shownAt = tickCount;
            endedAt = Integer.MAX_VALUE;
        }
        else if (seenMove != RESTING)
            endedAt = tickCount;
        seenMove = move;
    }

    /** On the client, the move whose echo it shows in its hand, or last showed. */
    public byte shownMove()
    {
        return shownMove;
    }

    /** On the client, how fully the echo of a gift shows in its hand, from its cue until it fades once done, 0 to 1. */
    public float echoShown(float partialTicks)
    {
        if (shownMove == RESTING)
            return 0;
        float now = tickCount + partialTicks;
        float shown = Mth.clamp((now - shownAt - CUE - STRIKE_HOLD) / SHOW_TICKS, 0, 1);
        float faded = Mth.clamp((now - endedAt) / FADE_TICKS, 0, 1);
        return shown * (1 - faded);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("echo_seed", echoSeed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        echoSeed = input.getLongOr("echo_seed", 0L);
        order = null;
    }
}
