package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

/**
 * A rune complex as a Graven Tablet holds it, before it is laid: the rune of each slate set into the tablet and the directed edges between them. Node 0 is
 * the one laid on the face the tablet is used on. Edges never join a node to itself, and never twice the same way. Each node also keeps the serial it was set
 * with, never given twice on one tablet, so an edit aimed at one slate never lands on another set at the same place since.
 */
public record ComplexDesign(List<Rune> nodes, List<ComplexGraph.Edge> edges, List<Integer> serials, int nextSerial)
{
    public static final ComplexDesign EMPTY = new ComplexDesign(List.of(), List.of());

    public static final Codec<ComplexDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Rune.CODEC.listOf().optionalFieldOf("nodes", List.of()).forGetter(ComplexDesign::nodes),
            ComplexGraph.Edge.CODEC.listOf().optionalFieldOf("edges", List.of()).forGetter(ComplexDesign::edges),
            Codec.INT.listOf().optionalFieldOf("serials", List.of()).forGetter(ComplexDesign::serials),
            Codec.INT.optionalFieldOf("next_serial", 0).forGetter(ComplexDesign::nextSerial)
    ).apply(instance, ComplexDesign::new));

    /** A design whose nodes are numbered in order, as a tablet saved before nodes kept serials is read. */
    public ComplexDesign(List<Rune> nodes, List<ComplexGraph.Edge> edges)
    {
        this(nodes, edges, List.of(), 0);
    }

    public ComplexDesign
    {
        nodes = List.copyOf(nodes);
        // Serials missing, short or given twice are drawn again in order, past any the tablet already gave
        if (serials.size() != nodes.size() || new HashSet<>(serials).size() != serials.size() || serials.stream().anyMatch(serial -> serial < 0))
        {
            int first = Math.max(nextSerial, serials.stream().mapToInt(serial -> serial + 1).max().orElse(0));
            serials = IntStream.range(first, first + nodes.size()).boxed().toList();
        }
        serials = List.copyOf(serials);
        nextSerial = Math.max(nextSerial, serials.stream().mapToInt(serial -> serial + 1).max().orElse(0));
        // What a saved tablet holds is trusted only as far as it still makes sense
        var kept = new ArrayList<ComplexGraph.Edge>();
        for (var edge : edges)
            if (edge.from() != edge.to() && edge.from() >= 0 && edge.to() >= 0 && edge.from() < nodes.size() && edge.to() < nodes.size() && !kept.contains(edge))
                kept.add(edge);
        edges = List.copyOf(kept);
    }

    public boolean isEmpty()
    {
        return nodes.isEmpty();
    }

    public int size()
    {
        return nodes.size();
    }

    /**
     * Every node's glyphs, and one more for each edge, which is what laying it weighs on whoever lays it.
     */
    public int weight()
    {
        return nodes.stream().mapToInt(Rune::weight).sum() + RuneBalance.EDGE_WEIGHT * edges.size();
    }

    public ComplexGraph graph()
    {
        return new ComplexGraph(nodes.stream().map(Rune::slate).toList(), edges);
    }

    public List<SlateSize> sizes()
    {
        return nodes.stream().map(Rune::slate).toList();
    }

    /** The serial a node was set with, the same until it is lifted. */
    public int serial(int node)
    {
        return serials.get(node);
    }

    public ComplexDesign withNode(Rune rune)
    {
        var next = new ArrayList<>(nodes);
        next.add(rune);
        var numbered = new ArrayList<>(serials);
        numbered.add(nextSerial);
        return new ComplexDesign(next, edges, numbered, nextSerial + 1);
    }

    /**
     * The design without one node and its edges, the nodes after it moving down one.
     */
    public ComplexDesign withoutNode(int node)
    {
        var next = new ArrayList<>(nodes);
        next.remove(node);
        var numbered = new ArrayList<>(serials);
        numbered.remove(node);
        var kept = new ArrayList<ComplexGraph.Edge>();
        for (var edge : edges)
            if (edge.from() != node && edge.to() != node)
                kept.add(new ComplexGraph.Edge(edge.from() > node ? edge.from() - 1 : edge.from(), edge.to() > node ? edge.to() - 1 : edge.to()));
        return new ComplexDesign(next, kept, numbered, nextSerial);
    }

    public ComplexDesign withRune(int node, Rune rune)
    {
        var next = new ArrayList<>(nodes);
        next.set(node, rune);
        return new ComplexDesign(next, edges, serials, nextSerial);
    }

    public boolean linked(int from, int to)
    {
        return edges.contains(new ComplexGraph.Edge(from, to));
    }

    /**
     * The design with the edge from one node to another drawn, or erased where it already was.
     */
    public ComplexDesign toggled(int from, int to)
    {
        var next = new ArrayList<>(edges);
        var edge = new ComplexGraph.Edge(from, to);
        if (!next.remove(edge))
            next.add(edge);
        return new ComplexDesign(nodes, next, serials, nextSerial);
    }

    /** The nodes with an edge into this one. */
    public List<Integer> upstream(int node)
    {
        return edges.stream().filter(edge -> edge.to() == node).map(ComplexGraph.Edge::from).toList();
    }

    /** The nodes this one has an edge into. */
    public List<Integer> downstream(int node)
    {
        return edges.stream().filter(edge -> edge.from() == node).map(ComplexGraph.Edge::to).toList();
    }

    /**
     * Whether every node can be reached from node 0 along edges taken either way, as the layout needs to lay them all.
     */
    public boolean connected()
    {
        if (nodes.isEmpty())
            return true;
        var graph = graph();
        var seen = new HashSet<Integer>();
        var queue = new ArrayDeque<Integer>();
        queue.add(0);
        seen.add(0);
        while (!queue.isEmpty())
            for (int next : graph.neighbours(queue.poll()))
                if (seen.add(next))
                    queue.add(next);
        return seen.size() == nodes.size();
    }
}
