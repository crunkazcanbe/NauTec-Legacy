package com.portingdeadmods.nautec.bacteria;

import com.google.gson.JsonObject;
import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;

import java.util.*;

/**
 * NauTec bacteria (upstream data/nautec/nautec/bacteria/*.json): a resource the colony produces in the
 * Bio Reactor plus stat ranges. A colony instance (stored as NBT "bacteria" on a Petri Dish) has the
 * rolled stats, a size, and whether it was analyzed.
 */
public final class Bacteria {
    public static final Map<String, Bacteria> ALL = new LinkedHashMap<>();
    private static final Random RNG = new Random();

    public final String id;
    public final ItemStack resource;
    public final int sizeMin, sizeMax, color, lifeMin, lifeMax;
    public final float growMin, growMax, mutMin, mutMax, prodMin, prodMax;

    private Bacteria(String id, JsonObject o) {
        this.id = id;
        this.resource = o.has("bacteria") ? NTRecipes.stack(o.getAsJsonObject("bacteria")) : ItemStack.EMPTY;
        JsonObject size = o.getAsJsonObject("initial_size");
        sizeMin = JsonUtils.getInt(size, "min");
        sizeMax = JsonUtils.getInt(size, "max");
        JsonObject s = o.getAsJsonObject("stats");
        color = JsonUtils.getInt(s, "color", -1);
        growMin = f(s, "growth_rate", "min");
        growMax = f(s, "growth_rate", "max");
        mutMin = f(s, "mutation_resistance", "min");
        mutMax = f(s, "mutation_resistance", "max");
        prodMin = f(s, "production_rate", "min");
        prodMax = f(s, "production_rate", "max");
        lifeMin = (int) f(s, "lifespan", "min");
        lifeMax = (int) f(s, "lifespan", "max");
    }

    private static float f(JsonObject s, String k, String m) {
        return JsonUtils.getFloat(s.getAsJsonObject(k), m);
    }

    public static void register(String id, JsonObject o) {
        if (!"empty".equals(id)) ALL.put(id, new Bacteria(id, o));
    }

    public static Bacteria get(String id) {
        return ALL.get(id);
    }

    private static float rf(float a, float b) {
        return a + RNG.nextFloat() * (b - a);
    }

    /** A freshly grafted / mutated colony (upstream BacteriaInstance.roll). */
    public NBTTagCompound roll() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("id", id);
        t.setLong("size", sizeMin + RNG.nextInt(Math.max(1, sizeMax - sizeMin + 1)));
        t.setFloat("growth", rf(growMin, growMax));
        t.setFloat("mutation", rf(mutMin, mutMax));
        t.setFloat("production", rf(prodMin, prodMax));
        t.setInteger("lifespan", lifeMin + RNG.nextInt(Math.max(1, lifeMax - lifeMin + 1)));
        t.setBoolean("analyzed", false);
        return t;
    }

    /** Upstream SimpleCollapsedStats.rollStats - the drift the Mutator applies (capped by config). */
    public static void rollStats(NBTTagCompound t) {
        float gr = t.getFloat("growth"), mr = t.getFloat("mutation"), pr = t.getFloat("production");
        int ls = t.getInteger("lifespan");
        gr = clamp(gr + rf(-gr, gr) / (10 * (1 + mr)), 0, NTConfig.bacteriaGrowthRateCap);
        mr = Math.max(0, mr + rf(0, 0.1f) / 10 * (NTConfig.bacteriaMutationResistanceCap - mr));
        pr = clamp(pr + rf(-pr, pr) / 10 * (1 + mr), 0, NTConfig.bacteriaProductionRateCap);
        ls = (int) clamp(ls + (RNG.nextInt(201) - 100) / (1 + mr), 0, NTConfig.bacteriaLifespanCap);
        t.setFloat("growth", gr);
        t.setFloat("mutation", mr);
        t.setFloat("production", pr);
        t.setInteger("lifespan", ls);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- petri dish helpers ----
    public static NBTTagCompound of(ItemStack dish) {
        return dish.hasTagCompound() && dish.getTagCompound().hasKey("bacteria") ? dish.getTagCompound().getCompoundTag("bacteria") : null;
    }

    public static void set(ItemStack dish, NBTTagCompound b) {
        if (!dish.hasTagCompound()) dish.setTagCompound(new NBTTagCompound());
        if (b == null) dish.getTagCompound().removeTag("bacteria");
        else dish.getTagCompound().setTag("bacteria", b);
    }

    public static String name(String id) {
        return I18n.translateToLocal("bacteria.nautec." + id);
    }

    public static void tooltip(NBTTagCompound b, List<String> tip, boolean shift) {
        if (b == null) {
            tip.add(TextFormatting.GRAY + "Empty");
            return;
        }
        tip.add(TextFormatting.WHITE + "Name: " + TextFormatting.AQUA + name(b.getString("id")));
        if (!b.getBoolean("analyzed")) {
            tip.add(TextFormatting.WHITE + "Stats: " + TextFormatting.YELLOW + "???");
            return;
        }
        tip.add(TextFormatting.WHITE + "Size: " + b.getLong("size"));
        Bacteria def = get(b.getString("id"));
        if (!shift) {
            tip.add(TextFormatting.WHITE + "Stats: <" + TextFormatting.YELLOW + "Shift" + TextFormatting.WHITE + ">");
            return;
        }
        if (def != null && !def.resource.isEmpty())
            tip.add(TextFormatting.WHITE + "Resource: " + TextFormatting.GREEN + def.resource.getDisplayName());
        tip.add(String.format("  Growth Rate: %.2f / %.0f", b.getFloat("growth"), NTConfig.bacteriaGrowthRateCap));
        tip.add(String.format("  Mutation Resistance: %.2f / %.0f", b.getFloat("mutation"), NTConfig.bacteriaMutationResistanceCap));
        tip.add(String.format("  Production Rate: %.2f / %.0f", b.getFloat("production"), NTConfig.bacteriaProductionRateCap));
        tip.add(String.format("  Lifespan: %d / %d", b.getInteger("lifespan"), NTConfig.bacteriaLifespanCap));
    }
}
