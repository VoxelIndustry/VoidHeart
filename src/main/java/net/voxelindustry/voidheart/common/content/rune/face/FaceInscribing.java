package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Graving the rune of a slate onto a block face, sneaking with the slate in hand. The slate stays a template: each face pays every glyph's price again, and
 * Graving Ink of its own. A Lesser rune takes one face and a Greater one 2x2 faces of one plane, laid as a complex of one rune; where they don't fit, a red
 * ghost shows what did. Ink and shards come from the inventory, then the pocket's hoard; essence from Ravenous Storages carried, then the pocket's reserve.
 */
public final class FaceInscribing
{
    private FaceInscribing()
    {
    }

    /**
     * What graving one face costs, all paid or none: ink, shards of each temper's habit and essence of each element. Profane glyphs are
     * paid in the graver's own corruption, which can always be paid.
     */
    record Price(int ink, Map<CrystalHabit, Integer> shards, Map<EssenceType, Integer> essences, int corruption)
    {
        static Price of(Rune rune)
        {
            return NOTHING.plus(rune).plusInk(RuneBalance.FACE_INK);
        }

        static final Price NOTHING = new Price(0, Map.of(), Map.of(), 0);

        /** This price and every glyph of the rune's. */
        Price plus(Rune rune)
        {
            int ink = this.ink;
            var shards = new EnumMap<CrystalHabit, Integer>(CrystalHabit.class);
            shards.putAll(this.shards);
            var essences = new LinkedHashMap<>(this.essences);
            int corruption = this.corruption;
            for (var placement : rune.placements())
            {
                var glyph = placement.glyph();
                var cost = RuneBalance.cost(glyph);
                switch (cost.payment())
                {
                    case INK -> ink += cost.amount();
                    case SHARD -> shards.merge(glyph.habit(), cost.amount(), Integer::sum);
                    case CORRUPTION -> corruption += cost.amount();
                    case ESSENCE -> essences.merge(GravingTableTile.essenceOf(glyph), cost.amount(), Integer::sum);
                }
            }
            return new Price(ink, shards, essences, corruption);
        }

        Price plusInk(int more)
        {
            return new Price(ink + more, shards, essences, corruption);
        }
    }

