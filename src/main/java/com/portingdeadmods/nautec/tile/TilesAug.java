package com.portingdeadmods.nautec.tile;

import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.augment.Augments;
import com.portingdeadmods.nautec.bacteria.Bacteria;
import com.portingdeadmods.nautec.block.BlockNT;
import com.portingdeadmods.nautec.block.Multiblocks;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

import javax.annotation.Nullable;
import java.util.*;

/** Augmentation Station (controller + extensions) and Bio Reactor tiles. */
public final class TilesAug {
    private TilesAug() {
    }

    public static class Station extends TileBase implements BlockNT.IActivate, BlockNT.IBreak {
        public boolean running;
        public int duration;
        private UUID player;
        private int openInterval;
        private String slot;
        public String augment;

        public boolean formed() {
            return world.getBlockState(pos).getValue(NTContent.FORMED);
        }

        public List<Extension> extensions() {
            List<Extension> l = new ArrayList<>();
            for (EnumFacing f : EnumFacing.HORIZONTALS) {
                TileEntity te = world.getTileEntity(pos.offset(f, 2));
                if (te instanceof Extension) l.add((Extension) te);
            }
            return l;
        }

        /** Upstream collectInputItems: each extension that holds a Claw Robot Arm offers its augment item. */
        public List<ItemStack> inputs() {
            List<ItemStack> l = new ArrayList<>();
            for (Extension e : extensions()) if (!e.augmentItem().isEmpty()) l.add(e.augmentItem());
            return l;
        }

        public NTRecipes.Augmentation recipe() {
            return NTRecipes.findAugmentation(inputs());
        }

        /** Returns an error text or null when started. */
        public String start(EntityPlayerMP p, Augments.Slot s) {
            if (running) return "Already running";
            NTRecipes.Augmentation r = recipe();
            if (r == null) return "No augmentation recipe - put an augment item + Claw Robot Arm into the extensions";
            Augments.Type t = Augments.Type.byId(r.augment);
            if (t == null) return "Unknown augment " + r.augment;
            if (!t.fits(s)) return Augments.name(t) + " only fits the " + Augments.slotName(t.slot) + " slot";
            for (Extension e : extensions())
                if (!e.augmentItem().isEmpty() && e.getPower() < NTConfig.augmentationStationPower)
                    return "Every extension needs " + NTConfig.augmentationStationPower + " AP (laser from below)";
            for (Extension e : extensions()) if (!e.augmentItem().isEmpty()) e.equip();
            running = true;
            duration = 80;
            player = p.getUniqueID();
            slot = s.id();
            augment = t.id();
            world.playSound(null, pos, SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.BLOCKS, 1, 0.6f);
            syncToClient();
            return null;
        }

        @Override
        public void update() {
            super.update();
            if (!formed()) return;
            List<EntityPlayer> players = world.getEntitiesWithinAABB(EntityPlayer.class, new AxisAlignedBB(pos.up()));
            if (!running) {
                if (players.isEmpty()) {
                    player = null;
                    return;
                }
                EntityPlayer p = players.get(0);
                if (player == null || !player.equals(p.getUniqueID())) {
                    player = p.getUniqueID();
                    openInterval = 10;
                }
                if (openInterval > 0 && --openInterval == 0 && world.isRemote) Nautec.proxy.openStationScreen(pos);
                return;
            }
            if (world.isRemote) return;
            EntityPlayer p = world.getPlayerEntityByUUID(player);
            if (p == null) {
                running = false;
                syncToClient();
                return;
            }
            // keep the patient on the table (upstream zeroes movement speed + jump strength)
            p.setPositionAndUpdate(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
            for (Extension e : extensions()) {
                if (!e.augmentItem().isEmpty() && e.getPower() < NTConfig.augmentationStationPower) {
                    running = false;
                    p.sendStatusMessage(new TextComponentString("Augmentation aborted - not enough power"), true);
                    syncToClient();
                    return;
                }
            }
            if (--duration <= 0) {
                running = false;
                Augments.Type t = Augments.Type.byId(augment);
                Augments.Slot s = Augments.Slot.byId(slot);
                if (t != null && s != null) {
                    Augments.set(p, s, t);
                    for (Extension e : extensions()) if (!e.augmentItem().isEmpty()) e.items.extractItem(0, 1, false);
                    world.playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1, 1.2f);
                    p.sendStatusMessage(new TextComponentString("Augment installed: " + Augments.name(t) + " (" + Augments.slotName(s) + ")"), false);
                }
                syncToClient();
            }
        }

        @Override
        public boolean onActivated(EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (!formed()) return false;
            if (world.isRemote) Nautec.proxy.openStationScreen(pos);
            return true;
        }

        @Override
        public void onBroken() {
            if (!world.isRemote && formed() && !Multiblocks.unforming) Multiblocks.unform(world, pos, pos);
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setBoolean("running", running);
            tag.setInteger("duration", duration);
            if (augment != null) tag.setString("augment", augment);
            if (slot != null) tag.setString("slot", slot);
            if (player != null) tag.setUniqueId("player", player);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            running = tag.getBoolean("running");
            duration = tag.getInteger("duration");
            augment = tag.hasKey("augment") ? tag.getString("augment") : null;
            slot = tag.hasKey("slot") ? tag.getString("slot") : null;
            if (tag.hasUniqueId("player")) player = tag.getUniqueId("player");
        }

        @Override
        public AxisAlignedBB getRenderBoundingBox() {
            return new AxisAlignedBB(pos.add(-2, 0, -2), pos.add(3, 3, 3));
        }
    }

