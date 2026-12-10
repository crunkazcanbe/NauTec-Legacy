package com.portingdeadmods.nautec;

import net.minecraftforge.common.config.Config;

/** Upstream NTConfig options (same names/defaults) as a Forge 1.12 @Config, plus 1.12-only extras. */
@Config(modid = Nautec.MODID, name = "nautec")
public class NTConfig {
    @Config.Comment("The amount of power required by the mixer each tick.")
    @Config.RangeInt(min = 0)
    public static int mixerPower = 10;
    @Config.Comment("The amount of power required by the Augmentation Station each tick.")
    public static int augmentationStationPower = 25;
    @Config.Comment("The amount of power required by the Deep Sea Drain each tick.")
    public static int drainPower = 20;
    @Config.Comment("The distance of normal lasers.")
    @Config.RangeInt(min = 1, max = 128)
    public static int laserDistance = 16;
    @Config.Comment("The distance of Long Distance Laser lasers.")
    @Config.RangeInt(min = 1, max = 128)
    public static int longDistanceLaserDistance = 64;
    @Config.Comment("The capacity of the Mixers Input Tank")
    public static int mixerInputCapacity = 1000;
    @Config.Comment("The capacity of the Mixers Output Tank")
    public static int mixerOutputCapacity = 1000;
    @Config.Comment("The amount of salt water collected by the Deep Sea Drain each second (mb)")
    public static int drainSaltWaterAmount = 500;
    @Config.Comment("The fluid capacity of the Deep Sea Drain")
    public static int drainCapacity = 128000;
    @Config.Comment("Give the player the NauTec guide book (Patchouli) when joining a world for the first time")
    public static boolean spawnBookInInventory = true;
    @Config.Comment("Filling a bucket with water in an ocean biome gives Salt Water")
    public static boolean collectSaltWater = true;
    @Config.Comment("Right-clicking a glass bottle on a bubble column (or on water above magma/soul sand) gives Pressurized Air")
    public static boolean collectAirWithBottle = true;
    @Config.Comment("The amount of damage the guardian eye augment laser deals")
    public static int guardianAugmentDamage = 3;
    @Config.Comment("Render augments (dolphin fin, guardian eye) on players")
    public static boolean allowAugmentRendering = true;
    @Config.Comment("The amount of laser power required to have the fisher work")
    public static int fisherLaserLevel = 1;
    @Config.Comment("The amount of ticks the fisher takes to make a new item")
    public static int fisherRunDuration = 40;
    @Config.Comment("The radius on the x and z plane the fisher checks for water")
    public static int fisherRadius = 2;
    @Config.Comment("The y depth the fisher checks for water")
    public static int fisherDepth = 2;
    @Config.Comment("The maximum rate at which bacteria can grow")
    public static float bacteriaGrowthRateCap = 5;
    @Config.Comment("The maximum rate at which bacteria can produce")
    public static float bacteriaProductionRateCap = 2;
    @Config.Comment("The maximum rate at which bacteria can resist mutation")
    public static float bacteriaMutationResistanceCap = 1;
    @Config.Comment("The maximum size a bacteria colony can grow to")
    public static int bacteriaColonySizeCap = 40000;
    @Config.Comment("The maximum lifespan of a bacteria colony")
    public static int bacteriaLifespanCap = 24000;
    @Config.Comment("Ticks the Bacterial Analyzer needs per Petri Dish")
    public static int bacteriaAnalyzerCraftingSpeed = 60;
    @Config.Comment("Power used by the Bacterial Analyzer each tick")
    public static int bacteriaAnalyzerPowerUsage = 5;
    @Config.Comment("Ticks the Mutator needs per mutation")
    public static int mutatorCraftingSpeed = 240;
    @Config.Comment("Power used by the Mutator each tick")
    public static int mutatorPowerUsage = 10;
    @Config.Comment("1.12: chance (0-1) that a guardian/dolphin/drowned drop table rolls (upstream loot modifier chances)")
    public static float mobDropChance = 0.2f;
    @Config.Comment("1.12: generate NauTec ocean ruins + crystal geodes (1 per 16x16 chunk region in ocean biomes)")
    public static boolean generateStructures = true;
    @Config.Comment("1.12: generate prismarine sand patches on ocean floors and beaches")
    public static boolean generatePrismarineSand = true;
    @Config.Comment("1.12: structure region size in chunks (upstream spacing 16)")
    @Config.RangeInt(min = 4, max = 64)
    public static int structureSpacing = 16;
}
