package net.voxelindustry.voidheart.common.content.carving;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.item.LoreItem;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A fragment of one kind of carving, laid on a wall: it begins a carving, or, held on one, fills the cell there or the nearest empty one.
 */
public class CarvingFragmentItem extends LoreItem
{
    private static final Map<CarvingKind, Item> BY_KIND = new EnumMap<>(CarvingKind.class);

    /** The carvings the client was told of, to tell before the server answers whether a fragment will go where it is held. */
    public static Supplier<Collection<Carving>> carvingsOnClient = List::of;

    private final CarvingKind kind;

    public CarvingFragmentItem(Properties properties, CarvingKind kind)
    {
        super(properties, MODID + ".carving_fragment.lore");
        this.kind = kind;
        BY_KIND.put(kind, this);
    }

    public static @Nullable Item of(CarvingKind kind)
    {
        return BY_KIND.get(kind);
    }

    public CarvingKind kind()
    {
        return kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var face = context.getClickedFace();
        var hit = context.getClickLocation();
        if (!(level instanceof ServerLevel server))
        {
            var target = CarvingPlacement.target(kind, carvingsOnClient.get(), pos, face, hit);
            return target instanceof CarvingPlacement.Refusal ? InteractionResult.PASS : InteractionResult.SUCCESS;
        }

        if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(pos, face, context.getItemInHand()))
            return InteractionResult.FAIL;
        var refusal = Carvings.get(server).lay(server, kind, pos, face, hit);
        if (refusal != null)
        {
            // Held to a floor or ceiling, it is simply not used there
            if (context.getPlayer() != null && face.getAxis().isHorizontal())
                context.getPlayer().sendOverlayMessage(Component.translatable(MODID + ".carving.refused." + refusal.name().toLowerCase(java.util.Locale.ROOT)));
            return InteractionResult.FAIL;
        }
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild)
            context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS_SERVER;
    }
}
