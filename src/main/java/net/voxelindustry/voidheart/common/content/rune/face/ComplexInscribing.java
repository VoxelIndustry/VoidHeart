package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneRubbings;
import net.voxelindustry.voidheart.common.content.works.Purse;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Laying a Graven Tablet's complex over the faces around the one it is used on. The first use shows a ghost of where every node would land; using it again on
 * the same face, soon enough and with the tablet unchanged, lays it. While the ghost shows, sneaking and using the tablet on other faces pins runes 2, 3 and
 * on to them in turn, and the rest are laid around those. The tablet stays a template: each laying pays every node's glyphs again, Graving Ink for
 * each node and each edge, from the inventory and then the hoards the graver may draw on, as a single face rune does.
 */
public final class ComplexInscribing
{
    /** The ghost each player was last shown, waiting for them to confirm it. */
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /**
     * @param pins the faces the player pinned runes 2, 3 and on to, in that order
     */
    private record Pending(ResourceKey<Level> level, RuneFace face, ComplexDesign design, ComplexLayout layout, long until, List<RuneFace> pins)
    {
        /** The same use on the same tablet, and the complex would still lie just where its ghost showed, the faces around unchanged since. */
        boolean confirms(ServerLevel level, RuneFace face, ComplexDesign design, ComplexLayout layout, long now)
        {
            return this.level == level.dimension() && this.face.equals(face) && this.design.equals(design) && this.layout.equals(layout) && now <= until;
        }

        /** Whether its ghost still stands for this tablet, so a sneaking use pins a rune of it rather than starting over. */
        boolean showing(ServerLevel level, ComplexDesign design, long now)
        {
            return this.level == level.dimension() && this.design.equals(design) && now <= until;
        }
    }

    /** The pins as the layout takes them: the first pinned face for node 1, the next for node 2, and so on. */
    private static Map<Integer, RuneFace> pinned(List<RuneFace> pins)
    {
        var byNode = new HashMap<Integer, RuneFace>();
        for (int i = 0; i < pins.size(); i++)
            byNode.put(i + 1, pins.get(i));
        return byNode;
    }

    private ComplexInscribing()
    {
    }

    public static void clear()
    {
        PENDING.clear();
    }

    /** Forgets the ghost a player was shown, as they leave: their client forgot it too, so a use after they come back shows it again first. */
    public static void forget(UUID player)
    {
        PENDING.remove(player);
    }

