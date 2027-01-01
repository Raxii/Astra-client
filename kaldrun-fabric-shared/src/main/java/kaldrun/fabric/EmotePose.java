package kaldrun.fabric;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kaldrun.common.emote.Emote;
import kaldrun.common.emote.EmoteWheel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Aplica el emote en curso al modelo del propio jugador. Los demás no lo ven. */
public final class EmotePose {

    private static final float BODY_LENGTH = 12;

    private EmotePose() {
    }

    private static Emote current(Entity entity) {
        KaldrunClientMod mod = KaldrunClientMod.get();
        return mod == null || entity != Minecraft.getInstance().player ? null : mod.client.emotes.playing(System.nanoTime());
    }

    /** Todos los jugadores comparten modelo y Minecraft no restaura estos valores en cada cuadro. */
    public static void reset(PlayerModel<?> model) {
        for (ModelPart part : new ModelPart[] {model.head, model.body}) {
            part.x = 0;
            part.z = 0;
            part.zRot = 0;
        }
    }

    public static void model(Entity entity, PlayerModel<?> model) {
        Emote emote = current(entity);
        if (emote == null) {
            return;
        }
        EmoteWheel wheel = KaldrunClientMod.get().client.emotes;
        float time = wheel.seconds(System.nanoTime());
        float weight = emote.weight(time);
        turn(model.head, emote.rotation(Emote.Bone.HEAD, time), weight);
        turn(model.body, emote.rotation(Emote.Bone.BODY, time), weight);
        turn(model.rightArm, emote.rotation(Emote.Bone.RIGHT_ARM, time), weight);
        turn(model.leftArm, emote.rotation(Emote.Bone.LEFT_ARM, time), weight);
        turn(model.rightLeg, emote.rotation(Emote.Bone.RIGHT_LEG, time), weight);
        turn(model.leftLeg, emote.rotation(Emote.Bone.LEFT_LEG, time), weight);
        bendAtHips(model);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    private static void turn(ModelPart part, float[] to, float weight) {
        if (to != null) {
            part.xRot += (to[0] - part.xRot) * weight;
            part.yRot += (to[1] - part.yRot) * weight;
            part.zRot += (to[2] - part.zRot) * weight;
        }
    }

    /**
     * Minecraft gira el torso por el cuello. Aquí se gira por la cadera: el cuello se desplaza y arrastra cabeza y
     * hombros, de modo que las piernas siguen unidas al cuerpo.
     */
    private static void bendAtHips(PlayerModel<?> model) {
        ModelPart body = model.body;
        if (body.xRot == 0 && body.yRot == 0 && body.zRot == 0) {
            return;
        }
        Quaternionf turn = new Quaternionf().rotationZYX(body.zRot, body.yRot, body.xRot);
        Vector3f neck = new Vector3f(0, BODY_LENGTH, 0).sub(turn.transform(new Vector3f(0, BODY_LENGTH, 0)));
        for (ModelPart part : new ModelPart[] {model.head, model.rightArm, model.leftArm, body}) {
            Vector3f moved = turn.transform(new Vector3f(part.x, part.y, part.z)).add(neck);
            part.setPos(moved.x, moved.y, moved.z);
        }
    }

    public static void root(Entity entity, PoseStack pose) {
        Emote emote = current(entity);
        if (emote != null) {
            float time = KaldrunClientMod.get().client.emotes.seconds(System.nanoTime());
            float[] root = emote.root(time);
            pose.translate(0, root[0], 0);
            pose.mulPose(Axis.YP.rotation(root[1]));
        }
    }
}
