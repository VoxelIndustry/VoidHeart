package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.SickleItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.SplittableRandom;
import java.util.function.DoubleSupplier;

/**
 * The bud a garden of three lineages showing Teeming brings up in the end, where its plants bow: rolled for once a minute, grown only while its ground
 * ticks, and either cut before its time is out or not, when it opens ({@link Monstrances}). Cut with a sickle it leaves its seed; beaten down it leaves
 * nothing. Either way the garden falls back to sprouts.
 */
public final class GardenBuds
{
    private static final int    MINUTE = 1200;
    /** How far everyone is told of one, and how far somebody is faced from, in blocks. */
    private static final double TOLD = 96, FACED = 48;
    /** How much a player has to beat one to fell it without a sickle. */
    static final float          TOUGH = 60;
    /** How long a felled one lies before it falls apart, in ticks. */
    public static final int     LIES = 76;
    private static final String COMES_KEY = "voidheart.overgrowth.bud.comes";

    private GardenBuds()
    {
    }

    static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(GardenBuds::tick);
        Autumns.register();
    }

    private static void tick(ServerLevel level)
    {
        if (!GlebeState.growsIn(level))
            return;
        var state = OvergrowthState.get(level);
        if (level.getGameTime() % MINUTE == 0)
            roll(level, level.getRandom()::nextDouble);
        for (var bud : List.copyOf(state.buds))
            if (level.isPositionEntityTicking(bud.spot))
                tick(level, state, bud);
        Monstrances.tick(level);
        Autumns.tick(level);
    }

    /** Has every garden that may bud do so if what is rolled for it is under its chance, and gives back how many did. */
    static int roll(ServerLevel level, DoubleSupplier rolled)
    {
        int came = 0;
        for (var garden : GlebeState.get(level).gardensReady(level))
            if (level.isPositionEntityTicking(garden.spot()) && rolled.getAsDouble() < TeemingRoll.chance(garden.ripe()) && plant(level, garden.spot(), garden.strains()))
                came++;
        return came;
    }

    /** Brings one up at a spot, and lets everyone near know. False where another stands too near. */
    static boolean plant(ServerLevel level, BlockPos spot, List<Genome> strains)
    {
        var state = OvergrowthState.get(level);
        if (!state.roomAt(spot))
            return false;
        state.buds.add(new OvergrowthState.Bud(spot.immutable(), level.getRandom().nextInt(), strains, 0, -1, true, 0));
        state.setDirty();
        var at = Vec3.atBottomCenterOf(spot);
        sound(level, at, VoidHeartSounds.GARDEN_BUD_BREAKS, 2);
        for (var player : level.players())
            if (player.distanceToSqr(at) <= TOLD * TOLD)
                VoidVoice.whisper(player, COMES_KEY);
        return true;
    }

    private static void tick(ServerLevel level, OvergrowthState state, OvergrowthState.Bud bud)
    {
        if (bud.standing == null || bud.standing.isRemoved())
            bud.standing = GardenBud.stand(level, bud);
        state.setDirty();
        if (bud.fallen >= 0)
        {
            if (++bud.fallen >= LIES)
                crumble(level, state, bud);
        }
        else if (!bud.held && bud.grown >= BudPosture.GROWS)
        {
            Monstrances.open(level, bud);
            return;
        }
        else if (!bud.held)
        {
            bud.grown++;
            if (bud.grown % BudPosture.pace(bud.grown) == 1)
                sound(level, bud.standing.position(), VoidHeartSounds.GARDEN_BUD_SWELLS, 0.5F + bud.grown / (float) BudPosture.GROWS);
        }
        bud.standing.follow(bud);
    }

    /** Whoever it faces in the end: the nearest player who can be. */
    static @Nullable Player faced(ServerLevel level, Vec3 from)
    {
        return level.getNearestPlayer(from.x, from.y, from.z, FACED, EntitySelector.NO_SPECTATORS);
    }

    /** A blow on one, from any part of it: only a player's tells, and a sickle's takes it off its stem at once. */
    static boolean struck(ServerLevel level, GardenBud struck, DamageSource source, float amount)
    {
        var bud = of(level, struck);
        if (bud == null || bud.fallen >= 0 || !(source.getEntity() instanceof Player player) || amount <= 0)
            return false;
        if (source.getDirectEntity() == player && player.getMainHandItem().getItem() instanceof SickleItem)
        {
            OvergrowthRewards.budCut(level, bud.spot);
            fell(level, bud, true);
            return true;
        }
        bud.harm += amount;
        sound(level, struck.position(), SoundEvents.CROP_BREAK, 1);
        if (bud.harm >= TOUGH)
            fell(level, bud, false);
        return true;
    }

    static boolean cut(ServerLevel level, GardenBud struck)
    {
        var bud = of(level, struck);
        if (bud == null || bud.fallen >= 0)
            return false;
        OvergrowthRewards.budCut(level, bud.spot);
        fell(level, bud, true);
        return true;
    }

    private static OvergrowthState.@Nullable Bud of(ServerLevel level, GardenBud standing)
    {
        return OvergrowthState.get(level).buds.stream().filter(bud -> bud.standing == standing).findFirst().orElse(null);
    }

    /** Parts its stem: its head falls, and what shows Teeming in its garden goes back to sprouts. */
    static void fell(ServerLevel level, OvergrowthState.Bud bud, boolean whole)
    {
        bud.fallen = 0;
        bud.whole = whole;
        OvergrowthState.get(level).setDirty();
        if (bud.standing != null)
            bud.standing.follow(bud);
        var at = Vec3.atBottomCenterOf(bud.spot);
        sound(level, at, SoundEvents.SHEEP_SHEAR, 1.4F);
        sound(level, at, VoidHeartSounds.GARDEN_BUD_CUT, 2);
        GlebeState.get(level).setBackTeeming(level, bud.spot);
    }

    private static void crumble(ServerLevel level, OvergrowthState state, OvergrowthState.Bud bud)
    {
        state.buds.remove(bud);
        var at = bud.standing == null ? Vec3.atCenterOf(bud.spot) : bud.standing.fallenAt();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), at.x, at.y, at.z, 60, 0.6, 0.4, 0.6, 0.05);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), bud.spot.getX() + 0.5, bud.spot.getY() + 0.8,
                bud.spot.getZ() + 0.5, 24, 0.2, 0.7, 0.2, 0.02);
        sound(level, at, SoundEvents.AZALEA_LEAVES_BREAK, 1.2F);
        if (bud.whole)
        {
            var seed = new ItemEntity(level, at.x, at.y, at.z, ScionItem.of(BudSeed.of(bud.grown, bud.strains, new SplittableRandom(bud.seed))));
            seed.setDefaultPickUpDelay();
            level.addFreshEntity(seed);
        }
        if (bud.standing != null)
            bud.standing.discard();
    }

    /** Takes one away as if it had never come, for review. */
    static void forget(ServerLevel level, OvergrowthState.Bud bud)
    {
        var state = OvergrowthState.get(level);
        state.buds.remove(bud);
        state.setDirty();
        if (bud.standing != null)
            bud.standing.discard();
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume)
    {
        level.playSound(null, at.x, at.y + 1, at.z, sound, SoundSource.BLOCKS, volume, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }
}
