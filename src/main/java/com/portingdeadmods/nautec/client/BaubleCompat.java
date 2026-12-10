package com.portingdeadmods.nautec.client;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraftforge.items.IItemHandler;

/** Only touched when Baubles is loaded. */
final class BaubleCompat {
    private BaubleCompat() {
    }

    static boolean wearing(EntityPlayer p, Item item) {
        IItemHandler h = baubles.api.BaublesApi.getBaublesHandler(p);
        if (h == null) return false;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).getItem() == item) return true;
        return false;
    }
}