    public static InteractionResult use(Player player, ItemStack tablet, BlockPos pos, Direction side)
    {
        var design = tablet.getOrDefault(VoidHeartDataComponents.RUNE_COMPLEX, ComplexDesign.EMPTY);
        if (!(player.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer graver))
            return design.isEmpty() && !RuneKeying.gravedOnClient.test(new RuneFace(pos, side)) ? InteractionResult.PASS : InteractionResult.SUCCESS;

        // A blank tablet used on a rune takes a rubbing of its complex instead
        var rubbed = design.isEmpty() ? RuneRubbings.take(level, graver, tablet, new RuneFace(pos.immutable(), side)) : null;
        if (rubbed != null)
            return rubbed;

        var server = level.getServer();
        var uuid = graver.getUUID();
        if (!RuneGates.passes(graver, RuneGates.GRAVEN_FACES))
        {
            PENDING.remove(uuid);
            return FaceInscribing.refuse(graver, "research");
        }
        int largest = ComplexRules.largest(research -> Knowledge.hasCompleted(server, uuid, research));
        int bearable = GravenMarks.bearable(graver);
        var flaw = ComplexRules.flaw(design, largest, bearable);
        if (flaw != null)
        {
            PENDING.remove(uuid);
            graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex.refused." + flaw.key(), flaw.node() + 1, largest));
            return InteractionResult.FAIL;
        }

        var graph = design.graph();
        var start = new RuneFace(pos.immutable(), side);
        long now = level.getGameTime();
        var pending = PENDING.get(uuid);

        // While a ghost shows, sneaking and using the tablet on another face pins the next rune there, or on a pinned face lets it go. On the first rune's
        // face it confirms as a plain use does, pins and all, being the only use that reaches a tablet on a block that opens, as a barrel
        if (graver.isSecondaryUseActive() && pending != null && pending.showing(level, design, now) && !pending.face().equals(start))
            return pin(graver, level, design, pending, start, now);

        var pins = pending != null && pending.showing(level, design, now) && pending.face().equals(start) ? pending.pins() : List.<RuneFace>of();
        var surface = ComplexSurfaces.around(level, pos, ComplexLayout.Reach.DEFAULT.steps());
        var layout = ComplexLayout.solve(graph, surface, start, ComplexLayout.Reach.DEFAULT, pinned(pins));
        if (!layout.complete())
        {
            PENDING.remove(uuid);
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, layout), true));
            return FaceInscribing.refuse(graver, "room");
        }

        if (pending == null || !pending.confirms(level, start, design, layout, now))
        {
            PENDING.put(uuid, new Pending(level.dimension(), start, design, layout, now + RuneBalance.CONFIRM_TICKS, pins));
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, layout), false));
            graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex.confirm"));
            return InteractionResult.SUCCESS;
        }
        PENDING.remove(uuid);

        var price = price(design);
        if (!graver.hasInfiniteMaterials())
        {
            var purse = Purse.of(graver).orElse(null);
            if (!FaceInscribing.affords(graver, purse, price))
                return FaceInscribing.refuse(graver, "price");
            FaceInscribing.pay(graver, purse, price);
        }

        LaidComplexes.get(level).lay(level, id -> LaidComplex.of(id, design.nodes(), graph, layout), new FacePower(-1, uuid, startCharge(design)));
        Milestone.FACE_RUNE.reach(graver);
        if (design.size() > 1)
            Milestone.RUNE_COMPLEX.reach(graver);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 1.1F);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    /**
     * Pins the next unpinned rune of the ghost to a face, or on a face already pinned lets that rune go with those pinned after it, whose places follow
     * from it, and shows the ghost laid out again. A pin the complex can't be laid around is refused and the ghost stays as it was, shown again so it is
     * what a confirming use would lay.
     */
    private static InteractionResult pin(ServerPlayer graver, ServerLevel level, ComplexDesign design, Pending pending, RuneFace face, long now)
    {
        var graph = design.graph();
        List<RuneFace> pins;
        String said;
        int rune;
        int pinnedAt = pending.pins().indexOf(face);
        if (pinnedAt >= 0)
        {
            pins = List.copyOf(pending.pins().subList(0, pinnedAt));
            said = "unpinned";
            rune = pinnedAt + 2;
        }
        else
        {
            if (pending.pins().size() >= design.size() - 1)
            {
                graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex.pinned_all"));
                return InteractionResult.FAIL;
            }
            var more = new ArrayList<>(pending.pins());
            more.add(face);
            pins = List.copyOf(more);
            said = "pinned";
            rune = pins.size() + 1;
        }
        var start = pending.face();
        var surface = ComplexSurfaces.around(level, start.block(), ComplexLayout.Reach.DEFAULT.steps());
        var layout = ComplexLayout.solve(graph, surface, start, ComplexLayout.Reach.DEFAULT, pinned(pins));
        if (!layout.complete())
        {
            // Shown afresh, so kept as long as the client keeps showing it
            PENDING.put(graver.getUUID(), new Pending(pending.level(), pending.face(), pending.design(), pending.layout(), now + RuneBalance.CONFIRM_TICKS, pending.pins()));
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, pending.layout()), false));
            graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex.pin_refused", pins.size() + 1));
            return InteractionResult.FAIL;
        }
        PENDING.put(graver.getUUID(), new Pending(level.dimension(), start, design, layout, now + RuneBalance.CONFIRM_TICKS, pins));
        ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, layout), false));
        graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex." + said, rune));
        return InteractionResult.SUCCESS;
    }

    /**
     * Every node's glyphs and face ink, and ink for each edge.
     */
    static FaceInscribing.Price price(ComplexDesign design)
    {
        var price = FaceInscribing.Price.NOTHING;
        for (var rune : design.nodes())
            price = price.plus(rune).plusInk(RuneBalance.FACE_INK);
        return price.plusInk(RuneBalance.EDGE_INK * design.edges().size());
    }

    /**
     * What a freshly laid complex holds of each element: what one face rune starts with, for each of its runes of that element.
     */
    static Map<Glyph, Integer> startCharge(ComplexDesign design)
    {
        var charge = new java.util.TreeMap<Glyph, Integer>();
        for (var rune : design.nodes())
            rune.single(GlyphRole.ELEMENT).ifPresent(element -> charge.merge(element, RuneBalance.FACE_START_CHARGE, Integer::sum));
        return charge;
    }
}
