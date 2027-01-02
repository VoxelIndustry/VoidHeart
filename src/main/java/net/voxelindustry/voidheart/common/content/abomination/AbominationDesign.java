package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Everything a making decides about a body: its frame, the blood that filled it, its parts and stops, its calling, the seed that varies its proportions so
 * that no two look alike, and the shape it stands in. Fixed once made.
 *
 * @param parts each part at most once, in the order they were set
 * @param graft the strain its graft grows, null without one
 */
public record AbominationDesign(FrameSize size, FrameForm form, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops, Calling calling, long seed,
                                net.voxelindustry.voidheart.common.content.glebe.@org.jspecify.annotations.Nullable Genome graft, BodyShape shape)
{
    public static final Codec<AbominationDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FrameSize.CODEC.fieldOf("size").forGetter(AbominationDesign::size),
            FrameForm.CODEC.fieldOf("form").forGetter(AbominationDesign::form),
            BloodTier.CODEC.fieldOf("blood").forGetter(AbominationDesign::blood),
            AbominationPart.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(AbominationDesign::parts),
            OrganStop.CODEC.listOf().optionalFieldOf("stops", List.of()).forGetter(design -> List.copyOf(design.stops())),
            Calling.CODEC.optionalFieldOf("calling", Calling.COMPANION).forGetter(AbominationDesign::calling),
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(AbominationDesign::seed),
            net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs.GENOME.optionalFieldOf("graft").forGetter(design -> java.util.Optional.ofNullable(design.graft())),
            BodyShape.CODEC.optionalFieldOf("shape", BodyShape.BEAST).forGetter(AbominationDesign::shape)
    ).apply(instance, (size, form, blood, parts, stops, calling, seed, graft, shape) -> new AbominationDesign(size, form, blood, parts, stopsOf(stops), calling, seed,
            graft.orElse(null), shape)));

    /** A design with no graft. */
    public AbominationDesign(FrameSize size, FrameForm form, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops, Calling calling, long seed)
    {
        this(size, form, blood, parts, stops, calling, seed, null);
    }

    /** A design that stands as a beast. */
    public AbominationDesign(FrameSize size, FrameForm form, BloodTier blood, List<AbominationPart> parts, Set<OrganStop> stops, Calling calling, long seed,
                             net.voxelindustry.voidheart.common.content.glebe.@org.jspecify.annotations.Nullable Genome graft)
    {
        this(size, form, blood, parts, stops, calling, seed, graft, BodyShape.BEAST);
    }

    public AbominationDesign
    {
        // Saved data may repeat a part; a body holds each once
        var distinct = new ArrayList<AbominationPart>();
        for (var part : parts)
            if (!distinct.contains(part))
                distinct.add(part);
        parts = List.copyOf(distinct);
        stops = stops.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(stops));
        // A graft part with no strain grows the plain one; a strain with no graft part is dropped
        if (!parts.contains(AbominationPart.GRAFT))
            graft = null;
        else if (graft == null)
            graft = net.voxelindustry.voidheart.common.content.glebe.WildStock.PLAIN;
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

    /** The parts' whole weight on the blood's budget, a heavy graft weighing one more. */
    public int weight()
    {
        return parts.stream().mapToInt(AbominationPart::weight).sum() + (graft == null ? 0 : GraftRules.weight(graft) - AbominationPart.GRAFT.weight());
    }

    public AbominationDesign withSeed(long seed)
    {
        return new AbominationDesign(size, form, blood, parts, stops, calling, seed, graft, shape);
    }

    public AbominationDesign withShape(BodyShape shape)
    {
        return new AbominationDesign(size, form, blood, parts, stops, calling, seed, graft, shape);
    }

    public AbominationDesign withCalling(Calling calling)
    {
        return new AbominationDesign(size, form, blood, parts, stops, calling, seed, graft, shape);
    }

    public AbominationDesign withParts(List<AbominationPart> parts)
    {
        return new AbominationDesign(size, form, blood, parts, stops, calling, seed, graft, shape);
    }

    /** Whether it stands upright, with hands to hold things in. */
    public boolean biped()
    {
        return shape == BodyShape.BIPED;
    }

    /** Its graft's expressed genes, nine bits per locus, or 0 without one: all the client needs to draw it and say what it does. */
    public long graftBits()
    {
        if (graft == null)
            return 0;
        long bits = 0;
        for (var locus : net.voxelindustry.voidheart.common.content.glebe.Locus.values())
            bits |= (long) (net.voxelindustry.voidheart.common.content.glebe.Alleles.rawId(graft.expressed(locus)) + 1) << locus.ordinal() * 9;
        return bits;
    }

    /** The strain sent as {@link #graftBits}, every gene shown and carried alike, or null for none. */
    public static net.voxelindustry.voidheart.common.content.glebe.@org.jspecify.annotations.Nullable Genome graftOf(long bits)
    {
        if (bits == 0)
            return null;
        var loci = net.voxelindustry.voidheart.common.content.glebe.Locus.values();
        var expressed = new net.voxelindustry.voidheart.common.content.glebe.Allele[loci.length];
        for (var locus : loci)
        {
            var allele = net.voxelindustry.voidheart.common.content.glebe.Alleles.byRawId((int) (bits >>> locus.ordinal() * 9 & 511) - 1);
            if (allele == null || allele.locus != locus)
                return null;
            expressed[locus.ordinal()] = allele;
        }
        return net.voxelindustry.voidheart.common.content.glebe.Genome.pure(expressed);
    }

    /**
     * Everything but the parts and the seed in one int, for the client to build the body from: 2 bits each of size, shape, blood and calling, a bit per stop
     * from the ninth, the calling's third bit after them, and the form's id in the registry in the third byte. Never saved, so the order only has to agree between a client and its server.
     */
    public int pack()
    {
        int bits = size.ordinal() | shape.ordinal() << 2 | blood.ordinal() << 4 | (calling.ordinal() & 3) << 6 | calling.ordinal() >> 2 << 12 | FrameForms.rawId(form) << 16;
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
        return unpack(bits, partBits, seed, 0);
    }

    public static AbominationDesign unpack(int bits, long partBits, long seed, long graftBits)
    {
        var parts = AbominationParts.ofBits(partBits);
        var stops = EnumSet.noneOf(OrganStop.class);
        for (var stop : OrganStop.values())
            if ((bits & 1 << 8 + stop.ordinal()) != 0)
                stops.add(stop);
        return new AbominationDesign(pick(FrameSize.values(), bits), FrameForms.byRawId(bits >> 16 & 0xFF), pick(BloodTier.values(), bits >> 4),
                parts, stops, Calling.values()[Math.min(Calling.values().length - 1, bits >> 6 & 3 | (bits >> 12 & 1) << 2)], seed, graftOf(graftBits),
                pick(BodyShape.values(), bits >> 2));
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
