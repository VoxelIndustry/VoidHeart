package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What a creature remembers of its life, told in its own words once it is over. The {@link AbominationRoster} keeps the moments as they come, the first of
 * each kind alone, and the {@link AbominationLegacy} takes them over at its death.
 */
public final class AbominationMemoir
{
    /** How many ways each moment may be told; which one a creature uses comes from its seed, so it never changes its story. */
    public static final int TELLINGS = 3;
    /** How long a creature lives before it tires of it, and before it has seen it all, in ticks. */
    public static final long WEARY = 20L * 60 * 60;
    public static final long OLD   = WEARY * 12;

    private static final String KEY = "voidheart.memoir.";

    public enum Moment implements StringRepresentable
    {
        /** Never noted: every life starts with it. */
        BORN,
        BREATH,
        MAKER,
        NAMED,
        JARRED,
        LENT,
        CHIME,
        ARMED,
        RIDDEN,
        INDWELT,
        GRAVEN,
        PICKED,
        SEED,
        STRUCK,
        BRINK,
        STUNNED,
        KILL,
        GREAT_KILL,
        MAKER_DIED,
        NETHER,
        END,
        DUNGEONS,
        DAEDALUS,
        SHORES,
        PALATINE,
        REGROWN,
        WEARY,
        OLD,
        // Never noted: every life ends with one of these, told by its cause
        SLAIN,
        DISMISSED,
        JAR_LOST,
        SPENT,
        VANISHED;

        public static final Codec<Moment> CODEC = StringRepresentable.fromEnum(Moment::values);

        /** Whether it is how a life ends, whose title is the cause of the death. */
        public boolean ends()
        {
            return compareTo(SLAIN) >= 0;
        }

        public String titleKey()
        {
            return KEY + getSerializedName();
        }

        public String tellingKey(int telling)
        {
            return titleKey() + "." + telling;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param at     the game time it came at while the creature lives, and how old the creature was once it is dead
     * @param detail who or what it was about, if anyone
     */
    public record Event(Moment moment, long at, Optional<Component> detail)
    {
        public static final Codec<Event> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Moment.CODEC.fieldOf("moment").forGetter(Event::moment),
                Codec.LONG.fieldOf("at").forGetter(Event::at),
                ComponentSerialization.CODEC.optionalFieldOf("detail").forGetter(Event::detail)
        ).apply(instance, Event::new));

        /** One that no longer reads is dropped without the others. */
        public static final Codec<List<Event>> LIST_CODEC = CODEC.listOf().promotePartial(error ->
        {
        });

        /** The moment of a dead creature's as it is kept while it lives, for one made again. */
        Event from(long born)
        {
            return new Event(moment, born + at, detail);
        }

        Event since(long born)
        {
            return new Event(moment, Math.max(0, at - born), detail);
        }
    }

    /**
     * A moment as the timeline shows it.
     *
     * @param age how old the creature was, empty at its birth or if its age was never counted
     */
    public record Told(Moment moment, Optional<Long> age, Component title, Component words)
    {
    }

    private AbominationMemoir()
    {
    }

    /** The whole of a lost creature's life, from its making to its end. */
    public static List<Told> of(AbominationLegacy.Entry entry)
    {
        long seed = entry.design().seed();
        var told = new ArrayList<Told>();
        told.add(new Told(Moment.BORN, Optional.empty(), Component.translatable(Moment.BORN.titleKey()), words(Moment.BORN, seed)));
        for (var event : entry.life())
        {
            Component title = Component.translatable(event.moment().titleKey());
            if (event.detail().isPresent())
                title = Component.translatable(KEY + "about", title, event.detail().get());
            told.add(new Told(event.moment(), entry.lived().map(lived -> event.at()), title, words(event.moment(), seed)));
        }
        var end = AbominationDeaths.endOf(entry.cause());
        told.add(new Told(end, entry.lived(), entry.cause(), words(end, seed)));
        return told;
    }

    private static Component words(Moment moment, long seed)
    {
        return Component.translatable(moment.tellingKey(telling(moment, seed))).withStyle(ChatFormatting.ITALIC);
    }

    /** Which of its tellings a creature of this seed gives a moment, mixed so that one creature doesn't give the same to all. */
    static int telling(Moment moment, long seed)
    {
        long mixed = (seed ^ moment.getSerializedName().hashCode() * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return (int) ((mixed ^ mixed >>> 31) >>> 33) % TELLINGS;
    }

    /** The moment of first setting foot in this dimension, or null for one that isn't worth telling. */
    static @Nullable Moment arrival(ResourceKey<Level> dimension)
    {
        if (dimension == Level.NETHER)
            return Moment.NETHER;
        if (dimension == Level.END)
            return Moment.END;
        if (dimension == VoidDungeons.WORLD_KEY)
            return Moment.DUNGEONS;
        if (dimension == VoidDaedalus.WORLD_KEY)
            return Moment.DAEDALUS;
        if (dimension == VoidShores.WORLD_KEY)
            return Moment.SHORES;
        if (dimension == VoidPalatine.WORLD_KEY)
            return Moment.PALATINE;
        return null;
    }
}
