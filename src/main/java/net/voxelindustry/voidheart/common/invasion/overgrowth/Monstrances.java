package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * The overgrowths of a level, each looking out of the Monstrance a garden's bud opened on. The kinds one takes make its stages; with its ground unloaded it
 * takes some of its biome's by itself. A blow does nothing to it but end its truce with whoever dealt it, and have its creatures go for them.
 */
public final class Monstrances
{
    private static final String OPENS_KEY = "voidheart.overgrowth.opens", STAGE_KEY = "voidheart.overgrowth.stage.";
    /** How far everyone is told that one opens, and how far it is heard, in blocks. */
    static final double         TOLD = 128;
    private static final float  LOUD = 3;
    /** How often it looks for room to grow in, and how long it takes no more notice of blows, in ticks. */
    private static final int    ROOM_EVERY = 100, NUMB = 10;
    /** How much of its petals' reach has to be clear of all but leaves, which they push through. */
    private static final float  CLEAR = 0.7F;
    /** How long its ground has to have been unloaded to count, in ticks. */
    private static final int    MISSED = 100;
    /** Whose kinds it takes by itself, the first there are of these. */
    private static final List<MobCategory> TAKES = List.of(MobCategory.CREATURE, MobCategory.AXOLOTLS, MobCategory.WATER_CREATURE, MobCategory.WATER_AMBIENT,
            MobCategory.UNDERGROUND_WATER_CREATURE, MobCategory.MONSTER);

    private Monstrances()
    {
    }

    /** Has a bud open: its garden's planters are spared from here on, whatever becomes of their garden. */
    static OvergrowthState.Overgrowth open(ServerLevel level, OvergrowthState.Bud bud)
    {
        var state = OvergrowthState.get(level);
        var overgrowth = new OvergrowthState.Overgrowth(bud.spot, bud.seed, bud.strains, level.getGameTime());
        float yaw = Math.floorMod(bud.seed, 360) - 180, gaze = 0;
        if (bud.standing != null)
        {
            yaw = bud.standing.getYRot();
            gaze = -bud.standing.getXRot();
        }
        GardenBuds.forget(level, bud);
        state.overgrowths.add(overgrowth);
        state.setDirty();
        overgrowth.standing = Monstrance.stand(level, overgrowth, yaw, gaze);
        for (var planter : GlebeState.get(level).plantersAt(bud.spot))
            OvergrowthTruce.get(level).spare(planter);
        return overgrowth;
    }

    static void tick(ServerLevel level)
    {
        var state = OvergrowthState.get(level);
        for (var overgrowth : List.copyOf(state.overgrowths))
        {
            // One closed or cut down in this very round is one no longer
            if (!state.overgrowths.contains(overgrowth))
                continue;
            if (level.isPositionEntityTicking(overgrowth.spot))
                tick(level, state, overgrowth);
            // Whoever is at the far end of what it threw may be far from it
            if (overgrowth.daughter == null && state.overgrowths.contains(overgrowth))
                Runners.tick(level, state, overgrowth);
        }
    }

    private static void tick(ServerLevel level, OvergrowthState state, OvergrowthState.Overgrowth overgrowth)
    {
        long now = level.getGameTime(), missed = now - overgrowth.seen;
        overgrowth.seen = now;
        state.setDirty();
        if (missed > MISSED && !overgrowth.held)
            catchUp(level, overgrowth, missed);
        if (overgrowth.daughter != null)
        {
            Daughters.tick(level, overgrowth);
            return;
        }
        if (overgrowth.standing == null || overgrowth.standing.isRemoved())
            overgrowth.standing = Monstrance.stand(level, overgrowth, Math.floorMod(overgrowth.seed, 360) - 180, 0);
        if (!overgrowth.held && overgrowth.age < MonstranceOpening.ENDS)
            opens(level, overgrowth, ++overgrowth.age);
        if (overgrowth.age >= MonstranceOpening.ENDS && now % ROOM_EVERY == 0)
            overgrowth.size = room(level, overgrowth.spot, overgrowth.size, overgrowth.tally.stage().ordinal());
        if (!overgrowth.held && overgrowth.age >= MonstranceOpening.ENDS)
        {
            Verdures.tick(level, overgrowth, now % ROOM_EVERY == 0);
            Grafts.tick(level, overgrowth);
            // Its wound shut, it is one no longer
            if (!state.overgrowths.contains(overgrowth))
                return;
            if (overgrowth.graft == null && now % 20 == 0)
                Grafts.leak(level, overgrowth);
            // With a graft on its stem it has eyes for nothing else, but for three already on their way together
            if (overgrowth.graft == null)
                Suitors.tick(level, overgrowth);
            if (overgrowth.graft == null || overgrowth.gathering != null)
                Espaliers.tick(level, overgrowth);
            Nuncios.tick(level, overgrowth);
        }
        overgrowth.standing.follow(overgrowth);
    }

