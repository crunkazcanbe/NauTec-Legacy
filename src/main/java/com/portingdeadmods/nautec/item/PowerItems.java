package com.portingdeadmods.nautec.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Aquatic Power stored on items (upstream ComponentPowerStorage) as NBT "power"; capacity per item. */
public final class PowerItems {
    public static final int BAR_COLOR = (94 << 16) | (133 << 8) | 164;

    private PowerItems() {
    }

    public interface IPowerItem {
        int getPowerCapacity();
    }

    public static boolean isPowerItem(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof IPowerItem;
    }

    public static int capacity(ItemStack s) {
        Item i = s.getItem();
        return i instanceof IPowerItem ? ((IPowerItem) i).getPowerCapacity() : 0;
    }

    public static int get(ItemStack s) {
        return s.hasTagCompound() ? s.getTagCompound().getInteger("power") : 0;
    }

    public static void set(ItemStack s, int v) {
        if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound());
        s.getTagCompound().setInteger("power", Math.max(0, Math.min(capacity(s), v)));
    }

    public static int fill(ItemStack s, int amount) {
        int before = get(s);
        set(s, before + amount);
        return get(s) - before;
    }

    public static boolean drain(ItemStack s, int amount) {
        int p = get(s);
        if (p <= 0) return false;
        set(s, p - amount);
        return true;
    }

    public static boolean flag(ItemStack s, String key) {
        return s.hasTagCompound() && s.getTagCompound().getBoolean(key);
    }

    public static void setFlag(ItemStack s, String key, boolean v) {
        if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound());
        s.getTagCompound().setBoolean(key, v);
    }

    public static boolean infused(ItemStack s) {
        return flag(s, "infused");
    }

    public static boolean ability(ItemStack s) {
        return flag(s, "ability");
    }

    public static double bar(ItemStack s) {
        int c = capacity(s);
        return c <= 0 ? 1 : 1 - (double) get(s) / c;
    }
}
