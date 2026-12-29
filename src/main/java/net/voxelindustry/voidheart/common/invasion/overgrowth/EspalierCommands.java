package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth espalier raise [<temper>]|grow} stands one bearing a cow, a sheep and a villager where the caller is, its arms of the
 * nearest overgrowth's lineages or all of one temper, or has it rise there. {@code gather} calls three Changelings of the nearest overgrowth together for one
 * at once; {@code strike}, {@code droop|cut low|high|crown} and {@code fall} work the nearest one.
 */
final class EspalierCommands
{
    private static final double REACH = 48;
    private static final String[] ARMS = { "low", "high", "crown" };
    private static final List<EntityType<? extends Mob>> BORNE = List.of(EntityTypes.COW, EntityTypes.SHEEP, EntityTypes.VILLAGER);

    private EspalierCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> espalier()
    {
        var raise = literal("raise").executes(context -> raise(context, null, true));
        for (var temper : List.of(Allele.INERT, Allele.THORNED, Allele.SNARING, Allele.SOPORIFIC, Allele.HUNGRY, Allele.NOURISHING))
            raise.then(literal(temper.name().toLowerCase(Locale.ROOT)).executes(context -> raise(context, temper, true)));
        var droop = literal("droop");
        var cut = literal("cut");
        for (int i = 0; i < ARMS.length; i++)
        {
            int arm = i;
            droop.then(literal(ARMS[arm]).executes(context -> nearest(context, tree -> host(tree, arm, Changelings::kneel))));
            cut.then(literal(ARMS[arm]).executes(context -> nearest(context, tree -> host(tree, arm, Changelings::cut))));
        }
        return literal("espalier")
                .then(raise)
                .then(literal("grow").executes(context -> raise(context, null, false)))
                .then(literal("gather").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                        told(context, Espaliers.gather(level, overgrowth) ? "Three come together" : "No three near one another, or no room for them"))))
                .then(literal("strike").executes(context -> nearest(context, Espalier::strikes)))
                .then(droop)
                .then(cut)
                .then(literal("fall").executes(context -> nearest(context, tree ->
                {
                    tree.fall();
                    return true;
                })));
    }

    private static boolean host(Espalier tree, int arm, Consumer<Mob> does)
    {
        var host = tree.host(arm);
        if (host == null)
            return false;
        does.accept(host);
        return true;
    }

    private static int raise(CommandContext<CommandSourceStack> context, Allele temper, boolean grown)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var at = source.getPosition();
        var overgrowth = OvergrowthState.get(level).nearestOpen(BlockPos.containing(at));
        int seed = level.getRandom().nextInt(1 << 16);
        List<Genome> strains = temper != null ? List.of(OvergrowthCommands.stalk(temper), OvergrowthCommands.stalk(temper), OvergrowthCommands.stalk(temper))
                : overgrowth != null ? Espaliers.strains(overgrowth.strains, seed)
                : List.of(OvergrowthCommands.strain(Allele.STALK, Allele.THORNED), OvergrowthCommands.strain(Allele.CANOPY, Allele.SNARING), OvergrowthCommands.strain(Allele.ROOT, Allele.HUNGRY));
        var hosts = new ArrayList<Mob>();
        for (int arm = 0; arm < BORNE.size(); arm++)
        {
            var host = BORNE.get(arm).create(level, EntitySpawnReason.COMMAND);
            if (host == null)
                return 0;
            host.snapTo(at.x, at.y, at.z, source.getRotation().y, 0);
            level.addFreshEntity(host);
            Changelings.graft(level, host, strains.get(arm));
            hosts.add(host);
        }
        Espalier.raise(level, overgrowth == null ? BlockPos.containing(at) : overgrowth.spot, at, source.getRotation().y, seed, hosts, strains, grown);
        told(context, "An Espalier " + (grown ? "stands" : "rises"));
        return 1;
    }

    private static int nearest(CommandContext<CommandSourceStack> context, Predicate<Espalier> does)
    {
        var at = context.getSource().getPosition();
        var tree = context.getSource().getLevel().getEntitiesOfClass(Espalier.class, new AABB(at, at).inflate(REACH)).stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(at)));
        if (tree.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No Espalier near"));
            return 0;
        }
        if (!does.test(tree.get()))
        {
            context.getSource().sendFailure(Component.literal("Nothing came of it"));
            return 0;
        }
        told(context, "Done");
        return 1;
    }

    private static void told(CommandContext<CommandSourceStack> context, String line)
    {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
    }
}
