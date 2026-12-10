package com.portingdeadmods.nautec.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.IIngredientFactory;
import net.minecraftforge.common.crafting.JsonContext;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.List;

/**
 * {"type":"nautec:alt","any":[...],"fallback":[...]} - 1.21 items that only exist in 1.12 through optional
 * backport mods (dried kelp, seagrass, heart of the sea, copper...). Every entry of "any" that is loaded is
 * accepted ("ore:name" = ore dictionary, "mod:item[:meta]"); if none is loaded the vanilla "fallback" is used.
 */
public class AltIngredientFactory implements IIngredientFactory {
    @Override
    public Ingredient parse(JsonContext context, JsonObject json) {
        return Ingredient.fromStacks(resolve(json).toArray(new ItemStack[0]));
    }

    public static List<ItemStack> resolve(JsonObject json) {
        List<ItemStack> out = collect(JsonUtils.getJsonArray(json, "any"));
        if (out.isEmpty()) out = collect(JsonUtils.getJsonArray(json, "fallback"));
        return out;
    }

    private static List<ItemStack> collect(JsonArray arr) {
        List<ItemStack> out = new ArrayList<>();
        for (JsonElement e : arr) out.addAll(stacks(e.getAsString()));
        return out;
    }

    public static List<ItemStack> stacks(String s) {
        List<ItemStack> out = new ArrayList<>();
        if (s.startsWith("ore:")) {
            out.addAll(OreDictionary.getOres(s.substring(4), false));
            return out;
        }
        String[] p = s.split(":");
        Item item = Item.REGISTRY.getObject(new ResourceLocation(p[0], p[1]));
        if (item != null) out.add(new ItemStack(item, 1, p.length > 2 ? Integer.parseInt(p[2]) : 0));
        return out;
    }
}
