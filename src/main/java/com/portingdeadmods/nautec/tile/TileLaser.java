package com.portingdeadmods.nautec.tile;

import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Port of NauTec's LaserBlockEntity: "Aquatic Power" (AP) is a per-tick laser throughput.
 * Every output side ray-traces up to {@link #getMaxLaserDistance()} blocks for a laser block that
 * accepts input from that side; each tick the sender pushes its power + purity into the receiver.
 * Living things in the beam burn, item entities in the beam run item-transformation recipes.
 */
public abstract class TileLaser extends TileBase {
    protected final EnumMap<EnumFacing, Integer> laserDistances = new EnumMap<>(EnumFacing.class);
    private final Map<EnumFacing, Map<EntityItem, Integer>> activeTransformations = new EnumMap<>(EnumFacing.class);
    private final EnumMap<EnumFacing, Integer> powerPerSide = new EnumMap<>(EnumFacing.class);
    private final EnumMap<EnumFacing, Float> purityPerSide = new EnumMap<>(EnumFacing.class);
    private int powerToTransfer;
    protected int power;
    private float newPurity;
    protected float purity;
    public float clientLaserTime;

    public abstract Set<EnumFacing> getLaserInputs();

    public abstract Set<EnumFacing> getLaserOutputs();

    public int getLaserDistance(EnumFacing f) {
        Integer d = laserDistances.get(f);
        return d == null ? 0 : d;
    }

    public boolean shouldRender(EnumFacing direction) {
        int dist = getLaserDistance(direction);
        if (dist <= 0 || !getLaserOutputs().contains(direction)) return false;
        TileEntity te = world.getTileEntity(pos.offset(direction, dist));
        return te instanceof TileLaser && ((TileLaser) te).getLaserInputs().contains(direction.getOpposite())
                && (power > 0 || powerToTransfer > 0);
    }

    public int getMaxLaserDistance() {
        return NTConfig.laserDistance;
    }

    public int getPower() {
        return power;
    }

    public int getPowerToTransfer() {
        return powerToTransfer;
    }

    public void transmitPower(int amount) {
        this.powerToTransfer = amount;
    }

    public void receivePower(int amount, EnumFacing direction) {
        Integer prev = powerPerSide.get(direction);
        powerPerSide.put(direction, amount);
        if (prev == null || prev != amount) onPowerChanged();
    }

    public float getPurity() {
        return purity;
    }

    public void setPurity(float amount) {
        this.newPurity = amount;
    }

    public void receiveNewPurity(float amount, EnumFacing direction) {
        purityPerSide.put(direction, amount);
    }

    protected void onPowerChanged() {
    }

    protected void onLaserDistancesChanged(EnumFacing direction, int prevDistance) {
        syncToClient();
    }

    protected int checkConnectionsInterval() {
        return 10;
    }

    @Override
    public void update() {
        super.update();
        if (world.isRemote) {
            clientLaserTime = clientLaserTime < 80 ? clientLaserTime + 0.5f : 0;
            return; // power/purity are computed on the server and synced
        }
        if (world.getTotalWorldTime() % checkConnectionsInterval() == 0) {
            checkConnections();
        }
        for (EnumFacing direction : getLaserOutputs()) {
            int distance = getLaserDistance(direction);
            if (distance > 0) {
                AxisAlignedBB box = beamBox(direction, distance);
                if (power > 0 || powerToTransfer > 0) damageLivingEntities(box);
                if (power > 0 || powerToTransfer > 0) processItemCrafting(box, direction);
                TileEntity te = world.getTileEntity(pos.offset(direction, distance));
                if (te instanceof TileLaser) {
                    ((TileLaser) te).receivePower(powerToTransfer, direction);
                    ((TileLaser) te).receiveNewPurity(purity, direction);
                }
            }
        }
        int p = 0;
        for (int v : powerPerSide.values()) p += v;
        float pu = 0;
        for (float v : purityPerSide.values()) pu += v;
        int size = purityPerSide.size();
        float newP = newPurity + pu / (size > 0 ? size : 1);
        if (p != power || Math.abs(newP - purity) > 0.001f) markDirtyAndSyncLater();
        this.power = p;
        this.purity = newP;
        powerPerSide.clear();
    }

    private void damageLivingEntities(AxisAlignedBB box) {
        for (EntityLivingBase e : world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
            e.attackEntityFrom(DamageSource.IN_FIRE, 3);
        }
    }

    private void processItemCrafting(AxisAlignedBB box, EnumFacing direction) {
        Map<EntityItem, Integer> active = activeTransformations.computeIfAbsent(direction, k -> new HashMap<>());
        for (EntityItem item : world.getEntitiesWithinAABB(EntityItem.class, box)) {
            if (!active.containsKey(item) && NTRecipes.findTransformation(item.getItem(), getPurity()) != null) {
                active.put(item, 0);
            }
        }
        Iterator<Map.Entry<EntityItem, Integer>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<EntityItem, Integer> entry = it.next();
            EntityItem cooking = entry.getKey();
            if (cooking.isDead || !box.intersects(cooking.getEntityBoundingBox())) {
                it.remove();
                continue;
            }
            NTRecipes.Transformation r = NTRecipes.findTransformation(cooking.getItem(), getPurity());
            if (r == null) {
                it.remove();
                continue;
            }
            if (entry.getValue() >= r.duration) {
                {
                    ItemStack result = r.result.copy();
                    result.setCount(cooking.getItem().getCount() * r.result.getCount());
                    EntityItem out = new EntityItem(world, cooking.posX, cooking.posY, cooking.posZ, result);
                    out.motionX = out.motionY = out.motionZ = 0;
                    world.spawnEntity(out);
                    cooking.setDead();
                }
                it.remove();
            } else {
                entry.setValue(entry.getValue() + 1);
                if (world.rand.nextInt(3) == 0) {
                    ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.END_ROD, cooking.posX, cooking.posY + .2, cooking.posZ, 2, .2, .2, .2, 0.01);
                }
            }
        }
    }

    /** Same box as upstream createLaserBeamAABB (0.3 half-width beam between the two blocks). */
    public AxisAlignedBB beamBox(EnumFacing direction, int distance) {
        Vec3d a = center(pos.offset(direction));
        Vec3d b = center(pos.offset(direction, distance - 1));
        double v = 0.3;
        double ex = direction.getAxis() == EnumFacing.Axis.X ? 0.5 : v;
        double ey = direction.getAxis() == EnumFacing.Axis.Y ? 0.5 : v;
        double ez = direction.getAxis() == EnumFacing.Axis.Z ? 0.5 : v;
        return new AxisAlignedBB(Math.min(a.x, b.x) - ex, Math.min(a.y, b.y) - ey, Math.min(a.z, b.z) - ez,
                Math.max(a.x, b.x) + ex, Math.max(a.y, b.y) + ey, Math.max(a.z, b.z) + ez);
    }

    private static Vec3d center(BlockPos p) {
        return new Vec3d(p.getX() + .5, p.getY() + .5, p.getZ() + .5);
    }

    protected void checkConnections() {
        for (EnumFacing direction : getLaserOutputs()) {
            int prev = getLaserDistance(direction);
            int found = 0;
            Vec3d from = center(pos.offset(direction));
            Vec3d to = center(pos.offset(direction, getMaxLaserDistance()));
            // the first block is the start cell itself; check it, then ray-trace the rest (collider blocks stop the beam)
            BlockPos hitPos = null;
            if (!world.isAirBlock(pos.offset(direction)) && world.getBlockState(pos.offset(direction)).getCollisionBoundingBox(world, pos.offset(direction)) != null) {
                hitPos = pos.offset(direction);
            } else {
                RayTraceResult hit = world.rayTraceBlocks(from, to, false, true, false);
                if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) hitPos = hit.getBlockPos();
            }
            if (hitPos != null) {
                TileEntity te = world.getTileEntity(hitPos);
                if (te instanceof TileLaser && ((TileLaser) te).getLaserInputs().contains(direction.getOpposite())) {
                    BlockPos d = pos.subtract(hitPos);
                    found = Math.abs(d.getX() + d.getY() + d.getZ());
                }
            }
            if (found != prev) {
                laserDistances.put(direction, found);
                onLaserDistancesChanged(direction, prev);
            }
        }
        for (EnumFacing f : EnumFacing.values()) {
            if (!getLaserOutputs().contains(f) && getLaserDistance(f) != 0) {
                int prev = getLaserDistance(f);
                laserDistances.put(f, 0);
                onLaserDistancesChanged(f, prev);
            }
        }
    }

    @Override
    protected void writeSync(NBTTagCompound tag) {
        super.writeSync(tag);
        int[] d = new int[6];
        for (EnumFacing f : EnumFacing.values()) d[f.ordinal()] = getLaserDistance(f);
        tag.setIntArray("laserDist", d);
        tag.setInteger("power", power);
        tag.setInteger("powerOut", powerToTransfer);
        tag.setFloat("purity", purity);
    }

    @Override
    protected void readSync(NBTTagCompound tag) {
        super.readSync(tag);
        int[] d = tag.getIntArray("laserDist");
        if (d.length == 6) for (EnumFacing f : EnumFacing.values()) laserDistances.put(f, d[f.ordinal()]);
        if (world != null && world.isRemote) {
            power = tag.getInteger("power");
            powerToTransfer = tag.getInteger("powerOut");
            purity = tag.getFloat("purity");
        }
    }

    /** Fraction 0..1 of the beam pulse animation (upstream getLaserScale). */
    public float getLaserScale(float partial) {
        return (clientLaserTime + partial) / 80f;
    }

    public static boolean isWater(net.minecraft.block.state.IBlockState s) {
        return s.getMaterial() == net.minecraft.block.material.Material.WATER || s.getBlock() == Blocks.WATER || s.getBlock() == Blocks.FLOWING_WATER;
    }
}
