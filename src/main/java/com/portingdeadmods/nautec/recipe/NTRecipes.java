package com.portingdeadmods.nautec.recipe;

import com.google.gson.*;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.bacteria.Bacteria;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.JsonContext;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** NauTec's custom recipe types, read from the upstream recipe JSON (converted by tools/gen_assets.py). */
public final class NTRecipes {
    public static final class Counted {
        public final Ingredient ing;
        public final int count;

        Counted(Ingredient ing, int count) {
            this.ing = ing;
            this.count = count;
        }
    }

    public static final class Transformation {
        public final Ingredient in;
        public final ItemStack result;
        public final float purity;
        public final int duration;

        Transformation(Ingredient in, ItemStack result, float purity, int duration) {
            this.in = in;
            this.result = result;
            this.purity = purity;
            this.duration = duration;
        }
    }

    public static final class Etching {
        public final Ingredient in;
        public final ItemStack result;
        public final int duration;

        Etching(Ingredient in, ItemStack result, int duration) {
            this.in = in;
            this.result = result;
            this.duration = duration;
        }
    }

    public static final class Channeling {
        public final String id;
        public final Ingredient in;
        public final int power, duration;
        public final float purity;

        Channeling(String id, Ingredient in, int power, int duration, float purity) {
            this.id = id;
            this.in = in;
            this.power = power;
            this.duration = duration;
            this.purity = purity;
        }
    }

    public static final class Mixing {
        public final List<Counted> ingredients;
        public final FluidStack fluidIn, fluidOut;
        public final ItemStack result;
        public final int duration;

        Mixing(List<Counted> ingredients, FluidStack fluidIn, ItemStack result, FluidStack fluidOut, int duration) {
            this.ingredients = ingredients;
            this.fluidIn = fluidIn;
            this.result = result;
            this.fluidOut = fluidOut;
            this.duration = duration;
        }
    }

    public static final class Augmentation {
        public final Item augmentItem;
        public final String desc, augment;
        public final List<Counted> ingredients;

        Augmentation(Item augmentItem, String desc, List<Counted> ingredients, String augment) {
            this.augmentItem = augmentItem;
            this.desc = desc;
            this.ingredients = ingredients;
            this.augment = augment;
        }
    }

    public static final class Incubation {
        public final String bacteria;
        public final Ingredient nutrient;
        public final float consumeChance;
        public final int growthMin, growthMax;

        Incubation(String bacteria, Ingredient nutrient, float consumeChance, int growthMin, int growthMax) {
            this.bacteria = bacteria;
            this.nutrient = nutrient;
            this.consumeChance = consumeChance;
            this.growthMin = growthMin;
            this.growthMax = growthMax;
        }
    }

    public static final class Mutation {
        public final String input, result;
        public final Ingredient catalyst;
        public final float chance;

        Mutation(String input, String result, Ingredient catalyst, float chance) {
            this.input = input;
            this.result = result;
            this.catalyst = catalyst;
            this.chance = chance;
        }
    }

    public static final List<Transformation> TRANSFORMATION = new ArrayList<>();
    public static final List<Etching> ETCHING = new ArrayList<>();
    public static final List<Channeling> CHANNELING = new ArrayList<>();
    public static final List<Mixing> MIXING = new ArrayList<>();
    public static final List<Augmentation> AUGMENTATION = new ArrayList<>();
    public static final List<Incubation> INCUBATION = new ArrayList<>();
    public static final List<Mutation> MUTATION = new ArrayList<>();
    /** block registry name -> {bacteria, biome tag name, chance} for the Grafting Tool. */
    public static final Map<String, JsonObject> OBTAINING = new HashMap<>();

    private static final JsonContext CTX = new JsonContext(Nautec.MODID);
    private static final Gson GSON = new Gson();

    private NTRecipes() {
    }

