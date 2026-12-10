package com.portingdeadmods.nautec.item;

import com.google.common.collect.Multimap;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.bacteria.Bacteria;
import com.portingdeadmods.nautec.block.Multiblocks;
import com.portingdeadmods.nautec.entity.EntityNTTrident;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import com.portingdeadmods.nautec.tile.Tiles;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Optional;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** NauTec item classes (ports of content/items). */
public final class Items {
    private Items() {
    }

    public static final Item.ToolMaterial AQUARINE_TOOL = EnumHelper.addToolMaterial("NAUTEC_AQUARINE", 2, 350, 7f, 3f, 20);
    public static final ItemArmor.ArmorMaterial DIVING = EnumHelper.addArmorMaterial("NAUTEC_DIVING", "nautec:diving_suit", 20, new int[]{2, 4, 5, 3}, 10, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 1);
    public static final ItemArmor.ArmorMaterial AQUARINE = EnumHelper.addArmorMaterial("NAUTEC_AQUARINE", "nautec:aquarine_steel", 25, new int[]{3, 6, 7, 3}, 10, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1);
    public static final ItemArmor.ArmorMaterial PRISMARINE = EnumHelper.addArmorMaterial("NAUTEC_PRISMARINE", "nautec:prismarine", 10, new int[]{0, 0, 0, 2}, 10, SoundEvents.ITEM_ARMOR_EQUIP_GENERIC, 0);

    static <T extends Item> T reg(T item, String name) {
        item.setRegistryName(Nautec.MODID, name);
        item.setUnlocalizedName(Nautec.MODID + "." + name);
        item.setCreativeTab(Nautec.TAB);
        return item;
    }

    // ------------------------------------------------------------------ power tools
    static void powerTooltip(ItemStack s, List<String> tip, String abilityKey) {
        tip.add(TextFormatting.GRAY + "Power: " + TextFormatting.AQUA + PowerItems.get(s) + "/" + PowerItems.capacity(s) + " AP");
        if (abilityKey == null) return;
        if (!PowerItems.infused(s)) {
            tip.add(TextFormatting.RED + net.minecraft.util.text.translation.I18n.translateToLocal("nautec.tool.infuse-me"));
            return;
        }
        tip.add(TextFormatting.DARK_AQUA + net.minecraft.util.text.translation.I18n.translateToLocal(abilityKey));
        tip.add(TextFormatting.GRAY + "Status: " + (PowerItems.ability(s) ? TextFormatting.GREEN + "Enabled" : TextFormatting.RED + "Shift + Right Click to Enable"));
    }

    /** Upstream NTEvents.onRightClick: shift+right click toggles the ability once infused in EAS. */
    static boolean toggleAbility(World w, EntityPlayer p, ItemStack s) {
        if (!p.isSneaking()) return false;
        if (!PowerItems.infused(s)) {
            if (w.isRemote) p.sendMessage(new TextComponentString(TextFormatting.RED + "Infuse in Algae Serum to unlock Abilities"));
            return true;
        }
        boolean en = PowerItems.ability(s);
        PowerItems.setFlag(s, "ability", !en);
        p.sendStatusMessage(new TextComponentString((en ? TextFormatting.RED + "Ability Disabled" : TextFormatting.GREEN + "Ability Enabled")), true);
        w.playSound(p, p.posX, p.posY, p.posZ, SoundEvents.BLOCK_NOTE_BELL, SoundCategory.PLAYERS, 0.4f, en ? 0.5f : 0.9f);
        return true;
    }

    public interface IPowerTool extends PowerItems.IPowerItem {
    }

    public static class AquarinePickaxe extends ItemPickaxe implements IPowerTool {
        public AquarinePickaxe() {
            super(AQUARINE_TOOL);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 1200;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            return toggleAbility(w, p, s) ? new ActionResult<>(EnumActionResult.SUCCESS, s) : super.onItemRightClick(w, p, h);
        }

