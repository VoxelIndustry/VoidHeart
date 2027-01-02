package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.factory.ArmouryTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LinePath;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/** What a line at work sounds like and throws off, each station a tick or two after the drum. Which sound comes on which tick is pure and unit tested. */
public final class LineVoices
{
    /** What a station is heard doing. Its sound is asked for only as it is played, so that the rest needs no registry. */
    enum Voice
    {
        HEAVE(() -> VoidHeartSounds.FRAME_PRESS_HEAVE, 0.7F),
        SHUT(() -> VoidHeartSounds.FRAME_PRESS_SHUT, 0.6F),
        RAM(() -> VoidHeartSounds.FRAME_PRESS_RAM, 0.7F),
        PART(() -> VoidHeartSounds.FRAME_PRESS_PART, 0.6F),
        FALL(() -> VoidHeartSounds.FRAME_PRESS_FALL, 0.8F),
        DIP(() -> VoidHeartSounds.BLOOD_VAT_DIP, 0.5F),
        GURGLE(() -> VoidHeartSounds.BLOOD_VAT_GURGLE, 0.6F),
        LIFT(() -> VoidHeartSounds.BLOOD_VAT_LIFT, 0.7F),
        STITCH(() -> VoidHeartSounds.GRAFTING_ARMS_STITCH, 0.35F),
        TAKE(() -> VoidHeartSounds.ARMOURY_TAKE, 0.5F),
        CLASP(() -> VoidHeartSounds.ARMOURY_CLASP, 0.45F),
        DOOR(() -> VoidHeartSounds.QUICKENING_KILN_SHUT, 0.8F),
        ROAR(() -> VoidHeartSounds.KILN_ROAR, 1.2F);

        private final Supplier<SoundEvent> sound;
        private final float                volume;

        Voice(Supplier<SoundEvent> sound, float volume)
        {
            this.sound = sound;
            this.volume = volume;
        }
    }

    private static final int   RAM_EVERY = 2, GURGLE_EVERY = 3, ROAR_EVERY = 2;
    private static final float PITCHES = 0.16F;
    private static final int   SLAM_STEAM = 16, PART_STEAM = 26, SPLASH = 22, DRAINS = 9;

    private LineVoices()
    {
    }

    /** What is heard so many ticks into a beat of a station's work on a body. */
    static @Nullable Voice at(Station station, int number, int beat, int tick)
    {
        return switch (station)
        {
            case PRESS -> beat == PressWork.HEAVE && tick == 1 ? Voice.HEAVE
                    : beat == PressWork.SLAM && tick == (int) PressWork.SLAMMED ? Voice.SHUT
                    : beat == PressWork.PART && tick == 1 ? Voice.PART
                    : beat == PressWork.FALL && tick == 6 ? Voice.FALL
                    : beat > PressWork.SLAM && beat < PressWork.PART && beat % RAM_EVERY == 0 && tick == PressWork.home(number, beat) ? Voice.RAM : null;
            case VAT -> beat == VatWork.DIP && tick == 4 ? Voice.DIP
                    : beat == VatWork.LIFT && tick == 2 ? Voice.LIFT
                    : beat > VatWork.DOWN && beat < VatWork.LIFT && beat % GURGLE_EVERY == 0 && tick == 3 + number % 9 ? Voice.GURGLE : null;
            case ARMS -> beat >= ArmWork.SEW && beat < ArmWork.FRONT_RESTS && beat % 2 == 0 && tick == 5 ? Voice.STITCH : null;
            case ARMOURY -> armed(beat, tick) != null ? armed(beat, tick) : armed(beat - ArmouryWork.SHIELD_AFTER, tick);
            case KILN -> beat == 1 && tick == 5 ? Voice.DOOR : beat > 1 && beat % ROAR_EVERY == 0 && tick == 2 ? Voice.ROAR : null;
            case DRUM -> null;
        };
    }

    /** What handing over one thing sounds like, by the beats since its arm set off for it. */
    private static @Nullable Voice armed(int own, int tick)
    {
        return own == ArmouryWork.PULL && tick == 2 ? Voice.TAKE : own >= ArmouryWork.CLASP && own < ArmouryWork.RESTS && own % 2 == 0 && tick == 5 ? Voice.CLASP : null;
    }

