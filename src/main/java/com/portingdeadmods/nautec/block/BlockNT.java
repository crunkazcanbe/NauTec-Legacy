package com.portingdeadmods.nautec.block;

import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.tile.TileBase;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;

import java.util.*;
import java.util.function.Supplier;

/**
 * One configurable block class for all NauTec blocks: optional tile entity, facing placement mode,
 * extra properties (meta-encoded or filled from the tile in getActualState), custom box, render flags.
 */
public class BlockNT extends Block {
    public static final PropertyDirection FACING6 = PropertyDirection.create("facing");
    public static final PropertyDirection FACING4 = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);

    public enum Place {NONE, LOOK_OPPOSITE, PLAYER_HORIZONTAL_OPPOSITE, CLICKED_OPPOSITE, PLAYER_HORIZONTAL}

    private static IProperty<?>[] pending;

    protected final IProperty<?>[] allProps;
    protected final List<IProperty<?>> metaProps = new ArrayList<>();
    public Supplier<? extends TileEntity> tile;
    public Place place = Place.NONE;
    public AxisAlignedBB box = FULL_BLOCK_AABB;
    public boolean full = true, cutout = false, translucent = false, tesrOnly = false, dropInventory = true;

    public static BlockNT make(String name, Material mat, float hardness, IProperty<?>... props) {
        pending = props;
        BlockNT b = new BlockNT(mat, props);
        b.setRegistryName(Nautec.MODID, name);
        b.setUnlocalizedName(Nautec.MODID + "." + name);
        b.setHardness(hardness);
        b.setResistance(hardness * 3);
        b.setCreativeTab(Nautec.TAB);
        return b;
    }

    protected BlockNT(Material mat, IProperty<?>[] props) {
        super(mat);
        this.allProps = props;
    }

    /** Properties stored in metadata (rest come from the tile via getActualState). Must fit 16 values. */
    public BlockNT meta(IProperty<?>... props) {
        metaProps.addAll(Arrays.asList(props));
        IBlockState s = blockState.getBaseState();
        for (IProperty<?> p : allProps) s = defaultOf(s, p);
        setDefaultState(s);
        return this;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState defaultOf(IBlockState s, IProperty p) {
        if (p == FACING6 || p == FACING4) return s.withProperty(p, EnumFacing.NORTH);
        return s.withProperty(p, (Comparable) vals(p).get(0));
    }

    @Override
    public Block setSoundType(net.minecraft.block.SoundType s) {
        return super.setSoundType(s);
    }

    public BlockNT tile(Supplier<? extends TileEntity> t) {
        this.tile = t;
        return this;
    }

    public BlockNT place(Place p) {
        this.place = p;
        return this;
    }

    public BlockNT box(double x1, double y1, double z1, double x2, double y2, double z2) {
        this.box = new AxisAlignedBB(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16);
        this.full = false;
        return this;
    }

    public BlockNT notFull() {
        this.full = false;
        return this;
    }

    public BlockNT cutout() {
        this.cutout = true;
        this.full = false;
        return this;
    }

    public BlockNT translucent() {
        this.translucent = true;
        this.full = false;
        return this;
    }

    public BlockNT tesr() {
        this.tesrOnly = true;
        this.full = false;
        return this;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        IProperty<?>[] p = pending == null ? new IProperty<?>[0] : pending;
        pending = null;
        return new BlockStateContainer(this, p);
    }

    // ---- meta ----
    /** Allowed values in meta order; booleans false first so meta 0 / the default state is unformed, closed, ... */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static List vals(IProperty p) {
        List v = new ArrayList(p.getAllowedValues());
        if (p instanceof net.minecraft.block.properties.PropertyBool) v.sort(null);
        return v;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public IBlockState getStateFromMeta(int meta) {
        IBlockState s = getDefaultState();
        for (IProperty p : metaProps) {
            List vals = vals(p);
            s = s.withProperty(p, (Comparable) vals.get(meta % vals.size() < vals.size() ? meta % vals.size() : 0));
            meta /= vals.size();
        }
        return s;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public int getMetaFromState(IBlockState state) {
        int meta = 0, mul = 1;
        for (IProperty p : metaProps) {
            List vals = vals(p);
            meta += vals.indexOf(state.getValue(p)) * mul;
            mul *= vals.size();
        }
        return meta;
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity te = world instanceof net.minecraft.world.ChunkCache ? ((net.minecraft.world.ChunkCache) world).getTileEntity(pos, net.minecraft.world.chunk.Chunk.EnumCreateEntityType.CHECK) : world.getTileEntity(pos);
        if (te instanceof IActualState) return ((IActualState) te).actualState(state);
        return state;
    }

    public interface IActualState {
        IBlockState actualState(IBlockState state);
    }

    public interface IActivate {
        boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz);
    }

    public interface IBreak {
        void onBroken();
    }

    public interface IPlaced {
        void onPlaced(@javax.annotation.Nullable EntityLivingBase placer, ItemStack stack);
    }

    /** Two-block machines (bacterial analyzer top): the upper block forwards clicks and breaks the lower one. */
    public boolean upperHalf;

    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IPlaced) ((IPlaced) te).onPlaced(placer, stack);
    }

    @Override
    public void onBlockHarvested(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        if (upperHalf && world.getBlockState(pos.down()).getBlock() != net.minecraft.init.Blocks.AIR && world.getTileEntity(pos.down()) != null)
            world.destroyBlock(pos.down(), !player.isCreative());
        super.onBlockHarvested(world, pos, state, player);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState s = getDefaultState();
        IProperty f = s.getPropertyKeys().contains(FACING6) ? FACING6 : s.getPropertyKeys().contains(FACING4) ? FACING4 : null;
        if (f == null) return s;
        EnumFacing dir;
        switch (place) {
            case LOOK_OPPOSITE:
                dir = EnumFacing.getDirectionFromEntityLiving(pos, placer);
                break;
            case CLICKED_OPPOSITE:
                dir = facing.getOpposite();
                break;
            case PLAYER_HORIZONTAL_OPPOSITE:
                dir = placer.getHorizontalFacing().getOpposite();
                break;
            case PLAYER_HORIZONTAL:
                dir = placer.getHorizontalFacing();
                break;
            default:
                dir = EnumFacing.NORTH;
        }
        if (f == FACING4 && dir.getAxis() == EnumFacing.Axis.Y) dir = placer.getHorizontalFacing().getOpposite();
        return s.withProperty(f, dir);
    }

    // ---- tile ----
    @Override
    public boolean hasTileEntity(IBlockState state) {
        return tile != null;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return tile == null ? null : tile.get();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float hx, float hy, float hz) {
        if (upperHalf) {
            IBlockState below = world.getBlockState(pos.down());
            return below.getBlock().onBlockActivated(world, pos.down(), below, player, hand, side, hx, hy, hz);
        }
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IActivate) return ((IActivate) te).onActivated(player, hand, side, hx, hy, hz);
        return false;
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof IBreak) ((IBreak) te).onBroken();
        if (dropInventory && te instanceof TileBase && ((TileBase) te).getItems() != null) {
            IItemHandler h = ((TileBase) te).getItems();
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(), s.copy());
            }
        }
        super.breakBlock(world, pos, state);
    }

    // ---- shape / render ----
    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return rotatedBox(state);
    }

    protected AxisAlignedBB rotatedBox(IBlockState state) {
        if (box == FULL_BLOCK_AABB) return box;
        EnumFacing f = state.getPropertyKeys().contains(FACING6) ? state.getValue(FACING6) : state.getPropertyKeys().contains(FACING4) ? state.getValue(FACING4) : EnumFacing.NORTH;
        return rotate(box, f);
    }

    /** Boxes are authored for NORTH (or UP-axis symmetric); rotate around the block centre. */
    public static AxisAlignedBB rotate(AxisAlignedBB b, EnumFacing f) {
        switch (f) {
            case SOUTH:
                return new AxisAlignedBB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY, 1 - b.minZ);
            case EAST:
                return new AxisAlignedBB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
            case WEST:
                return new AxisAlignedBB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
            case UP:
            case DOWN:
                return new AxisAlignedBB(b.minX, b.minZ, b.minY, b.maxX, b.maxZ, b.maxY);
            default:
                return b;
        }
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return full;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return full;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess w, IBlockState s, BlockPos p, EnumFacing f) {
        return full ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public BlockRenderLayer getBlockLayer() {
        return translucent ? BlockRenderLayer.TRANSLUCENT : cutout || !full ? BlockRenderLayer.CUTOUT : BlockRenderLayer.SOLID;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return tesrOnly ? EnumBlockRenderType.ENTITYBLOCK_ANIMATED : EnumBlockRenderType.MODEL;
    }

    @Override
    public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
        TileEntity te = world.getTileEntity(pos);
        if (te instanceof ICollide) ((ICollide) te).onCollide(entity);
    }

    public interface ICollide {
        void onCollide(Entity e);
    }
}
