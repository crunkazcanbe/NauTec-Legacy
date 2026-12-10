package com.portingdeadmods.nautec.tile;

import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.bacteria.Bacteria;
import com.portingdeadmods.nautec.block.BlockNT;
import com.portingdeadmods.nautec.block.Multiblocks;
import com.portingdeadmods.nautec.item.PowerItems;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidHandlerConcatenate;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;
import java.util.*;

/** All NauTec tile entities (ports of the upstream block entities), as public static nested classes. */
public final class Tiles {
    private Tiles() {
    }

    static final Set<EnumFacing> NONE = Collections.emptySet();
    static final Set<EnumFacing> ALL = EnumSet.allOf(EnumFacing.class);
    static final Set<EnumFacing> HORIZ = EnumSet.of(EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST);
    static final Set<EnumFacing> UPDOWN = EnumSet.of(EnumFacing.UP, EnumFacing.DOWN);

    static EnumFacing facing(TileEntity te) {
        IBlockState s = te.getWorld().getBlockState(te.getPos());
        for (IProperty<?> p : s.getPropertyKeys())
            if (p.getName().equals("facing")) return (EnumFacing) s.getValue(p);
        return EnumFacing.NORTH;
    }

    static boolean handFluid(TileBase te, EntityPlayer player, EnumHand hand, IFluidHandler handler) {
        ItemStack held = player.getHeldItem(hand);
        if (handler == null || held.isEmpty()) return false;
        return FluidUtil.interactWithFluidHandler(player, hand, handler);
    }

    // =========================================================== Aquatic Catalyst
    public static class Catalyst extends TileLaser implements BlockNT.IActivate, BlockNT.IActualState {
        private String current, next;
        private int duration;

        public Catalyst() {
            addItems(1);
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack stack) {
            return NTRecipes.findChanneling(stack) != null;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            NTRecipes.Channeling cur = current == null ? null : NTRecipes.channelingById(current);
            if (cur != null) {
                if (duration >= cur.duration) {
                    duration = 0;
                    current = null;
                    transmitPower(0);
                    markDirtyAndSyncLater();
                } else if (getLaserDistance(facing(this).getOpposite()) > 0) {
                    transmitPower(cur.power / cur.duration);
                    duration++;
                    if (duration % 20 == 0) markDirty();
                }
            } else {
                // upstream: the next queued fuel becomes current and one item is consumed
                transmitPower(0);
                NTRecipes.Channeling n = NTRecipes.findChanneling(items.getStackInSlot(0));
                if (n != null) {
                    current = n.id;
                    items.extractItem(0, 1, false);
                }
            }
        }

        public boolean isActive() {
            return current != null;
        }

        public int getDuration() {
            return duration;
        }

        public int getRemaining() {
            NTRecipes.Channeling c = current == null ? null : NTRecipes.channelingById(current);
            return c == null ? 0 : c.duration - duration;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return isActive() ? EnumSet.of(facing(this).getOpposite()) : NONE;
        }

        @Override
        public IBlockState actualState(IBlockState s) {
            int stage = (int) ((float) items.getStackInSlot(0).getCount() / 64 * 8);
            return s.withProperty(NTContent.STAGE, Math.min(8, stage));
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (world.isRemote) return true;
            ItemStack held = player.getHeldItem(hand);
            if (!held.isEmpty()) {
                if (isItemValid(0, held)) {
                    player.setHeldItem(hand, items.insertItem(0, held, false));
                    return true;
                }
                return false;
            }
            ItemStack out = items.extractItem(0, 64, false);
            ItemHandlerHelper.giveItemToPlayer(player, out);
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("duration", duration);
            if (current != null) tag.setString("current", current);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            duration = tag.getInteger("duration");
            current = tag.hasKey("current") ? tag.getString("current") : null;
        }
    }

    // =========================================================== Relay / Long distance laser
    public static class Relay extends TileLaser {
        @Override
        public Set<EnumFacing> getLaserInputs() {
            return EnumSet.of(facing(this).getOpposite());
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return EnumSet.of(facing(this));
        }

        @Override
        public void update() {
            super.update();
            if (!world.isRemote) transmitPower(getPower());
        }
    }

    public static class LongDistanceLaser extends Relay {
        @Override
        public int getMaxLaserDistance() {
            return NTConfig.longDistanceLaserDistance;
        }
    }

    // =========================================================== Laser Junction
    public static class Junction extends TileLaser implements BlockNT.IActualState {
        public final EnumSet<EnumFacing> inputs = EnumSet.noneOf(EnumFacing.class), outputs = EnumSet.noneOf(EnumFacing.class);

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return inputs;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return outputs;
        }

