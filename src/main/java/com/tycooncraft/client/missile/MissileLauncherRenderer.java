package com.tycooncraft.client.missile;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tycooncraft.client.vehicle.VehicleModels;
import com.tycooncraft.missile.MissileLauncherBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** 발사대: 3x3 갑판 + 발사탑 (+ 장전된 미사일이 서 있음) */
public class MissileLauncherRenderer implements BlockEntityRenderer<MissileLauncherBlockEntity> {
    public static final float K = 4f;

    public MissileLauncherRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(MissileLauncherBlockEntity t, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        var vc = VehicleModels.cutout(buffers);
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        VehicleModels.body(ps, vc, VehicleModels.LAUNCHER_BASE, K, light);
        if (t.loaded) {
            VehicleModels.translateUnits(ps, 0, 100, 0);
            VehicleModels.part(ps, vc, VehicleModels.MISSILE, K, light);
        }
        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(MissileLauncherBlockEntity t) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(MissileLauncherBlockEntity t) {
        var p = t.getBlockPos();
        return new AABB(p.getX() - 2, p.getY(), p.getZ() - 2, p.getX() + 3, p.getY() + 7, p.getZ() + 3);
    }
}
