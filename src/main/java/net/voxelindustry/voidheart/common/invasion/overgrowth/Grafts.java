package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.CollectorDraw;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Barren grafts on Monstrances' stems, the first half of closing an overgrowth. While one takes, every Changeling and Espalier of the overgrowth goes for
 * it, and more are roused now and then out of whoever sleeps in its pods or stands in its Verdure. It takes only with a way in left open to them, as they
 * break nothing. By the pure {@link GraftRules}.
 */
final class Grafts
{
    private static final String BARREN_KEY = "voidheart.overgrowth.graft.barren", WRONG_KEY = "voidheart.overgrowth.graft.wrong", BEARS_KEY = "voidheart.overgrowth.graft.bears",
            SHUT_KEY = "voidheart.overgrowth.graft.shut";
    private static final String SET_KEY = "voidheart.overgrowth.graft.set", LOST_KEY = "voidheart.overgrowth.graft.lost", TAKEN_KEY = "voidheart.overgrowth.graft.taken",
            THROWN_KEY = "voidheart.overgrowth.graft.thrown";
    /** How often it is looked for a way in, how often whoever is near is told there is none, in ticks, and how near that is, in blocks. */
    private static final int    LOOKS_EVERY = 40, TOLD_EVERY = 80;
    private static final double TOLD = 24;
    /** The highest a block may reach and still be walked through, a carpet or a patch of snow, for its own height. */
    private static final double LOW = 0.2;

    private Grafts()
    {
    }

    /** Whoever uses a scion on a Monstrance's stem. */
    static InteractionResult uses(ServerLevel level, ServerPlayer player, ItemStack held, OvergrowthState.Overgrowth overgrowth)
    {
        if (!held.is(GlebeContent.SCION) || overgrowth.age < MonstranceOpening.ENDS)
            return InteractionResult.PASS;
        var refused = refusal(overgrowth, held);
        if (refused != null)
        {
            player.sendOverlayMessage(refused);
            return InteractionResult.FAIL;
        }
        held.consume(1, player);
        OvergrowthTruce.get(level).breaks(player);
        set(level, overgrowth, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static @Nullable Component refusal(OvergrowthState.Overgrowth overgrowth, ItemStack held)
    {
        if (overgrowth.graft != null)
            return Component.translatable(BEARS_KEY);
        var scion = ScionItem.genome(held);
        if (!scion.barren())
            return Component.translatable(BARREN_KEY);
        var wrong = GraftRules.wrong(overgrowth.strains.getFirst(), scion);
        return wrong.isEmpty() ? null : Component.translatable(WRONG_KEY, ComponentUtils.formatList(wrong, Component.literal(", "),
                locus -> Component.translatable("voidheart.glebe.locus." + locus.name().toLowerCase(Locale.ROOT))));
    }

    /** Cuts one into the side of the stem that whoever makes it stands on. */
    static void set(ServerLevel level, OvergrowthState.Overgrowth overgrowth, ServerPlayer by)
    {
        var standing = overgrowth.standing;
        var to = by.position().subtract(standing.position());
        float way = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) - standing.getYRot();
        overgrowth.graft = new OvergrowthState.Graft(0, GraftRules.HEALTH, Math.floorMod(Math.round(way / 90), 4));
        OvergrowthState.get(level).setDirty();
        standing.struckBy(level, by);
        stand(level, overgrowth);
        sound(level, overgrowth, VoidHeartSounds.BARREN_GRAFT_SET);
        sound(level, overgrowth, VoidHeartSounds.MONSTRANCE_FLINCHES);
        Monstrances.tell(level, overgrowth.spot, SET_KEY);
    }

    private static void stand(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        overgrowth.graft.standing = BarrenGraft.stand(level, overgrowth);
    }

    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var graft = overgrowth.graft;
        if (graft == null)
            return;
        if (graft.standing == null || graft.standing.isRemoved())
            stand(level, overgrowth);
        graft.health = graft.standing.getHealth();
        if (graft.taken())
            seat(level, overgrowth.spot);
        if (graft.kept)
            return;
        if (graft.paid >= SutureRules.cost(overgrowth.tally.stage()))
        {
            if (++graft.shuts > SutureRules.SHUTS)
                Autumns.begin(level, overgrowth);
            return;
        }
        if (graft.taken())
        {
            // Counted anew from every time it is paid any
            if (++graft.held > GraftRules.TAKES + GraftRules.STAYS)
                off(level, overgrowth, THROWN_KEY);
            return;
        }
        long now = level.getGameTime();
        if (graft.looked == 0 || now - graft.looked >= LOOKS_EVERY)
        {
            graft.looked = now;
            graft.shut = !WayIn.leads(overgrowth.spot, GraftRules.OPEN_AT, ground(level));
        }
        if (graft.shut)
        {
            if (now - graft.told >= TOLD_EVERY)
            {
                graft.told = now;
                for (var player : level.players())
                    if (player.position().distanceTo(Vec3.atBottomCenterOf(overgrowth.spot)) <= TOLD)
                        player.sendOverlayMessage(Component.translatable(SHUT_KEY));
            }
            return;
        }
        if (GraftRules.rouses(graft.held++))
            rouse(level, overgrowth);
        if (graft.held == GraftRules.TAKES)
        {
            sound(level, overgrowth, VoidHeartSounds.BARREN_GRAFT_TAKES);
            Monstrances.tell(level, overgrowth.spot, TAKEN_KEY);
        }
    }