        @Override
        public boolean onBlockDestroyed(ItemStack s, World w, IBlockState state, BlockPos pos, EntityLivingBase e) {
            PowerItems.drain(s, 1);
            if (!w.isRemote && PowerItems.ability(s) && e instanceof EntityPlayer) {
                RayTraceResult hit = e.rayTrace(20, 0);
                EnumFacing face = hit == null ? EnumFacing.UP : hit.sideHit;
                for (BlockPos t : area3x3(pos, face)) {
                    if (t.equals(pos) || PowerItems.get(s) < 2) continue;
                    IBlockState ts = w.getBlockState(t);
                    if (ts.getBlock().isToolEffective("pickaxe", ts) && w.getTileEntity(t) == null && ts.getBlockHardness(w, t) >= 0) {
                        w.destroyBlock(t, true);
                        PowerItems.drain(s, 2);
                    }
                }
            }
            return true;
        }

        @Override
        public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) {
            PowerItems.drain(s, 1);
            return true;
        }

        @Override
        public float getDestroySpeed(ItemStack s, IBlockState st) {
            return PowerItems.get(s) <= 0 ? 0.1f : super.getDestroySpeed(s, st);
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s) || s.isItemEnchanted();
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, "nautec.tool.pickaxe.ability");
        }
    }

    static Iterable<BlockPos> area3x3(BlockPos c, EnumFacing face) {
        switch (face.getAxis()) {
            case Z:
                return BlockPos.getAllInBox(c.add(-1, -1, 0), c.add(1, 1, 0));
            case X:
                return BlockPos.getAllInBox(c.add(0, -1, -1), c.add(0, 1, 1));
            default:
                return BlockPos.getAllInBox(c.add(-1, 0, -1), c.add(1, 0, 1));
        }
    }

    public static class AquarineShovel extends ItemSpade implements IPowerTool {
        public AquarineShovel() {
            super(AQUARINE_TOOL);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 1200;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            return toggleAbility(w, p, s) ? new ActionResult<>(EnumActionResult.SUCCESS, s) : super.onItemRightClick(w, p, h);
        }

        @Override
        public boolean onBlockDestroyed(ItemStack s, World w, IBlockState state, BlockPos pos, EntityLivingBase e) {
            PowerItems.drain(s, 1);
            if (!w.isRemote && PowerItems.ability(s) && e instanceof EntityPlayer) {
                RayTraceResult hit = e.rayTrace(20, 0);
                for (BlockPos t : area3x3(pos, hit == null ? EnumFacing.UP : hit.sideHit)) {
                    if (t.equals(pos) || PowerItems.get(s) < 2) continue;
                    IBlockState ts = w.getBlockState(t);
                    if (ts.getBlock().isToolEffective("shovel", ts) && w.getTileEntity(t) == null) {
                        w.destroyBlock(t, true);
                        PowerItems.drain(s, 2);
                    }
                }
            }
            return true;
        }

        @Override
        public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) {
            PowerItems.drain(s, 1);
            return true;
        }

        @Override
        public float getDestroySpeed(ItemStack s, IBlockState st) {
            return PowerItems.get(s) <= 0 ? 0.1f : super.getDestroySpeed(s, st);
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s) || s.isItemEnchanted();
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, "nautec.tool.shovel.ability");
        }
    }

    public static class AquarineAxe extends ItemAxe implements IPowerTool {
        public AquarineAxe() {
            super(AQUARINE_TOOL, 8f, -3.0f);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 1200;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            return toggleAbility(w, p, s) ? new ActionResult<>(EnumActionResult.SUCCESS, s) : super.onItemRightClick(w, p, h);
        }

        @Override
        public boolean onBlockDestroyed(ItemStack s, World w, IBlockState state, BlockPos pos, EntityLivingBase e) {
            PowerItems.drain(s, 1);
            if (!w.isRemote && PowerItems.ability(s) && state.getBlock().isWood(w, pos)) {
                // upstream chopTree: flood through touching logs (26-neighbourhood), 2 AP per log
                java.util.ArrayDeque<BlockPos> q = new java.util.ArrayDeque<>();
                java.util.Set<BlockPos> seen = new java.util.HashSet<>();
                q.add(pos);
                seen.add(pos);
                int budget = 256;
                while (!q.isEmpty() && budget-- > 0 && PowerItems.get(s) >= 2) {
                    BlockPos c = q.poll();
                    for (BlockPos n : BlockPos.getAllInBox(c.add(-1, -1, -1), c.add(1, 1, 1))) {
                        BlockPos im = n.toImmutable();
                        if (seen.add(im) && w.getBlockState(im).getBlock().isWood(w, im)) {
                            w.destroyBlock(im, true);
                            PowerItems.drain(s, 2);
                            q.add(im);
                        }
                    }
                }
            }
            return true;
        }

        @Override
        public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) {
            PowerItems.drain(s, 1);
            return true;
        }

        @Override
        public float getDestroySpeed(ItemStack s, IBlockState st) {
            return PowerItems.get(s) <= 0 ? 0.1f : super.getDestroySpeed(s, st);
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s) || s.isItemEnchanted();
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, "nautec.tool.axe.ability");
        }
    }

    public static class AquarineHoe extends ItemHoe implements IPowerTool {
        public AquarineHoe() {
            super(AQUARINE_TOOL);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 700;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            return toggleAbility(w, p, s) ? new ActionResult<>(EnumActionResult.SUCCESS, s) : super.onItemRightClick(w, p, h);
        }

        @Override
        public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand h, EnumFacing f, float x, float y, float z) {
            ItemStack s = p.getHeldItem(h);
            if (PowerItems.get(s) <= 0) return EnumActionResult.FAIL;
            if (PowerItems.ability(s) && tillable(w.getBlockState(pos).getBlock())) {
                for (BlockPos t : BlockPos.getAllInBox(pos.add(-1, 0, -1), pos.add(1, 0, 1))) {
                    if (PowerItems.get(s) >= 2 && tillable(w.getBlockState(t).getBlock()) && w.isAirBlock(t.up())) {
                        if (!w.isRemote) w.setBlockState(t, Blocks.FARMLAND.getDefaultState(), 11);
                        PowerItems.drain(s, 2);
                    }
                }
                w.playSound(p, pos, SoundEvents.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1, 1);
                return EnumActionResult.SUCCESS;
            }
            EnumActionResult r = super.onItemUse(p, w, pos, h, f, x, y, z);
            if (r == EnumActionResult.SUCCESS) PowerItems.drain(s, 1);
            return r;
        }

        private static boolean tillable(Block b) {
            return b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.GRASS_PATH;
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s) || s.isItemEnchanted();
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, "nautec.tool.hoe.ability");
        }
    }

    public static class AquarineSword extends ItemSword implements IPowerTool {
        private static final UUID BONUS = UUID.fromString("5d3cb2a4-1d55-4a61-9f2b-7cf3d1c0e7a1");

        public AquarineSword() {
            super(AQUARINE_TOOL);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 1200;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            return toggleAbility(w, p, s) ? new ActionResult<>(EnumActionResult.SUCCESS, s) : super.onItemRightClick(w, p, h);
        }

        /** Ability: +70% damage while powered and a lightning strike on every hit (10 AP). */
        @Override
        public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack s) {
            Multimap<String, AttributeModifier> m = super.getAttributeModifiers(slot, s);
            if (slot == EntityEquipmentSlot.MAINHAND && PowerItems.ability(s) && PowerItems.get(s) > 0)
                m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(BONUS, "nautec ability", 0.7, 2));
            return m;
        }

        @Override
        public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) {
            if (PowerItems.ability(s)) {
                PowerItems.drain(s, 10);
                if (!t.world.isRemote) {
                    t.world.addWeatherEffect(new EntityLightningBolt(t.world, t.posX, t.posY, t.posZ, false));
                }
            } else PowerItems.drain(s, 1);
            return true;
        }

        @Override
        public boolean onBlockDestroyed(ItemStack s, World w, IBlockState st, BlockPos p, EntityLivingBase e) {
            PowerItems.drain(s, 1);
            return true;
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s) || s.isItemEnchanted();
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, "nautec.tool.sword.ability");
        }
    }

    // ------------------------------------------------------------------ armor
    public static class DivingArmor extends ItemArmor {
        public DivingArmor(EntityEquipmentSlot slot) {
            super(DIVING, 0, slot);
            setMaxStackSize(1);
        }

        public static int oxygen(ItemStack s) {
            return s.hasTagCompound() ? s.getTagCompound().getInteger("oxygen") : 0;
        }

        public static void setOxygen(ItemStack s, int v) {
            if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound());
            s.getTagCompound().setInteger("oxygen", Math.max(0, Math.min(600, v)));
        }

        public static boolean fullSet(EntityPlayer p) {
            return p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == NTContent.DIVING_HELMET
                    && p.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == NTContent.DIVING_CHESTPLATE
                    && p.getItemStackFromSlot(EntityEquipmentSlot.LEGS).getItem() == NTContent.DIVING_LEGGINGS
                    && p.getItemStackFromSlot(EntityEquipmentSlot.FEET).getItem() == NTContent.DIVING_BOOTS;
        }

        /** Upstream inventoryTick: full set + underwater -> 1 oxygen per second keeps the air bar full. */
        @Override
        public void onArmorTick(World w, EntityPlayer p, ItemStack s) {
            if (armorType != EntityEquipmentSlot.CHEST || w.isRemote) return;
            if (fullSet(p) && p.isInsideOfMaterial(Material.WATER) && !p.isCreative() && !p.isSpectator() && w.getTotalWorldTime() % 20 == 0) {
                int o = oxygen(s);
                if (o > 0) {
                    setOxygen(s, o - 1);
                    p.setAir(300);
                }
            }
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            if (armorType == EntityEquipmentSlot.HEAD) tip.add(TextFormatting.GRAY + "Allows you to see better underwater.");
            if (armorType == EntityEquipmentSlot.CHEST) {
                int o = oxygen(s);
                tip.add(TextFormatting.GRAY + "Oxygen: " + (o > 300 ? TextFormatting.GREEN : o > 60 ? TextFormatting.YELLOW : TextFormatting.RED) + String.format("%d:%02d", o / 60, o % 60) + TextFormatting.GRAY + " / 10:00");
                tip.add(TextFormatting.DARK_GRAY + "Craft with Pressurized Air Bottles or drink them while wearing it");
            }
            tip.add(TextFormatting.DARK_AQUA + "Full set: breathe underwater while the tank has oxygen");
        }

        @SideOnly(Side.CLIENT)
        @Override
        public net.minecraft.client.model.ModelBiped getArmorModel(EntityLivingBase e, ItemStack s, EntityEquipmentSlot slot, net.minecraft.client.model.ModelBiped def) {
            return armorType == EntityEquipmentSlot.HEAD ? Nautec.proxy.divingHelmetModel(def) : null;
        }

        @Override
        public String getArmorTexture(ItemStack s, Entity e, EntityEquipmentSlot slot, String type) {
            return armorType == EntityEquipmentSlot.HEAD ? "nautec:textures/example/diving_suit.png" : null;
        }
    }

    public static class AquarineArmor extends ItemArmor implements PowerItems.IPowerItem {
        private static final UUID[] IDS = {UUID.fromString("9c0f2a54-5b4f-4c1b-91a1-0b1d3a9e0001"), UUID.fromString("9c0f2a54-5b4f-4c1b-91a1-0b1d3a9e0002"),
                UUID.fromString("9c0f2a54-5b4f-4c1b-91a1-0b1d3a9e0003"), UUID.fromString("9c0f2a54-5b4f-4c1b-91a1-0b1d3a9e0004")};

        public AquarineArmor(EntityEquipmentSlot slot) {
            super(AQUARINE, 0, slot);
            setMaxDamage(0);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 512;
        }

        /** Upstream: +10 armor / +5 toughness per piece while it has power (damage drains power instead of durability). */
        @Override
        public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack s) {
            Multimap<String, AttributeModifier> m = super.getAttributeModifiers(slot, s);
            if (slot == armorType && PowerItems.get(s) > 0) {
                m.put(SharedMonsterAttributes.ARMOR.getName(), new AttributeModifier(IDS[slot.getIndex()], "nautec powered", 10, 0));
                m.put(SharedMonsterAttributes.ARMOR_TOUGHNESS.getName(), new AttributeModifier(IDS[slot.getIndex()], "nautec powered", 5, 0));
            }
            return m;
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, null);
            tip.add(TextFormatting.DARK_AQUA + "Ability: Increases protection when powered");
        }
    }

    @Optional.Interface(iface = "baubles.api.IBauble", modid = "baubles")
    public static class PrismMonocle extends ItemArmor implements PowerItems.IPowerItem, baubles.api.IBauble {
        public PrismMonocle() {
            super(PRISMARINE, 0, EntityEquipmentSlot.HEAD);
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 100;
        }

        @Optional.Method(modid = "baubles")
        @Override
        public baubles.api.BaubleType getBaubleType(ItemStack s) {
            return baubles.api.BaubleType.HEAD;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + "Shows laser power + purity of the block you look at");
            tip.add(TextFormatting.DARK_GRAY + "Wear it on your head or in the Baubles head slot");
        }
    }

    @Optional.Interface(iface = "baubles.api.IBauble", modid = "baubles")
    public static class Battery extends Item implements PowerItems.IPowerItem, baubles.api.IBauble {
        public Battery() {
            setMaxStackSize(1);
        }

        public int getPowerCapacity() {
            return 10000;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            ItemStack s = p.getHeldItem(h);
            if (p.isSneaking()) {
                PowerItems.setFlag(s, "ability", !PowerItems.ability(s));
                p.sendStatusMessage(new TextComponentString(PowerItems.ability(s) ? TextFormatting.GREEN + "Battery enabled" : TextFormatting.RED + "Battery disabled"), true);
                return new ActionResult<>(EnumActionResult.SUCCESS, s);
            }
            return super.onItemRightClick(w, p, h);
        }

        /** Upstream curioTick: when enabled, pours power into every chargeable item of the inventory. */
        public static void charge(ItemStack battery, EntityPlayer p) {
            if (!PowerItems.ability(battery) || PowerItems.get(battery) <= 0) return;
            for (ItemStack s : p.inventory.mainInventory) transfer(battery, s);
            for (ItemStack s : p.inventory.armorInventory) transfer(battery, s);
            for (ItemStack s : p.inventory.offHandInventory) transfer(battery, s);
        }

        private static void transfer(ItemStack b, ItemStack s) {
            if (s == b || !PowerItems.isPowerItem(s) || s.getItem() instanceof Battery) return;
            int want = Math.min(PowerItems.get(b), PowerItems.capacity(s) - PowerItems.get(s));
            if (want > 0) {
                PowerItems.fill(s, want);
                PowerItems.set(b, PowerItems.get(b) - want);
            }
        }

        @Override
        public void onUpdate(ItemStack s, World w, Entity e, int slot, boolean sel) {
            // without Baubles installed the battery works from the inventory
            if (!w.isRemote && e instanceof EntityPlayer && !Loader.isModLoaded("baubles")) charge(s, (EntityPlayer) e);
        }

        @Optional.Method(modid = "baubles")
        @Override
        public baubles.api.BaubleType getBaubleType(ItemStack s) {
            return baubles.api.BaubleType.BELT;
        }

        @Optional.Method(modid = "baubles")
        @Override
        public void onWornTick(ItemStack s, EntityLivingBase e) {
            if (!e.world.isRemote && e instanceof EntityPlayer) charge(s, (EntityPlayer) e);
        }

        @Override
        public boolean hasEffect(ItemStack s) {
            return PowerItems.ability(s);
        }

        @Override
        public boolean showDurabilityBar(ItemStack s) {
            return true;
        }

        @Override
        public double getDurabilityForDisplay(ItemStack s) {
            return PowerItems.bar(s);
        }

        @Override
        public int getRGBDurabilityForDisplay(ItemStack s) {
            return PowerItems.BAR_COLOR;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            powerTooltip(s, tip, null);
            tip.add(TextFormatting.GRAY + "Status: " + (PowerItems.ability(s) ? TextFormatting.GREEN + "Enabled" : TextFormatting.RED + "Shift + Right Click to Enable"));
            tip.add(TextFormatting.DARK_GRAY + (Loader.isModLoaded("baubles") ? "Charges your gear from the Baubles belt slot" : "Charges your gear from your inventory"));
        }
    }

    // ------------------------------------------------------------------ misc items
    public static class AirBottle extends Item {
        public AirBottle() {
            setMaxStackSize(16);
            setContainerItem(net.minecraft.init.Items.GLASS_BOTTLE);
        }

        @Override
        public EnumAction getItemUseAction(ItemStack s) {
            return EnumAction.DRINK;
        }

        @Override
        public int getMaxItemUseDuration(ItemStack s) {
            return 32;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            p.setActiveHand(h);
            return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(h));
        }

        @Override
        public ItemStack onItemUseFinish(ItemStack s, World w, EntityLivingBase e) {
            if (!w.isRemote) {
                e.addPotionEffect(new PotionEffect(MobEffects.LEVITATION, 200, 0));
                if (e instanceof EntityPlayer) {
                    EntityPlayer p = (EntityPlayer) e;
                    ItemStack chest = p.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
                    if (chest.getItem() == NTContent.DIVING_CHESTPLATE) DivingArmor.setOxygen(chest, DivingArmor.oxygen(chest) + 20);
                    if (!p.isCreative()) {
                        s.shrink(1);
                        if (!p.inventory.addItemStackToInventory(new ItemStack(net.minecraft.init.Items.GLASS_BOTTLE)))
                            p.dropItem(new ItemStack(net.minecraft.init.Items.GLASS_BOTTLE), false);
                    }
                }
            }
            return s;
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + "Edible");
            tip.add(TextFormatting.DARK_GRAY + "Craft with the Diving Chestplate or drink while wearing it to add oxygen");
            tip.add(TextFormatting.DARK_GRAY + "Fill: glass bottle on a bubble column (or water above magma / soul sand)");
        }
    }

    public static class Wrench extends Item {
        public Wrench() {
            setMaxStackSize(1);
        }

        @Override
        public EnumActionResult onItemUseFirst(EntityPlayer p, World w, BlockPos pos, EnumFacing side, float x, float y, float z, EnumHand h) {
            IBlockState s = w.getBlockState(pos);
            TileEntity te = w.getTileEntity(pos);
            if (te instanceof Tiles.Junction) {
                if (!w.isRemote) ((Tiles.Junction) te).cycle(side, p.isSneaking());
                return EnumActionResult.SUCCESS;
            }
            if (te instanceof Tiles.Part && s.getBlock() == NTContent.DRAIN_PART) {
                int part = s.getValue(NTContent.DRAIN_PART_PROP);
                if (part % 2 == 1 && side.getAxis() != EnumFacing.Axis.Y) {
                    if (!w.isRemote) {
                        Tiles.Part pt = (Tiles.Part) te;
                        for (EnumFacing f : EnumFacing.HORIZONTALS) {
                            TileEntity o = w.getTileEntity(pt.controller.offset(f));
                            if (o instanceof Tiles.Part) {
                                ((Tiles.Part) o).laserPort = null;
                                ((Tiles.Part) o).syncToClient();
                            }
                        }
                        pt.laserPort = side;
                        pt.markDirty();
                        pt.syncToClient();
                        p.sendStatusMessage(new TextComponentString("Laser port set on the " + side.getName() + " side"), true);
                    }
                    return EnumActionResult.SUCCESS;
                }
            }
            if (te instanceof Tiles.Part && s.getBlock() == NTContent.BIO_REACTOR_PART) {
                Tiles.Part pt = (Tiles.Part) te;
                if (s.getValue(NTContent.BIO_PART) % 2 == 1 && pt.controller != null && pos.getY() == pt.controller.getY()) {
                    if (!w.isRemote) {
                        pt.hatch = !pt.hatch;
                        pt.markDirty();
                        pt.syncToClient();
                        p.sendStatusMessage(new TextComponentString(pt.hatch ? "Hatch open - shoot a laser in from above" : "Hatch closed"), true);
                    }
                    return EnumActionResult.SUCCESS;
                }
                return EnumActionResult.FAIL;
            }
            if (!p.isSneaking()) {
                if (Multiblocks.isController(s.getBlock()) && !s.getValue(NTContent.FORMED)) {
                    Multiblocks.form(w, pos, p);
                    return EnumActionResult.SUCCESS;
                }
                for (IProperty<?> prop : s.getPropertyKeys()) {
                    if (prop instanceof PropertyDirection && prop.getName().equals("facing")) {
                        if (s.getBlock() instanceof com.portingdeadmods.nautec.block.BlockNT && Multiblocks.isController(s.getBlock())) break;
                        if (s.getPropertyKeys().contains(NTContent.FORMED) && s.getValue(NTContent.FORMED)) break;
                        PropertyDirection pd = (PropertyDirection) prop;
                        EnumFacing cur = s.getValue(pd);
                        EnumFacing nxt = cur;
                        for (int i = 0; i < 6; i++) {
                            nxt = EnumFacing.getFront((nxt.getIndex() + 1) % 6);
                            if (pd.getAllowedValues().contains(nxt)) break;
                        }
                        if (!w.isRemote) {
                            w.setBlockState(pos, s.withProperty(pd, nxt), 3);
                            w.playSound(null, pos, SoundEvents.ENTITY_ITEMFRAME_ROTATE_ITEM, SoundCategory.BLOCKS, 1, 1);
                        }
                        return EnumActionResult.SUCCESS;
                    }
                }
            }
            return EnumActionResult.PASS;
        }
    }

    public static class PetriDish extends Item {
        public PetriDish() {
            setMaxStackSize(1);
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            Bacteria.tooltip(Bacteria.of(s), tip, net.minecraft.client.gui.GuiScreen.isShiftKeyDown());
        }
    }

    public static class GraftingTool extends Item {
        public GraftingTool() {
            setMaxStackSize(1);
            setMaxDamage(80);
        }

        @Override
        public EnumActionResult onItemUse(EntityPlayer p, World w, BlockPos pos, EnumHand h, EnumFacing f, float x, float y, float z) {
            if (h != EnumHand.MAIN_HAND) return EnumActionResult.FAIL;
            IBlockState st = w.getBlockState(pos);
            com.google.gson.JsonObject data = NTRecipes.OBTAINING.get(legacyId(st));
            ItemStack dish = p.getHeldItemOffhand();
            if (data == null || dish.getItem() != NTContent.PETRI_DISH) return EnumActionResult.PASS;
            if (!biomeMatches(w, pos, data.get("biome").getAsString())) {
                if (!w.isRemote) p.sendStatusMessage(new TextComponentString("No useful bacteria here - wrong biome"), true);
                return EnumActionResult.SUCCESS;
            }
            if (!w.isRemote) {
                if (Bacteria.of(dish) == null && w.rand.nextFloat() <= data.get("chance").getAsFloat()) {
                    Bacteria b = Bacteria.get(data.get("bacteria").getAsString().replace("nautec:", ""));
                    if (b != null) {
                        Bacteria.set(dish, b.roll());
                        p.sendStatusMessage(new TextComponentString(TextFormatting.GREEN + "Grafted " + Bacteria.name(b.id)), true);
                    }
                }
                p.getHeldItem(h).damageItem(1, p);
                w.playSound(null, pos, SoundEvents.BLOCK_GRAVEL_HIT, SoundCategory.PLAYERS, 1, 1.4f);
            }
            return EnumActionResult.SUCCESS;
        }

        /** 1.21 block ids from the upstream data map -> the 1.12 block in front of us. */
        static String legacyId(IBlockState s) {
            Block b = s.getBlock();
            if (b == Blocks.STONE && s.getBlock().getMetaFromState(s) == 0) return "minecraft:stone";
            if (b == Blocks.SAND) return "minecraft:sand";
            if (b == Blocks.NETHERRACK) return "minecraft:netherrack";
            if (b == Blocks.DIRT && b.getMetaFromState(s) == 2) return "minecraft:podzol";
            return String.valueOf(b.getRegistryName());
        }

        static boolean biomeMatches(World w, BlockPos pos, String tag) {
            BiomeDictionary.Type t;
            switch (tag.replace("minecraft:", "").replace("#", "")) {
                case "is_ocean":
                    t = BiomeDictionary.Type.OCEAN;
                    break;
                case "is_beach":
                    t = BiomeDictionary.Type.BEACH;
                    break;
                case "is_nether":
                    t = BiomeDictionary.Type.NETHER;
                    break;
                case "is_forest":
                    t = BiomeDictionary.Type.FOREST;
                    break;
                default:
                    return true;
            }
            return BiomeDictionary.hasType(w.getBiome(pos), t);
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + "Hold a Petri Dish in your off hand and right click");
            tip.add(TextFormatting.DARK_GRAY + "Stone (ocean), Sand (beach), Podzol (forest), Netherrack (nether)");
        }
    }

    public static class NeptunesTrident extends Item {
        private static final UUID DMG = UUID.fromString("cb3f55d3-645c-4f38-a497-9c13a33db5cf");
        private static final UUID SPD = UUID.fromString("fa233e1c-4180-4865-b01b-bcce9785aca3");

        public NeptunesTrident() {
            setMaxStackSize(1);
            setMaxDamage(250);
        }

        @Override
        public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack s) {
            Multimap<String, AttributeModifier> m = super.getAttributeModifiers(slot, s);
            if (slot == EntityEquipmentSlot.MAINHAND) {
                m.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(DMG, "Weapon modifier", 15, 0));
                m.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(SPD, "Weapon modifier", -2.8, 0));
            }
            return m;
        }

        @Override
        public EnumAction getItemUseAction(ItemStack s) {
            return EnumAction.BOW;
        }

        @Override
        public int getMaxItemUseDuration(ItemStack s) {
            return 72000;
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            p.setActiveHand(h);
            return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(h));
        }

        @Override
        public void onPlayerStoppedUsing(ItemStack s, World w, EntityLivingBase e, int left) {
            if (getMaxItemUseDuration(s) - left < 10 || !(e instanceof EntityPlayer)) return;
            EntityPlayer p = (EntityPlayer) e;
            if (!w.isRemote) {
                s.damageItem(1, p);
                EntityNTTrident t = new EntityNTTrident(w, p, EntityNTTrident.Mode.THROWN, 0);
                t.setStack(s.copy());
                t.shoot(p, p.rotationPitch, p.rotationYaw, 0, 2.5f, 1);
                if (p.isCreative()) t.pickupStatus = net.minecraft.entity.projectile.EntityArrow.PickupStatus.CREATIVE_ONLY;
                w.spawnEntity(t);
                w.playSound(null, p.posX, p.posY, p.posZ, SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1, 0.5f);
                if (!p.isCreative()) p.inventory.deleteStack(s);
            }
        }

        @Override
        public boolean hitEntity(ItemStack s, EntityLivingBase t, EntityLivingBase a) {
            s.damageItem(1, a);
            return true;
        }
    }

    public static class Guide extends Item {
        public Guide() {
            setMaxStackSize(1);
        }

        @Override
        public ActionResult<ItemStack> onItemRightClick(World w, EntityPlayer p, EnumHand h) {
            if (Loader.isModLoaded("patchouli")) {
                if (!w.isRemote) Nautec.openGuide((net.minecraft.entity.player.EntityPlayerMP) p);
            } else if (!w.isRemote)
                p.sendMessage(new TextComponentString("The NauTec guide needs Patchouli installed."));
            return new ActionResult<>(EnumActionResult.SUCCESS, p.getHeldItem(h));
        }

        @SideOnly(Side.CLIENT)
        @Override
        public void addInformation(ItemStack s, @Nullable World w, List<String> tip, ITooltipFlag f) {
            tip.add(TextFormatting.GRAY + "Nautec's Guide");
        }
    }
}
