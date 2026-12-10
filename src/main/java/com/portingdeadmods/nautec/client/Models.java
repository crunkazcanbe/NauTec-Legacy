package com.portingdeadmods.nautec.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

/** Upstream entity-style models (PrismarineCrystalModel, AnchorModel, DivingArmorModel) rebuilt with 1.12 ModelRenderers. */
public final class Models {
    private Models() {
    }

    /** {u, v, x, y, z, w, h, d} rows -> boxes on r. */
    static void boxes(ModelRenderer r, int[][] rows) {
        for (int[] b : rows) r.setTextureOffset(b[0], b[1]).addBox(b[2], b[3], b[4], b[5], b[6], b[7]);
    }

    public static class Crystal extends ModelBase {
        final ModelRenderer main;

        public Crystal() {
            textureWidth = 256;
            textureHeight = 256;
            main = new ModelRenderer(this);
            main.setRotationPoint(0, 25, 0);
            boxes(main, new int[][]{{0, 0, -8, -61, -8, 16, 56, 16}, {85, 93, -8, -5, -8, 14, 3, 14}, {86, 38, -6, -65, -6, 14, 4, 14},
                    {0, 72, -6, -55, -14, 12, 40, 6}, {64, 0, -14, -52, -6, 6, 40, 12}, {53, 61, 0, -50, 2, 12, 35, 11}, {106, 110, 2, -55, 4, 8, 5, 7},
                    {99, 75, 2, -15, 4, 8, 5, 7}, {100, 0, 6, -47, -11, 5, 28, 10}, {36, 107, -11, -42, -11, 5, 21, 10}, {99, 56, -6, -73, -6, 12, 8, 11},
                    {48, 0, -3, -78, -4, 7, 5, 7}, {66, 110, -5, -2, -5, 10, 10, 10}, {0, 118, -3, 8, -3, 6, 4, 6}});
        }

        public void render(float scale) {
            main.render(scale);
        }
    }

    public static class Anchor extends ModelBase {
        final ModelRenderer anchor;

        public Anchor() {
            textureWidth = 64;
            textureHeight = 64;
            anchor = new ModelRenderer(this);
            anchor.setRotationPoint(1, 21, 0);
            anchor.rotateAngleZ = -0.3927f;
            ModelRenderer rod = new ModelRenderer(this);
            rod.setRotationPoint(-1, 0, 0);
            boxes(rod, new int[][]{{16, 8, -10, -37, -2, 8, 3, 4}, {16, 15, 2, -37, -2, 8, 3, 4}, {16, 36, -4, -43, -2, 8, 2, 4}, {0, 43, -4, -47, -2, 2, 4, 4},
                    {40, 8, -4, -49, -2, 8, 2, 4}, {40, 44, 2, -47, -2, 2, 4, 4}, {0, 0, -2, -41, -2, 4, 39, 4}});
            ModelRenderer bottom = new ModelRenderer(this);
            bottom.setRotationPoint(-1, 0, 0);
            boxes(bottom, new int[][]{{16, 0, -7, -2, -2, 14, 4, 4}, {40, 14, 7, -4, -2, 4, 4, 4}, {16, 22, 11, -12, -2, 4, 10, 4}, {16, 42, 11, -16, -2, 2, 4, 4},
                    {28, 42, -13, -16, -2, 2, 4, 4}, {40, 36, -11, -4, -2, 4, 4, 4}, {32, 22, -15, -12, -2, 4, 10, 4}});
            anchor.addChild(rod);
            anchor.addChild(bottom);
        }

        public void render(float scale) {
            anchor.render(scale);
        }
    }

    /** Diving helmet: upstream DivingArmorModel head cubes on a 64x64 texture (textures/example/diving_suit.png). */
    public static class DivingHelmet extends ModelBiped {
        public DivingHelmet() {
            super(0, 0, 64, 64);
            bipedHead = new ModelRenderer(this);
            bipedHeadwear = new ModelRenderer(this);
            bipedHeadwear.showModel = false;
            ModelRenderer h = new ModelRenderer(this);
            h.setRotationPoint(0.5f, 10.25f, 0.5f);
            boxes(h, new int[][]{{22, 15, -5, -11, -5, 9, 1, 2}, {26, 2, 2, -11, -3, 2, 1, 5}, {24, 21, -5, -11, -3, 2, 1, 5}, {29, 18, -4, -12, -6, 7, 1, 1},
                    {16, 29, -3, -17, -6, 5, 5, 1}, {9, 19, -4, -17, -6, 1, 5, 1}, {0, 19, 2, -17, -6, 1, 5, 1}, {28, 27, -4, -18, -6, 7, 1, 1},
                    {4, 0, -5, -18, -5, 1, 7, 1}, {0, 0, 3, -18, -5, 1, 7, 1}, {26, 0, -5, -11, 2, 9, 1, 1}, {0, 9, -5, -19, 3, 9, 9, 1},
                    {0, 0, -5, -19, -5, 9, 1, 8}, {0, 19, -6, -18, -4, 1, 7, 7}, {13, 12, 4, -18, -4, 1, 7, 7}, {22, 9, -3, -20, -3, 5, 1, 5}});
            bipedHead.addChild(h);
        }

        @Override
        public void render(Entity e, float a, float b, float c, float d, float f, float scale) {
            setRotationAngles(a, b, c, d, f, scale, e);
            bipedHead.render(scale);
        }
    }
}
