package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Everything a making decides about a body: its frame, the blood that filled it, its parts and stops, its calling, and the seed that varies its proportions so
 * that no two look alike. Fixed once made.
 *
 * @param parts each part at most once, in the order they were set
 */
public record AbominationDesign(FrameSize size, FrameForm form, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops, Calling calling, long seed)
{
    public static final Codec<AbominationDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FrameSize.CODEC.fieldOf("size").forGetter(AbominationDesign::size),
            FrameForm.CODEC.fieldOf("form").forGetter(AbominationDesign::form),
            BloodTier.CODEC.fieldOf("blood").forGetter(AbominationDesign::blood),
            AbominationPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(AbominationDesign::parts),
            OrganStop.CODEC.listOf().optionalFieldOf("stops", List.of()).forGetter(design -> List.copyOf(design.stops())),
            Calling.CODEC.optionalFieldOf("calling", Calling.COMPANION).forGetter(AbominationDesign::calling),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(AbominationDesign::seed)
    ).apply(instance, (size, form, blood, parts, stops, calling, seed) -> new AbominationDesign(size, form, blood, parts, stopsOf(stops), calling, seed)));

    public AbominationDesign
    {
        // Saved data may repeat a part; a body holds each once
        var distinct = new ArrayList<AbominationPart>();
        for (var part : parts)
            if (!distinct.contains(part))
                distinct.add(part);
        parts = List.copyOf(distinct);
        stops = stops.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(stops));
    }

    public boolean has(AbominationPart part)
    {
        return parts.contains(part);
    }

    public boolean has(OrganStop stop)
    {
        return stops.contains(stop);
    }

    /** Whether it holds a part of the mod's own of this kind. */
    public boolean has(BuiltInPart part)
    {
        for (var held : parts)
            if (held.kind() == part)
                return true;
        return false;
    }

    /** The parts' whole weight on the blood's budget. */
    public int weight()
    {
        return parts.stream().mapToInt(AbominationPart::weight).sum();
    }

    public AbominationDesign withSeed(long seed)
    {
        return new AbominationDesign(size, form, blood, parts, stops, calling, seed);
    }

    /**
     * Everything but the parts and the seed in one int, for the client to build the body from: 2 bits each of size, blood and calling, a bit per stop
     * from the ninth, and the form's id in the registry in the third byte. Never saved, so the order only has to agree between a client and its server.
     */
    public int pack()
    {
        int bits = size.ordinal() | blood.ordinal() << 4 | calling.ordinal() << 6 | FrameForms.rawId(form) << 16;
        for (var stop : stops)
            bits |= 1 << 8 + stop.ordinal();
        return bits;
    }

    /** Its parts as a bit per part's id in the registry, which both sides agree on. */
    public long partBits()
    {
        return AbominationParts.bits(parts);
    }

    public static AbominationDesign unpack(int bits, long partBits, long seed)
    {
        var parts = AbominationParts.ofBits(partBits);
        var stops = EnumSet.noneOf(OrganStop.class);
        for (var stop : OrganStop.values())
            if ((bits & 1 << 8 + stop.ordinal()) != 0)
                stops.add(stop);
        return new AbominationDesign(pick(FrameSize.values(), bits), FrameForms.byRawId(bits >> 16 & 0xFF), pick(BloodTier.values(), bits >> 4),
                parts, stops, pick(Calling.values(), bits >> 6), seed);
    }

    private static <T> T pick(T[] values, int bits)
    {
        return values[Math.min(values.length - 1, bits & 3)];
    }

    private static Set<OrganStop> stopsOf(List<OrganStop> stops)
    {
        return stops.isEmpty() ? Set.of() : EnumSet.copyOf(stops);
    }
}
