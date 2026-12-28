package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.rune.GearTriggers;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.PetMarkRoster;
import net.voxelindustry.voidheart.common.content.rune.mark.PetMarks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Graven Marks in a tamed creature's flesh, which the test addon opens to wolves and horses through Tide Lore, for a survival owner. A tamed wolf refuses a
 * mark until its owner studied Tide Lore, then eats one fed by hand while its owner eats none, refuses a Heartbreak mark and a second one, and its weight is
 * held back from its owner. An untamed wolf and a tamed cat, outside the addon's tag, are left alone. A Wound mark answers a zombie's blow, rests, gets no
 * answer from its owner's own blow nor once its owner starves. Salt, sneaking, scours it out. The addon's graven litany, the Brine Bond, never answers its
 * trigger: the wolf carrying it breathes under water by the addon's code, the mark's tooltip names it, and a staff of it refuses. The wolf's death frees its
 * owner's tolerance.
 */
public class PetMarkClientTest implements FabricClientGameTest
{
    private static final int    Y     = FLAT_FEET;
    private static final double X     = 0.5;
    private static final double Z     = 0.5;
    private static final double PET_X = X + 2.5;

    private static final Identifier TIDE_LORE = Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "tide_lore");

    private static final Rune WOUND      = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
    private static final Rune HEARTBREAK = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.FIERY, Glyph.BOLT, Glyph.HEARTBREAK);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean gating = VoidHeartConfig.get().researchGating;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                // Midnight, so the zombie never burns: fire quenches a Stillness rune. Not peaceful, where hunger never falls
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("difficulty easy");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                tp(server, X, Y, Z);
                context.waitTicks(5);

                var wolf = tamedWolf(server);
                feeding(context, server, wolf);
                answering(context, server, wolf);
                scouring(server, wolf);
                graven(context, server, wolf);
                death(context, server, wolf);
                foal(context, server);
            }
            finally
            {
                VoidHeartConfig.get().researchGating = gating;
                restoreClient(context, server, saved);
            }
        }
    }

    private static UUID tamedWolf(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var wolf = spawn(minecraft, EntityTypes.WOLF, PET_X, Y, Z);
            wolf.setNoAi(true);
            wolf.setPersistenceRequired();
            wolf.tame(player(minecraft));
            return wolf.getUUID();
        });
    }

    private static void feeding(ClientGameTestContext context, TestServerContext server, UUID wolf)
    {
        VoidHeartConfig.get().researchGating = true;
        server.runOnServer(minecraft -> knowledge(minecraft).getCompleted().remove(TIDE_LORE));
        expect(!feed(context, server, wolf, WOUND), "An owner who never studied Tide Lore should be refused, the mark kept");

        server.runOnServer(minecraft -> knowledge(minecraft).getCompleted().add(TIDE_LORE));
        expect(!feed(context, server, wolf, HEARTBREAK), "A wolf should refuse a Heartbreak mark");
        int bearsBefore = server.computeOnServer(minecraft -> GravenMarks.bearable(player(minecraft)));
        expect(feed(context, server, wolf, WOUND), "A tamed wolf should eat a Wound mark from its owner's hand");
        expect(marks(server, wolf).equals(List.of(WOUND)), "The wolf should carry the mark, carries " + marks(server, wolf));
        int bearsAfter = server.computeOnServer(minecraft -> GravenMarks.bearable(player(minecraft)));
        expect(bearsAfter == bearsBefore - WOUND.weight(), "The mark's weight should be held back from its owner: " + bearsBefore + " -> " + bearsAfter);
        expect(!feed(context, server, wolf, WOUND), "A wolf should refuse a second mark");

        // Creatures the addon doesn't name, or that aren't the player's, are left to what a mark does in hand
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var wild = spawn(minecraft, EntityTypes.WOLF, X - 2.5, Y, Z);
            wild.setNoAi(true);
            var cat = spawn(minecraft, EntityTypes.CAT, X, Y, Z - 2.5);
            cat.setNoAi(true);
            ((TamableAnimal) cat).tame(player);
            holdMark(minecraft, WOUND);
            expect(interact(minecraft, wild) == InteractionResult.PASS, "An untamed wolf should not take a mark");
            expect(interact(minecraft, cat) == InteractionResult.PASS, "A cat, outside the addon's tag, should not take a mark");
            expect(!PetMarks.marked(wild) && !PetMarks.marked(cat), "Neither should carry a mark");
            wild.discard();
            cat.discard();
            player.getInventory().clearContent();
        });
        VoidHeartConfig.get().researchGating = false;
    }

    private static void answering(ClientGameTestContext context, TestServerContext server, UUID wolf)
    {
        var zombie = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, EntityTypes.ZOMBIE, PET_X, Y, Z + 1.5);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            mob.setHealth(200);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            mob.setPersistenceRequired();
            player(minecraft).getFoodData().setFoodLevel(20);
            return mob.getUUID();
        });
        context.waitTicks(5);
        hurtBy(server, wolf, zombie);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A zombie's blow on the wolf should answer its Wound mark and still it");

        unstill(server, zombie);
        hurtBy(server, wolf, zombie);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "The wolf's mark should rest between answers");
        context.waitTicks(GearTriggers.rest(Glyph.WOUND) + 2);

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var hurt = living(minecraft, wolf);
            hurt.damageCooldownTime = 0;
            hurt.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1);
        });
        context.waitTicks(2);
        expect(!stilled(server, zombie), "The owner's own blow should get no answer");

        server.runOnServer(minecraft -> player(minecraft).getFoodData().setFoodLevel(0));
        hurtBy(server, wolf, zombie);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "A starved owner should pay no answer");

        server.runOnServer(minecraft -> player(minecraft).getFoodData().setFoodLevel(20));
        hurtBy(server, wolf, zombie);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A fed owner should pay the answer again");
        server.runOnServer(minecraft ->
        {
            living(minecraft, zombie).discard();
            var hurt = living(minecraft, wolf);
            hurt.setHealth(hurt.getMaxHealth());
        });
    }

    private static void scouring(TestServerContext server, UUID wolf)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            int bears = GravenMarks.bearable(player);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.SALT, 4));
            player.getInventory().setSelectedSlot(0);
            player.setShiftKeyDown(true);
            var result = interact(minecraft, living(minecraft, wolf));
            player.setShiftKeyDown(false);
            expect(result == InteractionResult.SUCCESS, "Salt, sneaking, should scour the wolf's mark, got " + result);
            expect(marks(minecraft, wolf).isEmpty(), "The wolf should carry no mark once scoured");
            expect(player.getInventory().getItem(0).isEmpty(), "Scouring should burn the four salt");
            expect(GravenMarks.bearable(player) == bears + WOUND.weight(), "Scouring should free the owner's tolerance");
        });
    }

    private static void graven(ClientGameTestContext context, TestServerContext server, UUID wolf)
    {
        var brine = Glyph.byId(TestAddon.brineGlyph);
        var bond = new Rune(SlateSize.LESSER, List.of(new Placement(brine, 0, 0, 0), new Placement(Glyph.TOUCH, 3, 1, 0),
                new Placement(Glyph.STILL, 0, 2, 0), new Placement(Glyph.WOUND, 3, 3, 0)));
        var staffBond = new Rune(SlateSize.LESSER, bond.placements().subList(0, 3));
        server.runOnServer(minecraft ->
        {
            var answer = Litanies.matching(minecraft.registryAccess(), bond, RuneCarrier.BODY, id -> true);
            expect(answer != null && answer.id().equals(TestAddon.brineBond), "Brine, a Touch and Still should be the addon's graven litany on a body's slate");
            Litanies.tell(player(minecraft));
        });
        waitForClient(context, 20, "The mark's tooltip should name the Brine Bond", minecraft ->
        {
            var name = Litanies.shownName(bond, RuneCarrier.BODY);
            return name != null && name.getString().equals("Brine Bond");
        });

        expect(feed(context, server, wolf, bond), "The wolf should eat the Brine Bond");
        waitFor(context, server, TestAddon.BOND_PERIOD * 3, "The addon should let the wolf carrying the Brine Bond breathe under water",
                minecraft -> living(minecraft, wolf).hasEffect(MobEffects.WATER_BREATHING));
        server.runOnServer(minecraft ->
        {
            expect(VoidHeartApi.runes().carriesLitany(living(minecraft, wolf), TestAddon.brineBond), "The API should tell the wolf carries the Brine Bond");
            expect(!VoidHeartApi.runes().carriesLitany(player(minecraft), TestAddon.brineBond), "Its owner should not carry it themselves");
            var refused = Litanies.answering(player(minecraft), staffBond, RuneCarrier.STAFF);
            expect(refused != null, "A staff of the Brine Bond should answer as it, to refuse");
            var told = refused.cast().refusalMessage(minecraft.overworld(), player(minecraft));
            expect(told != null && told.getString().equals("It answers only from graven flesh"), "A staff should refuse a graven litany, told " + told);
        });

        var zombie = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, EntityTypes.ZOMBIE, PET_X, Y, Z + 1.5);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            mob.setPersistenceRequired();
            return mob.getUUID();
        });
        context.waitTicks(5);
        hurtBy(server, wolf, zombie);
        // Past the Still glyph's wait, so an answer it held back would have landed
        context.waitTicks(RuneBalance.STILL_WAIT_TICKS + 4);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).entityTags().contains(TestAddon.SOAKED)),
                "A graven litany should never answer its mark's trigger");
        server.runOnServer(minecraft -> living(minecraft, zombie).discard());
    }

    private static void death(ClientGameTestContext context, TestServerContext server, UUID wolf)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            int bears = GravenMarks.bearable(player);
            int weight = PetMarkRoster.get(minecraft).weightOf(player.getUUID());
            expect(weight > 0, "The Brine Bond should weigh on its owner");
            living(minecraft, wolf).kill(minecraft.overworld());
            expect(GravenMarks.bearable(player) == bears + weight, "The wolf's death should free its owner's tolerance");
            expect(PetMarkRoster.get(minecraft).of(wolf).isEmpty(), "The wolf's mark should go with it");
        });
        context.waitTicks(2);
    }

    /** A foal, whose owner no client is told and which nothing else is done with by hand, eats a mark, and refuses a second without its owner eating it. */
    private static void foal(ClientGameTestContext context, TestServerContext server)
    {
        var foal = server.computeOnServer(minecraft ->
        {
            var horse = spawn(minecraft, EntityTypes.HORSE, PET_X, Y, Z);
            horse.setNoAi(true);
            horse.setBaby(true);
            horse.tameWithName(player(minecraft));
            return horse.getUUID();
        });
        context.waitTicks(5);
        expect(feed(context, server, foal, WOUND), "A tamed foal should eat a Wound mark from its owner's hand");
        expect(!feed(context, server, foal, WOUND), "A foal should refuse a second mark");
    }

    // Scene

    /** Feeds a mark by hand, holding the use key on the wolf; whether the wolf took it. The player never eats it. */
    private static boolean feed(ClientGameTestContext context, TestServerContext server, UUID wolf, Rune rune)
    {
        server.runOnServer(minecraft -> holdMark(minecraft, rune));
        var at = server.computeOnServer(minecraft -> living(minecraft, wolf).getBoundingBox().getCenter());
        aimCamera(server, X, Y, Z, at.x, at.y, at.z);
        context.waitTicks(5);
        int playerMarks = server.computeOnServer(minecraft -> GravenMarks.marks(player(minecraft)).size());
        context.getInput().holdKeyFor(options -> options.keyUse, 40);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> GravenMarks.marks(player(minecraft)).size()) == playerMarks, "The player should never eat a mark fed to their wolf");
        return server.computeOnServer(minecraft ->
        {
            var held = player(minecraft).getInventory().getItem(0);
            if (held.isEmpty())
                return true;
            expect(held.is(RuneContent.GRAVEN_MARK) && rune.equals(held.get(VoidHeartDataComponents.RUNE)), "A refused mark should be kept, held " + held);
            player(minecraft).getInventory().clearContent();
            return false;
        });
    }

    private static void holdMark(MinecraftServer minecraft, Rune rune)
    {
        var stack = new ItemStack(RuneContent.GRAVEN_MARK);
        stack.set(VoidHeartDataComponents.RUNE, rune);
        var player = player(minecraft);
        player.getInventory().setItem(0, stack);
        player.getInventory().setSelectedSlot(0);
    }

    private static InteractionResult interact(MinecraftServer minecraft, LivingEntity creature)
    {
        return UseEntityCallback.EVENT.invoker().interact(player(minecraft), minecraft.overworld(), InteractionHand.MAIN_HAND, creature, null);
    }

    /** The zombie hits the wolf, past its grace after an earlier hit, so each call lands. */
    private static void hurtBy(TestServerContext server, UUID wolf, UUID attacker)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var hurt = living(minecraft, wolf);
            hurt.damageCooldownTime = 0;
            hurt.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), 1);
        });
    }

    private static boolean stilled(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(RuneContent.STILLED));
    }

    private static void unstill(TestServerContext server, UUID id)
    {
        server.runOnServer(minecraft -> living(minecraft, id).removeAllEffects());
    }

    private static List<Rune> marks(TestServerContext server, UUID wolf)
    {
        return server.computeOnServer(minecraft -> marks(minecraft, wolf));
    }

    private static List<Rune> marks(MinecraftServer minecraft, UUID wolf)
    {
        return PetMarkRoster.get(minecraft).marksOf(wolf, player(minecraft).getUUID());
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }
}
