package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusBlock;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTomb;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A cliff tomb for review: its front in the escarpment from the foot of its stair, its door from its ledge, a burial chamber with its sarcophagus shut; a
 * player stepping into the chamber raises its husk, which casts its staff's rune after a circle of glyphs, raises its rune shield when hurt, which soaks a
 * light blow and breaks on a hard one, and steps through the walls to come out behind a player out of reach, never leaving its tomb; slain, its
 * sarcophagus holds its gear and the slate graven with its rune, and the tomb is laid back by review.
 */
public class ShoresTombClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int RISE_WAIT_TICKS     = 60;
    private static final int CAST_WAIT_TICKS     = 200;
    private static final int VEIL_WAIT_TICKS     = 400;
    /** How far from the husk's foot the player stands to draw its cast, inside its reach and outside the veil step's. */
    private static final int CAST_STAND          = 4;
    /** Where in the vestibule the player waits for the veil step, how deep from the front. */
    private static final int VESTIBULE_MIDDLE    = 5;
    /** How near behind the player the husk must come out. */
    private static final double BEHIND_NEAR      = 4.5;
    private static final float HARD_BLOW         = 12;
    private static final float LIGHT_BLOW        = 4;
    private static final int   BLOW_GAP_TICKS    = 25;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                // A tomb climbed to from the strand, with the most chambers among the first dominions'
                ShoresTomb tomb = null;
                int dominion = -1;
                for (int each = 0; each < ShoresLanding.SEALED && tomb == null; each++)
                {
                    for (var candidate : plan.tombs(each).tombs())
                    {
                        if (candidate.approach() == ShoresTomb.Approach.FOOT && candidate.chambers().size() >= 2)
                        {
                            tomb = candidate;
                            dominion = each;
                            break;
                        }
                    }
                }
                expect(tomb != null, "Some dominion should have a foot tomb of two chambers or more");
                var t = tomb;
                int d = dominion;
                int index = plan.tombs(d).tombs().indexOf(t);
                var chamber = t.chambers().getFirst();
                var head = new BlockPos(chamber.head()[0], chamber.head()[1], chamber.head()[2]);
                var foot = new BlockPos(chamber.foot()[0], chamber.foot()[1], chamber.foot()[2]);
                int outX = -chamber.slot().headX;
                int outZ = -chamber.slot().headZ;
                int[] box = t.bounds();

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores tomb " + d + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Its front, from the foot of its stair and from off to the side, then its door from its ledge
                int[] door = t.door();
                var end = t.stairEnd();
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(t.x() + (end.u0() + end.u1()) / 2 + 0.5, end.y() + 2, -end.inland() + 4.5,
                        door[0] + 0.5, door[1] + t.height() / 2.0, door[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-tomb-stair");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(door[0] + 18.5, door[1] + 6, door[2] + 16.5, door[0] + 0.5, door[1] + 4, door[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-tomb-front");
                server.runCommand("execute as @a run voidheart shores tomb door " + d + " " + index);
                context.waitTicks(SETTLE_TICKS);
                expect(server.computeOnServer(minecraft -> player(minecraft).getY()) >= t.feet() - 0.01, "The tomb's door command should stand the player on its ledge");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(door[0] + 0.5, door[1] + 0.5, door[2] + 4.5, door[0] + 0.5, door[1] + 2.5, door[2] - 1));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-door");

                // The sarcophagus, shut, its void-walker laid in it with their rune
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var headState = level.getBlockState(head);
                    var footState = level.getBlockState(foot);
                    expect(headState.is(ShoresContent.PALE_SARCOPHAGUS) && headState.getValue(PaleSarcophagusBlock.PART) == PaleSarcophagusBlock.Part.HEAD,
                            "The chamber's niche should hold a sarcophagus's head, not " + headState);
                    expect(footState.is(ShoresContent.PALE_SARCOPHAGUS) && footState.getValue(PaleSarcophagusBlock.PART) == PaleSarcophagusBlock.Part.FOOT,
                            "A sarcophagus's foot should lie before its head, not " + footState);
                    expect(!headState.getValue(PaleSarcophagusBlock.OPEN), "A sarcophagus should lie shut until its husk rises");
                    expect(level.getBlockEntity(head) instanceof PaleSarcophagusTile tile && tile.rune() != null && !tile.risen(),
                            "The sarcophagus's head should hold a rune and its husk not yet risen");
                });
                // Its allicium, hung in a chamber's far corner and drawing the dark on both sides
                var hung = t.allicium().getFirst();
                var bundle = new BlockPos(hung.x(), hung.y(), hung.z());
                var holder = t.chambers().stream().filter(each -> each.holds(hung.x(), hung.y(), hung.z())).findFirst().orElseThrow();
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (var each : t.allicium())
                    {
                        var state = level.getBlockState(new BlockPos(each.x(), each.y(), each.z()));
                        expect(state.is(AlliciumContent.bundle(each.size())) && state.getValue(AmethystClusterBlock.FACING) == Direction.DOWN,
                                "A tomb's allicium should hang from its ceiling, not " + state);
                    }
                    expect(((AlliciumShade.Holder) level).voidheart$alliciumSources().darkAt(hung.x(), hung.y(), hung.z()) > 0,
                            "A tomb's allicium should draw the dark on the server");
                });
                waitForClient(context, SETTLE_TICKS, "The client should draw a tomb's allicium's dark too",
                        minecraft -> ((AlliciumShade.Holder) minecraft.level).voidheart$alliciumSources().darkAt(hung.x(), hung.y(), hung.z()) > 0);
                int[] low = holder.low(), high = holder.high();
                server.runCommand(IN_SHORES + "tp @a " + aimedPose((low[0] + high[0]) / 2.0 + 0.5, low[1], (low[2] + high[2]) / 2.0 + 0.5,
                        bundle.getX() + 0.5, bundle.getY() + 0.5, bundle.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-allicium");
                double standX = foot.getX() + 0.5 + outX * CAST_STAND;
                double standZ = foot.getZ() + 0.5 + outZ * CAST_STAND;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(foot.getX() + 0.5 + outX * 2 + outZ * 1.5, foot.getY() + 0.9, foot.getZ() + 0.5 + outZ * 2 + outX * 1.5,
                        foot.getX() + 0.5 - outX * 0.5, foot.getY() + 0.5, foot.getZ() + 0.5 - outZ * 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-sarcophagus");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(standX, foot.getY(), standZ, foot.getX() + 0.5, foot.getY() + 0.8, foot.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-chamber");

                // A player in survival stepping in raises it
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("effect give @a minecraft:regeneration 1000 2 true");
                server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                server.runCommand("gamemode survival @a");
                waitFor(context, server, RISE_WAIT_TICKS, "The husk should rise once a player steps into its chamber", minecraft -> husk(minecraft, box) != null);
                context.waitTicks(UnraisedHusk.RISE_TICKS / 3);
                context.takeScreenshot("shores-tomb-rising");
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(level.getBlockState(foot).getValue(PaleSarcophagusBlock.OPEN), "The sarcophagus's foot should lie open once its husk rises");
                    var tile = (PaleSarcophagusTile) Objects.requireNonNull(level.getBlockEntity(head));
                    var husk = husk(minecraft, box);
                    expect(tile.risen(), "The sarcophagus should know its husk has risen");
                    expect(Objects.equals(husk.getMainHandItem().get(VoidHeartDataComponents.RUNE), tile.rune()),
                            "The husk's staff should hold the rune its sarcophagus keeps");
                });
                waitFor(context, server, UnraisedHusk.RISE_TICKS + 20, "The husk should finish rising", minecraft -> !husk(minecraft, box).isRising());

                // It casts at a player in its reach after its circle of glyphs
                waitFor(context, server, CAST_WAIT_TICKS, "The husk should draw its circle of glyphs at a player in reach",
                        minecraft -> husk(minecraft, box).act() == UnraisedHusk.Act.TELL);
                context.waitTicks(UnraisedHusk.TELL_TICKS / 2);
                context.takeScreenshot("shores-tomb-tell");
                waitFor(context, server, UnraisedHusk.TELL_TICKS + 20, "The husk should let its rune go after its circle",
                        minecraft -> husk(minecraft, box).act() != UnraisedHusk.Act.TELL);
                context.waitTicks(3);
                context.takeScreenshot("shores-tomb-cast");

                // Its shield: a hard blow raises it, a light one is soaked, a hard one breaks it and lands
                float before = server.computeOnServer(minecraft -> strike(minecraft, box, HARD_BLOW));
                context.waitTicks(BLOW_GAP_TICKS);
                server.runOnServer(minecraft ->
                {
                    var husk = husk(minecraft, box);
                    expect(husk.getHealth() < before, "A hard blow before the shield should land");
                    expect(husk.shielded(), "A blow under " + (int) (100 * 0.85F) + "% of its health should raise its shield");
                });
                float shielded = server.computeOnServer(minecraft -> strike(minecraft, box, LIGHT_BLOW));
                context.waitTicks(4);
                context.takeScreenshot("shores-tomb-shield");
                context.waitTicks(BLOW_GAP_TICKS);
                server.runOnServer(minecraft ->
                {
                    var husk = husk(minecraft, box);
                    expect(husk.getHealth() >= shielded, "The shield should soak a light blow, health " + husk.getHealth() + " from " + shielded);
                    expect(husk.shielded(), "A light blow should leave the shield up");
                });
                float broken = server.computeOnServer(minecraft -> strike(minecraft, box, UnraisedHusk.SHIELD_BREAK + 1));
                context.waitTicks(4);
                server.runOnServer(minecraft ->
                {
                    var husk = husk(minecraft, box);
                    expect(!husk.shielded(), "A hard blow should break the shield");
                    expect(husk.getHealth() < broken, "The blow that breaks the shield should land");
                });

                // Out of its reach in the vestibule, it steps through the walls and comes out behind the player
                double vestibuleZ = -(t.front() + VESTIBULE_MIDDLE) + 0.5;
                server.runCommand(IN_SHORES + "tp @a " + (t.x() + 0.5) + " " + t.feet() + " " + vestibuleZ + " 0 10");
                waitFor(context, server, VEIL_WAIT_TICKS, "The husk should sink into a wall for a player out of its reach",
                        minecraft -> husk(minecraft, box).act() == UnraisedHusk.Act.SINK);
                // Turned for a moment toward where it sinks, and back before it picks where to come out
                var sinking = server.computeOnServer(minecraft -> husk(minecraft, box).position());
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(t.x() + 0.5, t.feet(), vestibuleZ, sinking.x, sinking.y + 1, sinking.z));
                context.waitTicks(UnraisedHusk.ENTRY_MARK / 2);
                context.takeScreenshot("shores-tomb-veil-mark");
                server.runCommand(IN_SHORES + "tp @a " + (t.x() + 0.5) + " " + t.feet() + " " + vestibuleZ + " 0 10");
                waitFor(context, server, UnraisedHusk.ENTRY_MARK + UnraisedHusk.SINK_TICKS + UnraisedHusk.HIDE_TICKS + 20,
                        "The husk should come out of a wall", minecraft -> husk(minecraft, box).act() == UnraisedHusk.Act.EMERGE);
                context.waitTicks(UnraisedHusk.EXIT_MARK - 4);
                // Turned round to see it come out behind
                server.runCommand(IN_SHORES + "tp @a " + (t.x() + 0.5) + " " + t.feet() + " " + vestibuleZ + " 180 10");
                context.waitTicks(4);
                context.takeScreenshot("shores-tomb-emerge");
                server.runCommand(IN_SHORES + "tp @a " + (t.x() + 0.5) + " " + t.feet() + " " + vestibuleZ + " 0 10");
                waitFor(context, server, UnraisedHusk.EMERGE_TICKS + 20, "The husk should step out of the wall",
                        minecraft -> husk(minecraft, box).act() == UnraisedHusk.Act.NONE);
                server.runOnServer(minecraft ->
                {
                    var husk = husk(minecraft, box);
                    var player = player(minecraft);
                    var apart = husk.position().subtract(player.position());
                    expect(apart.horizontalDistance() < BEHIND_NEAR, "The husk should come out near the player, not " + apart.horizontalDistance() + " away");
                    expect(apart.dot(new Vec3(0, 0, 1)) < 0, "The husk should come out behind the player, who faces the door, not at " + apart);
                    expect(husk.inBounds(husk.position(), 0), "The husk should stay inside its tomb, not stand at " + husk.position());
                });

                // Slain, it leaves its staff behind it in no one's hands, and its sarcophagus holds its gear and its slate
                server.runCommand("gamemode spectator @a");
                server.runOnServer(minecraft ->
                {
                    var husk = husk(minecraft, box);
                    husk.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 1000);
                });
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(husk(minecraft, box) == null, "The husk should be slain");
                    var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(box[0] - 2, box[1] - 2, box[2] - 2, box[3] + 3, box[4] + 3, box[5] + 3));
                    expect(drops.stream().noneMatch(item -> item.getItem().is(RuneContent.RUNE_STAFF)), "A husk's staff should never drop");
                    var tile = (PaleSarcophagusTile) Objects.requireNonNull(level.getBlockEntity(head));
                    tile.unpackLootTable(player(minecraft));
                    int stacks = 0;
                    ItemStack slate = ItemStack.EMPTY;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                    {
                        var stack = tile.getItem(slot);
                        if (stack.isEmpty())
                            continue;
                        stacks++;
                        if (stack.is(RuneContent.GREATER_SLATE))
                            slate = stack;
                    }
                    expect(stacks >= 3, "The sarcophagus should hold the walker's gear, not " + stacks + " stacks");
                    expect(Objects.equals(slate.get(VoidHeartDataComponents.RUNE), tile.rune()), "The sarcophagus should hold a slate graven with its husk's rune");
                });
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(foot.getX() + 0.5 + outX * 2 + outZ * 1.5, foot.getY() + 0.9, foot.getZ() + 0.5 + outZ * 2 + outX * 1.5,
                        foot.getX() + 0.5 - outX * 0.5, foot.getY() + 0.5, foot.getZ() + 0.5 - outZ * 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-opened");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(foot.getX() + 0.5 + outX * 1.5 - outZ * 2.5, foot.getY() + 0.4, foot.getZ() + 0.5 + outZ * 1.5 - outX * 2.5,
                        foot.getX() + 0.5, foot.getY() + 0.4, foot.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-tomb-opened-lid");

                // Laid back by review
                server.runCommand("execute as @a run voidheart shores tomb reset");
                context.waitTicks(2);
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(!level.getBlockState(foot).getValue(PaleSarcophagusBlock.OPEN), "A reset sarcophagus should lie shut");
                    expect(!((PaleSarcophagusTile) Objects.requireNonNull(level.getBlockEntity(head))).risen(), "A reset sarcophagus's husk should wait to rise");
                });
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static UnraisedHusk husk(MinecraftServer minecraft, int[] box)
    {
        var level = VoidShores.level(minecraft);
        return level.getEntitiesOfClass(UnraisedHusk.class, new AABB(box[0] - 2, box[1] - 2, box[2] - 2, box[3] + 3, box[4] + 3, box[5] + 3))
                .stream().filter(UnraisedHusk::isAlive).findFirst().orElse(null);
    }

    /** Strikes the husk as the player, returning its health just before. */
    private static float strike(MinecraftServer minecraft, int[] box, float damage)
    {
        var level = VoidShores.level(minecraft);
        var husk = husk(minecraft, box);
        float health = husk.getHealth();
        husk.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), damage);
        return health;
    }
}
