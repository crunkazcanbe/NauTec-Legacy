package com.portingdeadmods.nautec.entity;

import com.portingdeadmods.nautec.NTContent;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Port of NauTec's ThrownBouncingTrident / ThrownSpreadingTrident (1.12 has no trident, so this is an arrow-based
 * spear): augments throw it; on a block hit it reflects (vertical boost 0.3, forward damping 0.5); the spreading
 * variant splits into three (0 / +8 / -8 degrees). Neptune's Trident thrown by hand uses mode THROWN (pick-up-able).
 */
public class EntityNTTrident extends EntityArrow {
    public enum Mode {BOUNCING, SPREADING, THROWN}

    private static final DataParameter<Integer> MODE = EntityDataManager.createKey(EntityNTTrident.class, DataSerializers.VARINT);
    private int bouncesLeft;
    private ItemStack stack = ItemStack.EMPTY;

    public EntityNTTrident(World w) {
        super(w);
        setDamage(8);
    }

    public EntityNTTrident(World w, EntityLivingBase shooter, Mode mode, int bounces) {
        super(w, shooter);
        dataManager.set(MODE, mode.ordinal());
        bouncesLeft = bounces;
        setDamage(mode == Mode.THROWN ? 8 : 4);
        if (mode != Mode.THROWN) pickupStatus = PickupStatus.DISALLOWED;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(MODE, 0);
    }

    public Mode mode() {
        return Mode.values()[dataManager.get(MODE)];
    }

    public void setStack(ItemStack s) {
        stack = s;
    }

    @Override
    protected ItemStack getArrowStack() {
        return mode() == Mode.THROWN && !stack.isEmpty() ? stack.copy() : ItemStack.EMPTY;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote && mode() != Mode.THROWN && ticksExisted > 200) setDead();
        if (!world.isRemote && mode() == Mode.THROWN && inGround && stack.isEmpty()) setDead();
    }

    @Override
    protected void onHit(RayTraceResult r) {
        if (r.typeOfHit == RayTraceResult.Type.BLOCK && bouncesLeft > 0 && mode() != Mode.THROWN && !world.isRemote) {
            bouncesLeft--;
            Vec3d n = new Vec3d(r.sideHit.getDirectionVec());
            Vec3d m = new Vec3d(motionX, motionY, motionZ);
            Vec3d refl = m.subtract(n.scale(m.dotProduct(n) * 2)).addVector(0, 0.3, 0);
            refl = new Vec3d(refl.x * 0.5, refl.y, refl.z * 0.5);
            if (mode() == Mode.SPREADING) {
                spawnChild(r, refl, 0);
                spawnChild(r, refl, 8);
                spawnChild(r, refl, -8);
            } else spawnChild(r, refl, 0);
            setDead();
            return;
        }
        if (r.entityHit != null) bouncesLeft = 0;
        super.onHit(r);
    }

    private void spawnChild(RayTraceResult r, Vec3d v, double yawDeg) {
        double a = Math.toRadians(yawDeg);
        Vec3d rv = new Vec3d(v.x * Math.cos(a) - v.z * Math.sin(a), v.y, v.x * Math.sin(a) + v.z * Math.cos(a));
        EntityNTTrident t = new EntityNTTrident(world, shootingEntity instanceof EntityLivingBase ? (EntityLivingBase) shootingEntity : null, mode(), bouncesLeft);
        if (shootingEntity == null) t = new EntityNTTrident(world);
        t.dataManager.set(MODE, mode().ordinal());
        t.bouncesLeft = bouncesLeft;
        t.setPosition(r.hitVec.x + rv.x / 5, r.hitVec.y + rv.y / 5, r.hitVec.z + rv.z / 5);
        t.motionX = rv.x;
        t.motionY = rv.y;
        t.motionZ = rv.z;
        t.pickupStatus = PickupStatus.DISALLOWED;
        world.spawnEntity(t);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("mode", dataManager.get(MODE));
        tag.setInteger("bounces", bouncesLeft);
        if (!stack.isEmpty()) tag.setTag("stack", stack.writeToNBT(new NBTTagCompound()));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataManager.set(MODE, tag.getInteger("mode"));
        bouncesLeft = tag.getInteger("bounces");
        stack = tag.hasKey("stack") ? new ItemStack(tag.getCompoundTag("stack")) : ItemStack.EMPTY;
    }

    public static ItemStack renderStack() {
        return new ItemStack(NTContent.NEPTUNES_TRIDENT);
    }
}
