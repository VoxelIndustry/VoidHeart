package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.content.rune.DragoonBeamLitany;
import net.voxelindustry.voidheart.common.content.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.litany.FuriousSunMouthLitany;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFangsLitany;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Weighs one cast of each of the star's litanies, by each weight of star, against the Dragoon's Beam and a Klein Star, and reports them into
 * {@code star-balance.txt} in the run folder: on one foe that stands still, on six that charge, on a Fallen Knight in its armour and on a Kernacian Dragoon,
 * which hardens to whatever one thing strikes it, its caster keeping the nearest in their sight. What they deal over their rest is what tells whether one leaves the others no use.
 */
public class StarLitaniesBalanceClientTest implements FabricClientGameTest
{
    private static final int    Y      = FLAT_FEET;
    private static final double HEALTH = 1000;
    /** Longer than any of them lasts, what burns after included. */
    private static final int    WATCHED = 260;

    private record Tried(String name, LitanyCast litany, @Nullable Double weight)
    {
    }

    private record Fight(String name, EntityType<? extends Mob> type, int foes, boolean moves)
    {
    }

    private static final List<Tried> TRIED = List.of(
            new Tried("fangs even", StellarFangsLitany.INSTANCE, 0D), new Tried("fangs dense", StellarFangsLitany.INSTANCE, 1D), new Tried("fangs swollen", StellarFangsLitany.INSTANCE, -1D),
            new Tried("mouth even", FuriousSunMouthLitany.INSTANCE, 0D), new Tried("mouth dense", FuriousSunMouthLitany.INSTANCE, 1D), new Tried("mouth swollen", FuriousSunMouthLitany.INSTANCE, -1D),
            new Tried("dragoon's beam", DragoonBeamLitany.INSTANCE, null), new Tried("klein star", KleinStarLitany.INSTANCE, null));

    private static final List<Fight> FIGHTS = List.of(new Fight("still", EntityTypes.HUSK, 1, false), new Fight("six charge", EntityTypes.HUSK, 6, true),
            new Fight("knight", VoidHeartEntities.FALLEN_KNIGHT, 1, true),
            new Fight("dragoon", VoidHeartEntities.KERNACIAN_DRAGOON, 1, true));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var lines = new ArrayList<String>();
                Map<String, Double> dealt = new HashMap<>();
                for (var tried : TRIED)
                    for (var fight : FIGHTS)
                    {
                        double lost = weigh(context, server, tried, fight);
                        dealt.put(tried.name() + "/" + fight.name(), lost);
                        int cooldown = tried.litany().cooldown();
                        lines.add(String.format(Locale.ROOT, "%-15s %-11s %6.0f a cast  %5.1f a second  %5.0f for a hundred of charge", tried.name(), fight.name(), lost,
                                lost * 20 / cooldown, lost * 100 / tried.litany().demand()));
                    }
                lines.forEach(line -> System.out.println("STAR BALANCE " + line));
                Files.write(Path.of("star-balance.txt"), lines);
                for (var fight : FIGHTS.subList(0, 3))
                    expect(dealt.get("mouth even/" + fight.name()) > dealt.get("dragoon's beam/" + fight.name()) * 2.5,
                            "Expected a Furious Sun Mouth to deal far more than a Dragoon's Beam to " + fight.name() + ": " + lines);
                // Fangs find their foes themselves, so what they deal in their time may not run away from what must be aimed
                expect(perTick(dealt, "still", 0) < perTick(dealt, "still", 6) * 1.75, "Expected Stellar Fangs to leave a Dragoon's Beam its use: " + lines);
                expect(perTick(dealt, "six charge", 0) < perTick(dealt, "six charge", 7), "Expected a Klein Star to be better on a crowd than Stellar Fangs: " + lines);
                expect(dealt.get("mouth dense/still") > dealt.get("mouth even/still") && dealt.get("mouth swollen/still") < dealt.get("mouth even/still"),
                        "Expected a dense star's beam to be best on one foe: " + lines);
            }
            catch (IOException failed)
            {
                throw new AssertionError("Could not write the report", failed);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static double perTick(Map<String, Double> dealt, String fight, int tried)
    {
        return dealt.get(TRIED.get(tried).name() + "/" + fight) / TRIED.get(tried).litany().cooldown();
    }

    private static double weigh(ClientGameTestContext context, TestServerContext server, Tried tried, Fight fight)
    {
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("effect clear @a");
        tp(server, 0.5, Y, 0.5);
        context.waitTicks(3);
        // Hurt by nothing, yet hunted
        server.runCommand("effect give @a resistance 60 4 true");
        server.runCommand("effect give @a fire_resistance 60 0 true");
        var foes = server.computeOnServer(minecraft ->
        {
            RadiantCover.clear();
            var self = player(minecraft).getUUID();
            var stars = Stars.get(minecraft);
            stars.forget(self);
            stars.seed(self);
            var star = stars.of(self);
            star.kindleTo(1, Stars.now(minecraft));
            star.setTrait(StarTrait.WEIGHT, tried.weight() == null ? 0 : tried.weight());
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, tried.litany().example());
            RuneHolders.setCharge(staff, RuneHolders.element(staff), RuneHolders.capacity(staff));
            staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(self, "Somebody"));
            player(minecraft).getInventory().setItem(0, staff);
            player(minecraft).getInventory().setSelectedSlot(0);
            heal(minecraft);

            var made = new ArrayList<Integer>();
            for (int foe = 0; foe < fight.foes(); foe++)
            {
                double aside = fight.foes() == 1 ? 0 : (foe - (fight.foes() - 1) / 2.0) * 2.5;
                var mob = spawn(minecraft, fight.type(), 0.5 + aside, Y, fight.moves() ? 14.5 : 10.5);
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
                mob.setHealth((float) HEALTH);
                mob.setPersistenceRequired();
                mob.setNoAi(!fight.moves());
                if (fight.moves())
                    mob.setTarget(player(minecraft));
                made.add(mob.getId());
            }
            return made;
        });
        look(server, foes);
        context.waitTicks(2);
        server.runOnServer(minecraft -> tried.litany().cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND));
        for (int tick = 0; tick < WATCHED; tick += 2)
        {
            look(server, foes);
            context.waitTicks(2);
        }
        return server.computeOnServer(minecraft -> foes.stream().mapToDouble(id -> minecraft.overworld().getEntity(id) instanceof LivingEntity living
                ? living.getMaxHealth() - living.getHealth() : HEALTH).sum());
    }

    /** Turns the player to the nearest of them, where they stand. */
    private static void look(TestServerContext server, List<Integer> foes)
    {
        var at = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            LivingEntity nearest = null;
            for (int id : foes)
                if (minecraft.overworld().getEntity(id) instanceof LivingEntity foe && foe.isAlive() && (nearest == null || foe.distanceTo(player) < nearest.distanceTo(player)))
                    nearest = foe;
            return nearest == null ? null : nearest.getBoundingBox().getCenter();
        });
        if (at != null)
            aimCamera(server, 0.5, Y, 0.5, at.x, at.y, at.z);
    }
}