    // The wound under one that has taken

    /** Has what relays bind to stand in its stem, where there is room for it. */
    private static void seat(ServerLevel level, BlockPos spot)
    {
        for (var at : seats(spot))
            if (level.getBlockState(at).is(InvasionContent.STEM_CUT))
                return;
        for (var at : seats(spot))
        {
            var there = level.getBlockState(at);
            if (there.canBeReplaced() && there.getFluidState().isEmpty())
            {
                level.setBlock(at, InvasionContent.STEM_CUT.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                return;
            }
        }
    }

    private static List<BlockPos> seats(BlockPos spot)
    {
        return List.of(spot.above(), spot.above(2), spot);
    }

    static void unseat(ServerLevel level, BlockPos spot)
    {
        for (var at : seats(spot))
            if (level.getBlockState(at).is(InvasionContent.STEM_CUT))
                level.removeBlock(at, false);
    }

    /** The overgrowth whose stem a taken graft is cut into at a place, or null. */
    static OvergrowthState.@Nullable Overgrowth cutAt(ServerLevel level, BlockPos at)
    {
        for (var overgrowth : OvergrowthState.get(level).overgrowths)
            if (overgrowth.graft != null && overgrowth.graft.taken() && seats(overgrowth.spot).contains(at))
                return overgrowth;
        return null;
    }

    /** How much Contravoid its wound takes now. */
    static int room(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var graft = overgrowth.graft;
        return Math.max(0, Math.min(SutureRules.may(graft.left, level.getGameTime() - graft.fed), SutureRules.cost(overgrowth.tally.stage()) - graft.paid));
    }

    static void pay(ServerLevel level, OvergrowthState.Overgrowth overgrowth, int amount)
    {
        var graft = overgrowth.graft;
        long now = level.getGameTime();
        graft.left = Math.max(0, SutureRules.may(graft.left, now - graft.fed) - amount);
        graft.fed = now;
        var stage = overgrowth.tally.stage();
        int eyes = SutureRules.eyes(SutureRules.share(graft.paid, stage));
        graft.paid += amount;
        int left = SutureRules.eyes(SutureRules.share(graft.paid, stage));
        if (left < eyes && overgrowth.standing != null)
            Monstrances.sound(level, overgrowth.standing.headAt(), VoidHeartSounds.MONSTRANCE_KNITS, 1.2F - 0.05F * (SutureRules.EYES - left));
        graft.held = GraftRules.TAKES;
        OvergrowthState.get(level).setDirty();
    }

    /** What one with no graft on it breathes out, for whatever collectors stand near. */
    static void leak(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        overgrowth.leaks += SutureRules.leak(overgrowth.tally.stage());
        int whole = (int) overgrowth.leaks;
        if (whole == 0)
            return;
        overgrowth.leaks -= whole;
        CollectorDraw.emit(level, overgrowth.spot.above(2), SutureRules.LEAKS_TO, EssenceRegistry.CONTRAVOID, whole);
    }

    private static WayIn.Ground ground(ServerLevel level)
    {
        return new WayIn.Ground()
        {
            @Override
            public boolean clear(BlockPos at)
            {
                var shape = level.getBlockState(at).getCollisionShape(level, at);
                return shape.isEmpty() || shape.max(Direction.Axis.Y) <= LOW;
            }

            @Override
            public boolean holds(BlockPos at)
            {
                var state = level.getBlockState(at);
                var shape = state.getCollisionShape(level, at);
                return !state.getFluidState().isEmpty() || !shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1;
            }
        };
    }

    /** Has its strains walk off whoever sleeps in its pods, long enough or not, then whoever of its hosts stands nearest in its Verdure. */
    static void rouse(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        int left = GraftRules.wave(overgrowth.tally.stage());
        for (var pod : Suitors.pods(level, overgrowth))
            if (left > 0 && pod.wakes(level, overgrowth))
                left--;
        var spot = Vec3.atBottomCenterOf(overgrowth.spot);
        level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(overgrowth.spread + 1), mob -> Changelings.takes(mob) && Sleepwalkers.courted(mob)
                        && level.getBlockState(mob.blockPosition()).getBlock() instanceof VerdureBlock).stream()
                .sorted(Comparator.comparingDouble(mob -> mob.position().distanceToSqr(spot))).limit(left).toList().forEach(mob ->
                {
                    Changelings.graft(level, mob, overgrowth.strains.get(level.getRandom().nextInt(overgrowth.strains.size())));
                    Changelings.sound(mob, VoidHeartSounds.CHANGELING_ROUSE);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AZALEA_LEAVES.defaultBlockState()), mob.getX(), mob.getY(0.8), mob.getZ(), 16, 0.3, 0.3, 0.3, 0.06);
                });
    }

    /** What one of the overgrowth's creatures has to go for before anyone else, or null. */
    static @Nullable BarrenGraft sought(ServerLevel level, Mob host)
    {
        for (var overgrowth : OvergrowthState.get(level).overgrowths)
        {
            var graft = overgrowth.graft;
            if (graft == null || graft.standing == null || !graft.standing.isAlive() || graft.taken())
                continue;
            if (host.position().distanceTo(graft.standing.position()) <= overgrowth.tally.stage().reach + SuitorRules.PAST)
                return graft.standing;
        }
        return null;
    }

    /** Beaten off its stem. */
    static void felled(ServerLevel level, BarrenGraft standing)
    {
        for (var overgrowth : OvergrowthState.get(level).overgrowths)
            if (overgrowth.graft != null && overgrowth.graft.standing == standing)
                off(level, overgrowth, LOST_KEY);
    }

    static void off(ServerLevel level, OvergrowthState.Overgrowth overgrowth, String told)
    {
        var standing = overgrowth.graft.standing;
        sound(level, overgrowth, VoidHeartSounds.BARREN_GRAFT_LOST);
        if (standing != null)
        {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PALE_OAK_LEAVES.defaultBlockState()), standing.getX(), standing.getY(0.5), standing.getZ(), 30,
                    standing.getBbWidth() / 3, 0.3, standing.getBbWidth() / 3, 0.05);
            if (standing.isAlive())
                standing.discard();
        }
        unseat(level, overgrowth.spot);
        overgrowth.graft = null;
        OvergrowthState.get(level).setDirty();
        Monstrances.tell(level, overgrowth.spot, told);
    }

    static void lose(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        off(level, overgrowth, LOST_KEY);
    }

    private static void sound(ServerLevel level, OvergrowthState.Overgrowth overgrowth, SoundEvent sound)
    {
        var at = Vec3.atBottomCenterOf(overgrowth.spot).add(0, BarrenGraft.UP + 0.5, 0);
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, 2, Mth.nextFloat(level.getRandom(), 0.95F, 1.05F));
    }
}
