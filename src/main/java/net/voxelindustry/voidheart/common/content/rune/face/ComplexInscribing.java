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
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Laying a Graven Tablet's complex over the faces around the one it is used on. The first use shows a ghost of where every node would land; using it again on
 * the same face, soon enough and with the tablet unchanged, lays it. The tablet stays a template: each laying pays every node's glyphs again, Graving Ink for
 * each node and each edge, from the inventory and then the pocket's hoard, as a single face rune does.
 */
public final class ComplexInscribing
{
    /** The ghost each player was last shown, waiting for them to confirm it. */
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(ResourceKey<Level> level, RuneFace face, ComplexDesign design, ComplexLayout layout, long until)
    {
        /** The same use on the same tablet, and the complex would still lie just where its ghost showed, the faces around unchanged since. */
        boolean confirms(ServerLevel level, RuneFace face, ComplexDesign design, ComplexLayout layout, long now)
        {
            return this.level == level.dimension() && this.face.equals(face) && this.design.equals(design) && this.layout.equals(layout) && now <= until;
        }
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
            return design.isEmpty() ? InteractionResult.PASS : InteractionResult.SUCCESS;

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
        var surface = ComplexSurfaces.around(level, pos, ComplexLayout.Reach.DEFAULT.steps());
        var layout = ComplexLayout.solve(graph, surface, start);
        if (!layout.complete())
        {
            PENDING.remove(uuid);
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, layout), true));
            return FaceInscribing.refuse(graver, "room");
        }

        long now = level.getGameTime();
        var pending = PENDING.get(uuid);
        if (pending == null || !pending.confirms(level, start, design, layout, now))
        {
            PENDING.put(uuid, new Pending(level.dimension(), start, design, layout, now + RuneBalance.CONFIRM_TICKS));
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(LaidComplex.of(-1, design.nodes(), graph, layout), false));
            graver.sendOverlayMessage(Component.translatable(MODID + ".rune_complex.confirm"));
            return InteractionResult.SUCCESS;
        }
        PENDING.remove(uuid);

        var price = price(design);
        if (!graver.hasInfiniteMaterials())
        {
            var hoard = FaceInscribing.hoard(level, graver);
            if (!FaceInscribing.affords(graver, hoard, price))
                return FaceInscribing.refuse(graver, "price");
            FaceInscribing.pay(graver, hoard, price);
        }

        LaidComplexes.get(level).lay(level, id -> LaidComplex.of(id, design.nodes(), graph, layout), new FacePower(-1, uuid, startCharge(design)));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 1.1F);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.2F);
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
        var charge = new EnumMap<Glyph, Integer>(Glyph.class);
        for (var rune : design.nodes())
            rune.single(GlyphRole.ELEMENT).ifPresent(element -> charge.merge(element, RuneBalance.FACE_START_CHARGE, Integer::sum));
        return charge;
    }
}
