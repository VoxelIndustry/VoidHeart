package net.voxelindustry.voidheart.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.model.armor.VoidArmorModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.armor.UnderFrame;
import net.voxelindustry.voidheart.common.content.armor.UnderFrames;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a frame shows of the Chthonian and Firmament armour seated under it, since it hides the armour itself: each plate's lacing row over a seated piece
 * is cut as a channel of the void, and over Firmament a gold wire runs in it, the pulse leaving the chest, both through {@code armour_void.fsh} as the
 * armour's own channels are. The helmet shows on the helm, the chestplate on the body, the leggings on the legs and the boots on the arms, so a partial
 * set reads at a glance. The maps lie on the frame's skin layout, painted by {@code .claude/tools/frame_seams.lua}.
 */
public final class FrameSeams
{
    /** After the frame's body and its glow, so the channel lies over the cords it replaces. */
    private static final int ORDER_PAST_FRAME = 1;

    /** The armour seated under the frame a player wears, while it is closed round them. */
    public static final RenderStateDataKey<UnderFrame> KEY = RenderStateDataKey.create(() -> "voidheart:under_frame");

    private enum Region
    {
        HEAD,
        BODY,
        ARMS,
        LEGS;

        private final Identifier chthonian = map("chthonian");
        private final Identifier firmament = map("firmament");

        private Identifier map(String material)
        {
            return Identifier.fromNamespaceAndPath(MODID, "textures/entity/void_armor_seams/" + material + "_" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }

        private UnderFrame.Seat seat(UnderFrame under)
        {
            return switch (this)
            {
                case HEAD -> under.helmet();
                case BODY -> under.chestplate();
                case LEGS -> under.leggings();
                case ARMS -> under.boots();
            };
        }
    }

    private FrameSeams()
    {
    }

    public static UnderFrame of(Player player)
    {
        return UnderFrames.of(player);
    }

    public static void submit(VoidArmorModel model, AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords)
    {
        var under = ((FabricRenderState) state).getDataOrDefault(KEY, UnderFrame.NONE);
        if (!under.any())
            return;
        for (var region : Region.values())
        {
            var seat = region.seat(under);
            if (!seat.chthonian())
                continue;
            var map = seat.firmament() ? region.firmament : region.chthonian;
            collector.order(ORDER_PAST_FRAME).submitModel(model, state, poseStack, VoidHeartRenderTypes.armourVoid(map), lightCoords, OverlayTexture.NO_OVERLAY,
                    -1, null, 0);
        }
    }
}
