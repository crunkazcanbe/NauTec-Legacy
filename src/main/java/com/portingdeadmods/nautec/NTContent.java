package com.portingdeadmods.nautec;

import com.portingdeadmods.nautec.block.BlockNT;
import com.portingdeadmods.nautec.block.BlockNT.Place;
import com.portingdeadmods.nautec.item.Items;
import com.portingdeadmods.nautec.tile.Tiles;
import com.portingdeadmods.nautec.tile.TilesAug;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Every NauTec block, item and fluid (ports of registries/NTBlocks, NTItems, NTFluids). */
public final class NTContent {
    private NTContent() {
    }

    // ---- properties ----
    public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 8);
    public static final PropertyInteger INDEX = PropertyInteger.create("index", 0, 5);
    public static final PropertyBool FORMED = PropertyBool.create("formed");
    public static final PropertyBool OPEN = PropertyBool.create("open");
    public static final PropertyBool LASER_PORT = PropertyBool.create("laser_port");
    public static final PropertyBool HATCH = PropertyBool.create("hatch");
    public static final PropertyBool TOP = PropertyBool.create("top");
    public static final PropertyInteger DRAIN_PART_PROP = PropertyInteger.create("drain_part", 0, 8);
    public static final PropertyInteger AS_PART = PropertyInteger.create("as_part", 0, 8);
    public static final PropertyInteger BIO_PART = PropertyInteger.create("bio_reactor_part", 0, 8);

    public enum Conn implements IStringSerializable {
        NONE, INPUT, OUTPUT;

        @Override
        public String getName() {
            return name().toLowerCase();
        }
    }

    @SuppressWarnings("unchecked")
    public static final PropertyEnum<Conn>[] CONNECTION = new PropertyEnum[6];

    static {
        for (EnumFacing f : EnumFacing.values()) CONNECTION[f.ordinal()] = PropertyEnum.create(f.getName(), Conn.class);
    }

    public static IProperty<Integer> partProp(Block controller) {
        return controller == DRAIN ? DRAIN_PART_PROP : controller == AUGMENTATION_STATION ? AS_PART : BIO_PART;
    }

    // ---- fluids ----
    public static Fluid SALTWATER, EAS, ETCHING_ACID, OIL;

    static Fluid fluid(String name, String still, String flow, int color, int density, int viscosity) {
        Fluid f = new Fluid(name, new ResourceLocation(still), new ResourceLocation(flow), color) {
        }.setUnlocalizedName(Nautec.MODID + "." + name).setDensity(density).setViscosity(viscosity);
        if (!FluidRegistry.registerFluid(f)) f = FluidRegistry.getFluid(name);
        FluidRegistry.addBucketForFluid(f);
        return f;
    }

    public static void initFluids() {
        SALTWATER = fluid("saltwater", "minecraft:blocks/water_still", "minecraft:blocks/water_flow", 0xFF3F76E4, 1025, 1000);
        EAS = fluid("eas", "nautec:fluid/eas_fluid", "nautec:fluid/eas_fluid", 0xFFFFFFFF, 1100, 1500);
        ETCHING_ACID = fluid("etching_acid", "nautec:fluid/etching_acid", "nautec:fluid/etching_acid", 0xFFFFFFFF, 1200, 1200);
        OIL = fluid("oil", "minecraft:blocks/water_still", "minecraft:blocks/water_flow", 0xFF1A1410, 900, 4000);
    }

    public static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();

    // ---- blocks ----
    public static Block PRISMARINE_SAND, CRATE, RUSTY_CRATE, OIL_BARREL, BROWN_POLYMER_BLOCK, DARK_PRISMARINE_PILLAR, CHISELED_DARK_PRISMARINE,
            POLISHED_PRISMARINE, AQUARINE_STEEL_BLOCK, CAST_IRON_BLOCK, AQUATIC_CATALYST, PRISMARINE_RELAY, MIXER, LONG_DISTANCE_LASER, LASER_JUNCTION,
            PRISMARINE_CRYSTAL, PRISMARINE_CRYSTAL_PART, DECORATIVE_PRISMARINE_CRYSTAL, DECORATIVE_PRISMARINE_CRYSTAL_PART, ANCHOR, CHARGER, FISHING_STATION,
            MUTATOR, INCUBATOR, BIO_REACTOR, BIO_REACTOR_PART, BACTERIAL_ANALYZER, BACTERIAL_ANALYZER_TOP, DRAIN, DRAIN_WALL, DRAIN_PART,
            AUGMENTATION_STATION, AUGMENTATION_STATION_PART, AUGMENTATION_STATION_EXTENSION, BACTERIAL_CONTAINMENT_SHIELD, CREATIVE_POWER_SOURCE,
            CREATIVE_ENERGY_SOURCE, ENERGY_CONVERTER;
    public static Block SALTWATER_BLOCK, EAS_BLOCK, ETCHING_ACID_BLOCK, OIL_BLOCK;

    // ---- items ----
    public static Item AQUARINE_STEEL_INGOT, ATLANTIC_GOLD_INGOT, ATLANTIC_GOLD_NUGGET, PRISMARINE_CRYSTAL_SHARD, PRISMARINE_LENS, AIR_BOTTLE,
            AQUARINE_STEEL_COMPOUND, CAST_IRON_COMPOUND, SALT, RUSTY_GEAR, GEAR, ANCIENT_VALVE, VALVE, BROKEN_WHISK, WHISK, DAMAGED_AQUATIC_CHIP,
            AQUATIC_CHIP, BURNT_COIL, LASER_CHANNELING_COIL, CAST_IRON_INGOT, CAST_IRON_NUGGET, CAST_IRON_ROD, BROWN_POLYMER, DROWNED_LUNGS,
            DOLPHIN_FIN, GUARDIAN_EYE, ELDRITCH_HEART, CLAW_ROBOT_ARM, GLASS_VIAL, EAS_VIAL, GRAFTING_TOOL, PETRI_DISH, PRISMATIC_BATTERY,
            PRISM_MONOCLE, DIVING_HELMET, DIVING_CHESTPLATE, DIVING_LEGGINGS, DIVING_BOOTS, AQUARINE_HELMET, AQUARINE_CHESTPLATE, AQUARINE_LEGGINGS,
            AQUARINE_BOOTS, NEPTUNES_TRIDENT, AQUARINE_SWORD, AQUARINE_AXE, AQUARINE_HOE, AQUARINE_PICKAXE, AQUARINE_SHOVEL, AQUARINE_WRENCH, CROWBAR,
            NAUTEC_GUIDE;

    static Block add(Block b, boolean item) {
        BLOCKS.add(b);
        if (item) ITEMS.add(new ItemBlock(b).setRegistryName(b.getRegistryName()));
        return b;
    }

    static BlockNT simple(String name, Material m, float h, SoundType st) {
        BlockNT b = BlockNT.make(name, m, h);
        b.meta();
        b.setSoundType(st);
        add(b, true);
        return b;
    }

    public static class PrismarineSand extends BlockFalling {
        public PrismarineSand() {
            super(Material.SAND);
            setRegistryName(Nautec.MODID, "prismarine_sand");
            setUnlocalizedName(Nautec.MODID + ".prismarine_sand");
            setHardness(0.5f);
            setSoundType(SoundType.SAND);
            setCreativeTab(Nautec.TAB);
        }

        @Override
        public int getExpDrop(IBlockState state, IBlockAccess world, BlockPos pos, int fortune) {
            return 4 + new Random().nextInt(3);
        }

        @Override
        public MapColor getMapColor(IBlockState s, IBlockAccess w, BlockPos p) {
            return MapColor.DIAMOND;
        }
    }

    public static class Pillar extends BlockRotatedPillar {
        public Pillar() {
            super(Material.ROCK);
            setRegistryName(Nautec.MODID, "dark_prismarine_pillar");
            setUnlocalizedName(Nautec.MODID + ".dark_prismarine_pillar");
            setHardness(1.5f);
            setResistance(6);
            setCreativeTab(Nautec.TAB);
        }
    }

    public static void initBlocks() {
        Material IRON = Material.IRON, ROCK = Material.ROCK;
        PRISMARINE_SAND = add(new PrismarineSand(), true);
        CRATE = add(BlockNT.make("crate", Material.WOOD, 2.5f, OPEN).meta(OPEN).tile(Tiles.Crate::new), true);
        RUSTY_CRATE = add(BlockNT.make("rusty_crate", Material.WOOD, 2.5f, OPEN).meta(OPEN).tile(Tiles.Crate::new), true);
        ((BlockNT) CRATE).setSoundType(SoundType.WOOD);
        ((BlockNT) RUSTY_CRATE).setSoundType(SoundType.WOOD);
        OIL_BARREL = add(BlockNT.make("oil_barrel", IRON, 3f, BlockNT.FACING6, OPEN).meta(BlockNT.FACING6, OPEN).tile(Tiles.OilBarrel::new).place(Place.LOOK_OPPOSITE), true);
        BROWN_POLYMER_BLOCK = simple("brown_polymer_block", Material.CLOTH, 1f, SoundType.CLOTH);
        DARK_PRISMARINE_PILLAR = add(new Pillar(), true);
        CHISELED_DARK_PRISMARINE = simple("chiseled_dark_prismarine", ROCK, 1.5f, SoundType.STONE);
        POLISHED_PRISMARINE = simple("polished_prismarine", ROCK, 1.5f, SoundType.STONE);
        AQUARINE_STEEL_BLOCK = simple("aquarine_steel_block", IRON, 5f, SoundType.METAL);
        CAST_IRON_BLOCK = simple("cast_iron_block", IRON, 5f, SoundType.METAL);
        AQUATIC_CATALYST = add(BlockNT.make("aquatic_catalyst", ROCK, 3f, BlockNT.FACING6, STAGE).meta(BlockNT.FACING6).tile(Tiles.Catalyst::new).place(Place.LOOK_OPPOSITE), true);
        PRISMARINE_RELAY = add(BlockNT.make("prismarine_laser_relay", ROCK, 1.5f, BlockNT.FACING6).meta(BlockNT.FACING6).tile(Tiles.Relay::new).place(Place.CLICKED_OPPOSITE).box(4, 4, 0, 12, 12, 16), true);
        MIXER = add(BlockNT.make("mixer", IRON, 3f).meta().tile(Tiles.Mixer::new).cutout(), true);
        LONG_DISTANCE_LASER = add(BlockNT.make("long_distance_laser", IRON, 3f, BlockNT.FACING6).meta(BlockNT.FACING6).tile(Tiles.LongDistanceLaser::new).place(Place.LOOK_OPPOSITE).cutout(), true);
        LASER_JUNCTION = add(BlockNT.make("laser_junction", IRON, 3f, CONNECTION).meta().tile(Tiles.Junction::new).cutout(), true);
        PRISMARINE_CRYSTAL = add(BlockNT.make("prismarine_crystal", Material.GLASS, 3f).meta().tile(Tiles.Crystal::new).tesr().box(2, 0, 2, 14, 16, 14), true);
        PRISMARINE_CRYSTAL_PART = add(BlockNT.make("prismarine_crystal_part", Material.GLASS, 3f, INDEX).meta(INDEX).tile(Tiles.CrystalPart::new).tesr().box(2, 0, 2, 14, 16, 14), false);
        DECORATIVE_PRISMARINE_CRYSTAL = add(BlockNT.make("decorative_prismarine_crystal", Material.GLASS, 1f).meta().tile(Tiles.DecoCrystal::new).tesr().box(2, 0, 2, 14, 16, 14), true);
        DECORATIVE_PRISMARINE_CRYSTAL_PART = add(BlockNT.make("decorative_prismarine_crystal_part", Material.GLASS, 1f, INDEX).meta(INDEX).tile(Tiles.DecoCrystalPart::new).tesr().box(2, 0, 2, 14, 16, 14), false);
        for (Block b : new Block[]{PRISMARINE_CRYSTAL, PRISMARINE_CRYSTAL_PART, DECORATIVE_PRISMARINE_CRYSTAL, DECORATIVE_PRISMARINE_CRYSTAL_PART}) {
            ((BlockNT) b).setSoundType(SoundType.GLASS);
            b.setLightLevel(0.6f);
        }
        ANCHOR = add(BlockNT.make("anchor", IRON, 5f, BlockNT.FACING4).meta(BlockNT.FACING4).tile(Tiles.Anchor::new).place(Place.PLAYER_HORIZONTAL).tesr().box(0, 0, 6, 16, 16, 10), true);
        CHARGER = add(BlockNT.make("charger", IRON, 3f).meta().tile(Tiles.Charger::new).cutout(), true);
        FISHING_STATION = add(BlockNT.make("fishing_station", IRON, 3f).meta().tile(Tiles.FishingStation::new).cutout(), true);
        MUTATOR = add(BlockNT.make("mutator", IRON, 3f).meta().tile(Tiles.Mutator::new).cutout(), true);
        INCUBATOR = add(BlockNT.make("incubator", IRON, 3f).meta().tile(Tiles.Incubator::new).cutout(), true);
        BIO_REACTOR = add(BlockNT.make("bio_reactor", IRON, 3f, FORMED).meta(FORMED).tile(TilesAug.BioReactor::new), true);
        BIO_REACTOR_PART = add(BlockNT.make("bio_reactor_part", IRON, 3f, BIO_PART, HATCH, TOP).meta(BIO_PART).tile(Tiles.Part::new).translucent(), false);
        BACTERIAL_ANALYZER = add(BlockNT.make("bacterial_analyzer", IRON, 3f, BlockNT.FACING4).meta(BlockNT.FACING4).tile(Tiles.Analyzer::new).place(Place.PLAYER_HORIZONTAL_OPPOSITE).cutout(), true);
        BACTERIAL_ANALYZER_TOP = add(BlockNT.make("bacterial_analyzer_top", IRON, 3f, BlockNT.FACING4).meta(BlockNT.FACING4).cutout(), false);
        ((BlockNT) BACTERIAL_ANALYZER_TOP).upperHalf = true;
        DRAIN = add(BlockNT.make("deep_sea_drain", IRON, 4f, FORMED).meta(FORMED).tile(Tiles.Drain::new), true);
        DRAIN_WALL = simple("deep_sea_drain_wall", IRON, 4f, SoundType.METAL);
        DRAIN_PART = add(BlockNT.make("deep_sea_drain_part", IRON, 4f, DRAIN_PART_PROP, LASER_PORT).meta(DRAIN_PART_PROP).tile(Tiles.Part::new), false);
        AUGMENTATION_STATION = add(BlockNT.make("augmentation_station", IRON, 4f, FORMED).meta(FORMED).tile(TilesAug.Station::new).cutout(), true);
        AUGMENTATION_STATION_PART = add(BlockNT.make("augmentation_station_part", IRON, 4f, AS_PART).meta(AS_PART).tile(Tiles.Part::new).cutout(), false);
        AUGMENTATION_STATION_EXTENSION = add(BlockNT.make("augmentation_station_extension", IRON, 4f, BlockNT.FACING4, FORMED).meta(BlockNT.FACING4, FORMED)
                .tile(TilesAug.Extension::new).place(Place.PLAYER_HORIZONTAL_OPPOSITE).cutout(), true);
        BACTERIAL_CONTAINMENT_SHIELD = add(BlockNT.make("bacterial_containment_shield", Material.GLASS, 1.5f).meta().translucent(), true);
        ((BlockNT) BACTERIAL_CONTAINMENT_SHIELD).setSoundType(SoundType.GLASS);
        CREATIVE_POWER_SOURCE = add(BlockNT.make("creative_power_source", IRON, -1f).meta().tile(Tiles.CreativePower::new), true);
        CREATIVE_ENERGY_SOURCE = add(BlockNT.make("creative_energy_source", IRON, -1f).meta().tile(Tiles.CreativeEnergy::new), true);
        ENERGY_CONVERTER = add(BlockNT.make("energy_converter", IRON, 3f).meta().tile(Tiles.EnergyConverter::new), true);
        for (Block b : BLOCKS)
            if (b instanceof BlockNT && b.getDefaultState().getMaterial() == IRON) ((BlockNT) b).setSoundType(SoundType.METAL);
        ((BlockNT) CREATIVE_POWER_SOURCE).setBlockUnbreakable();
        ((BlockNT) CREATIVE_ENERGY_SOURCE).setBlockUnbreakable();
        // fluid blocks
        SALTWATER_BLOCK = fluidBlock(SALTWATER, Material.WATER);
        EAS_BLOCK = fluidBlock(EAS, Material.WATER);
        ETCHING_ACID_BLOCK = fluidBlock(ETCHING_ACID, Material.WATER);
        OIL_BLOCK = fluidBlock(OIL, Material.WATER);
    }

    static Block fluidBlock(Fluid f, Material m) {
        BlockFluidClassic b = new BlockFluidClassic(f, m);
        b.setRegistryName(Nautec.MODID, f.getName());
        b.setUnlocalizedName(Nautec.MODID + "." + f.getName());
        BLOCKS.add(b);
        return b;
    }

    static Item item(String name) {
        return item(new Item(), name);
    }

    static <T extends Item> T item(T i, String name) {
        i.setRegistryName(Nautec.MODID, name);
        i.setUnlocalizedName(Nautec.MODID + "." + name);
        i.setCreativeTab(Nautec.TAB);
        ITEMS.add(i);
        return i;
    }

    public static void initItems() {
        AQUARINE_STEEL_INGOT = item("aquarine_steel_ingot");
        ATLANTIC_GOLD_INGOT = item("atlantic_gold_ingot");
        ATLANTIC_GOLD_NUGGET = item("atlantic_gold_nugget");
        PRISMARINE_CRYSTAL_SHARD = item("prismarine_crystal_shard");
        PRISMARINE_LENS = item("prismarine_lens");
        AIR_BOTTLE = item(new Items.AirBottle(), "air_bottle");
        AQUARINE_STEEL_COMPOUND = item("aquarine_steel_compound");
        CAST_IRON_COMPOUND = item("cast_iron_compound");
        SALT = item("salt");
        RUSTY_GEAR = item("rusty_gear");
        GEAR = item("gear");
        ANCIENT_VALVE = item("ancient_valve");
        VALVE = item("valve");
        BROKEN_WHISK = item("broken_whisk");
        WHISK = item("whisk");
        DAMAGED_AQUATIC_CHIP = item("damaged_aquatic_chip");
        AQUATIC_CHIP = item("aquatic_chip");
        BURNT_COIL = item("burnt_coil");
        LASER_CHANNELING_COIL = item("laser_channeling_coil");
        CAST_IRON_INGOT = item("cast_iron_ingot");
        CAST_IRON_NUGGET = item("cast_iron_nugget");
        CAST_IRON_ROD = item("cast_iron_rod");
        BROWN_POLYMER = item("brown_polymer");
        DROWNED_LUNGS = item("drowned_lungs");
        DOLPHIN_FIN = item("dolphin_fin");
        GUARDIAN_EYE = item("guardian_eye");
        ELDRITCH_HEART = item("eldritch_heart");
        CLAW_ROBOT_ARM = item(new Item().setMaxStackSize(16), "claw_robot_arm");
        GLASS_VIAL = item("glass_vial");
        EAS_VIAL = item("eas_vial");
        GRAFTING_TOOL = item(new Items.GraftingTool(), "grafting_tool");
        PETRI_DISH = item(new Items.PetriDish(), "petri_dish");
        PRISMATIC_BATTERY = item(new Items.Battery(), "prismatic_battery");
        PRISM_MONOCLE = item(new Items.PrismMonocle(), "prism_monocle");
        DIVING_HELMET = item(new Items.DivingArmor(EntityEquipmentSlot.HEAD), "diving_helmet");
        DIVING_CHESTPLATE = item(new Items.DivingArmor(EntityEquipmentSlot.CHEST), "diving_chestplate");
        DIVING_LEGGINGS = item(new Items.DivingArmor(EntityEquipmentSlot.LEGS), "diving_leggings");
        DIVING_BOOTS = item(new Items.DivingArmor(EntityEquipmentSlot.FEET), "diving_boots");
        AQUARINE_HELMET = item(new Items.AquarineArmor(EntityEquipmentSlot.HEAD), "aquarine_steel_helmet");
        AQUARINE_CHESTPLATE = item(new Items.AquarineArmor(EntityEquipmentSlot.CHEST), "aquarine_steel_chestplate");
        AQUARINE_LEGGINGS = item(new Items.AquarineArmor(EntityEquipmentSlot.LEGS), "aquarine_steel_leggings");
        AQUARINE_BOOTS = item(new Items.AquarineArmor(EntityEquipmentSlot.FEET), "aquarine_steel_boots");
        NEPTUNES_TRIDENT = item(new Items.NeptunesTrident(), "neptunes_trident");
        AQUARINE_SWORD = item(new Items.AquarineSword(), "aquarine_steel_sword");
        AQUARINE_AXE = item(new Items.AquarineAxe(), "aquarine_steel_axe");
        AQUARINE_HOE = item(new Items.AquarineHoe(), "aquarine_steel_hoe");
        AQUARINE_PICKAXE = item(new Items.AquarinePickaxe(), "aquarine_steel_pickaxe");
        AQUARINE_SHOVEL = item(new Items.AquarineShovel(), "aquarine_steel_shovel");
        AQUARINE_WRENCH = item(new Items.Wrench(), "aquarine_steel_wrench");
        CROWBAR = item(new Item().setMaxStackSize(1), "crowbar");
        NAUTEC_GUIDE = item(new Items.Guide(), "nautec_guide");
    }

    public static void registerTiles() {
        String m = Nautec.MODID + ":";
        GameRegistry.registerTileEntity(Tiles.Catalyst.class, new ResourceLocation(m + "aquatic_catalyst"));
        GameRegistry.registerTileEntity(Tiles.Relay.class, new ResourceLocation(m + "prismarine_laser_relay"));
        GameRegistry.registerTileEntity(Tiles.LongDistanceLaser.class, new ResourceLocation(m + "long_distance_laser"));
        GameRegistry.registerTileEntity(Tiles.Junction.class, new ResourceLocation(m + "laser_junction"));
        GameRegistry.registerTileEntity(Tiles.Crystal.class, new ResourceLocation(m + "prismarine_crystal"));
        GameRegistry.registerTileEntity(Tiles.CrystalPart.class, new ResourceLocation(m + "prismarine_crystal_part"));
        GameRegistry.registerTileEntity(Tiles.DecoCrystal.class, new ResourceLocation(m + "decorative_prismarine_crystal"));
        GameRegistry.registerTileEntity(Tiles.DecoCrystalPart.class, new ResourceLocation(m + "decorative_prismarine_crystal_part"));
        GameRegistry.registerTileEntity(Tiles.Charger.class, new ResourceLocation(m + "charger"));
        GameRegistry.registerTileEntity(Tiles.CreativePower.class, new ResourceLocation(m + "creative_power_source"));
        GameRegistry.registerTileEntity(Tiles.CreativeEnergy.class, new ResourceLocation(m + "creative_energy_source"));
        GameRegistry.registerTileEntity(Tiles.EnergyConverter.class, new ResourceLocation(m + "energy_converter"));
        GameRegistry.registerTileEntity(Tiles.Mixer.class, new ResourceLocation(m + "mixer"));
        GameRegistry.registerTileEntity(Tiles.FishingStation.class, new ResourceLocation(m + "fishing_station"));
        GameRegistry.registerTileEntity(Tiles.OilBarrel.class, new ResourceLocation(m + "oil_barrel"));
        GameRegistry.registerTileEntity(Tiles.Incubator.class, new ResourceLocation(m + "incubator"));
        GameRegistry.registerTileEntity(Tiles.Mutator.class, new ResourceLocation(m + "mutator"));
        GameRegistry.registerTileEntity(Tiles.Analyzer.class, new ResourceLocation(m + "bacterial_analyzer"));
        GameRegistry.registerTileEntity(Tiles.Anchor.class, new ResourceLocation(m + "anchor"));
        GameRegistry.registerTileEntity(Tiles.Crate.class, new ResourceLocation(m + "crate"));
        GameRegistry.registerTileEntity(Tiles.Part.class, new ResourceLocation(m + "multiblock_part"));
        GameRegistry.registerTileEntity(Tiles.Drain.class, new ResourceLocation(m + "deep_sea_drain"));
        GameRegistry.registerTileEntity(TilesAug.Station.class, new ResourceLocation(m + "augmentation_station"));
        GameRegistry.registerTileEntity(TilesAug.Extension.class, new ResourceLocation(m + "augmentation_station_extension"));
        GameRegistry.registerTileEntity(TilesAug.BioReactor.class, new ResourceLocation(m + "bio_reactor"));
    }
}
