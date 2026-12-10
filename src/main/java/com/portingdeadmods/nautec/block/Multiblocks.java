package com.portingdeadmods.nautec.block;

import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.tile.Tiles;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Port of NauTec's three multiblocks (upstream content/multiblocks): Deep Sea Drain (3x3 of drain walls around the
 * drain), Augmentation Station (5x5 cross: steel corners, polished prismarine, 4 extensions) and Bio Reactor
 * (3x3x2: pillar corners, containment shields, polished prismarine floor, controller on top). Formed with the
 * Aquarine Steel Wrench on the controller; breaking any piece unforms it and gives the blocks back.
 */
public final class Multiblocks {
    public static boolean unforming;

    private Multiblocks() {
    }

    static final class Entry {
        final BlockPos rel;
        final Block expect;
        final int index; // part index (-1 = controller / extension)

        Entry(int x, int y, int z, Block expect, int index) {
            this.rel = new BlockPos(x, y, z);
            this.expect = expect;
            this.index = index;
        }
    }

    static List<Entry> layout(Block controller) {
        List<Entry> l = new ArrayList<>();
        if (controller == NTContent.DRAIN) {
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++)
                    if (dx != 0 || dz != 0) l.add(new Entry(dx, 0, dz, NTContent.DRAIN_WALL, (dz + 1) * 3 + dx + 1));
        } else if (controller == NTContent.AUGMENTATION_STATION) {
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    Block b = dx != 0 && dz != 0 ? NTContent.AQUARINE_STEEL_BLOCK : NTContent.POLISHED_PRISMARINE;
                    l.add(new Entry(dx, 0, dz, b, (dz + 1) * 3 + dx + 1));
                }
            for (EnumFacing f : EnumFacing.HORIZONTALS)
                l.add(new Entry(f.getFrontOffsetX() * 2, 0, f.getFrontOffsetZ() * 2, NTContent.AUGMENTATION_STATION_EXTENSION, -1));
        } else if (controller == NTContent.BIO_REACTOR) {
            for (int dy = -1; dy <= 0; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0 && dy == 0) continue;
                        Block b = dx != 0 && dz != 0 ? NTContent.DARK_PRISMARINE_PILLAR : dx == 0 && dz == 0 ? NTContent.POLISHED_PRISMARINE : NTContent.BACTERIAL_CONTAINMENT_SHIELD;
                        l.add(new Entry(dx, dy, dz, b, (dz + 1) * 3 + dx + 1));
                    }
        }
        return l;
    }

    static Block partBlock(Block controller) {
        return controller == NTContent.DRAIN ? NTContent.DRAIN_PART : controller == NTContent.AUGMENTATION_STATION ? NTContent.AUGMENTATION_STATION_PART : NTContent.BIO_REACTOR_PART;
    }

    public static boolean isController(Block b) {
        return b == NTContent.DRAIN || b == NTContent.AUGMENTATION_STATION || b == NTContent.BIO_REACTOR;
    }

    /** Wrench on an unformed controller. */
    public static boolean form(World world, BlockPos pos, EntityPlayer player) {
        IBlockState cs = world.getBlockState(pos);
        Block c = cs.getBlock();
        if (!isController(c) || cs.getValue(NTContent.FORMED)) return false;
        List<Entry> l = layout(c);
        for (Entry e : l) {
            BlockPos p = pos.add(e.rel);
            IBlockState s = world.getBlockState(p);
            boolean ok = s.getBlock() == e.expect && (e.expect != NTContent.AUGMENTATION_STATION_EXTENSION || !s.getValue(NTContent.FORMED));
            if (!ok) {
                if (!world.isRemote) {
                    player.sendMessage(new TextComponentString("§cMissing or invalid block"));
                    player.sendMessage(new TextComponentString(String.format("Coordinates: %d, %d, %d", p.getX(), p.getY(), p.getZ())));
                    player.sendMessage(new TextComponentString("Expected: " + new ItemStack(e.expect).getDisplayName()));
                    player.sendMessage(new TextComponentString("Block: " + s.getBlock().getLocalizedName()));
                }
                return true;
            }
        }
        if (world.isRemote) return true;
        for (Entry e : l) {
            BlockPos p = pos.add(e.rel);
            IBlockState orig = world.getBlockState(p);
            if (e.expect == NTContent.AUGMENTATION_STATION_EXTENSION) {
                EnumFacing towards = EnumFacing.getFacingFromVector(-e.rel.getX(), 0, -e.rel.getZ());
                world.setBlockState(p, orig.withProperty(NTContent.FORMED, true).withProperty(BlockNT.FACING4, towards), 3);
                continue;
            }
            IBlockState part = partBlock(c).getDefaultState().withProperty(NTContent.partProp(c), e.index);
            world.setBlockState(p, part, 3);
            TileEntity te = world.getTileEntity(p);
            if (te instanceof Tiles.Part) {
                ((Tiles.Part) te).controller = pos;
                ((Tiles.Part) te).original = orig;
                ((Tiles.Part) te).markDirty();
            }
        }
        world.setBlockState(pos, cs.withProperty(NTContent.FORMED, true), 3);
        world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.6f, 1.4f);
        return true;
    }

    /** Restore every piece; the piece at {@code broken} (being destroyed right now) drops its original block. */
    public static void unform(World world, BlockPos controller, BlockPos broken) {
        IBlockState cs = world.getBlockState(controller);
        Block c = cs.getBlock();
        if (!isController(c)) return;
        unforming = true;
        try {
            for (Entry e : layout(c)) {
                BlockPos p = controller.add(e.rel);
                IBlockState s = world.getBlockState(p);
                if (e.expect == NTContent.AUGMENTATION_STATION_EXTENSION) {
                    if (s.getBlock() == NTContent.AUGMENTATION_STATION_EXTENSION && !p.equals(broken))
                        world.setBlockState(p, s.withProperty(NTContent.FORMED, false), 3);
                    continue;
                }
                TileEntity te = world.getTileEntity(p);
                IBlockState orig = te instanceof Tiles.Part && ((Tiles.Part) te).original != null ? ((Tiles.Part) te).original : e.expect.getDefaultState();
                if (s.getBlock() != partBlock(c)) continue;
                if (p.equals(broken)) {
                    InventoryHelper.spawnItemStack(world, p.getX(), p.getY(), p.getZ(), new ItemStack(orig.getBlock(), 1, orig.getBlock().damageDropped(orig)));
                } else world.setBlockState(p, orig, 3);
            }
            if (!controller.equals(broken)) world.setBlockState(controller, cs.withProperty(NTContent.FORMED, false), 3);
        } finally {
            unforming = false;
        }
    }
}