    private static JsonElement read(String path) {
        InputStream in = NTRecipes.class.getResourceAsStream("/assets/nautec/nautec_recipes/" + path);
        if (in == null) throw new IllegalStateException("missing nautec data " + path);
        return GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonElement.class);
    }

    public static Ingredient ingredient(JsonElement e) {
        if (e.isJsonObject()) e = withData(e.getAsJsonObject());
        return CraftingHelper.getIngredient(e, CTX);
    }

    /** 1.12 wants an explicit "data" for items with subtypes (coal, sand, stone); upstream ids mean meta 0. */
    private static JsonObject withData(JsonObject o) {
        if (!o.has("item") || o.has("data") || o.has("type")) return o;
        o = new com.google.gson.JsonParser().parse(o.toString()).getAsJsonObject();
        o.addProperty("data", 0);
        return o;
    }

    public static ItemStack stack(JsonObject o) {
        if (o == null || o.entrySet().isEmpty()) return ItemStack.EMPTY;
        if (o.has("type") && "nautec:alt".equals(JsonUtils.getString(o, "type"))) {
            List<ItemStack> l = AltIngredientFactory.resolve(o);
            return l.isEmpty() ? ItemStack.EMPTY : l.get(0).copy();
        }
        return CraftingHelper.getItemStack(withData(o), CTX);
    }

    private static FluidStack fluid(JsonObject o) {
        if (o == null || !o.has("id")) return null;
        String id = JsonUtils.getString(o, "id");
        String name = id.substring(id.indexOf(':') + 1);
        return FluidRegistry.getFluidStack(name, JsonUtils.getInt(o, "amount", 1000));
    }

    private static List<Counted> counted(JsonArray a) {
        List<Counted> l = new ArrayList<>();
        for (JsonElement e : a) l.add(new Counted(ingredient(e), JsonUtils.getInt(e.getAsJsonObject(), "count", 1)));
        return l;
    }

    public static void load() {
        JsonArray index = read("_index.json").getAsJsonArray();
        for (JsonElement e : index) {
            String path = e.getAsString();
            try {
                if (path.startsWith("bacteria/")) {
                    Bacteria.register(path.substring(9, path.length() - 5), read(path).getAsJsonObject());
                    continue;
                }
                if (path.equals("_index.json")) continue;
                if (path.equals("bacteria_obtaining.json")) {
                    for (Map.Entry<String, JsonElement> en : read(path).getAsJsonObject().entrySet())
                        OBTAINING.put(en.getKey(), en.getValue().getAsJsonObject());
                    continue;
                }
                if (path.equals("smelting.json")) {
                    for (JsonElement s : read(path).getAsJsonArray()) {
                        JsonObject o = s.getAsJsonObject();
                        for (ItemStack in : ingredient(o.get("input")).getMatchingStacks())
                            GameRegistry.addSmelting(in, stack(o.getAsJsonObject("result")), JsonUtils.getFloat(o, "xp", 0));
                    }
                    continue;
                }
                JsonObject o = read(path).getAsJsonObject();
                String type = JsonUtils.getString(o, "type");
                switch (type) {
                    case "nautec:item_transformation":
                        TRANSFORMATION.add(new Transformation(ingredient(o.get("ingredient")), stack(o.getAsJsonObject("result")),
                                JsonUtils.getFloat(o, "purity", 0), JsonUtils.getInt(o, "duration", 100)));
                        break;
                    case "nautec:item_etching":
                        ETCHING.add(new Etching(ingredient(o.get("ingredient")), stack(o.getAsJsonObject("result")), JsonUtils.getInt(o, "duration", 100)));
                        break;
                    case "nautec:aquatic_catalyst_channeling":
                        CHANNELING.add(new Channeling(path, ingredient(o.get("ingredient")), JsonUtils.getInt(o, "power_amount"),
                                JsonUtils.getInt(o, "duration"), JsonUtils.getFloat(o, "purity", 0)));
                        break;
                    case "nautec:mixing":
                        MIXING.add(new Mixing(counted(o.getAsJsonArray("ingredients")), fluid(o.getAsJsonObject("fluid_ingredient")),
                                stack(o.getAsJsonObject("result")), fluid(o.getAsJsonObject("fluid_result")), JsonUtils.getInt(o, "duration", 100)));
                        break;
                    case "nautec:augmentation":
                        AUGMENTATION.add(new Augmentation(Item.REGISTRY.getObject(new ResourceLocation(JsonUtils.getString(o, "augmentItem"))),
                                JsonUtils.getString(o, "desc", ""), counted(o.getAsJsonArray("ingredients")),
                                JsonUtils.getString(o, "resultAugment").replace("nautec:", "")));
                        break;
                    case "nautec:bacteria_incubation": {
                        JsonObject g = o.getAsJsonObject("growth");
                        INCUBATION.add(new Incubation(JsonUtils.getString(o, "bacteria").replace("nautec:", ""), ingredient(o.get("nutrient")),
                                JsonUtils.getFloat(o, "consume_chance", 0.1f), JsonUtils.getInt(g, "min"), JsonUtils.getInt(g, "max")));
                        break;
                    }
                    case "nautec:bacteria_mutation":
                        MUTATION.add(new Mutation(JsonUtils.getString(o, "input_bacteria").replace("nautec:", ""),
                                JsonUtils.getString(o, "result_bacteria").replace("nautec:", ""), ingredient(o.get("catalyst")),
                                JsonUtils.getFloat(o, "chance", 1)));
                        break;
                    default:
                        Nautec.LOGGER.warn("Unknown NauTec recipe type {} in {}", type, path);
                }
            } catch (Exception ex) {
                Nautec.LOGGER.error("Failed to load NauTec data {}", path, ex);
            }
        }
        Nautec.LOGGER.info("NauTec Legacy: {} transformation, {} etching, {} channeling, {} mixing, {} augmentation, {} incubation, {} mutation recipes, {} bacteria",
                TRANSFORMATION.size(), ETCHING.size(), CHANNELING.size(), MIXING.size(), AUGMENTATION.size(), INCUBATION.size(), MUTATION.size(), Bacteria.ALL.size());
    }

    public static Transformation findTransformation(ItemStack s, float purity) {
        for (Transformation r : TRANSFORMATION) if (r.in.apply(s) && purity >= r.purity) return r;
        return null;
    }

    public static Etching findEtching(ItemStack s) {
        for (Etching r : ETCHING) if (r.in.apply(s)) return r;
        return null;
    }

    public static Channeling findChanneling(ItemStack s) {
        if (s.isEmpty()) return null;
        for (Channeling r : CHANNELING) if (r.in.apply(s)) return r;
        return null;
    }

    public static Channeling channelingById(String id) {
        for (Channeling r : CHANNELING) if (r.id.equals(id)) return r;
        return null;
    }

    /**
     * Upstream RecipeUtils.compareItems: the non-empty input stacks must pair 1:1 with the ingredients
     * (same count of stacks and ingredients), each stack holding at least the ingredient's count.
     */
    public static boolean matchCounted(List<ItemStack> inputs, List<Counted> ings) {
        if (inputs.size() != ings.size()) return false;
        return assign(inputs, ings, 0, new boolean[inputs.size()]);
    }

    private static boolean assign(List<ItemStack> in, List<Counted> ings, int i, boolean[] used) {
        if (i == ings.size()) return true;
        Counted c = ings.get(i);
        for (int j = 0; j < in.size(); j++) {
            if (!used[j] && c.ing.apply(in.get(j)) && in.get(j).getCount() >= c.count) {
                used[j] = true;
                if (assign(in, ings, i + 1, used)) return true;
                used[j] = false;
            }
        }
        return false;
    }

    public static Mixing findMixing(List<ItemStack> inputs, FluidStack fluid) {
        for (Mixing r : MIXING) {
            boolean fluidOk = r.fluidIn != null && fluid != null && fluid.getFluid() == r.fluidIn.getFluid() && fluid.amount >= r.fluidIn.amount;
            if (fluidOk && matchCounted(inputs, r.ingredients)) return r;
        }
        return null;
    }

    public static Augmentation findAugmentation(List<ItemStack> inputs) {
        for (Augmentation r : AUGMENTATION) if (matchCounted(inputs, r.ingredients)) return r;
        return null;
    }

    public static Incubation findIncubation(String bacteria, ItemStack nutrient) {
        for (Incubation r : INCUBATION) if (r.bacteria.equals(bacteria) && r.nutrient.apply(nutrient)) return r;
        return null;
    }

    public static Mutation findMutation(String bacteria, ItemStack catalyst) {
        for (Mutation r : MUTATION) if (r.input.equals(bacteria) && r.catalyst.apply(catalyst)) return r;
        return null;
    }
}
