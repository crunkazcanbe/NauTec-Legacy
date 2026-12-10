package com.portingdeadmods.nautec.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nullable;

/** Shared TE plumbing: optional item handler + up to two fluid tanks, NBT, client sync. */
public abstract class TileBase extends TileEntity implements ITickable {
    protected ItemStackHandler items;
    protected FluidTank tank, tank2;
    private boolean syncPending;

    protected void addItems(int slots) {
        items = new ItemStackHandler(slots) {
            @Override
            protected void onContentsChanged(int slot) {
                onItemsChanged(slot);
                markDirtyAndSyncLater();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return TileBase.this.isItemValid(slot, stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return TileBase.this.getSlotLimit(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
            }
        };
    }

    protected FluidTank makeTank(int cap) {
        FluidTank t = new FluidTank(cap) {
            @Override
            protected void onContentsChanged() {
                onFluidChanged();
                markDirtyAndSyncLater();
            }
        };
        t.setTileEntity(this);
        return t;
    }

    /** Insert ignoring isItemValid (machine output slots). Returns the remainder. */
    public ItemStack insertForced(int slot, ItemStack s) {
        ItemStack cur = items.getStackInSlot(slot);
        if (s.isEmpty()) return s;
        if (cur.isEmpty()) {
            items.setStackInSlot(slot, s.copy());
            return ItemStack.EMPTY;
        }
        if (!net.minecraftforge.items.ItemHandlerHelper.canItemStacksStack(cur, s)) return s;
        int move = Math.min(s.getCount(), Math.min(cur.getMaxStackSize(), getSlotLimit(slot)) - cur.getCount());
        if (move <= 0) return s;
        ItemStack n = cur.copy();
        n.grow(move);
        items.setStackInSlot(slot, n);
        ItemStack r = s.copy();
        r.shrink(move);
        return r;
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public FluidTank getTank() {
        return tank;
    }

    public FluidTank getTank2() {
        return tank2;
    }

    protected boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    protected int getSlotLimit(int slot) {
        return 64;
    }

    protected void onItemsChanged(int slot) {
    }

    protected void onFluidChanged() {
    }

    public void markDirtyAndSyncLater() {
        markDirty();
        syncPending = true;
    }

    public void syncToClient() {
        if (world != null && !world.isRemote) {
            IBlockState s = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, s, s, 3);
        }
    }

    @Override
    public void update() {
        if (syncPending && world != null && !world.isRemote && world.getTotalWorldTime() % 4 == 0) {
            syncPending = false;
            syncToClient();
        }
    }

    // ---- NBT ----
    protected void writeSync(NBTTagCompound tag) {
        if (items != null) tag.setTag("items", items.serializeNBT());
        if (tank != null) tag.setTag("tank", tank.writeToNBT(new NBTTagCompound()));
        if (tank2 != null) tag.setTag("tank2", tank2.writeToNBT(new NBTTagCompound()));
    }

    protected void readSync(NBTTagCompound tag) {
        if (items != null && tag.hasKey("items")) items.deserializeNBT(tag.getCompoundTag("items"));
        if (tank != null) {
            tank.setFluid(null);
            tank.readFromNBT(tag.getCompoundTag("tank"));
        }
        if (tank2 != null) {
            tank2.setFluid(null);
            tank2.readFromNBT(tag.getCompoundTag("tank2"));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeSync(tag);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readSync(tag);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Nullable
    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeSync(tag);
        return new SPacketUpdateTileEntity(pos, 0, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readSync(pkt.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos, pos);
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newSate) {
        return oldState.getBlock() != newSate.getBlock();
    }

    // ---- capabilities ----
    protected boolean exposeItems(@Nullable EnumFacing side) {
        return items != null;
    }

    protected Object fluidHandler(@Nullable EnumFacing side) {
        return tank;
    }

    @Override
    public boolean hasCapability(Capability<?> cap, @Nullable EnumFacing side) {
        if (cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && exposeItems(side)) return true;
        if (cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && fluidHandler(side) != null) return true;
        return super.hasCapability(cap, side);
    }

    @SuppressWarnings("unchecked")
    @Nullable
    @Override
    public <T> T getCapability(Capability<T> cap, @Nullable EnumFacing side) {
        if (cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && exposeItems(side)) return (T) items;
        if (cap == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && fluidHandler(side) != null) return (T) fluidHandler(side);
        return super.getCapability(cap, side);
    }
}
