package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;

import java.util.ArrayList;
import java.util.List;

/**
 * A rune complex as the layout sees it: the slate size of each node, which sets how many faces it covers, and the directed edges between them. Node 0 is the
 * one laid on the face the player chose.
 */
public record ComplexGraph(List<SlateSize> nodes, List<Edge> edges)
{
    public record Edge(int from, int to)
    {
        public static final Codec<Edge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 63).fieldOf("from").forGetter(Edge::from),
                Codec.intRange(0, 63).fieldOf("to").forGetter(Edge::to)
        ).apply(instance, Edge::new));

        public static final StreamCodec<ByteBuf, Edge> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edge::from,
                ByteBufCodecs.VAR_INT, Edge::to,
                Edge::new);
    }

    public ComplexGraph
    {
        nodes = List.copyOf(nodes);
        edges = List.copyOf(edges);
        if (nodes.isEmpty())
            throw new IllegalArgumentException("A complex needs at least one node");
        for (var edge : edges)
            if (edge.from() < 0 || edge.to() < 0 || edge.from() >= nodes.size() || edge.to() >= nodes.size() || edge.from() == edge.to())
                throw new IllegalArgumentException("Bad edge " + edge);
    }

    /**
     * The side of the square of faces a node takes: one face for a Lesser rune, 2x2 for a Greater one, 3x3 for a Supreme one.
     */
    public int span(int node)
    {
        return nodes.get(node).ordinal() + 1;
    }

    public List<Integer> neighbours(int node)
    {
        var found = new ArrayList<Integer>();
        for (var edge : edges)
        {
            if (edge.from() == node && !found.contains(edge.to()))
                found.add(edge.to());
            else if (edge.to() == node && !found.contains(edge.from()))
                found.add(edge.from());
        }
        return found;
    }

    /**
     * A chain of nodes, each pointing at the next.
     */
    public static ComplexGraph chain(SlateSize... sizes)
    {
        var edges = new ArrayList<Edge>();
        for (int i = 1; i < sizes.length; i++)
            edges.add(new Edge(i - 1, i));
        return new ComplexGraph(List.of(sizes), edges);
    }
}