    /** What is heard and thrown as it opens. */
    private static void opens(ServerLevel level, OvergrowthState.Overgrowth overgrowth, int age)
    {
        var heart = overgrowth.standing.headAt();
        for (int sepal = 0; sepal < 3; sepal++)
            if (age == MonstranceOpening.tearsAt(sepal))
            {
                sound(level, heart, VoidHeartSounds.MONSTRANCE_TEARS, 0.85F + sepal * 0.1F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AZALEA_LEAVES.defaultBlockState()), heart.x, heart.y, heart.z, 40, 0.6, 0.7, 0.6, 0.12);
            }
        for (int ring = 0; ring < 2; ring++)
            if (age == MonstranceOpening.springsAt(ring))
                sound(level, heart, VoidHeartSounds.MONSTRANCE_UNFURLS, 1 + ring * 0.15F);
        if (age == MonstranceOpening.LOOKS)
        {
            sound(level, heart, VoidHeartSounds.MONSTRANCE_LOOKS, 1);
            tell(level, overgrowth.spot, OPENS_KEY);
        }
    }

    /** Takes a kind, a petal unrolling for each whole one. False for one it has. */
    static boolean take(ServerLevel level, OvergrowthState.Overgrowth overgrowth, KindTally.Kind kind)
    {
        var before = overgrowth.tally.stage();
        int petals = overgrowth.tally.petals().size();
        if (!overgrowth.tally.take(kind))
            return false;
        var state = OvergrowthState.get(level);
        state.setDirty();
        var daughter = overgrowth.daughter;
        var at = Vec3.atBottomCenterOf(overgrowth.spot).add(0, daughter == null ? 5 : 1, 0);
        if (overgrowth.tally.petals().size() > petals)
            sound(level, at, VoidHeartSounds.MONSTRANCE_UNFURLS, 0.8F);
        // What a daughter takes its mother has too, and it is she who speaks
        if (daughter != null)
        {
            if (state.founded(daughter.mother) instanceof OvergrowthState.Overgrowth mother)
                take(level, mother, kind);
            return true;
        }
        var now = overgrowth.tally.stage();
        if (now != before)
        {
            sound(level, at, VoidHeartSounds.MONSTRANCE_LOOKS, 0.8F);
            tell(level, overgrowth.spot, STAGE_KEY + now.key());
        }
        return true;
    }

    /** Takes what kinds it would have while nobody was near, all without a word. */
    private static void catchUp(ServerLevel level, OvergrowthState.Overgrowth overgrowth, long missed)
    {
        overgrowth.owed += missed;
        int takes = overgrowth.tally.unwatched(overgrowth.owed);
        overgrowth.owed %= KindTally.UNWATCHED;
        var random = new SplittableRandom(overgrowth.seed + overgrowth.tally.taken().size() * 31L);
        for (int i = 0; i < takes; i++)
        {
            var kind = ofBiome(level, overgrowth, random);
            if (kind == null)
                break;
            overgrowth.tally.take(kind);
            if (overgrowth.daughter != null && OvergrowthState.get(level).founded(overgrowth.daughter.mother) instanceof OvergrowthState.Overgrowth mother)
                mother.tally.take(kind);
        }
        overgrowth.age = MonstranceOpening.ENDS;
        Verdures.comesOn(overgrowth, missed);
        if (overgrowth.daughter != null)
        {
            overgrowth.daughter.body = overgrowth.daughter.body.mended(missed / DaughterRules.MENDS);
            // Whoever had cut it had no hand in what comes after
            if (overgrowth.daughter.body.equals(DaughterRules.Body.WHOLE))
                overgrowth.daughter.cutters.clear();
        }
        else
            overgrowth.size = room(level, overgrowth.spot, overgrowth.size, overgrowth.tally.stage().ordinal());
    }

    /** One of its biome's creatures it hasn't taken, or null with none left. */
    private static KindTally.@Nullable Kind ofBiome(ServerLevel level, OvergrowthState.Overgrowth overgrowth, SplittableRandom random)
    {
        var spawns = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, overgrowth.spot);
        for (var category : TAKES)
        {
            var left = spawns.getMobsToSpawn(category).unwrap().stream().map(spawn -> creature(BuiltInRegistries.ENTITY_TYPE.getKey(spawn.value().type()).toString()))
                    .filter(kind -> !overgrowth.tally.has(kind)).distinct().toList();
            if (!left.isEmpty())
                return left.get(random.nextInt(left.size()));
        }
        return null;
    }

    static KindTally.Kind creature(String id)
    {
        return new KindTally.Kind(id, false);
    }

    static KindTally.Kind plant(String id)
    {
        return new KindTally.Kind(id, true);
    }

    /** The largest size up to one it has room for where it stands, never under the one it has. */
    static int room(ServerLevel level, BlockPos spot, int from, int to)
    {
        int size = from;
        while (size < to && clear(level, spot, size + 1))
            size++;
        return size;
    }

    /** Whether nothing but leaves stands where its petals would at a size: under a roof it stays as small as it opened. */
    private static boolean clear(ServerLevel level, BlockPos spot, int size)
    {
        float heart = MonstrancePosture.at(MonstranceOpening.ENDS, size, 0).heartUp();
        int across = Mth.ceil(MonstrancePosture.reach(size) * CLEAR), top = Mth.ceil(MonstrancePosture.top(size));
        for (var at : BlockPos.betweenClosed(spot.offset(-across, (int) heart, -across), spot.offset(across, top, across)))
        {
            int dx = at.getX() - spot.getX(), dz = at.getZ() - spot.getZ();
            if (dx * dx + dz * dz > across * across)
                continue;
            var block = level.getBlockState(at);
            if (!block.is(BlockTags.LEAVES) && !block.getCollisionShape(level, at).isEmpty())
                return false;
        }
        return true;
    }

    static OvergrowthState.@Nullable Overgrowth of(ServerLevel level, Monstrance standing)
    {
        return OvergrowthState.get(level).overgrowths.stream().filter(any -> any.standing == standing).findFirst().orElse(null);
    }

    /** A blow on any part of one: only a player's tells. */
    static boolean struck(ServerLevel level, Monstrance struck, DamageSource source)
    {
        var overgrowth = of(level, struck);
        if (overgrowth == null || !(source.getEntity() instanceof ServerPlayer player))
            return false;
        OvergrowthTruce.get(level).breaks(player);
        if (level.getGameTime() - overgrowth.struck < NUMB)
            return false;
        overgrowth.struck = level.getGameTime();
        struck.struckBy(level, player);
        sound(level, struck.headAt(), VoidHeartSounds.MONSTRANCE_FLINCHES, 1);
        // Nothing calls them off a graft but a blow of their own
        if (!Changelings.harms(level, player) || overgrowth.graft != null)
            return true;
        int reach = overgrowth.tally.stage().reach;
        for (var host : level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(reach), Changelings::holds))
            Changelings.rouse(host, player);
        if (overgrowth.nuncio != null)
            overgrowth.nuncio.struckBy(player);
        return true;
    }

    /** Takes one away as if it had never come, for review. */
    static void forget(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var state = OvergrowthState.get(level);
        state.overgrowths.remove(overgrowth);
        List.copyOf(overgrowth.out).forEach(Suitor::discard);
        Daughters.forget(level, overgrowth);
        state.setDirty();
        if (overgrowth.graft != null && overgrowth.graft.standing != null)
            overgrowth.graft.standing.discard();
        Grafts.unseat(level, overgrowth.spot);
        if (overgrowth.nuncio != null)
            overgrowth.nuncio.discard();
        if (overgrowth.standing != null)
            overgrowth.standing.discard();
    }

    static void tell(ServerLevel level, BlockPos spot, String key)
    {
        tell(level, key, spot);
    }

    /** Has it speak once to everyone near any of a few places. */
    static void tell(ServerLevel level, String key, BlockPos... spots)
    {
        for (var player : level.players())
            for (var spot : spots)
                if (player.distanceToSqr(Vec3.atCenterOf(spot)) <= TOLD * TOLD)
                {
                    VoidVoice.whisper(player, key);
                    break;
                }
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, LOUD, pitch * (0.95F + level.getRandom().nextFloat() * 0.1F));
    }
}
