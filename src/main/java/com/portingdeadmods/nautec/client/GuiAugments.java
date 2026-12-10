package com.portingdeadmods.nautec.client;

import com.portingdeadmods.nautec.augment.Augments;
import com.portingdeadmods.nautec.net.NTNet;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import com.portingdeadmods.nautec.tile.TilesAug;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * Upstream AugmentationViewerScreen (key B, pos == null) and AugmentationStationScreen (standing on a formed station):
 * the nine body slots with their installed augment; at a station each slot button starts the augmentation.
 */
public class GuiAugments extends GuiScreen {
    @Nullable
    private final BlockPos station;

    public GuiAugments(@Nullable BlockPos station) {
        this.station = station;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        Augments.Slot[] s = Augments.Slot.values();
        for (int i = 0; i < s.length; i++) {
            GuiButton b = new GuiButton(i, width / 2 - 150 + (i % 3) * 102, height / 2 - 40 + (i / 3) * 34, 98, 20, Augments.slotName(s[i]));
            b.enabled = station != null;
            buttonList.add(b);
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (station == null) return;
        NTNet.sendStart(station, Augments.Slot.values()[b.id]);
        mc.displayGuiScreen(null);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, station == null ? "Augments" : "Augmentation Station", width / 2, height / 2 - 92, 0x7fd4ff);
        if (station != null) {
            TileEntity te = mc.world.getTileEntity(station);
            String info = "No recipe: put an augment item + Claw Robot Arm into the extensions";
            if (te instanceof TilesAug.Station) {
                NTRecipes.Augmentation r = ((TilesAug.Station) te).recipe();
                if (((TilesAug.Station) te).running) info = "Augmenting...";
                else if (r != null && Augments.Type.byId(r.augment) != null) {
                    Augments.Type t = Augments.Type.byId(r.augment);
                    info = "Recipe: " + Augments.name(t) + (t.slot != null ? " -> " + Augments.slotName(t.slot) + " slot" : "") + " - pick a slot";
                }
            }
            drawCenteredString(fontRenderer, info, width / 2, height / 2 - 76, 0xffffff);
        }
        super.drawScreen(mx, my, pt);
        Augments.Slot[] s = Augments.Slot.values();
        for (int i = 0; i < s.length; i++) {
            Augments.Type t = Augments.CLIENT.get(s[i]);
            Integer cd = Augments.CLIENT_COOLDOWN.get(s[i]);
            String txt = t == null ? "§8empty" : "§b" + Augments.name(t) + (cd != null && cd > 0 ? " §7(" + cd + ")" : "");
            drawCenteredString(fontRenderer, txt, width / 2 - 101 + (i % 3) * 102, height / 2 - 40 + (i / 3) * 34 + 21, 0xffffff);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
