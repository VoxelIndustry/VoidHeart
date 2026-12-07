package net.voxelindustry.voidheart.common.content.eyebottle;

import com.geckolib.util.GeckoLibUtil;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.animation.AnimationController;
import com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.GeoBlockEntity;
import net.voxelindustry.voidheart.common.util.ProfileUtil;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class EyeBottleTile extends TileBase implements GeoBlockEntity
{
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Random                  actRandom = new Random();
    /**
     * What the eye is doing, on the client only.
     */
    @Getter
    private       EyeBottleAct            act;

    @Getter
    private UUID playerID;
    @Getter
    private ResolvableProfile playerProfile;
    private final Map<UUID, Long> lastPlayerHitCache = new HashMap<>();

    public EyeBottleTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.EYE_BOTTLE, pos, state);
    }

    @Override
    public void setLevel(Level world)
    {
        super.setLevel(world);

        refreshPlayerProfile();
    }

    public void setPlayerID(UUID playerID)
    {
        this.playerID = playerID;

        refreshPlayerProfile();
    }

    private void refreshPlayerProfile()
    {
        if (!isServer() || playerID == null)
            return;

        ProfileUtil.resolve(level.getServer(), playerID, profile ->
        {
            playerProfile = profile;
            sync();
        });
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        if (tag.read("playerID", UUIDUtil.CODEC).isPresent())
            playerID = tag.read("playerID", UUIDUtil.CODEC).orElseThrow();

        if (isClient())
            playerProfile = tag.read("ownerProfile", ResolvableProfile.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (playerID != null)
        {
            tag.store("playerID", UUIDUtil.CODEC, playerID);

            if (isServer() && playerProfile != null)
                tag.store("ownerProfile", ResolvableProfile.CODEC, playerProfile);
        }

        super.saveAdditional(tag);
    }

    @Override
    public void registerControllers(ControllerRegistrar controllers)
    {
        var animationController = new AnimationController<EyeBottleTile>("main", this::deployAnimController);
        animationController.setSoundKeyframeHandler(event ->
        {
            var bottle = event.animatable();
            var level = bottle.getLevel();

            if (level != null)
                level.playLocalSound(bottle.getBlockPos(), SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.1F, level.getRandom().nextFloat() * 0.1F + 0.9F, false);
        });
        controllers.add(animationController);
    }

    /**
     * Plays one act to its end, then picks the next.
     */
    protected <E extends EyeBottleTile> PlayState deployAnimController(AnimationTest<E> state)
    {
        var controller = state.controller();
        if (act != null && !controller.hasAnimationFinished())
            return PlayState.CONTINUE;

        act = EyeBottleAct.next(act, actRandom);
        controller.reset();
        return state.setAndContinue(act.animation());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache()
    {
        return this.cache;
    }
}
