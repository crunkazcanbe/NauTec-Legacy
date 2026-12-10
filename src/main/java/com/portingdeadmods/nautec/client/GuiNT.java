package com.portingdeadmods.nautec.client;

import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.gui.ContainerNT;
import com.portingdeadmods.nautec.tile.TileLaser;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;

import java.util.ArrayList;
import java.util.List;

/** Generic machine screen using upstream's GUI textures, progress sprites and fluid slots. */
public class GuiNT extends GuiContainer {
    private static final String[] TEX = {"mixer", "fishing_station", "incubator", "mutator", "bacterial_analyzer", null, "augment_station_extension", "bio_reactor"};
    private static final ResourceLocation CHEST = new ResourceLocation("textures/gui/container/generic_54.png");
    private final ContainerNT c;

    public GuiNT(ContainerNT c) {
        super(c);
        this.c = c;
        ySize = c.height;
    }

    private static ResourceLocation rl(String p) {
        return new ResourceLocation(Nautec.MODID, "textures/gui/" + p + ".png");
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        super.drawScreen(mx, my, pt);
        renderHoveredToolTip(mx, my);
        if (c.id == Nautec.GUI_MIXER) {
            tankTip(c.tile.getTank(), 122, 11, mx, my);
            tankTip(c.tile.getTank2(), 122, 66, mx, my);
        }
    }

    private void tankTip(FluidTank t, int x, int y, int mx, int my) {
        if (t == null || !isPointInRegion(x, y, 18, 18, mx, my)) return;
        List<String> l = new ArrayList<>();
        FluidStack f = t.getFluid();
        l.add(f == null ? "Empty" : f.getLocalizedName());
        l.add("§7" + t.getFluidAmount() + " / " + t.getCapacity() + " mB");
        drawHoveringText(l, mx, my);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float pt, int mx, int my) {
        GlStateManager.color(1, 1, 1, 1);
        if (c.id == Nautec.GUI_CRATE) {
            mc.getTextureManager().bindTexture(CHEST);
            drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, 3 * 18 + 17);
            drawTexturedModalRect(guiLeft, guiTop + 3 * 18 + 17, 0, 126, xSize, 96);
            return;
        }
        mc.getTextureManager().bindTexture(rl(TEX[c.id]));
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
        int p = c.fields[2], max = Math.max(1, c.fields[3]);
        switch (c.id) {
            case Nautec.GUI_MUTATOR:
                sprite("mutator", 62, 14, guiLeft + 56, guiTop + 36, (int) Math.ceil(p / (float) max * 62), 14, 0);
                break;
            case Nautec.GUI_INCUBATOR: {
                int h = (int) Math.ceil(p / (float) max * 29);
                sprite("incubator", 46, 29, guiLeft + 65, guiTop + 47 - h, 46, h, 29 - h);
                break;
            }
            case Nautec.GUI_ANALYZER:
                sprite("bacterial_analyzer", 24, 24, guiLeft + 76, guiTop + 29, (int) Math.ceil(p / (float) max * 24), 24, 0);
                break;
            case Nautec.GUI_BIOREACTOR:
                for (int i = 0; i < 3; i++)
                    sprite("bio_reactor", 24, 10, guiLeft + 76, guiTop + 20 + i * 22, Math.min(24, c.fields[4 + i] * 24 / 100), 10, 0);
                break;
            case Nautec.GUI_MIXER:
                tank(c.tile.getTank(), guiLeft + 123, guiTop + 12);
                tank(c.tile.getTank2(), guiLeft + 123, guiTop + 67);
                break;
            default:
        }
    }

    private void sprite(String m, int tw, int th, int x, int y, int w, int h, int v) {
        if (w <= 0 || h <= 0) return;
        mc.getTextureManager().bindTexture(rl("sprites/container/" + m + "/progress_arrow"));
        drawModalRectWithCustomSizedTexture(x, y, 0, v, w, h, tw, th);
    }

    private void tank(FluidTank t, int x, int y) {
        if (t == null || t.getFluid() == null || t.getCapacity() <= 0) return;
        int h = Math.max(1, t.getFluidAmount() * 16 / t.getCapacity());
        int col = t.getFluid().getFluid().getColor(t.getFluid());
        if ((col & 0xFFFFFF) == 0xFFFFFF) col = 0xFF3F76E4;
        drawRect(x, y + 16 - h, x + 16, y + 16, col | 0xFF000000);
        GlStateManager.color(1, 1, 1, 1);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mx, int my) {
        String title = c.tile.getBlockType() == null ? "" : c.tile.getBlockType().getLocalizedName();
        fontRenderer.drawString(title, 8, c.id == Nautec.GUI_CRATE || c.id == Nautec.GUI_EXTENSION ? 6 : 4, 0x404040);
        if (c.tile instanceof TileLaser) {
            String s = c.fields[0] + " AP  " + (c.fields[1] / 100f) + " purity";
            fontRenderer.drawStringWithShadow(s, xSize - fontRenderer.getStringWidth(s), -10, 0x7fd4ff);
        }
    }
}