    public static InteractionResult inscribe(Player player, ItemStack slate, Rune rune, BlockPos pos, Direction side)
    {
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        if (!(player.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer graver))
            return cast == null ? InteractionResult.PASS : InteractionResult.SUCCESS;
        if (!RuneGates.passes(graver, RuneGates.GRAVEN_FACES))
            return refuse(graver, "research");
        if (cast == null)
            return refuse(graver, "unread");
        if (!rune.of(GlyphRole.TARGET).isEmpty() && !WorldVerbs.alone(cast.element()))
            return refuse(graver, "complex");
        // What the graver's Graven Marks weigh is held back, as at the table
        if (rune.weight() > GravenMarks.bearable(graver))
            return refuse(graver, "heavy");

        var graph = new ComplexGraph(List.of(rune.slate()), List.of());
        int span = graph.span(0);
        // The face clicked and the space before it must be loaded; the surface around them leaves out whatever isn't
        if (!level.isLoaded(pos) || !level.isLoaded(pos.relative(side)))
            return refuse(graver, "room");
        var surface = ComplexSurfaces.around(level, pos, span);
        var start = new RuneFace(pos.immutable(), side);
        var layout = ComplexLayout.solve(graph, surface, start, new ComplexLayout.Reach(0, span + 1));
        var laid = LaidComplexes.get(level);
        if (!layout.complete())
        {
            var ghost = LaidComplex.of(-1, List.of(rune), graph, layout);
            // With no room for the rune at all its ghost would be empty, so it shows the square the rune would cover from the chosen face
            if (ghost.nodes().isEmpty())
                ghost = new LaidComplex(-1, List.of(new LaidComplex.Node(rune, square(start, span))), List.of());
            ServerPlayNetworking.send(graver, new ComplexPayloads.Ghost(ghost, true));
            return refuse(graver, "room");
        }

        var price = Price.of(rune);
        if (!graver.hasInfiniteMaterials())
        {
            var hoard = hoard(level, graver);
            if (!affords(graver, hoard, price))
                return refuse(graver, "price");
            pay(graver, hoard, price);
        }

        var element = rune.single(GlyphRole.ELEMENT).orElseThrow();
        laid.lay(level, id -> LaidComplex.of(id, List.of(rune), graph, layout),
                new FacePower(-1, graver.getUUID(), Map.of(element, RuneBalance.FACE_START_CHARGE)));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.9F, 1.1F);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.4F);
        return InteractionResult.SUCCESS;
    }

    static List<RuneFace> square(RuneFace corner, int span)
    {
        var faces = new ArrayList<RuneFace>(span * span);
        for (int row = 0; row < span; row++)
            for (int column = 0; column < span; column++)
                faces.add(corner.shifted(column, row));
        return faces;
    }

    static InteractionResult refuse(ServerPlayer player, String why)
    {
        player.sendOverlayMessage(Component.translatable(MODID + ".rune_face.refused." + why));
        return InteractionResult.FAIL;
    }

    static PocketHoard.@Nullable Hoard hoard(ServerLevel level, ServerPlayer player)
    {
        if (HoardReach.forbidden(level) || !VoidPocketState.getVoidPocketState(level).hasPocket(player.getUUID()))
            return null;
        return PocketHoard.get(level.getServer()).of(player.getUUID());
    }

    static boolean affords(Player player, PocketHoard.@Nullable Hoard hoard, Price price)
    {
        if (held(player, hoard, FaceInscribing::isInk) < price.ink())
            return false;
        for (var shard : price.shards().entrySet())
            if (held(player, hoard, stack -> GravingMenu.isShardOf(stack, shard.getKey())) < shard.getValue())
                return false;
        for (var essence : price.essences().entrySet())
            if (carriedEssence(player, essence.getKey()) + (hoard == null ? 0 : hoard.reserve().amountOf(essence.getKey())) < essence.getValue())
                return false;
        return true;
    }

    static void pay(ServerPlayer player, PocketHoard.@Nullable Hoard hoard, Price price)
    {
        Corruption.raise(player, price.corruption());
        take(player, hoard, FaceInscribing::isInk, price.ink());
        for (var shard : price.shards().entrySet())
            take(player, hoard, stack -> GravingMenu.isShardOf(stack, shard.getKey()), shard.getValue());
        for (var essence : price.essences().entrySet())
        {
            int left = essence.getValue() - drainCarried(player, essence.getKey(), essence.getValue());
            if (left > 0 && hoard != null)
                hoard.extractEssence(essence.getKey(), left);
        }
    }

    private static boolean isInk(ItemStack stack)
    {
        return stack.is(RuneContent.GRAVING_INK);
    }

    private static long held(Player player, PocketHoard.@Nullable Hoard hoard, Predicate<ItemStack> matches)
    {
        long found = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (matches.test(inventory.getItem(i)))
                found += inventory.getItem(i).getCount();
        if (hoard != null)
            for (var entry : hoard.view().entrySet())
                if (matches.test(entry.getKey().toStack()))
                    found += entry.getValue();
        return found;
    }

    private static void take(Player player, PocketHoard.@Nullable Hoard hoard, Predicate<ItemStack> matches, int count)
    {
        int left = count;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++)
        {
            var stack = inventory.getItem(i);
            if (!matches.test(stack))
                continue;
            int taken = Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
        inventory.setChanged();
        if (left > 0 && hoard != null)
            for (var entry : List.copyOf(hoard.view().entrySet()))
            {
                if (left <= 0)
                    break;
                if (matches.test(entry.getKey().toStack()))
                    left -= (int) hoard.extract(entry.getKey(), Math.min(left, entry.getValue()));
            }
    }

    /** Essence held by Ravenous Storages carried, which keep it on the item. Storages holding the same stack together, each with its own. */
    private static long carriedEssence(Player player, EssenceType essence)
    {
        long found = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
        {
            var stack = inventory.getItem(i);
            var storage = stack.get(VoidHeartDataComponents.ESSENCE_STORAGE);
            if (storage != null && storage.type() == essence)
                found += (long) storage.amount() * stack.getCount();
        }
        return found;
    }

    /**
     * Drains carried storages one at a time: one drawn from a stack is split off it and put back apart, since it no longer holds what the rest do.
     */
    private static int drainCarried(Player player, EssenceType essence, int amount)
    {
        int drained = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && drained < amount; i++)
        {
            var stack = inventory.getItem(i);
            var storage = stack.get(VoidHeartDataComponents.ESSENCE_STORAGE);
            if (storage == null || storage.type() != essence || storage.amount() <= 0)
                continue;
            while (drained < amount && !stack.isEmpty())
            {
                var one = stack.getCount() == 1 ? stack : stack.split(1);
                var copy = storage.copy();
                drained += copy.drain(essence, amount - drained);
                one.set(VoidHeartDataComponents.ESSENCE_STORAGE, copy);
                if (one == stack)
                    break;
                inventory.placeItemBackInInventory(one, Prediction.SERVER_ONLY);
            }
        }
        return drained;
    }
}
