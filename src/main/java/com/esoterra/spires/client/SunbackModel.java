package com.esoterra.spires.client;

import com.esoterra.spires.lizard.Sunback;
import com.esoterra.spires.lizard.body.LizardPose;
import com.esoterra.spires.lizard.body.LizardRig;
import com.esoterra.spires.lizard.body.LizardSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.annotation.Nullable;

/**
 * The Sunback as drawn: its shape laid on its body afresh each frame ({@link LizardPose}), so its back and tail bend as one skin along its spine and each of its
 * six legs reaches from its shoulder to the foot it has set on the stone. The body is worked out smaller than it is; here it gets its size.
 */
public class SunbackModel extends EntityModel<Sunback> {
    private static final double SIZE = LizardSpec.SIZE;
    private final LizardPose pose = new LizardPose(LizardRig.shared());
    private final LizardPose.Inputs in = new LizardPose.Inputs();
    private float partialTick;
    @Nullable private Level level;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    private final Matrix4f matrix = new Matrix4f();
    private final Matrix3f normals = new Matrix3f();
    private final Vector4f p4 = new Vector4f();
    private final Vector3f n3 = new Vector3f();
    private VertexConsumer out;
    private int overlay;
    private float red, green, blue, alpha;
    private boolean burning;

    public SunbackModel() { super(RenderType::entityCutoutNoCull); }

    @Override
    public void prepareMobModel(Sunback e, float limbSwing, float limbSwingAmount, float partialTick) { this.partialTick = partialTick; }

    @Override
    public void setupAnim(Sunback e, float limbSwing, float amount, float age, float netHeadYaw, float headPitch) {
        float pt = partialTick;
        level = e.level();
        burning = e.isOnFire();
        in.jaw = e.yawn(pt);
        in.age = age * 0.8;
        in.seed = e.getId();
        // on a floor it turns its head to what it watches; on a wall it looks ahead
        in.look = e.onFloor() && e.state() != Sunback.SLEEP;
        in.lookYaw = Mth.wrapDegrees(netHeadYaw) * Mth.DEG_TO_RAD;
        in.lookPitch = headPitch * Mth.DEG_TO_RAD;
        in.dying = e.deathTime > 0 ? Math.sqrt(Math.min(1, (e.deathTime + pt - 1) / 20 * 1.6)) : 0;
        pose.compute(e.body(), pt, in, Mth.lerp(pt, e.xOld, e.getX()) / SIZE, Mth.lerp(pt, e.yOld, e.getY()) / SIZE, Mth.lerp(pt, e.zOld, e.getZ()) / SIZE, this::light,
                LevelRenderer.getLightColor(level, e.blockPosition()));
        level = null;
    }

    /** The light where a part of it is, or the brightest beside that if it lies in the stone. */
    private int light(double x, double y, double z) {
        Level l = level;
        if (l == null) return LightTexture.FULL_BRIGHT;
        int cx = Mth.floor(x * SIZE), cy = Mth.floor(y * SIZE), cz = Mth.floor(z * SIZE);
        BlockState state = l.getBlockState(at.set(cx, cy, cz));
        if (!state.isSolidRender(l, at)) return LevelRenderer.getLightColor(l, state, at);
        int best = -1, most = -1;
        for (Direction d : Direction.values()) {
            BlockState s = l.getBlockState(at.set(cx + d.getStepX(), cy + d.getStepY(), cz + d.getStepZ()));
            if (s.isSolidRender(l, at)) continue;
            int c = LevelRenderer.getLightColor(l, s, at), sum = LightTexture.block(c) + LightTexture.sky(c);
            if (sum > most) {
                most = sum;
                best = c;
            }
        }
        return most < 0 ? LevelRenderer.getLightColor(l, state, at.set(cx, cy, cz)) : best;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer consumer, int packedLight, int packedOverlay, float r, float g, float b, float a) {
        if (!pose.ready()) return;
        stack.pushPose();
        // the game's own renderer has turned models upside down and dropped them a little: here they lie in the world as it is
        stack.translate(0, 1.501F, 0);
        stack.scale(-1, -1, 1);
        matrix.set(stack.last().pose());
        normals.set(stack.last().normal());
        stack.popPose();
        out = consumer;
        overlay = packedOverlay;
        red = r;
        green = g;
        blue = b;
        alpha = a;
        pose.emit(this::vertex, LightTexture.FULL_BRIGHT, false);
        out = null;
    }

    private void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
        float s = (float) SIZE;
        matrix.transform(p4.set(x * s, y * s, z * s, 1));
        normals.transform(n3.set(nx, ny, nz));
        out.vertex(p4.x(), p4.y(), p4.z(), red, green, blue, alpha, u, v, overlay, burning ? light & 0xFFFF0000 | 0xF0 : light, n3.x(), n3.y(), n3.z());
    }
}
