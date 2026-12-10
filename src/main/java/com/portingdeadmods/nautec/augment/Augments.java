package com.portingdeadmods.nautec.augment;

import com.portingdeadmods.nautec.NTConfig;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.entity.EntityNTTrident;
import com.portingdeadmods.nautec.net.NTNet;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.init.PotionTypes;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * NauTec augments (upstream api/augments + content/augments). An augment occupies one body slot of the player;
 * the four real ones (Drowned Lung, Dolphin Fin, Guardian Eye, Eldritch Heart) are installed by the Augmentation
 * Station, the rest are upstream's command-only augments (/nautec augment set ...). Stored in the player's
 * persisted NBT (kept on death like upstream copyOnDeath) and synced to the client.
 */
public final class Augments {
    private Augments() {
    }

    public enum Slot {
        HEAD, EYES, BODY, LUNG, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, HEART;

        public String id() {
            return name().toLowerCase();
        }

        public static Slot byId(String s) {
            for (Slot x : values()) if (x.id().equals(s)) return x;
            return null;
        }
    }

    /** Keys sent from the client keybinds (upstream NTKeybinds). */
    public enum Key {SCREEN, THROW_TRIDENT, LEAP, THROW_POTION, THROW_SPREADING, LASER}

    public enum Type {
        DROWNED_LUNG(Slot.LUNG, null), DOLPHIN_FIN(Slot.BODY, null), GUARDIAN_EYE(Slot.EYES, Key.LASER), ELDRITCH_HEART(Slot.HEART, null),
        THROW_RANDOM_POTION(null, Key.THROW_POTION), THROW_BOUNCING_TRIDENT(null, Key.THROW_TRIDENT), SPREADING_TRIDENT(null, Key.THROW_SPREADING),
        LEAP(null, Key.LEAP), PREVENT_FALL_DAMAGE(null, null), STEP_UP(null, null), UNDERWATER_MINING_SPEED(null, null),
        BONUS_HEARTS(null, null), CREATIVE_FLIGHT(null, null), MAGNET(null, null), ENDER_MAGNET(null, null), WALKING_SPEED(null, null);

        /** null = fits any slot (upstream AugmentType.of(constructor) without a slot). */
        public final Slot slot;
        public final Key key;

        Type(Slot slot, Key key) {
            this.slot = slot;
            this.key = key;
        }

        public String id() {
            return name().toLowerCase();
        }

        public static Type byId(String s) {
            for (Type t : values()) if (t.id().equals(s)) return t;
            return null;
        }

        public boolean fits(Slot s) {
            return slot == null || slot == s;
        }
    }