    /** The beats after the weapon's are heard only with a shield to hand over. */
    private static boolean silent(Level level, LinePath.Stop stop, int beat, Voice voice)
    {
        int own = beat - ArmouryWork.SHIELD_AFTER;
        return stop.station() == Station.ARMOURY && (own >= ArmouryWork.SET || own == ArmouryWork.PULL && voice == Voice.TAKE)
                && !(level.getBlockEntity(stop.foot()) instanceof ArmouryTile armoury && armoury.nextShield() >= 0);
    }

    public static void tick(ScoreDrumTile drum)
    {
        var level = drum.getLevel();
        if (level == null)
            return;
        // A quick line may pass two of a beat's ticks in one
        int last = (int) Math.min(1000, Math.floor(drum.into(level.getGameTime())));
        for (int tick = (int) Math.min(999, Math.floor(drum.into(level.getGameTime() - 1))) + 1; tick <= last; tick++)
            tick(drum, level, tick);
    }

    private static void tick(ScoreDrumTile drum, Level level, int tick)
    {
        for (var stop : drum.path().stops())
        {
            var body = drum.run().at(drum.path().cells().get(stop.cell()));
            if (body == null || body.worked() <= 0)
                continue;
            var voice = at(stop.station(), body.number(), body.worked(), tick);
            var middle = Vec3.atBottomCenterOf(stop.foot());
            if (voice != null && !silent(level, stop, body.worked(), voice))
                level.playLocalSound(middle.x, middle.y + 1.5, middle.z, voice.sound.get(), SoundSource.BLOCKS, voice.volume,
                        1 + PITCHES * (Beat.noise(body.number(), 400 + body.worked()) - 0.5F), false);
            thrown(level, stop.station(), stop.foot(), drum.path().way(stop.cell()), body, tick);
        }
    }

    private static void thrown(Level level, Station station, BlockPos foot, Direction way, HungBody body, int tick)
    {
        int beat = body.worked();
        switch (station)
        {
            case PRESS ->
            {
                if (beat == PressWork.SLAM && tick == (int) PressWork.SLAMMED)
                    burst(level, ParticleTypes.CLOUD, foot, way, SLAM_STEAM, 1.05, 1, 2.7, 0.25, 0.06);
                else if (beat == PressWork.PART && tick == 2)
                    burst(level, ParticleTypes.CLOUD, foot, way, PART_STEAM, 0.9, 1.2, 3, 0.3, 0.04);
            }
            case VAT ->
            {
                var crumbs = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());
                double blood = StationGeometry.BLOOD_HIGH / 16.0;
                if ((beat == VatWork.DIP || beat == VatWork.DOWN) && tick == 4)
                    burst(level, crumbs, foot, way, SPLASH, 0.7, blood, blood + 0.15, 0.5, 0.12);
                else if (beat >= VatWork.LIFT && beat <= VatWork.OUT && tick % 5 == 2)
                    burst(level, crumbs, foot, way, DRAINS, 0.6, blood + 0.3, blood + 0.7, 0.35, 0);
            }
            case KILN ->
            {
                var random = level.getRandom();
                double x = foot.getX() + 0.5, y = foot.getY() + StationGeometry.CHIMNEY / 16.0, z = foot.getZ() + 0.5;
                if (tick % 3 == 0)
                    level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x + (random.nextDouble() - 0.5) * 0.7, y, z + (random.nextDouble() - 0.5) * 0.7, 0, 0.07, 0);
                if (random.nextInt(3) == 0)
                    level.addParticle(ParticleTypes.GLOW, x + (random.nextDouble() - 0.5) * 0.8, y + 0.1, z + (random.nextDouble() - 0.5) * 0.8, 0, 0.1, 0);
            }
            case ARMS, ARMOURY, DRUM ->
            {
            }
        }
    }

    /** Throws some up from a box round what hangs in a station, so long to each side along the chain and so wide across it. */
    private static void burst(Level level, ParticleOptions particle, BlockPos foot, Direction way, int count, double along, double low, double high, double across, double speed)
    {
        var random = level.getRandom();
        var aside = way.getClockWise();
        for (int i = 0; i < count; i++)
        {
            double a = (random.nextDouble() * 2 - 1) * along, b = (random.nextDouble() * 2 - 1) * across;
            level.addParticle(particle, foot.getX() + 0.5 + way.getStepX() * a + aside.getStepX() * b, foot.getY() + low + random.nextDouble() * (high - low),
                    foot.getZ() + 0.5 + way.getStepZ() * a + aside.getStepZ() * b, (random.nextDouble() - 0.5) * speed, random.nextDouble() * speed, (random.nextDouble() - 0.5) * speed);
        }
    }
}