    public static class Extension extends TileLaser implements BlockNT.IActivate {
        public float prevMiddle, prevTip, middle, tip;
        private int armSpeed, animTime, animInterval;
        public int animation; // 0 idle, 1 forward, 2 backward
        public boolean animRunning;

        public Extension() {
            addItems(2); // 0 augment item, 1 robot arm
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack s) {
            return slot == 0 || s.getItem() == NTContent.CLAW_ROBOT_ARM;
        }

        @Override
        protected int getSlotLimit(int slot) {
            return slot == 1 ? 1 : 64;
        }

        public ItemStack augmentItem() {
            return items.getStackInSlot(1).getItem() == NTContent.CLAW_ROBOT_ARM ? items.getStackInSlot(0) : ItemStack.EMPTY;
        }

        public void equip() {
            animTime = 50;
            armSpeed = 7;
            animation = 1;
            animRunning = true;
            world.addBlockEvent(pos, getBlockType(), 1, 0);
        }

        @Override
        public boolean receiveClientEvent(int id, int type) {
            if (id == 1) {
                animTime = 50;
                armSpeed = 7;
                animation = 1;
                animRunning = true;
                return true;
            }
            return super.receiveClientEvent(id, type);
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return EnumSet.of(EnumFacing.DOWN);
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return Tiles.NONE;
        }

        @Override
        public void update() {
            super.update();
            if (animInterval > 0) {
                animInterval--;
                if (animation == 2 && animInterval == 35 && !world.isRemote)
                    world.playSound(null, pos, SoundEvents.ENTITY_ITEMFRAME_REMOVE_ITEM, SoundCategory.BLOCKS, 1, 1);
            } else if (animTime > 0) {
                animTime--;
                prevMiddle = middle;
                prevTip = tip;
                middle += (armSpeed * 10 / 3f) * 0.25f;
                tip += (middle - prevMiddle) * 1.5f;
                if (animTime == 0) {
                    if (animation == 1) {
                        animInterval = 40;
                        animTime = 50;
                        armSpeed = -7;
                        animation = 2;
                    } else {
                        animation = 0;
                        animRunning = false;
                        middle = tip = prevMiddle = prevTip = 0;
                    }
                }
            }
        }

        @Override
        public boolean onActivated(EntityPlayer p, EnumHand h, EnumFacing s, float x, float y, float z) {
            if (!world.isRemote) p.openGui(Nautec.instance, Nautec.GUI_EXTENSION, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }
    }

    public static class BioReactor extends TileLaser implements BlockNT.IActivate, BlockNT.IBreak {
        public final int[] progress = new int[3];

        public BioReactor() {
            addItems(6); // 0-2 petri dishes, 3-5 produced resources
        }

        @Override
        protected boolean isItemValid(int slot, ItemStack s) {
            return slot < 3 && s.getItem() == NTContent.PETRI_DISH;
        }

        @Override
        protected int getSlotLimit(int slot) {
            return slot < 3 ? 1 : 64;
        }

        public boolean formed() {
            return world.getBlockState(pos).getValue(NTContent.FORMED);
        }

        @Override
        public Set<EnumFacing> getLaserInputs() {
            return formed() ? Tiles.HORIZ : Tiles.NONE;
        }

        @Override
        public Set<EnumFacing> getLaserOutputs() {
            return Tiles.NONE;
        }

        /** Docs: bigger + more productive colonies produce faster (upstream code used a flat 100 ticks). */
        public static int interval(NBTTagCompound b) {
            float speed = (0.5f + b.getFloat("production")) * (float) Math.min(2.0, 0.5 + Math.log10(Math.max(10, b.getLong("size"))) / 4);
            return Math.max(20, Math.min(200, (int) (100 / speed)));
        }

        @Override
        public void update() {
            super.update();
            if (world.isRemote || !formed()) return;
            int colonies = 0;
            for (int i = 0; i < 3; i++) if (Bacteria.of(items.getStackInSlot(i)) != null) colonies++;
            // upstream: > 50 AP; the cost scales per colony (docs)
            if (colonies > 0 && getPower() > 50 * colonies) {
                for (int i = 0; i < 3; i++) {
                    NBTTagCompound b = Bacteria.of(items.getStackInSlot(i));
                    Bacteria def = b == null ? null : Bacteria.get(b.getString("id"));
                    if (def == null) {
                        progress[i] = 0;
                        continue;
                    }
                    if (++progress[i] > interval(b)) {
                        progress[i] = 0;
                        if (!def.resource.isEmpty()) {
                            ItemStack rem = insertForced(3 + i, def.resource.copy());
                            if (!rem.isEmpty()) progress[i] = interval(b);
                        }
                    }
                }
                markDirtyAndSyncLater();
            } else Arrays.fill(progress, 0);
        }

        @Override
        public boolean onActivated(EntityPlayer p, EnumHand h, EnumFacing s, float x, float y, float z) {
            if (!formed()) return false;
            if (!world.isRemote) p.openGui(Nautec.instance, Nautec.GUI_BIOREACTOR, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }

        @Override
        public void onBroken() {
            if (!world.isRemote && formed() && !Multiblocks.unforming) Multiblocks.unform(world, pos, pos);
        }

        @Override
        protected void writeSync(NBTTagCompound tag) {
            super.writeSync(tag);
            tag.setIntArray("progress", progress);
        }

        @Override
        protected void readSync(NBTTagCompound tag) {
            super.readSync(tag);
            int[] p = tag.getIntArray("progress");
            for (int i = 0; i < 3 && i < p.length; i++) progress[i] = p[i];
        }
    }
}
