package com.portingdeadmods.nautec.gui;

import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.tile.TileBase;
import com.portingdeadmods.nautec.tile.TileLaser;
import com.portingdeadmods.nautec.tile.Tiles;
import com.portingdeadmods.nautec.tile.TilesAug;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/**
 * One container for every NauTec machine GUI; slot positions are upstream's menus (so upstream's GUI textures line up).
 * Upstream's bacteria "storage slots" are Petri Dish item slots in this port, placed where the storage slot was drawn.
 */
public class ContainerNT extends Container {
    public final int id;
    public final TileBase tile;
    public final int machineSlots, height;
    /** 0 power, 1 purity*100, 2 progress, 3 max progress, 4-6 bio reactor progress. */
    public final int[] fields = new int[7];
    private final int[] sent = new int[7];

    public ContainerNT(int id, InventoryPlayer inv, TileBase tile) {
        this.id = id;
        this.tile = tile;
        int[][] pos;
        int invY = 92;
        switch (id) {
            case Nautec.GUI_MIXER:
                pos = new int[][]{{29, 12}, {51, 12}, {73, 12}, {95, 12}, {62, 67}};
                break;
            case Nautec.GUI_FISHING: {
                pos = new int[15][];
                for (int i = 0; i < 5; i++) for (int j = 0; j < 3; j++) pos[j * 5 + i] = new int[]{45 + i * 18, 20 + j * 18};
                break;
            }
            case Nautec.GUI_INCUBATOR:
                pos = new int[][]{{80, 49}, {80, 26}};
                break;
            case Nautec.GUI_MUTATOR:
                pos = new int[][]{{79, 61}, {32, 33}, {126, 33}};
                break;
            case Nautec.GUI_ANALYZER:
                pos = new int[][]{{53, 34}, {107, 34}};
                break;
            case Nautec.GUI_CRATE: {
                pos = new int[27][];
                for (int k = 0; k < 3; k++) for (int l = 0; l < 9; l++) pos[l + k * 9] = new int[]{8 + l * 18, 18 + k * 18};
                invY = 84;
                break;
            }
            case Nautec.GUI_EXTENSION:
                pos = new int[][]{{80, 48}, {80, 26}};
                invY = 84;
                break;
            case Nautec.GUI_BIOREACTOR:
                pos = new int[][]{{52, 12}, {52, 34}, {52, 56}, {107, 12}, {107, 34}, {107, 56}};
                break;
            default:
                pos = new int[0][];
        }
        machineSlots = Math.min(pos.length, tile.getItems() == null ? 0 : tile.getItems().getSlots());
        for (int i = 0; i < machineSlots; i++) addSlotToContainer(new SlotItemHandler(tile.getItems(), i, pos[i][0], pos[i][1]));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlotToContainer(new Slot(inv, c + r * 9 + 9, 8 + c * 18, invY + r * 18));
        for (int c = 0; c < 9; c++) addSlotToContainer(new Slot(inv, c, 8 + c * 18, invY + 58));
        height = invY + 82;
    }

    private void compute() {
        if (tile instanceof TileLaser) {
            fields[0] = ((TileLaser) tile).getPower();
            fields[1] = Math.round(((TileLaser) tile).getPurity() * 100);
        }
        if (tile instanceof Tiles.Mixer) {
            fields[2] = ((Tiles.Mixer) tile).getDuration();
            fields[3] = ((Tiles.Mixer) tile).getMaxDuration();
        } else if (tile instanceof Tiles.Incubator) {
            fields[2] = ((Tiles.Incubator) tile).progress;
            fields[3] = Tiles.Incubator.MAX_PROGRESS;
        } else if (tile instanceof Tiles.Mutator) {
            fields[2] = ((Tiles.Mutator) tile).progress;
            fields[3] = NTConfig.mutatorCraftingSpeed;
        } else if (tile instanceof Tiles.Analyzer) {
            fields[2] = ((Tiles.Analyzer) tile).progress;
            fields[3] = NTConfig.bacteriaAnalyzerCraftingSpeed;
        } else if (tile instanceof TilesAug.BioReactor) {
            for (int i = 0; i < 3; i++) fields[4 + i] = ((TilesAug.BioReactor) tile).progress[i];
        }
    }

    @Override
    public void addListener(IContainerListener l) {
        super.addListener(l);
        compute();
        for (int i = 0; i < fields.length; i++) l.sendWindowProperty(this, i, fields[i]);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        compute();
        for (int i = 0; i < fields.length; i++) {
            if (fields[i] != sent[i]) {
                sent[i] = fields[i];
                for (IContainerListener l : listeners) l.sendWindowProperty(this, i, fields[i]);
            }
        }
    }

    @Override
    public void updateProgressBar(int id, int data) {
        if (id >= 0 && id < fields.length) fields[id] = data;
    }

    @Override
    public boolean canInteractWith(EntityPlayer p) {
        return !tile.isInvalid() && p.getDistanceSq(tile.getPos().add(.5, .5, .5)) <= 64;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack s = slot.getStack(), copy = s.copy();
        if (index < machineSlots) {
            if (!mergeItemStack(s, machineSlots, inventorySlots.size(), true)) return ItemStack.EMPTY;
        } else if (!mergeItemStack(s, 0, machineSlots, false)) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.putStack(ItemStack.EMPTY);
        else slot.onSlotChanged();
        return copy;
    }
}
