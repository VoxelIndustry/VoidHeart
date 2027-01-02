package net.voxelindustry.voidheart.client.body.farhand;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.body.farhand.FarHand;
import net.voxelindustry.voidheart.common.content.body.farhand.FarWork;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The far hands out now, on this client: its own player's come out as they work, everybody else's as the server tells. A hand goes on to what is near it
 * without going back in, and goes back in once it has had nothing to do for a while.
 */
public final class FarHands
{
    /** How long between two hands of one player heard coming out, in ticks. */
    private static final int   HUSH   = 12;
    private static final float VOLUME = 0.5F;

    private static final Map<Integer, Bearer> BEARERS = new HashMap<>();
    /** What this client's own player last did far off. */
    private static @Nullable FarWork own;

    /** A hand that is out, or coming out or going back. */
    static final class Hand
    {
        final HandSeat             seat;
        final boolean              off;
        final ItemStackRenderState held = new ItemStackRenderState();
        final long                 born;
        long                       worked, turnedAt;
        /** When it was let go, or under 0 while it is at work. */
        long                       letGo = -1;
        Vec3                       touch, from;
        boolean                    full;

        private Hand(HandSeat seat, boolean off, Vec3 touch, long now)
        {
            this.seat = seat;
            this.off = off;
            this.touch = touch;
            from = touch;
            born = worked = now;
            turnedAt = now - (long) HandMotion.TURN;
        }

        float letGoFor(double now)
        {
            return letGo < 0 ? -1 : (float) (now - letGo);
        }

        Vec3 touching(double now)
        {
            return from.lerp(touch, HandMotion.turned((float) (now - turnedAt)));
        }
    }

    private static final class Bearer
    {
        private final List<Hand> hands = new ArrayList<>();
        private @Nullable FarWork seen;
        private long              heard = Long.MIN_VALUE / 2;
    }

    private FarHands()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(FarHands::tick);
    }

    /** This client's own player worked a block, which takes a far hand if it is far enough. */
    public static void worked(FarWork work)
    {
        var player = Minecraft.getInstance().player;
        if (player != null && FarHand.isFar(player, work.at()))
            own = work;
    }

    /** This client's own player used something on nothing in particular, which a few things do to the block looked at. */
    public static void usedAtLook(Minecraft minecraft, InteractionHand hand)
    {
        if (minecraft.level != null && minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
            && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)
            worked(FarHand.used(minecraft.level, hit.getBlockPos(), hit.getDirection(), hand));
    }

    private static void tick(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
        {
            BEARERS.clear();
            own = null;
            return;
        }
        if (minecraft.isPaused() || !level.tickRateManager().runsNormally())
            return;
        long now = level.getGameTime();
        for (var player : level.players())
            tend(minecraft, level, player, now);
        BEARERS.entrySet().removeIf(entry ->
        {
            entry.getValue().hands.removeIf(hand -> HandMotion.gone(hand.letGoFor(now)));
            return !(level.getEntity(entry.getKey()) instanceof Player);
        });
    }

    private static void tend(Minecraft minecraft, ClientLevel level, AbstractClientPlayer player, long now)
    {
        var work = player.isLocalPlayer() ? own : FarHand.lastWork(player);
        var bearer = BEARERS.get(player.getId());
        if (bearer == null)
        {
            if (work == null)
                return;
            BEARERS.put(player.getId(), bearer = new Bearer());
            // Done before this client came to see them
            if (!player.isLocalPlayer() && now - work.when() > HandMotion.LINGER)
                bearer.seen = work;
        }
        boolean shown = player.isAlive() && !player.isInvisible();
        var land = land(level);
        if (work != null && work != bearer.seen && shown)
            put(level, player, bearer, work, land, now);
        bearer.seen = work;
        for (var hand : bearer.hands)
        {
            if (hand.letGo >= 0)
                continue;
            if (!shown || now - hand.worked > HandMotion.LINGER || !hand.seat.stands(land))
            {
                hand.letGo = now;
                continue;
            }
            hold(minecraft, player, hand);
        }
    }

    private static void put(ClientLevel level, AbstractClientPlayer player, Bearer bearer, FarWork work, HandSeat.Land land, long now)
    {
        for (var hand : bearer.hands)
        {
            if (hand.letGo >= 0)
                continue;
            if (hand.off == work.off() && hand.seat.reaches(land, work.at(), work.face()))
            {
                var touch = hand.seat.touch(work.at(), work.face());
                if (!touch.equals(hand.touch))
                {
                    hand.from = hand.touching(now);
                    hand.touch = touch;
                    hand.turnedAt = now;
                }
                hand.worked = now;
                return;
            }
            if (hand.off == work.off())
                hand.letGo = now;
        }
        var seat = HandSeat.beside(land, work.at(), work.face(), player.getEyePosition(), rightArm(player, work.off()));
        bearer.hands.add(new Hand(seat, work.off(), seat.touch(work.at(), work.face()), now));
        if (now - bearer.heard >= HUSH)
        {
            bearer.heard = now;
            sound(level, seat.at(), VoidHeartSounds.FAR_HAND_OUT);
        }
    }

    /** Has a hand carry what its bearer has in that hand now, which isn't drawn on them meanwhile. */
    private static void hold(Minecraft minecraft, AbstractClientPlayer player, Hand hand)
    {
        var stack = player.getItemInHand(hand.off ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        var context = rightArm(player, hand.off) ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                                                 : net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        hand.full = !stack.isEmpty();
        minecraft.getItemModelResolver().updateForLiving(hand.held, stack, context, player);
    }

    private static void sound(ClientLevel level, Vec3 at, SoundEvent sound)
    {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, VOLUME, 0.9F + level.getRandom().nextFloat() * 0.2F, false);
    }

    private static HandSeat.Land land(ClientLevel level)
    {
        return new HandSeat.Land()
        {
            @Override
            public boolean holds(BlockPos at, Direction face)
            {
                return level.getBlockState(at).isFaceSturdy(level, at, face);
            }

            @Override
            public boolean open(BlockPos at)
            {
                return level.getBlockState(at).getCollisionShape(level, at).isEmpty();
            }
        };
    }

    static boolean rightArm(Player player, boolean off)
    {
        return player.getMainArm() == HumanoidArm.RIGHT != off;
    }

    static Map<Integer, List<Hand>> out()
    {
        var out = new HashMap<Integer, List<Hand>>();
        BEARERS.forEach((id, bearer) -> out.put(id, bearer.hands));
        return out;
    }

    /** What one of a player's own hands is away at, or null with it on its wrist. */
    public static @Nullable Away away(Player player, boolean right, float partialTicks)
    {
        var bearer = BEARERS.get(player.getId());
        if (bearer == null)
            return null;
        double now = player.level().getGameTime() + (double) partialTicks;
        Away away = null;
        for (var hand : bearer.hands)
        {
            if (rightArm(player, hand.off) != right)
                continue;
            float out = HandMotion.out((float) (now - hand.born), hand.letGoFor(now));
            if (out > 0 && (away == null || out > away.out))
                away = new Away(out, hand.touching(now));
        }
        return away;
    }

    /**
     * @param out how much of the hand is out of its stain, 0 to 1
     * @param to  what it is at
     */
    public record Away(float out, Vec3 to)
    {
    }
}
