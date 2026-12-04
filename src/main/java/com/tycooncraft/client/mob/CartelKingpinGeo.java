package com.tycooncraft.client.mob;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

import java.util.HashMap;
import java.util.Map;

/** 자동 생성 (scripts/gen_cartel.py) — 직접 수정하지 말 것 */
public final class CartelKingpinGeo {
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition p_root = mesh.getRoot();
        PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-9F, -19F, -5F, 18F, 17F, 10F).texOffs(0, 136).addBox(-10F, -20F, -5.5F, 20F, 3F, 11F).texOffs(62, 136).addBox(-5F, -17F, -5.4F, 10F, 13F, 1F).texOffs(60, 220).addBox(-3F, -19F, -5.6F, 6F, 3F, 1F).texOffs(74, 220).addBox(-2F, -17F, -5.6F, 4F, 3F, 1F).texOffs(22, 226).addBox(5.5F, -16F, -5.6F, 2F, 2F, 1F).texOffs(0, 150).addBox(-9.5F, -3F, -5.5F, 19F, 3F, 11F).texOffs(84, 220).addBox(-2F, -3F, -6F, 4F, 3F, 1F).texOffs(20, 230).addBox(-5F, -18F, -6.3F, 1F, 1F, 1F).texOffs(24, 230).addBox(-6F, -18F, -6.5F, 1F, 1F, 1F).texOffs(28, 230).addBox(4F, -18F, -6.3F, 1F, 1F, 1F).texOffs(32, 230).addBox(5F, -18F, -6.5F, 1F, 1F, 1F).texOffs(36, 230).addBox(-4.25F, -16.8F, -6.3F, 1F, 1F, 1F).texOffs(40, 230).addBox(-5.2F, -16.4F, -6.5F, 1F, 1F, 1F).texOffs(44, 230).addBox(3.25F, -16.8F, -6.3F, 1F, 1F, 1F).texOffs(48, 230).addBox(4.2F, -16.4F, -6.5F, 1F, 1F, 1F).texOffs(52, 230).addBox(-3.5F, -15.6F, -6.3F, 1F, 1F, 1F).texOffs(56, 230).addBox(-4.4F, -14.8F, -6.5F, 1F, 1F, 1F).texOffs(60, 230).addBox(2.5F, -15.6F, -6.3F, 1F, 1F, 1F).texOffs(64, 230).addBox(3.4F, -14.8F, -6.5F, 1F, 1F, 1F).texOffs(68, 230).addBox(-2.75F, -14.4F, -6.3F, 1F, 1F, 1F).texOffs(72, 230).addBox(-3.6F, -13.2F, -6.5F, 1F, 1F, 1F).texOffs(76, 230).addBox(1.75F, -14.4F, -6.3F, 1F, 1F, 1F).texOffs(80, 230).addBox(2.6F, -13.2F, -6.5F, 1F, 1F, 1F).texOffs(84, 230).addBox(-2F, -13.2F, -6.3F, 1F, 1F, 1F).texOffs(88, 230).addBox(-2.8F, -11.6F, -6.5F, 1F, 1F, 1F).texOffs(92, 230).addBox(1F, -13.2F, -6.3F, 1F, 1F, 1F).texOffs(96, 230).addBox(1.8F, -11.6F, -6.5F, 1F, 1F, 1F).texOffs(100, 230).addBox(-1.25F, -12F, -6.3F, 1F, 1F, 1F).texOffs(104, 230).addBox(-2F, -10F, -6.5F, 1F, 1F, 1F).texOffs(108, 230).addBox(0.25F, -12F, -6.3F, 1F, 1F, 1F).texOffs(112, 230).addBox(1F, -10F, -6.5F, 1F, 1F, 1F).texOffs(30, 220).addBox(-1.5F, -10.5F, -6.9F, 3F, 4F, 1F), PartPose.offsetAndRotation(0F, 8F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__lapel_0 = p_body.addOrReplaceChild("lapel_0", CubeListBuilder.create().texOffs(48, 164).addBox(-1.5F, 0F, -0.5F, 3F, 12F, 1F), PartPose.offsetAndRotation(-5.5F, -19F, -5.6F, 0F, 0F, 0.18F));
        PartDefinition p_body__lapel_1 = p_body.addOrReplaceChild("lapel_1", CubeListBuilder.create().texOffs(56, 164).addBox(-1.5F, 0F, -0.5F, 3F, 12F, 1F), PartPose.offsetAndRotation(5.5F, -19F, -5.6F, 0F, 0F, -0.18F));
        PartDefinition p_body__coat = p_body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(0, 212).addBox(-7F, -2F, 3F, 14F, 4F, 4F).texOffs(64, 164).addBox(-11F, -2F, -4F, 4F, 4F, 9F).texOffs(90, 164).addBox(7F, -2F, -4F, 4F, 4F, 9F).texOffs(60, 150).addBox(-11F, 1F, 5F, 22F, 13F, 1F).texOffs(56, 0).addBox(-12F, 1F, -3F, 2F, 14F, 9F).texOffs(78, 0).addBox(10F, 1F, -3F, 2F, 14F, 9F), PartPose.offsetAndRotation(0F, -20F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__coat__coat_tail = p_body__coat.addOrReplaceChild("coat_tail", CubeListBuilder.create().texOffs(0, 178).addBox(-11F, 0F, -0.5F, 22F, 12F, 1F).texOffs(32, 47).addBox(-12F, 0F, -8.5F, 2F, 10F, 9F).texOffs(54, 47).addBox(10F, 0F, -8.5F, 2F, 10F, 9F), PartPose.offsetAndRotation(0F, 14F, 5.5F, 0F, 0F, 0F));
        PartDefinition p_body__backpack = p_body.addOrReplaceChild("backpack", CubeListBuilder.create().texOffs(76, 47).addBox(-6F, -4F, 0F, 12F, 13F, 6F).texOffs(46, 178).addBox(-7F, -2F, 1F, 1F, 9F, 4F).texOffs(56, 178).addBox(6F, -2F, 1F, 1F, 9F, 4F).texOffs(66, 178).addBox(-8F, 6F, 1F, 3F, 9F, 3F), PartPose.offsetAndRotation(0F, -14F, 6.5F, 0F, 0F, 0F));
        PartDefinition p_body__backpack__pod = p_body__backpack.addOrReplaceChild("pod", CubeListBuilder.create().texOffs(0, 67).addBox(-3F, -7F, -9F, 7F, 7F, 12F).texOffs(0, 220).addBox(-2F, -1F, -2F, 5F, 2F, 4F), PartPose.offsetAndRotation(6F, -5F, 2F, 0F, 0F, 0F));
        PartDefinition p_body__head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(36, 212).addBox(-3F, -2F, -3F, 6F, 2F, 6F).texOffs(0, 27).addBox(-5F, -12F, -5F, 10F, 10F, 10F).texOffs(78, 178).addBox(-5.5F, -12.5F, -0.5F, 11F, 6F, 6F).texOffs(38, 220).addBox(-6F, -8F, -1F, 1F, 3F, 2F).texOffs(44, 220).addBox(5F, -8F, -1F, 1F, 3F, 2F).texOffs(28, 226).addBox(-1F, -7F, -6F, 2F, 2F, 1F).texOffs(0, 233).addBox(-3F, -5F, -5.7F, 6F, 1F, 1F).texOffs(34, 226).addBox(-3.5F, -5F, -5.6F, 1F, 2F, 1F).texOffs(38, 226).addBox(2.5F, -5F, -5.6F, 1F, 2F, 1F).texOffs(42, 226).addBox(-4.5F, -9F, -6F, 4F, 2F, 1F).texOffs(52, 226).addBox(0.5F, -9F, -6F, 4F, 2F, 1F).texOffs(14, 233).addBox(-5F, -9.5F, -6.2F, 10F, 1F, 1F).texOffs(60, 212).addBox(-5.5F, -9.5F, -6F, 1F, 1F, 7F).texOffs(76, 212).addBox(4.5F, -9.5F, -6F, 1F, 1F, 7F).texOffs(50, 220).addBox(1F, -4F, -9.5F, 1F, 1F, 4F).texOffs(36, 233).addBox(1F, -4F, -10.5F, 1F, 1F, 1F), PartPose.offsetAndRotation(0F, -20F, -0.5F, 0F, 0F, 0F));
        PartDefinition p_body__head__hat = p_body__head.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 86).addBox(-8.5F, -1F, -9F, 17F, 1F, 17F).texOffs(34, 104).addBox(-5.5F, -6F, -5.5F, 11F, 5F, 11F).texOffs(92, 212).addBox(-5F, -7F, -3F, 10F, 1F, 7F).texOffs(0, 164).addBox(-6F, -3F, -6F, 12F, 2F, 12F).texOffs(94, 220).addBox(5.5F, -3.5F, -2F, 1F, 2F, 2F), PartPose.offsetAndRotation(0F, -12F, 0F, -0.08F, 0F, 0F));
        PartDefinition p_body__right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(68, 86).addBox(-4.5F, -3F, -4.5F, 8F, 8F, 9F).texOffs(78, 104).addBox(-4F, 5F, -4F, 7F, 7F, 8F).texOffs(98, 191).addBox(-4F, 11F, -4F, 7F, 2F, 8F, new CubeDeformation(0.15F)).texOffs(0, 202).addBox(-3.5F, 13F, -3.5F, 6F, 3F, 7F), PartPose.offsetAndRotation(-12.5F, -17F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__right_arm__minigun = p_body__right_arm.addOrReplaceChild("minigun", CubeListBuilder.create().texOffs(38, 67).addBox(-5F, 0F, -5F, 10F, 9F, 10F).texOffs(26, 202).addBox(-7F, 2F, -2F, 2F, 5F, 5F).texOffs(70, 202).addBox(-6F, 1F, 4F, 4F, 6F, 3F).texOffs(18, 220).addBox(-2F, -3F, -6.5F, 4F, 4F, 2F).texOffs(84, 202).addBox(5F, 1F, -1F, 1F, 7F, 2F).texOffs(62, 226).addBox(5F, 1F, -1F, 3F, 1F, 2F).texOffs(72, 226).addBox(5F, 7F, -1F, 3F, 1F, 2F).texOffs(90, 202).addBox(7F, 1F, -1F, 1F, 7F, 2F), PartPose.offsetAndRotation(-0.5F, 15F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__right_arm__minigun__barrels = p_body__right_arm__minigun.addOrReplaceChild("barrels", CubeListBuilder.create().texOffs(40, 27).addBox(1.7F, 0F, -1F, 2F, 18F, 2F).texOffs(48, 27).addBox(0.35F, 0F, 1.34F, 2F, 18F, 2F).texOffs(56, 27).addBox(-2.35F, 0F, 1.34F, 2F, 18F, 2F).texOffs(64, 27).addBox(-3.7F, 0F, -1F, 2F, 18F, 2F).texOffs(72, 27).addBox(-2.35F, 0F, -3.34F, 2F, 18F, 2F).texOffs(80, 27).addBox(0.35F, 0F, -3.34F, 2F, 18F, 2F).texOffs(78, 67).addBox(-1F, 0F, -1F, 2F, 17F, 2F).texOffs(0, 191).addBox(-4.5F, 7F, -4.5F, 9F, 2F, 9F).texOffs(36, 191).addBox(-4.5F, 16F, -4.5F, 9F, 2F, 9F), PartPose.offsetAndRotation(0F, 9F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 104).addBox(-3.5F, -3F, -4.5F, 8F, 8F, 9F).texOffs(0, 121).addBox(-3F, 5F, -4F, 7F, 7F, 8F).texOffs(40, 202).addBox(-3F, 11F, -4F, 7F, 2F, 8F, new CubeDeformation(0.15F)).texOffs(40, 233).addBox(-3F, 10.5F, -4.2F, 7F, 1F, 1F).texOffs(72, 191).addBox(-2.5F, 13F, -3.5F, 6F, 4F, 7F).texOffs(82, 226).addBox(-2.5F, 14F, -4.5F, 6F, 2F, 1F), PartPose.offsetAndRotation(12.5F, -17F, 0F, 0F, 0F, 0F));
        PartDefinition p_body__left_arm__grenade = p_body__left_arm.addOrReplaceChild("grenade", CubeListBuilder.create().texOffs(96, 202).addBox(-2F, 0F, -2F, 4F, 5F, 4F).texOffs(96, 226).addBox(-1F, -1F, -1F, 2F, 1F, 2F).texOffs(100, 220).addBox(1F, -1F, -0.5F, 1F, 3F, 1F), PartPose.offsetAndRotation(0.5F, 18F, -0.5F, 0F, 0F, 0F));
        PartDefinition p_left_leg = p_root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(88, 27).addBox(-4F, 0F, -4F, 8F, 12F, 8F).texOffs(30, 121).addBox(-4.5F, 11F, -5.5F, 9F, 5F, 10F).texOffs(104, 220).addBox(-4.5F, 14F, -6F, 9F, 2F, 2F).texOffs(104, 226).addBox(-4F, 15F, 3.5F, 8F, 1F, 2F), PartPose.offsetAndRotation(4.5F, 8F, 0F, 0F, 0F, 0F));
        PartDefinition p_right_leg = p_root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 47).addBox(-4F, 0F, -4F, 8F, 12F, 8F).texOffs(68, 121).addBox(-4.5F, 11F, -5.5F, 9F, 5F, 10F).texOffs(0, 226).addBox(-4.5F, 14F, -6F, 9F, 2F, 2F).texOffs(0, 230).addBox(-4F, 15F, 3.5F, 8F, 1F, 2F), PartPose.offsetAndRotation(-4.5F, 8F, 0F, 0F, 0F, 0F));
        return LayerDefinition.create(mesh, 128, 256);
    }

    public static Map<String, ModelPart> bones(ModelPart root) {
        Map<String, ModelPart> m = new HashMap<>();
        m.put("body", root.getChild("body"));
        m.put("lapel_0", root.getChild("body").getChild("lapel_0"));
        m.put("lapel_1", root.getChild("body").getChild("lapel_1"));
        m.put("coat", root.getChild("body").getChild("coat"));
        m.put("coat_tail", root.getChild("body").getChild("coat").getChild("coat_tail"));
        m.put("backpack", root.getChild("body").getChild("backpack"));
        m.put("pod", root.getChild("body").getChild("backpack").getChild("pod"));
        m.put("head", root.getChild("body").getChild("head"));
        m.put("hat", root.getChild("body").getChild("head").getChild("hat"));
        m.put("right_arm", root.getChild("body").getChild("right_arm"));
        m.put("minigun", root.getChild("body").getChild("right_arm").getChild("minigun"));
        m.put("barrels", root.getChild("body").getChild("right_arm").getChild("minigun").getChild("barrels"));
        m.put("left_arm", root.getChild("body").getChild("left_arm"));
        m.put("grenade", root.getChild("body").getChild("left_arm").getChild("grenade"));
        m.put("left_leg", root.getChild("left_leg"));
        m.put("right_leg", root.getChild("right_leg"));
        return m;
    }

    private CartelKingpinGeo() {}
}
