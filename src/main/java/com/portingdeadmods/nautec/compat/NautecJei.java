package com.portingdeadmods.nautec.compat;

import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** JEI pages for NauTec's own machines (upstream NauTec JEI): laser transformation, acid etching, mixer, augmentation. */
@JEIPlugin
public class NautecJei implements IModPlugin {
    static final String TRANSFORM = "nautec.item_transformation", ETCH = "nautec.item_etching", MIX = "nautec.mixing", AUG = "nautec.augmentation";

    static ItemStack block(String id) {
        Block b = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(Nautec.MODID, id));
        return b == null ? ItemStack.EMPTY : new ItemStack(b);
    }

    static ItemStack acidBucket() {
        ItemStack b = FluidUtil.getFilledBucket(new FluidStack(NTContent.ETCHING_ACID, 1000));
        return b.isEmpty() ? new ItemStack(net.minecraft.init.Items.BUCKET) : b;
    }

    static List<ItemStack> stacks(Ingredient i, int n) {
        List<ItemStack> l = new ArrayList<>();
        for (ItemStack s : i.getMatchingStacks()) { ItemStack c = s.copy(); c.setCount(n); l.add(c); }
        return l;
    }

    /** one recipe: item inputs (+fluid) -> item output (+fluid) and a few info lines */
    static class W implements IRecipeWrapper {
        final List<List<ItemStack>> in = new ArrayList<>();
        ItemStack out = ItemStack.EMPTY;
        FluidStack fin, fout;
        final List<String> lines = new ArrayList<>();
        static IDrawable SLOT;

        @Override
        public void getIngredients(IIngredients i) {
            i.setInputLists(VanillaTypes.ITEM, in);
            if (fin != null) i.setInput(VanillaTypes.FLUID, fin);
            if (!out.isEmpty()) i.setOutput(VanillaTypes.ITEM, out);
            if (fout != null) i.setOutput(VanillaTypes.FLUID, fout);
        }

        @Override
        public void drawInfo(Minecraft mc, int w, int h, int mx, int my) {
            if (fin != null) SLOT.draw(mc, 3, 41);
            if (fout != null) SLOT.draw(mc, 131, 21);
            int y = h - 10 * lines.size();
            for (String s : lines) { mc.fontRenderer.drawString(s, 0, y, 0x404040); y += 10; }
        }
    }

    static class Cat implements IRecipeCategory<W> {
        final String uid, title; final IDrawable bg, icon, slot; final IGuiHelper g;
        Cat(IGuiHelper g, String uid, String title, ItemStack icon) {
            this.g = g; this.uid = uid; this.title = title;
            this.bg = g.createBlankDrawable(150, 74);
            this.icon = g.createDrawableIngredient(icon);
            this.slot = g.getSlotDrawable();
            W.SLOT = this.slot;
        }
        @Override public String getUid() { return uid; }
        @Override public String getTitle() { return title; }
        @Override public String getModName() { return "NauTec Legacy"; }
        @Override public IDrawable getBackground() { return bg; }
        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void drawExtras(Minecraft mc) {
            for (int i = 0; i < 6; i++) slot.draw(mc, 3 + i % 3 * 18, 3 + i / 3 * 18);
            slot.draw(mc, 109, 21);
            // recipe arrow (shaft + head)
            net.minecraft.client.gui.Gui.drawRect(66, 28, 92, 31, 0xFF8B8B8B);
            for (int i = 0; i < 6; i++) net.minecraft.client.gui.Gui.drawRect(92 + i, 24 + i, 93 + i, 35 - i, 0xFF8B8B8B);
        }

        @Override
        public void setRecipe(IRecipeLayout layout, W w, IIngredients ing) {
            for (int i = 0; i < w.in.size() && i < 6; i++) layout.getItemStacks().init(i, true, 3 + i % 3 * 18, 3 + i / 3 * 18);
            layout.getItemStacks().init(10, false, 109, 21);
            if (w.fin != null) layout.getFluidStacks().init(20, true, 4, 42, 16, 16, Math.max(1000, w.fin.amount), false, null);
            if (w.fout != null) layout.getFluidStacks().init(21, false, 132, 22, 16, 16, Math.max(1000, w.fout.amount), false, null);
            layout.getItemStacks().set(ing);
            layout.getFluidStacks().set(ing);
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration r) {
        IGuiHelper g = r.getJeiHelpers().getGuiHelper();
        r.addRecipeCategories(
                new Cat(g, TRANSFORM, "Item Transformation", block("aquatic_catalyst")),
                new Cat(g, ETCH, "Item Etching", acidBucket()),
                new Cat(g, MIX, "Mixing", block("mixer")),
                new Cat(g, AUG, "Augmentation", block("augmentation_station")));
    }

    @Override
    public void register(IModRegistry r) {
        List<W> t = new ArrayList<>(), e = new ArrayList<>(), m = new ArrayList<>(), a = new ArrayList<>();
        for (NTRecipes.Transformation x : NTRecipes.TRANSFORMATION) {
            W w = new W(); w.in.add(stacks(x.in, 1)); w.out = x.result;
            w.lines.add(x.purity > 0 ? String.format("Laser purity >= %.0f%%   %.1f s", x.purity * 100, x.duration / 20f) : String.format("Any laser   %.1f s", x.duration / 20f)); t.add(w);
        }
        for (NTRecipes.Etching x : NTRecipes.ETCHING) {
            W w = new W(); w.in.add(stacks(x.in, 1)); w.out = x.result; w.fin = new FluidStack(NTContent.ETCHING_ACID, 1000);
            w.lines.add(String.format("Thrown into etching acid   %.1f s", x.duration / 20f)); e.add(w);
        }
        for (NTRecipes.Mixing x : NTRecipes.MIXING) {
            W w = new W(); for (NTRecipes.Counted c : x.ingredients) w.in.add(stacks(c.ing, c.count));
            w.out = x.result == null ? ItemStack.EMPTY : x.result; w.fin = x.fluidIn; w.fout = x.fluidOut;
            w.lines.add(String.format("%.1f s", x.duration / 20f)); m.add(w);
        }
        for (NTRecipes.Augmentation x : NTRecipes.AUGMENTATION) {
            W w = new W(); for (NTRecipes.Counted c : x.ingredients) w.in.add(stacks(c.ing, c.count));
            w.out = new ItemStack(x.augmentItem);
            if (x.desc != null) w.lines.addAll(Minecraft.getMinecraft().fontRenderer.listFormattedStringToWidth(x.desc, 150));
            a.add(w);
        }
        r.addRecipes(t, TRANSFORM); r.addRecipes(e, ETCH); r.addRecipes(m, MIX); r.addRecipes(a, AUG);
        r.addRecipeCatalyst(block("aquatic_catalyst"), TRANSFORM);
        r.addRecipeCatalyst(block("prismarine_laser_relay"), TRANSFORM);
        r.addRecipeCatalyst(acidBucket(), ETCH);
        r.addRecipeCatalyst(block("mixer"), MIX);
        r.addRecipeCatalyst(block("augmentation_station"), AUG);
    }
}
