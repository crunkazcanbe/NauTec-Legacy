package com.portingdeadmods.nautec.client;

import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.tile.TileLaser;
import com.portingdeadmods.nautec.tile.Tiles;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

public final class Renderers {
    private Renderers() {
    }

    static final ResourceLocation BEAM = new ResourceLocation(Nautec.MODID, "textures/entity/laser_beam.png");
    static final ResourceLocation CRYSTAL = new ResourceLocation(Nautec.MODID, "textures/entity/prismarine_crystal.png");
    static final ResourceLocation ANCHOR = new ResourceLocation(Nautec.MODID, "textures/entity/anchor.png");

    /** Upstream LaserBlockEntityRenderer: a scrolling beam from the block centre to the receiver on every powered output. */
    public static class LaserTESR extends TileEntitySpecialRenderer<TileLaser> {
        @Override
        public void render(TileLaser te, double x, double y, double z, float pt, int destroy, float alpha) {
            for (EnumFacing f : te.getLaserOutputs()) {
                if (!te.shouldRender(f)) continue;
                beam(x + .5, y + .5, z + .5, f, te.getLaserDistance(f), te.getWorld().getTotalWorldTime() + pt, te.getPurity());
            }
        }

        @Override
        public boolean isGlobalRenderer(TileLaser te) {
            return true;
        }
    }

    static void beam(double x, double y, double z, EnumFacing f, int dist, float time, float purity) {
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(BEAM);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        switch (f) {
            case DOWN:
                GlStateManager.rotate(180, 1, 0, 0);
                break;
            case NORTH:
                GlStateManager.rotate(-90, 1, 0, 0);
                break;
            case SOUTH:
                GlStateManager.rotate(90, 1, 0, 0);
                break;
            case EAST:
                GlStateManager.rotate(-90, 0, 0, 1);
                break;
            case WEST:
                GlStateManager.rotate(90, 0, 0, 1);
                break;
            default:
        }
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.depthMask(false);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
        // purity 0..3+ tints from murky green to bright aqua
        float p = MathHelper.clamp(purity / 3f, 0, 1);
        float r = 0.2f + 0.3f * p, g = 0.7f + 0.3f * p, bl = 0.4f + 0.6f * p;
        float len = dist - 0.5f, v0 = -time * 0.05f, v1 = v0 + len;
        for (float w : new float[]{0.06f, 0.12f}) {
            float a = w < 0.1f ? 0.9f : 0.3f;
            b.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            quad(b, -w, -w, w, -w, len, v0, v1, r, g, bl, a);
            quad(b, w, -w, w, w, len, v0, v1, r, g, bl, a);
            quad(b, w, w, -w, w, len, v0, v1, r, g, bl, a);
            quad(b, -w, w, -w, -w, len, v0, v1, r, g, bl, a);
            t.draw();
        }
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.popMatrix();
    }

    private static void quad(BufferBuilder b, float x1, float z1, float x2, float z2, float len, float v0, float v1, float r, float g, float bl, float a) {
        b.pos(x1, 0, z1).tex(0, v0).color(r, g, bl, a).endVertex();
        b.pos(x1, len, z1).tex(0, v1).color(r, g, bl, a).endVertex();
        b.pos(x2, len, z2).tex(1, v1).color(r, g, bl, a).endVertex();
        b.pos(x2, 0, z2).tex(1, v0).color(r, g, bl, a).endVertex();
    }

    public static class CrystalTESR extends TileEntitySpecialRenderer<Tiles.Crystal> {
        private final Models.Crystal model = new Models.Crystal();

        @Override
        public void render(Tiles.Crystal te, double x, double y, double z, float pt, int destroy, float alpha) {
            bindTexture(CRYSTAL);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + .5, y - 2 + 1.5, z + .5);
            if (te.breaking && te.breakDuration > 0) {
                float f = (10 - te.breakDuration + pt) / 10f * 6.2831855f;
                GlStateManager.rotate((float) Math.toDegrees(-1.5f * (MathHelper.cos(f) + 0.5f) * MathHelper.sin(f / 2) * 0.015625f), 1, 0, 0);
                GlStateManager.rotate((float) Math.toDegrees(MathHelper.sin(f) * 0.015625f), 0, 0, 1);
            }
            GlStateManager.scale(-1, -1, 1);
            model.render(0.0625f);
            GlStateManager.popMatrix();
        }

        @Override
        public boolean isGlobalRenderer(Tiles.Crystal te) {
            return true;
        }
    }

    public static class AnchorTESR extends TileEntitySpecialRenderer<Tiles.Anchor> {
        private final Models.Anchor model = new Models.Anchor();

        @Override
        public void render(Tiles.Anchor te, double x, double y, double z, float pt, int destroy, float alpha) {
            IBlockState s = te.getWorld().getBlockState(te.getPos());
            if (s.getBlock() != NTContent.ANCHOR) return;
            bindTexture(ANCHOR);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + .5, y + 1.5, z + .5);
            GlStateManager.rotate(-s.getValue(com.portingdeadmods.nautec.block.BlockNT.FACING4).getHorizontalAngle(), 0, 1, 0);
            GlStateManager.scale(-1, -1, 1);
            model.render(0.0625f);
            GlStateManager.popMatrix();
        }
    }
}
