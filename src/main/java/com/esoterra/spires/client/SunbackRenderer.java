package com.esoterra.spires.client;

import com.esoterra.spires.Spires;
import com.esoterra.spires.lizard.Sunback;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Draws the Sunback where its body lies, in the skin of its land, with its eyes shut while it sleeps. */
public class SunbackRenderer extends MobRenderer<Sunback, SunbackModel> {
    private static final String[] SKINS = {"green", "sand", "red", "pale"};
    private static final ResourceLocation[] AWAKE = skins(""), ASLEEP = skins("_asleep");

    private static ResourceLocation[] skins(String suffix) {
        ResourceLocation[] r = new ResourceLocation[SKINS.length];
        for (int i = 0; i < r.length; i++) r[i] = new ResourceLocation(Spires.MOD_ID, "textures/entity/sunback/" + SKINS[i] + suffix + ".png");
        return r;
    }

    public SunbackRenderer(EntityRendererProvider.Context ctx) { super(ctx, new SunbackModel(), 1.8F); }

    @Override
    public ResourceLocation getTextureLocation(Sunback e) {
        // now and then it blinks; in the sun it dozes off for a while
        boolean shut = e.state() == Sunback.SLEEP || e.isDeadOrDying() || (e.tickCount + e.getId() * 13) % 130 < 4 || e.state() == Sunback.BASK && (e.tickCount / 200 + e.getId()) % 3 == 0;
        return (shut ? ASLEEP : AWAKE)[e.skin()];
    }

    /** Its body lies in the world as it is, turned and bent already. */
    @Override
    protected void setupRotations(Sunback e, PoseStack pose, float bob, float bodyYaw, float partialTick) {}
}
