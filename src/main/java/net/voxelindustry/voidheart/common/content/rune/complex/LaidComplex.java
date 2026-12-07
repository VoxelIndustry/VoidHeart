package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A complex as it lies in the world: each node's rune and the faces it covers, and each line's faces between the nodes it joins. Also what a ghost shows, where
 * the nodes that never fit are left out.
 */
public record LaidComplex(int id, List<Node> nodes, List<Line> lines)
{
    /**
     * @param faces in rows along {@link RuneFace#down()} from the corner the rune's top left sits on, as {@link ComplexLayout} lays them
     * @param key   the item the rune is keyed to, so it acts only on that kind and its place takes only that kind, or null for any
     */
    public record Node(Rune rune, List<RuneFace> faces, @Nullable Identifier key)
    {
        public static final Codec<Node> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Rune.CODEC.fieldOf("rune").forGetter(Node::rune),
                RuneFace.CODEC.listOf().fieldOf("faces").forGetter(Node::faces),
                Identifier.CODEC.optionalFieldOf("key").forGetter(node -> Optional.ofNullable(node.key()))
        ).apply(instance, (rune, faces, key) -> new Node(rune, faces, key.orElse(null))));

        public static final StreamCodec<RegistryFriendlyByteBuf, Node> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodecWithRegistries(Rune.CODEC), Node::rune,
                RuneFace.STREAM_CODEC.apply(ByteBufCodecs.list()), Node::faces,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), node -> Optional.ofNullable(node.key()),
                (rune, faces, key) -> new Node(rune, faces, key.orElse(null)));

        public Node(Rune rune, List<RuneFace> faces)
        {
            this(rune, faces, null);
        }

        public Node keyed(@Nullable Identifier key)
        {
            return new Node(rune, faces, key);
        }

        public int span()
        {
            return (int) Math.round(Math.sqrt(faces.size()));
        }
    }

    /**
     * @param from  the node it flows out of, an index into {@link #nodes}
     * @param to    the node it flows into
     * @param faces the faces it crosses, from {@code from} to {@code to}
     */
    public record Line(int from, int to, List<RuneFace> faces)
    {
        public static final Codec<Line> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("from").forGetter(Line::from),
                Codec.INT.fieldOf("to").forGetter(Line::to),
                RuneFace.CODEC.listOf().fieldOf("faces").forGetter(Line::faces)
        ).apply(instance, Line::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Line::from,
                ByteBufCodecs.VAR_INT, Line::to,
                RuneFace.STREAM_CODEC.apply(ByteBufCodecs.list()), Line::faces,
                Line::new);
    }

    public static final Codec<LaidComplex> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(LaidComplex::id),
            Node.CODEC.listOf().fieldOf("nodes").forGetter(LaidComplex::nodes),
            Line.CODEC.listOf().optionalFieldOf("lines", List.of()).forGetter(LaidComplex::lines)
    ).apply(instance, LaidComplex::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, LaidComplex> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LaidComplex::id,
            Node.STREAM_CODEC.apply(ByteBufCodecs.list()), LaidComplex::nodes,
            Line.STREAM_CODEC.apply(ByteBufCodecs.list()), LaidComplex::lines,
            LaidComplex::new);

    public LaidComplex
    {
        nodes = List.copyOf(nodes);
        lines = List.copyOf(lines);
    }

    /**
     * The chunk it is kept with and sent from, packed: the one under its first rune's first face. Its other runes may lie in the chunks around.
     */
    public long home()
    {
        return ChunkPos.pack(nodes.getFirst().faces().getFirst().block());
    }

    /**
     * What a layout lays, giving each node the rune of the same index. Nodes the layout never reached are left out, and lines join the nodes as renumbered.
     */
    public static LaidComplex of(int id, List<Rune> runes, ComplexGraph graph, ComplexLayout layout)
    {
        var nodes = new ArrayList<Node>();
        var index = new int[graph.nodes().size()];
        for (int node = 0; node < index.length; node++)
        {
            var faces = layout.nodes().get(node);
            index[node] = faces == null ? -1 : nodes.size();
            if (faces != null)
                nodes.add(new Node(runes.get(node), faces));
        }
        var lines = new ArrayList<Line>();
        for (int edge = 0; edge < layout.lines().size(); edge++)
        {
            var joined = graph.edges().get(edge);
            lines.add(new Line(index[joined.from()], index[joined.to()], layout.lines().get(edge)));
        }
        return new LaidComplex(id, nodes, lines);
    }
}