    // ---- storage ----
    private static NBTTagCompound root(EntityPlayer p) {
        NBTTagCompound persisted = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!p.getEntityData().hasKey(EntityPlayer.PERSISTED_NBT_TAG)) p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        if (!persisted.hasKey("nautec_augments")) persisted.setTag("nautec_augments", new NBTTagCompound());
        return persisted.getCompoundTag("nautec_augments");
    }

    /** Client-side mirror (set by the sync packet). */
    public static final Map<Slot, Type> CLIENT = new EnumMap<>(Slot.class);
    public static final Map<Slot, Integer> CLIENT_COOLDOWN = new EnumMap<>(Slot.class);

    public static Map<Slot, Type> get(EntityPlayer p) {
        if (p.world.isRemote) return CLIENT;
        Map<Slot, Type> m = new EnumMap<>(Slot.class);
        NBTTagCompound r = root(p);
        for (Slot s : Slot.values()) {
            if (r.hasKey(s.id())) {
                Type t = Type.byId(r.getCompoundTag(s.id()).getString("type"));
                if (t != null) m.put(s, t);
            }
        }
        return m;
    }

    public static int cooldown(EntityPlayer p, Slot s) {
        return root(p).getCompoundTag(s.id()).getInteger("cooldown");
    }

    private static void setCooldown(EntityPlayer p, Slot s, int c) {
        NBTTagCompound r = root(p);
        if (r.hasKey(s.id())) r.getCompoundTag(s.id()).setInteger("cooldown", c);
    }

    public static boolean set(EntityPlayer p, Slot slot, Type type) {
        if (!type.fits(slot)) return false;
        remove(p, slot);
        NBTTagCompound t = new NBTTagCompound();
        t.setString("type", type.id());
        root(p).setTag(slot.id(), t);
        onAdded(p, type);
        sync(p);
        return true;
    }

    public static void remove(EntityPlayer p, Slot slot) {
        NBTTagCompound r = root(p);
        if (!r.hasKey(slot.id())) return;
        Type t = Type.byId(r.getCompoundTag(slot.id()).getString("type"));
        r.removeTag(slot.id());
        if (t != null) onRemoved(p, t);
        sync(p);
    }

    public static void clear(EntityPlayer p) {
        for (Slot s : Slot.values()) remove(p, s);
    }

    public static void sync(EntityPlayer p) {
        if (p instanceof EntityPlayerMP) NTNet.sendAugments((EntityPlayerMP) p, root(p));
    }

    // ---- behaviours ----
    private static void onAdded(EntityPlayer p, Type t) {
        switch (t) {
            case BONUS_HEARTS:
                p.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40);
                break;
            case CREATIVE_FLIGHT:
                p.capabilities.allowFlying = true;
                p.sendPlayerAbilities();
                break;
            case STEP_UP:
                p.stepHeight = 1.0f;
                break;
            case WALKING_SPEED:
                p.capabilities.setPlayerWalkSpeed(0.25f);
                p.sendPlayerAbilities();
                break;
            default:
        }
    }

    private static void onRemoved(EntityPlayer p, Type t) {
        switch (t) {
            case BONUS_HEARTS:
                p.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20);
                if (p.getHealth() > 20) p.setHealth(20);
                break;
            case CREATIVE_FLIGHT:
                if (!p.isCreative() && !p.isSpectator()) {
                    p.capabilities.allowFlying = false;
                    p.capabilities.isFlying = false;
                    p.sendPlayerAbilities();
                }
                break;
            case STEP_UP:
                p.stepHeight = 0.6f;
                break;
            case WALKING_SPEED:
                p.capabilities.setPlayerWalkSpeed(0.1f);
                p.sendPlayerAbilities();
                break;
            default:
        }
    }

    /** Re-apply attribute style augments after login/respawn (attributes are not persisted with the augment). */
    public static void reapply(EntityPlayer p) {
        for (Type t : get(p).values()) onAdded(p, t);
        sync(p);
    }

    public static boolean underwater(EntityPlayer p) {
        return p.isInsideOfMaterial(Material.WATER);
    }

    public static void serverTick(EntityPlayer p) {
        Map<Slot, Type> m = get(p);
        if (m.isEmpty()) return;
        boolean changed = false;
        for (Map.Entry<Slot, Type> e : m.entrySet()) {
            int cd = cooldown(p, e.getKey());
            if (cd > 0) {
                setCooldown(p, e.getKey(), cd - 1);
                if (cd == 1) changed = true;
            }
            switch (e.getValue()) {
                case DROWNED_LUNG:
                    if (underwater(p)) p.setAir(300);
                    break;
                case DOLPHIN_FIN:
                    // 1.12 has no Dolphin's Grace: give the same "glide fast while swimming" via motion + Speed underwater
                    if (p.isInWater()) p.addPotionEffect(new PotionEffect(MobEffects.SPEED, 20, 1, true, false));
                    break;
                case ELDRITCH_HEART:
                    if (p.isInWater() && p.ticksExisted % 20 == 0) p.heal(1.0f);
                    break;
                case MAGNET:
                    if (!p.isSneaking()) {
                        for (EntityItem it : p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(5))) {
                            Vec3d pull = p.getPositionVector().subtract(it.getPositionVector()).normalize().scale(0.2);
                            it.setNoPickupDelay();
                            it.motionX += pull.x;
                            it.motionY += pull.y;
                            it.motionZ += pull.z;
                        }
                    }
                    break;
                case ENDER_MAGNET:
                    if (!p.isSneaking()) {
                        for (EntityItem it : p.world.getEntitiesWithinAABB(EntityItem.class, p.getEntityBoundingBox().grow(5))) {
                            if (!it.isDead && p.inventory.addItemStackToInventory(it.getItem())) {
                                if (it.getItem().isEmpty()) it.setDead();
                            }
                        }
                    }
                    break;
                case STEP_UP:
                    p.stepHeight = Math.max(p.stepHeight, 1.0f);
                    break;
                case CREATIVE_FLIGHT:
                    if (!p.capabilities.allowFlying) {
                        p.capabilities.allowFlying = true;
                        p.sendPlayerAbilities();
                    }
                    break;
                default:
            }
        }
        if (changed) sync(p);
    }

    /** Dolphin fin on the client: the real swim boost (motion is client authoritative for the player). */
    public static void clientTick(EntityPlayer p) {
        if (CLIENT.containsValue(Type.DOLPHIN_FIN) && p.isInWater() && (p.moveForward != 0 || p.moveStrafing != 0)) {
            p.motionX *= 1.09;
            p.motionZ *= 1.09;
            if (p.isSprinting()) p.motionY *= 1.05;
        }
        if (CLIENT.containsValue(Type.STEP_UP)) p.stepHeight = Math.max(p.stepHeight, 1.0f);
        for (Map.Entry<Slot, Integer> e : CLIENT_COOLDOWN.entrySet()) if (e.getValue() > 0) e.setValue(e.getValue() - 1);
    }

    /** Server: a keybind for an augment action was pressed (upstream KeyPressedPayload). */
    public static void onKey(EntityPlayerMP p, Key key) {
        for (Map.Entry<Slot, Type> e : get(p).entrySet()) {
            Type t = e.getValue();
            if (t.key != key || cooldown(p, e.getKey()) > 0) continue;
            WorldServer w = p.getServerWorld();
            switch (t) {
                case GUARDIAN_EYE: {
                    Vec3d look = p.getLookVec(), eye = p.getPositionEyes(1);
                    for (double d = 0; d <= 15; d += 0.1) {
                        Vec3d c = eye.add(look.scale(d));
                        List<EntityLivingBase> hits = w.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(c.x - .5, c.y - .5, c.z - .5, c.x + .5, c.y + .5, c.z + .5), x -> x != p);
                        if (!hits.isEmpty()) {
                            EntityLivingBase target = hits.get(0);
                            target.attackEntityFrom(DamageSource.causeIndirectMagicDamage(p, p), NTConfig.guardianAugmentDamage);
                            Vec3d to = target.getPositionVector().addVector(0, target.height / 2, 0);
                            double dist = to.distanceTo(eye);
                            for (double s = 0; s < dist; s += 0.6) {
                                Vec3d b = eye.add(to.subtract(eye).normalize().scale(s));
                                w.spawnParticle(EnumParticleTypes.WATER_BUBBLE, b.x, b.y, b.z, 1, 0D, 0D, 0D, 0D);
                                w.spawnParticle(EnumParticleTypes.SPELL_MOB, b.x, b.y, b.z, 0, 0.3, 0.9, 1.0, 1D);
                            }
                            setCooldown(p, e.getKey(), 10);
                            break;
                        }
                    }
                    break;
                }
                case THROW_RANDOM_POTION: {
                    PotionType[] types = {PotionTypes.HEALING, PotionTypes.HARMING, PotionTypes.REGENERATION, PotionTypes.SWIFTNESS, PotionTypes.SLOWNESS};
                    ItemStack s = PotionUtils.addPotionToItemStack(new ItemStack(Items.SPLASH_POTION), types[p.getRNG().nextInt(types.length)]);
                    EntityPotion pot = new EntityPotion(w, p, s);
                    pot.shoot(p, p.rotationPitch, p.rotationYaw, -20.0F, 0.5F, 1.0F);
                    w.spawnEntity(pot);
                    setCooldown(p, e.getKey(), 20);
                    break;
                }
                case THROW_BOUNCING_TRIDENT:
                case SPREADING_TRIDENT: {
                    EntityNTTrident tr = new EntityNTTrident(w, p, t == Type.SPREADING_TRIDENT ? EntityNTTrident.Mode.SPREADING : EntityNTTrident.Mode.BOUNCING, 1);
                    tr.shoot(p, p.rotationPitch, p.rotationYaw, 0, 1.5f, 0);
                    w.spawnEntity(tr);
                    w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1, 0.6f);
                    setCooldown(p, e.getKey(), 20);
                    break;
                }
                case LEAP: {
                    // upstream LeapAugment maths: pitch-scaled impulse along the look vector, 25 tick cooldown
                    Vec3d look = p.getLookVec();
                    double pitch = Math.toDegrees(Math.asin(look.y));
                    Vec3d v = pitch > 80 ? new Vec3d(0, 1, 0) : new Vec3d(look.x, look.y + 0.17, look.z).normalize();
                    double coef = 1.6 - (0.6 + Math.abs(pitch) / 90.0 * 0.4);
                    v = v.scale(1.8 * coef);
                    p.motionX = v.x;
                    p.motionY = v.y;
                    p.motionZ = v.z;
                    p.velocityChanged = true;
                    w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_ENDERDRAGON_FLAP, SoundCategory.PLAYERS, 0.6f, 1.4f);
                    setCooldown(p, e.getKey(), 25);
                    break;
                }
                default:
            }
        }
        sync(p);
    }

    public static boolean cancelsFall(EntityPlayer p) {
        return get(p).containsValue(Type.PREVENT_FALL_DAMAGE);
    }

    public static boolean fastUnderwaterMining(EntityPlayer p) {
        return get(p).containsValue(Type.UNDERWATER_MINING_SPEED);
    }

    public static String name(Type t) {
        return net.minecraft.util.text.translation.I18n.translateToLocal("augment_type.nautec." + t.id());
    }

    public static String slotName(Slot s) {
        return net.minecraft.util.text.translation.I18n.translateToLocal("augment_slot.nautec." + s.id());
    }

    static {
        Nautec.class.getName(); // keep class init order simple
    }
}