        @Override
        public void update() {
            super.update();
            if (!world.isRemote) transmitPower(outputs.isEmpty() ? 0 : getPower() / outputs.size());
        }

        /** Wrench: plain click cycles NONE->INPUT->NONE, sneak cycles towards OUTPUT (upstream AquarineWrenchItem). */
        public void cycle(EnumFacing side, boolean sneak) {
            int cur = inputs.contains(side) ? 1 : outputs.contains(side) ? 2 : 0;
            int nxt;
            if (cur == 1) nxt = sneak ? 2 : 0;
            else if (cur == 2) nxt = sneak ? 0 : 1;
            else nxt = sneak ? 2 : 1;
            inputs.remove(side);
            outputs.remove(side);
            if (nxt == 1) inputs.add(side);
            if (nxt == 2) outputs.add(side);
            markDirty();
            syncToClient();
        }

        @Override
        public IBlockState actualState(IBlockState s) {
            for (EnumFacing f : EnumFacing.values())
                s = s.withProperty(NTContent.CONNECTION[f.ordinal()], inputs.contains(f) ? NTContent.Conn.INPUT : outputs.contains(f) ? NTContent.Conn.OUTPUT : NTContent.Conn.NONE);
            return s;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            int in = 0, out = 0;
            for (EnumFacing f : inputs) in |= 1 << f.ordinal();
            for (EnumFacing f : outputs) out |= 1 << f.ordinal();
            tag.setInteger("in", in);
            tag.setInteger("out", out);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            inputs.clear();
            outputs.clear();
            for (EnumFacing f : EnumFacing.values()) {
                if ((tag.getInteger("in") >> f.ordinal() & 1) != 0) inputs.add(f);
                if ((tag.getInteger("out") >> f.ordinal() & 1) != 0) outputs.add(f);
            }
        }
    }

    // =========================================================== Prismarine crystal (6 tall)
    public static class Crystal extends TileLaser {
        public boolean breaking;
        public long startTick;
        public int breakDuration;
        public boolean decorative;

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return decorative ? NONE : HORIZ;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) {
                if (breakDuration > 0 && --breakDuration == 0) breaking = false;
                return;
            }
            setPurity(3f);
            if (breakDuration > 0 && breaking && --breakDuration == 0) breaking = false;
        }

        public void playBreakAnimation() {
            breaking = true;
            startTick = world.getTotalWorldTime();
            breakDuration = 10;
            world.addBlockEvent(pos, getBlockType(), 1, 0);
        }

        @Override
        public boolean receiveClientEvent(int id, int type) {
            if (id == 1) {
                breaking = true;
                startTick = world.getTotalWorldTime();
                breakDuration = 10;
                return true;
            }
            return super.receiveClientEvent(id, type);
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            return new AxisAlignedBB(pos.add(-1, -3, -1), pos.add(2, 4, 2));
        }
    }

    public static class CrystalPart extends TileLaser {
        public int index() {
            return world.getBlockState(pos).getValue(NTContent.INDEX);
        }

        public BlockPos crystalPos() {
            return pos.up(index() - 2);
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            if (world.getBlockState(pos).getBlock() != NTContent.PRISMARINE_CRYSTAL_PART) return NONE;
            int i = index();
            return i == 0 ? EnumSet.of(EnumFacing.UP) : i == 5 ? EnumSet.of(EnumFacing.DOWN) : NONE;
        }

        @Override
        public boolean shouldRender(EnumFacing d) {
            return getLaserOutputs().contains(d) && getPowerToTransfer() > 0 && getLaserDistance(d) > 0;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            TileEntity te = world.getTileEntity(crystalPos());
            if (te instanceof Crystal) {
                int i = index();
                if (i == 0 || i == 5) transmitPower(((Crystal) te).getPower());
                setPurity(3);
            }
        }

        /** Upstream: the beam leaving the crystal stops at the first non-replaceable block (it may hit any block). */
        @Override
        protected void checkConnections() {
            for (EnumFacing d : getLaserOutputs()) {
                int prev = getLaserDistance(d);
                int max = getMaxLaserDistance(), found = 0;
                for (int i = 1; i < max; i++) {
                    BlockPos p = pos.offset(d, i);
                    TileEntity te = world.getTileEntity(p);
                    if (te instanceof TileLaser && ((TileLaser) te).getLaserInputs().contains(d.getOpposite())) {
                        found = i;
                        break;
                    }
                    if (!world.getBlockState(p).getBlock().isReplaceable(world, p) || i == max - 1) {
                        found = i;
                        break;
                    }
                }
                if (found != prev) {
                    laserDistances.put(d, found);
                    onLaserDistancesChanged(d, prev);
                }
            }
        }
    }

    /** Decorative crystal: same look, no laser function. */
    public static class DecoCrystal extends Crystal {
        public DecoCrystal() {
            decorative = true;
        }
    }

    public static class DecoCrystalPart extends CrystalPart {
        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
        }
    }

    // =========================================================== Charger
    public static class Charger extends TileLaser implements BlockNT.IActivate {
        public Charger() {
            addItems(1);
        }

        @Override
        protected int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return ALL;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote || getPower() <= 0) return;
            ItemStack s = items.getStackInSlot(0);
            if (PowerItems.isPowerItem(s) && PowerItems.get(s) < PowerItems.capacity(s)) {
                PowerItems.fill(s, 4);
                markDirtyAndSyncLater();
                if (world.getTotalWorldTime() % 4 == 0)
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT_MAGIC, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, 3, .25, .1, .25, 0.02);
            }
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (world.isRemote) return true;
            ItemStack held = player.getHeldItem(hand);
            ItemStack in = items.getStackInSlot(0);
            if (!in.isEmpty()) {
                ItemHandlerHelper.giveItemToPlayer(player, items.extractItem(0, 1, false));
                return true;
            }
            if (PowerItems.isPowerItem(held)) {
                items.setStackInSlot(0, held.splitStack(1));
                return true;
            }
            return false;
        }
    }

    // =========================================================== Creative power / FE converter / creative FE
    public static class CreativePower extends TileLaser {
        @Override
        public Set<EnumFacing> getLaserInputs() {
            return NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return ALL;
        }

        @Override
        public void update() {
            super.update();
            if (!world.isRemote) transmitPower(100);
        }
    }

    /** Forge Energy -> Aquatic Power (upstream: up to 100 AP per tick from a 100k FE buffer). */
    public static class EnergyConverter extends TileLaser implements IEnergyStorage {
        private int fe;

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return ALL;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            int outs = 0;
            for (EnumFacing f : EnumFacing.values()) if (getLaserDistance(f) > 0) outs++;
            int amount = outs == 0 ? 0 : Math.min(100, fe / outs);
            transmitPower(amount);
            if (amount > 0) {
                fe -= amount * outs;
                markDirty();
            }
        }

        @Override
        public int receiveEnergy(int max, boolean sim) {
            int r = Math.min(100000 - fe, max);
            if (!sim) fe += r;
            return r;
        }

        @Override
        public int extractEnergy(int max, boolean sim) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return fe;
        }

        @Override
        public int getMaxEnergyStored() {
            return 100000;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }

        @Override
        public boolean hasCapability(Capability<?> c, @Nullable EnumFacing f) {
            return c == CapabilityEnergy.ENERGY || super.hasCapability(c, f);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T> T getCapability(Capability<T> c, @Nullable EnumFacing f) {
            return c == CapabilityEnergy.ENERGY ? (T) this : super.getCapability(c, f);
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("fe", fe);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            fe = tag.getInteger("fe");
        }
    }

    public static class CreativeEnergy extends TileEntity implements ITickable, IEnergyStorage {
        @Override
        public void update() {
            if (world.isRemote) return;
            for (EnumFacing f : EnumFacing.values()) {
                TileEntity te = world.getTileEntity(pos.offset(f));
                if (te != null && te.hasCapability(CapabilityEnergy.ENERGY, f.getOpposite())) {
                    IEnergyStorage e = te.getCapability(CapabilityEnergy.ENERGY, f.getOpposite());
                    if (e != null && e.canReceive()) e.receiveEnergy(Integer.MAX_VALUE, false);
                }
            }
        }

        public int receiveEnergy(int m, boolean s) {
            return 0;
        }

        public int extractEnergy(int m, boolean s) {
            return m;
        }

        public int getEnergyStored() {
            return Integer.MAX_VALUE;
        }

        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        public boolean canExtract() {
            return true;
        }

        public boolean canReceive() {
            return false;
        }

        @Override
        public boolean hasCapability(Capability<?> c, @Nullable EnumFacing f) {
            return c == CapabilityEnergy.ENERGY || super.hasCapability(c, f);
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T> T getCapability(Capability<T> c, @Nullable EnumFacing f) {
            return c == CapabilityEnergy.ENERGY ? (T) this : super.getCapability(c, f);
        }
    }

    // =========================================================== Mixer
    public static class Mixer extends TileLaser implements BlockNT.IActivate {
        public static final int OUTPUT_SLOT = 4;
        private NTRecipes.Mixing recipe;
        private int duration;
        public boolean running;
        public float angle, prevAngle, velocity;

        public Mixer() {
            addItems(5);
            tank = makeTank(NTConfig.mixerInputCapacity);
            tank2 = makeTank(NTConfig.mixerOutputCapacity);
            tank2.setCanFill(false);
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack stack) {
            return slot != OUTPUT_SLOT;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return ALL;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        protected Object fluidHandler(@Nullable EnumFacing side) {
            return new FluidHandlerConcatenate(tank, tank2);
        }

        @Override
        protected void onItemsChanged(int slot) {
            recipe = null;
        }

        @Override
        protected void onFluidChanged() {
            recipe = null;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) {
                prevAngle = angle;
                velocity += ((running ? 20 * 10 / 3f : 0) - velocity) * .25f;
                angle += velocity;
                return;
            }
            if (recipe == null) recipe = findRecipe();
            boolean wasRunning = running;
            if (recipe != null && getPower() > NTConfig.mixerPower) {
                running = true;
                if (duration >= recipe.duration) {
                    duration = 0;
                    NTRecipes.Mixing r = recipe;
                    setOutputs(r);
                    removeInputs(r);
                    recipe = findRecipe();
                } else duration++;
            } else {
                running = false;
                duration = 0;
            }
            if (wasRunning != running) syncToClient();
        }

        private List<ItemStack> inputs() {
            List<ItemStack> l = new ArrayList<>();
            for (int i = 0; i < OUTPUT_SLOT; i++) if (!items.getStackInSlot(i).isEmpty()) l.add(items.getStackInSlot(i));
            return l;
        }

        private NTRecipes.Mixing findRecipe() {
            List<ItemStack> all = inputs();
            NTRecipes.Mixing r = NTRecipes.findMixing(all, tank.getFluid());
            if (r == null && all.size() > 1) {
                // upstream tryRecipeWithSubsets: single inputs, then contiguous sub-lists
                for (ItemStack s : all) {
                    r = NTRecipes.findMixing(Collections.singletonList(s), tank.getFluid());
                    if (r != null) break;
                }
                for (int size = 2; r == null && size < all.size(); size++)
                    for (int start = 0; r == null && start <= all.size() - size; start++)
                        r = NTRecipes.findMixing(all.subList(start, start + size), tank.getFluid());
            }
            if (r == null) return null;
            ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
            boolean itemOk = r.result.isEmpty() || out.isEmpty() || (ItemHandlerHelper.canItemStacksStack(out, r.result) && out.getCount() + r.result.getCount() <= out.getMaxStackSize());
            boolean fluidOk = r.fluidOut == null || tank2.getFluidAmount() == 0 || (tank2.getFluid().isFluidEqual(r.fluidOut) && tank2.getFluidAmount() + r.fluidOut.amount <= tank2.getCapacity());
            return itemOk && fluidOk ? r : null;
        }

        private void removeInputs(NTRecipes.Mixing r) {
            List<NTRecipes.Counted> left = new ArrayList<>(r.ingredients);
            for (int i = 0; i < OUTPUT_SLOT; i++) {
                ItemStack s = items.getStackInSlot(i);
                for (NTRecipes.Counted c : left) {
                    if (c.ing.apply(s)) {
                        items.extractItem(i, c.count, false);
                        left.remove(c);
                        break;
                    }
                }
            }
            if (r.fluidIn != null) tank.drainInternal(r.fluidIn.amount, true);
        }

        private void setOutputs(NTRecipes.Mixing r) {
            if (!r.result.isEmpty()) {
                ItemStack out = items.getStackInSlot(OUTPUT_SLOT);
                ItemStack n = r.result.copy();
                n.setCount(out.getCount() + r.result.getCount());
                items.setStackInSlot(OUTPUT_SLOT, n);
            }
            if (r.fluidOut != null) tank2.fillInternal(r.fluidOut.copy(), true);
        }

        public int getDuration() {
            return duration;
        }

        public int getMaxDuration() {
            NTRecipes.Mixing r = recipe;
            return r == null ? 0 : r.duration;
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (handFluid(this, player, hand, (IFluidHandler) fluidHandler(side))) return true;
            if (!world.isRemote) player.openGui(Nautec.instance, Nautec.GUI_MIXER, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("duration", duration);
            tag.setBoolean("running", running);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            duration = tag.getInteger("duration");
            running = tag.getBoolean("running");
        }
    }

    // =========================================================== Fishing station
    public static class FishingStation extends TileLaser implements BlockNT.IActivate {
        private int progress;
        public boolean running;
        public float angle, prevAngle, velocity;

        public FishingStation() {
            addItems(15);
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return UPDOWN;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        private boolean canRun() {
            for (BlockPos p : BlockPos.getAllInBoxMutable(pos.add(-NTConfig.fisherRadius, -NTConfig.fisherDepth, -NTConfig.fisherRadius), pos.add(NTConfig.fisherRadius, -1, NTConfig.fisherRadius)))
                if (!isWater(world.getBlockState(p))) return false;
            return true;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) {
                prevAngle = angle;
                velocity += ((running ? 100 * 10 / 3f : 0) - velocity) * .25f;
                angle += velocity;
                return;
            }
            boolean was = running;
            if (getPower() >= NTConfig.fisherLaserLevel) {
                if (world.getTotalWorldTime() % 100 == 0 || !running) running = canRun();
                if (running && ++progress >= NTConfig.fisherRunDuration) {
                    progress = 0;
                    LootContext ctx = new LootContext.Builder((WorldServer) world).withLuck(0).build();
                    for (ItemStack s : world.getLootTableManager().getLootTableFromLocation(LootTableList.GAMEPLAY_FISHING).generateLootForPools(world.rand, ctx)) {
                        ItemStack rem = s;
                        for (int i = 0; i < items.getSlots() && !rem.isEmpty(); i++) rem = insertForced(i, rem);
                        if (!rem.isEmpty()) InventoryHelper.spawnItemStack(world, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, rem);
                    }
                }
            } else running = false;
            if (was != running) syncToClient();
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (!world.isRemote) player.openGui(Nautec.instance, Nautec.GUI_FISHING, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("progress", progress);
            tag.setBoolean("running", running);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            progress = tag.getInteger("progress");
            running = tag.getBoolean("running");
        }
    }

    // =========================================================== Oil barrel
    public static class OilBarrel extends TileBase implements BlockNT.IActivate {
        public OilBarrel() {
            tank = makeTank(8000);
        }

        @Override
        protected Object fluidHandler(@Nullable EnumFacing side) {
            return world != null && world.getBlockState(pos).getBlock() == NTContent.OIL_BARREL && world.getBlockState(pos).getValue(NTContent.OPEN) ? tank : null;
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            IBlockState s = world.getBlockState(pos);
            if (player.getHeldItem(hand).getItem() == NTContent.CROWBAR && !s.getValue(NTContent.OPEN)) {
                world.setBlockState(pos, s.withProperty(NTContent.OPEN, true));
                world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1, 1);
                return true;
            }
            return handFluid(this, player, hand, (IFluidHandler) fluidHandler(side));
        }
    }

    // =========================================================== Incubator / Mutator / Analyzer (bacteria)
    public static class Incubator extends TileLaser implements BlockNT.IActivate {
        public static final int MAX_PROGRESS = 100, POWER_USAGE = 20;
        public int progress;

        public Incubator() {
            addItems(2); // 0 nutrient, 1 petri dish
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack s) {
            return slot != 1 || s.getItem() == NTContent.PETRI_DISH;
        }

        @Override
        protected int getSlotLimit(int slot) {
            return slot == 1 ? 1 : 64;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return UPDOWN;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            ItemStack dish = items.getStackInSlot(1);
            NBTTagCompound b = Bacteria.of(dish);
            NTRecipes.Incubation r = b == null || b.getLong("size") >= NTConfig.bacteriaColonySizeCap ? null : NTRecipes.findIncubation(b.getString("id"), items.getStackInSlot(0));
            if (r != null && getPower() >= POWER_USAGE) {
                if (progress >= MAX_PROGRESS) {
                    if (world.rand.nextFloat() < r.consumeChance) items.extractItem(0, 1, false);
                    ItemStack d = dish.copy();
                    NBTTagCompound nb = Bacteria.of(d);
                    int growth = r.growthMin + world.rand.nextInt(r.growthMax - r.growthMin + 1);
                    nb.setLong("size", Math.min(NTConfig.bacteriaColonySizeCap, nb.getLong("size") + Math.round(growth * Math.max(0.1f, nb.getFloat("growth")))));
                    items.setStackInSlot(1, d);
                    progress = 0;
                } else progress++;
            } else progress = 0;
        }

        @Override
        public boolean onActivated(EntityPlayer p, EnumHand h, EnumFacing s, float x, float y, float z) {
            if (!world.isRemote) p.openGui(Nautec.instance, Nautec.GUI_INCUBATOR, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("progress", progress);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            progress = tag.getInteger("progress");
        }
    }

    public static class Mutator extends TileLaser implements BlockNT.IActivate {
        public int progress;

        public Mutator() {
            addItems(3); // 0 catalyst, 1 input dish, 2 output dish (empty dish to receive)
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack s) {
            return slot == 0 || s.getItem() == NTContent.PETRI_DISH;
        }

        @Override
        protected int getSlotLimit(int slot) {
            return slot == 0 ? 64 : 1;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return UPDOWN;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            NBTTagCompound in = Bacteria.of(items.getStackInSlot(1));
            ItemStack outDish = items.getStackInSlot(2);
            NBTTagCompound out = Bacteria.of(outDish);
            NTRecipes.Mutation r = in == null || outDish.isEmpty() ? null : NTRecipes.findMutation(in.getString("id"), items.getStackInSlot(0));
            if (r != null && out != null && !out.getString("id").equals(r.result)) r = null;
            if (r != null && getPower() >= NTConfig.mutatorPowerUsage && Bacteria.get(r.result) != null) {
                if (progress >= NTConfig.mutatorCraftingSpeed) {
                    ItemStack src = items.getStackInSlot(1).copy();
                    Bacteria.set(src, null);
                    items.setStackInSlot(1, src);
                    ItemStack d = outDish.copy();
                    NBTTagCompound res = Bacteria.get(r.result).roll();
                    // inherit the drifted stats of the parent colony (upstream mutator tooltip "->" ranges)
                    res.setFloat("growth", in.getFloat("growth"));
                    res.setFloat("mutation", in.getFloat("mutation"));
                    res.setFloat("production", in.getFloat("production"));
                    res.setInteger("lifespan", in.getInteger("lifespan"));
                    Bacteria.rollStats(res);
                    if (out != null) res.setLong("size", res.getLong("size") + out.getLong("size"));
                    Bacteria.set(d, res);
                    items.setStackInSlot(2, d);
                    items.extractItem(0, 1, false);
                    progress = 0;
                } else progress++;
            } else progress = 0;
        }

        @Override
        public boolean onActivated(EntityPlayer p, EnumHand h, EnumFacing s, float x, float y, float z) {
            if (!world.isRemote) p.openGui(Nautec.instance, Nautec.GUI_MUTATOR, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("progress", progress);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            progress = tag.getInteger("progress");
        }
    }

    public static class Analyzer extends TileLaser implements BlockNT.IActivate {
        public int progress;

        public Analyzer() {
            addItems(2);
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack s) {
            return slot == 0 && s.getItem() == NTContent.PETRI_DISH;
        }

        @Override
        protected int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return EnumSet.of(EnumFacing.DOWN);
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            NBTTagCompound b = Bacteria.of(items.getStackInSlot(0));
            boolean has = b != null && !b.getBoolean("analyzed") && items.getStackInSlot(1).isEmpty();
            if (has && getPower() >= NTConfig.bacteriaAnalyzerPowerUsage) {
                if (progress >= NTConfig.bacteriaAnalyzerCraftingSpeed) {
                    ItemStack r = items.getStackInSlot(0).copy();
                    Bacteria.of(r).setBoolean("analyzed", true);
                    items.setStackInSlot(0, ItemStack.EMPTY);
                    items.setStackInSlot(1, r);
                    progress = 0;
                } else progress++;
            } else progress = 0;
        }

        @Override
        public boolean onActivated(EntityPlayer p, EnumHand h, EnumFacing s, float x, float y, float z) {
            if (!world.isRemote) p.openGui(Nautec.instance, Nautec.GUI_ANALYZER, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setInteger("progress", progress);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            progress = tag.getInteger("progress");
        }
    }

    // =========================================================== Anchor (decor, rendered by TESR)
    public static class Anchor extends TileEntity {
        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            return new AxisAlignedBB(pos.add(-1, -1, -1), pos.add(2, 3, 2));
        }
    }

    // =========================================================== Crate (lockpicked with a crowbar, etched from rusty)
    public static class Crate extends TileBase implements BlockNT.IActivate {
        public net.minecraft.util.ResourceLocation lootTable;
        public long lootSeed;

        public Crate() {
            addItems(27);
        }

        @Override
        protected boolean exposeItems(@Nullable EnumFacing side) {
            return world != null && world.getBlockState(pos).getPropertyKeys().contains(NTContent.OPEN) && world.getBlockState(pos).getValue(NTContent.OPEN);
        }

        public void fillLoot(@Nullable EntityPlayer player) {
            if (lootTable == null || world.isRemote) return;
            net.minecraft.world.storage.loot.LootTable t = world.getLootTableManager().getLootTableFromLocation(lootTable);
            lootTable = null;
            Random r = lootSeed == 0 ? new Random() : new Random(lootSeed);
            LootContext.Builder b = new LootContext.Builder((WorldServer) world);
            if (player != null) b.withLuck(player.getLuck()).withPlayer(player);
            net.minecraft.inventory.InventoryBasic inv = new net.minecraft.inventory.InventoryBasic("crate", false, 27);
            t.fillInventory(inv, r, b.build());
            for (int i = 0; i < 27; i++) items.setStackInSlot(i, inv.getStackInSlot(i));
            markDirty();
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (world.isRemote) return true;
            IBlockState s = world.getBlockState(pos);
            boolean open = s.getValue(NTContent.OPEN);
            ItemStack held = player.getHeldItem(hand);
            if (!open && held.getItem() == NTContent.CROWBAR && s.getBlock() == NTContent.CRATE) {
                if (player.getCooldownTracker().hasCooldown(held.getItem())) return true;
                world.setBlockState(pos, s.withProperty(NTContent.OPEN, true));
                player.getCooldownTracker().setCooldown(held.getItem(), 30);
                world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.5f, 0.9f + world.rand.nextFloat() * 0.1f);
                return true;
            }
            if (!open) {
                world.playSound(null, pos, SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS, 0.5f, 1);
                if (s.getBlock() == NTContent.RUSTY_CRATE)
                    player.sendStatusMessage(new TextComponentString("The lock is rusted shut - etch it in Etching Acid first."), true);
                else player.sendStatusMessage(new TextComponentString("Locked - pry it open with a Crowbar."), true);
                return true;
            }
            fillLoot(player);
            world.playSound(null, pos, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.BLOCKS, 0.5f, 0.9f + world.rand.nextFloat() * 0.1f);
            player.openGui(Nautec.instance, Nautec.GUI_CRATE, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            if (lootTable != null) {
                tag.setString("LootTable", lootTable.toString());
                tag.setLong("LootTableSeed", lootSeed);
            }
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            lootTable = tag.hasKey("LootTable") ? new net.minecraft.util.ResourceLocation(tag.getString("LootTable")) : null;
            lootSeed = tag.getLong("LootTableSeed");
        }
    }

    // =========================================================== Multiblock part (drain / augmentation station / bio reactor)
    public static class Part extends TileLaser implements BlockNT.IActivate, BlockNT.IActualState, BlockNT.IBreak {
        public BlockPos controller;
        public IBlockState original;
        public EnumFacing laserPort; // drain: wrench-set input side; bio reactor: hatch = UP
        public boolean hatch;

        @Override
        public Set<EnumFacing> getLaserInputs() {
            if (laserPort != null) return EnumSet.of(laserPort);
            if (hatch) return EnumSet.of(EnumFacing.UP);
            return NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return laserPort != null ? EnumSet.of(laserPort.getOpposite()) : NONE;
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote) return;
            if (laserPort != null) transmitPower(getPower());
            if (hatch && controller != null) {
                // upstream BioReactorPartBlockEntity: a top hatch feeds the controller below/beside it directly
                TileEntity te = world.getTileEntity(controller);
                if (te instanceof TileLaser) {
                    BlockPos d = controller.subtract(pos);
                    EnumFacing dir = EnumFacing.getFacingFromVector(d.getX(), d.getY(), d.getZ()).getOpposite();
                    ((TileLaser) te).receivePower(getPower(), dir);
                    ((TileLaser) te).receiveNewPurity(purity, dir);
                }
            }
        }

        @Override
        public IBlockState actualState(IBlockState s) {
            if (s.getPropertyKeys().contains(NTContent.LASER_PORT)) s = s.withProperty(NTContent.LASER_PORT, laserPort != null);
            if (s.getPropertyKeys().contains(NTContent.HATCH)) s = s.withProperty(NTContent.HATCH, hatch);
            if (s.getPropertyKeys().contains(NTContent.TOP) && controller != null) s = s.withProperty(NTContent.TOP, pos.getY() > controller.getY());
            return s;
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (controller == null) return false;
            IBlockState cs = world.getBlockState(controller);
            return cs.getBlock().onBlockActivated(world, controller, cs, player, hand, side, x, y, z);
        }

        @Override
        public void onBroken() {
            if (!world.isRemote && controller != null && !Multiblocks.unforming) Multiblocks.unform(world, controller, pos);
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            if (controller != null) tag.setLong("controller", controller.toLong());
            if (original != null) tag.setInteger("original", net.minecraft.block.Block.getStateId(original));
            tag.setInteger("laserPort", laserPort == null ? -1 : laserPort.ordinal());
            tag.setBoolean("hatch", hatch);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            controller = tag.hasKey("controller") ? BlockPos.fromLong(tag.getLong("controller")) : null;
            if (tag.hasKey("original")) original = net.minecraft.block.Block.getStateById(tag.getInteger("original"));
            int lp = tag.hasKey("laserPort") ? tag.getInteger("laserPort") : -1;
            laserPort = lp < 0 ? null : EnumFacing.getFront(lp);
            hatch = tag.getBoolean("hatch");
        }
    }

    // =========================================================== Deep Sea Drain
    public static class Drain extends TileLaser implements BlockNT.IActivate, BlockNT.ICollide, BlockNT.IBreak {
        public boolean open, closing, hasPower;
        public int valveInUse, lidInUse, valveLidInterval;
        public float valveSpeed, lidSpeed, valveAngle, valveVel, lidAngle, lidVel, prevLid, prevValve;

        public Drain() {
            tank = makeTank(NTConfig.drainCapacity);
            tank.setCanFill(false);
        }

        public boolean formed() {
            return world.getBlockState(pos).getValue(NTContent.FORMED);
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return formed() ? HORIZ : NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return NONE;
        }

        @Override
        protected Object fluidHandler(@Nullable EnumFacing side) {
            return side == null || side == EnumFacing.DOWN ? tank : null;
        }

        public boolean isMoving() {
            return lidInUse > 0 || valveInUse > 0;
        }

        public void openLid() {
            valveInUse = 12;
            valveSpeed = 30;
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 1, 1);
            open = true;
            syncToClient();
        }

        public void closeLid() {
            lidInUse = 36;
            lidSpeed = -6;
            closing = true;
            syncToClient();
        }

        private boolean hasWater() {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (!isWater(world.getBlockState(pos.add(dx, 1, dz)))) return false;
            return true;
        }

        @Override
        public void update() {
            super.update();
            animate();
            if (world.isRemote) {
                if (open && hasPower && lidInUse == 0 && world.rand.nextInt(2) == 0)
                    world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, pos.getX() - 1 + world.rand.nextDouble() * 3, pos.getY() + 1.1, pos.getZ() - 1 + world.rand.nextDouble() * 3, 0, -0.2, 0);
                return;
            }
            boolean hp = getPower() > 15;
            if (hp != hasPower) {
                hasPower = hp;
                syncToClient();
            }
            if (world.getTotalWorldTime() % 20 == 0 && lidInUse == 0 && open && getPower() > NTConfig.drainPower && formed() && hasWater()
                    && BiomeDictionary.hasType(world.getBiome(pos), BiomeDictionary.Type.OCEAN)) {
                tank.fillInternal(new FluidStack(NTContent.SALTWATER, NTConfig.drainSaltWaterAmount), true);
            }
        }

        private void animate() {
            prevValve = valveAngle;
            prevLid = lidAngle;
            valveVel += ((valveSpeed * 10 / 3f) - valveVel) * .25f;
            valveAngle += valveVel;
            if (valveInUse > 0 && --valveInUse == 0) {
                valveSpeed = 0;
                if (!closing) valveLidInterval = 60;
                else {
                    closing = false;
                    open = false;
                }
            }
            if (valveLidInterval > 0 && --valveLidInterval == 0) {
                if (!closing) {
                    lidInUse = 72;
                    lidSpeed = 3;
                } else {
                    valveInUse = 12;
                    valveSpeed = -30;
                }
            }
            lidVel += ((lidSpeed * 10 / 3f) - lidVel) * .25f;
            lidAngle += lidVel;
            if (lidInUse > 0 && --lidInUse == 0) {
                lidSpeed = 0;
                if (closing) valveLidInterval = 30;
            }
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (player.isSneaking() && player.getHeldItem(hand).isEmpty()) {
                if (!world.isRemote && !isMoving() && formed()) {
                    if (open) closeLid();
                    else openLid();
                }
                return true;
            }
            if (formed() && handFluid(this, player, hand, tank)) return true;
            if (!world.isRemote && formed())
                player.sendStatusMessage(new TextComponentString(String.format("Salt Water: %,d / %,d mB  |  Lid: %s  |  Power: %d AP", tank.getFluidAmount(), tank.getCapacity(), open ? "open" : "closed", getPower())), true);
            return formed();
        }

        @Override
        public void onCollide(Entity e) {
            if (open && hasPower) e.attackEntityFrom(DamageSource.DROWN, 4);
        }

        @Override
        public void onBroken() {
            if (!world.isRemote && formed() && !Multiblocks.unforming) Multiblocks.unform(world, pos, pos);
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            return new AxisAlignedBB(pos.add(-1, 0, -1), pos.add(2, 3, 2));
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setBoolean("open", open);
            tag.setBoolean("closing", closing);
            tag.setBoolean("hasPower", hasPower);
            tag.setFloat("angle", lidAngle);
            tag.setInteger("valveInUse", valveInUse);
            tag.setInteger("lidInUse", lidInUse);
            tag.setInteger("interval", valveLidInterval);
            tag.setFloat("valveSpeed", valveSpeed);
            tag.setFloat("lidSpeed", lidSpeed);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            open = tag.getBoolean("open");
            closing = tag.getBoolean("closing");
            hasPower = tag.getBoolean("hasPower");
            lidAngle = tag.getFloat("angle");
            valveInUse = tag.getInteger("valveInUse");
            lidInUse = tag.getInteger("lidInUse");
            valveLidInterval = tag.getInteger("interval");
            valveSpeed = tag.getFloat("valveSpeed");
            lidSpeed = tag.getFloat("lidSpeed");
        }
    }
}
