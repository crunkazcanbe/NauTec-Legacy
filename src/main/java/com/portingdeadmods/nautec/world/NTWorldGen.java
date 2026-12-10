package com.portingdeadmods.nautec.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.NTEvents;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.tile.Tiles;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.IWorldGenerator;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Upstream worldgen: prismarine sand patches (ocean floor + beaches) and the two structure sets - ocean ruins (ruins_1)
 * on the ocean floor and crystal geodes (stone/deepslate) buried 10-25 blocks below it. Structures are the upstream
 * NBT templates converted by tools/gen_structures.py; one attempt per structureSpacing x structureSpacing chunk region.
 */
public class NTWorldGen implements IWorldGenerator {
    static final class Template {
        final int[] size;
        final IBlockState[] palette;
        final JsonArray blocks;

        Template(String name) {
            JsonObject o = new JsonParser().parse(new InputStreamReader(NTWorldGen.class.getResourceAsStream("/assets/nautec/structures/" + name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray s = o.getAsJsonArray("size");
            size = new int[]{s.get(0).getAsInt(), s.get(1).getAsInt(), s.get(2).getAsInt()};
            JsonArray p = o.getAsJsonArray("palette");
            palette = new IBlockState[p.size()];
            for (int i = 0; i < p.size(); i++) {
                String str = p.get(i).getAsString();
                int c = str.lastIndexOf(':');
                Block b = Block.getBlockFromName(str.substring(0, c));
                palette[i] = b == null ? Blocks.STONE.getDefaultState() : b.getStateFromMeta(Integer.parseInt(str.substring(c + 1)));
            }
            blocks = o.getAsJsonArray("blocks");
        }

        void place(World w, BlockPos origin, Random rand) {
            for (int i = 0; i < blocks.size(); i++) {
                JsonArray b = blocks.get(i).getAsJsonArray();
                BlockPos p = origin.add(b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt());
                IBlockState s = palette[b.get(3).getAsInt()];
                if (p.getY() < 1 || p.getY() > 255) continue;
                if (s.getBlock() == NTContent.PRISMARINE_CRYSTAL) {
                    NTEvents.buildCrystal(w, p, false, false);
                    continue;
                }
                w.setBlockState(p, s, 2);
                if (b.size() > 4) {
                    ResourceLocation lt = new ResourceLocation(b.get(4).getAsString());
                    TileEntity te = w.getTileEntity(p);
                    if (te instanceof Tiles.Crate) {
                        ((Tiles.Crate) te).lootTable = lt;
                        ((Tiles.Crate) te).lootSeed = rand.nextLong();
                    } else if (te instanceof TileEntityChest) ((TileEntityChest) te).setLootTable(lt, rand.nextLong());
                }
            }
        }
    }

    private static Template ruins, stoneGeode, deepGeode;

    private static void load() {
        if (ruins != null) return;
        ruins = new Template("ruins_1");
        stoneGeode = new Template("stone_crystal_geode");
        deepGeode = new Template("deepslate_crystal_geode");
    }

    @Override
    public void generate(Random random, int cx, int cz, World w, IChunkGenerator gen, IChunkProvider prov) {
        if (w.provider.getDimension() != 0) return;
        int x = cx * 16 + 8, z = cz * 16 + 8;
        Biome biome = w.getBiome(new BlockPos(x + 8, 64, z + 8));
        boolean ocean = BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN), beach = BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH);
        if (NTConfig.generatePrismarineSand && (ocean || beach) && random.nextInt(ocean ? 2 : 4) == 0) sand(w, random, x + random.nextInt(16), z + random.nextInt(16));
        if (!NTConfig.generateStructures || !ocean) return;
        load();
        // ruins_1 (salt like upstream structure_set) and geodes (salt 1224877321): one chunk per region
        if (isStart(w, cx, cz, 14357618)) {
            BlockPos floor = floor(w, x + 4, z + 4);
            if (floor != null && floor.getY() < w.getSeaLevel() - 2) {
                ruins.place(w, floor.down(), random);
                Nautec.LOGGER.info("NauTec ruins at {}", floor);
            }
        }
        if (isStart(w, cx, cz, 1224877321)) {
            BlockPos floor = floor(w, x + 10, z + 10);
            if (floor != null) {
                int y = floor.getY() - 10 - random.nextInt(16) - 18;
                if (y > 6) {
                    (random.nextBoolean() ? stoneGeode : deepGeode).place(w, new BlockPos(x, y, z), random);
                    Nautec.LOGGER.info("NauTec geode at {} {} {}", x, y, z);
                }
            }
        }
    }

    /** Random spread placement: region of structureSpacing chunks, start chunk in its first half (separation). */
    static boolean isStart(World w, int cx, int cz, int salt) {
        int sp = NTConfig.structureSpacing, sep = Math.max(1, sp / 2);
        int rx = Math.floorDiv(cx, sp), rz = Math.floorDiv(cz, sp);
        Random r = new Random(rx * 341873128712L + rz * 132897987541L + w.getSeed() + salt);
        return cx == rx * sp + r.nextInt(sp - sep) && cz == rz * sp + r.nextInt(sp - sep);
    }

    /** First non-water, non-air block below the water column. */
    static BlockPos floor(World w, int x, int z) {
        BlockPos p = new BlockPos(x, w.getSeaLevel() - 1, z);
        if (w.getBlockState(p).getMaterial() != Material.WATER) return null;
        while (p.getY() > 5 && (w.getBlockState(p).getMaterial() == Material.WATER || w.isAirBlock(p))) p = p.down();
        return p.up();
    }

    static void sand(World w, Random r, int x, int z) {
        BlockPos top = w.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));
        BlockPos f = floor(w, x, z);
        BlockPos c = (f != null ? f : top).down();
        int rad = 2 + r.nextInt(3);
        IBlockState sand = NTContent.PRISMARINE_SAND.getDefaultState();
        for (int dx = -rad; dx <= rad; dx++)
            for (int dz = -rad; dz <= rad; dz++) {
                if (dx * dx + dz * dz > rad * rad) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos p = c.add(dx, dy, dz);
                    Block b = w.getBlockState(p).getBlock();
                    if (b == Blocks.SAND || b == Blocks.GRAVEL || b == Blocks.DIRT || b == Blocks.CLAY) w.setBlockState(p, sand, 2);
                }
            }
    }
}
