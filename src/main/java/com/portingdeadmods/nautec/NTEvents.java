package com.portingdeadmods.nautec;

import com.portingdeadmods.nautec.augment.Augments;
import com.portingdeadmods.nautec.item.PowerItems;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import com.portingdeadmods.nautec.tile.Tiles;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryTable;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.RandomChance;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;

/** Ports of upstream NTEvents + AugmentEvents (server/common side). */
public final class NTEvents {
    private NTEvents() {
    }

    // ---------------------------------------------------------------- player
    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        EntityPlayer p = e.player;
        if (p.world.isRemote) {
            Augments.clientTick(p);
            return;
        }
        Augments.serverTick(p);
        // Diving helmet: clear vision underwater (upstream clears fog client side; client fog is in ClientProxy too)
        if (p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == NTContent.DIVING_HELMET && Augments.underwater(p) && p.ticksExisted % 20 == 0)
            p.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 260, 0, true, false));
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntityLiving() instanceof EntityPlayer && Augments.cancelsFall((EntityPlayer) e.getEntityLiving())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void login(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent e) {
        EntityPlayer p = e.player;
        Augments.reapply(p);
        if (NTConfig.spawnBookInInventory && net.minecraftforge.fml.common.Loader.isModLoaded("patchouli")) {
            NBTTagCompound per = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
            if (!per.getBoolean("nautec_has_guide")) {
                ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(NTContent.NAUTEC_GUIDE));
                per.setBoolean("nautec_has_guide", true);
                p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, per);
            }
        }
    }

    @SubscribeEvent
    public static void respawn(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent e) {
        Augments.reapply(e.player);
    }

    @SubscribeEvent
    public static void dimChange(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent e) {
        Augments.sync(e.player);
    }

    @SubscribeEvent
    public static void breakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        EntityPlayer p = e.getEntityPlayer();
        // vanilla /5 when submerged and /5 again when not on ground; the augment undoes both (upstream UnderwaterMiningSpeed)
        if (p.isInsideOfMaterial(net.minecraft.block.material.Material.WATER) && Augments.fastUnderwaterMining(p))
            e.setNewSpeed(e.getNewSpeed() * (p.onGround ? 5 : 25));
    }

    // ---------------------------------------------------------------- crystals
    /** Upstream PrismarineCrystalBlock.setPlacedBy: the crystal is a 6 block column (parts index 0 = top .. 5 = bottom, crystal at 2). */
    public static boolean buildCrystal(World w, BlockPos crystal, boolean decorative, boolean check) {
        Block cb = decorative ? NTContent.DECORATIVE_PRISMARINE_CRYSTAL : NTContent.PRISMARINE_CRYSTAL;
        Block pb = decorative ? NTContent.DECORATIVE_PRISMARINE_CRYSTAL_PART : NTContent.PRISMARINE_CRYSTAL_PART;
        BlockPos top = crystal.up(2);
        if (check)
            for (int i = 0; i < 6; i++) {
                BlockPos c = top.down(i);
                // upstream replaces the 3 blocks below unconditionally (the crystal is sunk into the floor);
                // the 2 above must be free, and below we never eat bedrock/unbreakables or tile entities
                if (i < 2 && !w.getBlockState(c).getBlock().isReplaceable(w, c)) return false;
                if (i > 2 && (w.getBlockState(c).getBlockHardness(w, c) < 0 || w.getTileEntity(c) != null)) return false;
            }
        for (int i = 0; i < 6; i++) {
            BlockPos c = top.down(i);
            w.setBlockState(c, i == 2 ? cb.getDefaultState() : pb.getDefaultState().withProperty(NTContent.INDEX, i), 3);
        }
        return true;
    }

    static BlockPos crystalOf(World w, BlockPos pos, IBlockState s) {
        Block b = s.getBlock();
        if (b == NTContent.PRISMARINE_CRYSTAL || b == NTContent.DECORATIVE_PRISMARINE_CRYSTAL) return pos;
        if (b == NTContent.PRISMARINE_CRYSTAL_PART || b == NTContent.DECORATIVE_PRISMARINE_CRYSTAL_PART) return pos.up(s.getValue(NTContent.INDEX) - 2);
        return null;
    }

    @SubscribeEvent
    public static void place(BlockEvent.EntityPlaceEvent e) {
        Block b = e.getPlacedBlock().getBlock();
        if (b != NTContent.PRISMARINE_CRYSTAL && b != NTContent.DECORATIVE_PRISMARINE_CRYSTAL) return;
        World w = e.getWorld();
        if (w.isRemote) return;
        if (!buildCrystal(w, e.getPos(), b == NTContent.DECORATIVE_PRISMARINE_CRYSTAL, true)) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void breakBlock(BlockEvent.BreakEvent e) {
        World w = e.getWorld();
        BlockPos c = crystalOf(w, e.getPos(), e.getState());
        if (c == null || w.isRemote) return;
        boolean deco = e.getState().getBlock() == NTContent.DECORATIVE_PRISMARINE_CRYSTAL || e.getState().getBlock() == NTContent.DECORATIVE_PRISMARINE_CRYSTAL_PART;
        for (int i = 0; i < 6; i++) {
            BlockPos q = c.up(2).down(i);
            if (!q.equals(e.getPos()) && crystalOf(w, q, w.getBlockState(q)) != null) w.setBlockState(q, Blocks.AIR.getDefaultState(), 3);
        }
        EntityPlayer p = e.getPlayer();
        ItemStack held = p.getHeldItemMainhand();
        if (deco) {
            if (!p.isCreative()) Block.spawnAsEntity(w, c, new ItemStack(NTContent.DECORATIVE_PRISMARINE_CRYSTAL));
        } else if (held.getItem() == NTContent.AQUARINE_PICKAXE && PowerItems.ability(held) && PowerItems.get(held) >= 100 && !p.isCreative()) {
            Block.spawnAsEntity(w, c, new ItemStack(NTContent.PRISMARINE_CRYSTAL_SHARD, 3 + w.rand.nextInt(5)));
            PowerItems.drain(held, 100);
            w.playSound(null, c, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1, 1);
        }
    }

    /** Upstream LeftClickBlock: an enabled Aquarine Pickaxe chips shards off a crystal, 1 in 4 shatters it. */
    @SubscribeEvent
    public static void leftClick(PlayerInteractEvent.LeftClickBlock e) {
        World w = e.getWorld();
        EntityPlayer p = e.getEntityPlayer();
        ItemStack held = p.getHeldItemMainhand();
        if (w.isRemote || p.isCreative() || held.getItem() != NTContent.AQUARINE_PICKAXE || !PowerItems.ability(held)) return;
        IBlockState s = w.getBlockState(e.getPos());
        if (s.getBlock() != NTContent.PRISMARINE_CRYSTAL && s.getBlock() != NTContent.PRISMARINE_CRYSTAL_PART) return;
        BlockPos c = crystalOf(w, e.getPos(), s);
        TileEntity te = w.getTileEntity(c);
        if (!(te instanceof Tiles.Crystal) || ((Tiles.Crystal) te).breaking) return;
        ((Tiles.Crystal) te).playBreakAnimation();
        ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(NTContent.PRISMARINE_CRYSTAL_SHARD, 1 + w.rand.nextInt(2)));
        if (w.rand.nextInt(4) == 0) {
            for (int i = 0; i < 6; i++) w.setBlockState(c.up(2).down(i), Blocks.AIR.getDefaultState(), 3);
            w.playSound(null, c, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 4, 0.75f);
        } else w.playSound(null, c, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 1, 0.5f);
        e.setCanceled(true);
    }

    // ---------------------------------------------------------------- item etching (acid) + infusion (EAS)
    @SubscribeEvent
    public static void worldTick(TickEvent.WorldTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.world.isRemote || e.world.getTotalWorldTime() % 5 != 0) return;
        Fluid acid = NTContent.ETCHING_ACID, eas = NTContent.EAS;
        for (Entity en : new ArrayList<>(e.world.loadedEntityList)) {
            if (!(en instanceof EntityItem) || en.isDead) continue;
            EntityItem it = (EntityItem) en;
            BlockPos pos = new BlockPos(it);
            Fluid f = FluidRegistry.lookupFluidForBlock(e.world.getBlockState(pos).getBlock());
            if (f == null) f = FluidRegistry.lookupFluidForBlock(e.world.getBlockState(pos.down()).getBlock());
            NBTTagCompound d = it.getEntityData();
            if (f == acid) etch((WorldServer) e.world, it, d);
            else if (f == eas) infuse((WorldServer) e.world, it, d, pos);
            else if (d.hasKey("nautec_t")) d.removeTag("nautec_t");
        }
    }

    private static void etch(WorldServer w, EntityItem it, NBTTagCompound d) {
        NTRecipes.Etching r = NTRecipes.findEtching(it.getItem());
        if (r == null) return;
        int t = d.getInteger("nautec_t") + 5;
        w.spawnParticle(EnumParticleTypes.FLAME, it.posX, it.posY + .2, it.posZ, 2, .1, .1, .1, 0.01);
        if (t < r.duration) {
            d.setInteger("nautec_t", t);
            return;
        }
        ItemStack res = r.result.copy();
        res.setCount(it.getItem().getCount() * Math.max(1, r.result.getCount()));
        if (it.getItem().getItem() == net.minecraft.item.Item.getItemFromBlock(NTContent.RUSTY_CRATE) && it.getItem().hasTagCompound()) res.setTagCompound(it.getItem().getTagCompound().copy());
        it.setDead();
        if (w.rand.nextInt(3) == 2) w.setBlockToAir(new BlockPos(it));
        w.spawnEntity(new EntityItem(w, it.posX, it.posY, it.posZ, res));
    }

    private static void infuse(WorldServer w, EntityItem it, NBTTagCompound d, BlockPos pos) {
        ItemStack s = it.getItem();
        if (!(s.getItem() instanceof PowerItems.IPowerItem) || PowerItems.infused(s)) return;
        int t = d.getInteger("nautec_t") + 5;
        if (t % 10 == 0) w.spawnParticle(EnumParticleTypes.SPELL_MOB, it.posX, it.posY + .3, it.posZ, 0, 0.2, 0.9, 0.4, 1D);
        if (t % 50 == 0) w.playSound(null, pos, SoundEvents.BLOCK_BREWING_STAND_BREW, SoundCategory.BLOCKS, 1, 1);
        if (t < 150) {
            d.setInteger("nautec_t", t);
            return;
        }
        ItemStack n = s.copy();
        PowerItems.setFlag(n, "infused", true);
        it.setItem(n);
        d.removeTag("nautec_t");
        BlockPos src = FluidRegistry.lookupFluidForBlock(w.getBlockState(pos).getBlock()) == NTContent.EAS ? pos : pos.down();
        w.setBlockToAir(src);
        w.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, it.posX, it.posY + .3, it.posZ, 20, .3, .3, .3, 0D);
        w.playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 1, 1);
    }

    // ---------------------------------------------------------------- upstream BottleItemMixin / BucketItemMixin (as events, no mixins)
    /** Air bottles: 1.12 has no bubble columns, so water with soul sand or magma at the bottom of its column counts as one. */
    @SubscribeEvent
    public static void bottle(PlayerInteractEvent.RightClickItem e) {
        if (!NTConfig.collectAirWithBottle || e.getItemStack().getItem() != net.minecraft.init.Items.GLASS_BOTTLE) return;
        EntityPlayer p = e.getEntityPlayer();
        World w = e.getWorld();
        net.minecraft.util.math.RayTraceResult r = w.rayTraceBlocks(p.getPositionEyes(1), p.getPositionEyes(1).add(p.getLookVec().scale(5)), true);
        if (r == null || r.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) return;
        BlockPos q = r.getBlockPos();
        if (w.getBlockState(q).getMaterial() != net.minecraft.block.material.Material.WATER) return;
        while (q.getY() > 0 && w.getBlockState(q).getMaterial() == net.minecraft.block.material.Material.WATER) q = q.down();
        Block b = w.getBlockState(q).getBlock();
        if (b != Blocks.SOUL_SAND && b != Blocks.MAGMA) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
        w.playSound(p, p.posX, p.posY, p.posZ, SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.NEUTRAL, 1, 1);
        if (w.isRemote) return;
        if (!p.isCreative()) e.getItemStack().shrink(1);
        ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(NTContent.AIR_BOTTLE));
    }

    /** Salt water: an empty bucket used on ocean water gives a Salt Water bucket. */
    @SubscribeEvent
    public static void bucket(net.minecraftforge.event.entity.player.FillBucketEvent e) {
        net.minecraft.util.math.RayTraceResult r = e.getTarget();
        if (!NTConfig.collectSaltWater || r == null || r.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK
                || e.getEmptyBucket().getItem() != net.minecraft.init.Items.BUCKET) return;
        World w = e.getWorld();
        BlockPos q = r.getBlockPos();
        IBlockState s = w.getBlockState(q);
        if (s.getBlock() != Blocks.WATER || s.getValue(net.minecraft.block.BlockLiquid.LEVEL) != 0
                || !net.minecraftforge.common.BiomeDictionary.hasType(w.getBiome(q), net.minecraftforge.common.BiomeDictionary.Type.OCEAN)) return;
        w.setBlockToAir(q);
        e.setFilledBucket(net.minecraftforge.fluids.FluidUtil.getFilledBucket(new net.minecraftforge.fluids.FluidStack(NTContent.SALTWATER, 1000)));
        e.setResult(net.minecraftforge.fml.common.eventhandler.Event.Result.ALLOW);
    }

    // ---------------------------------------------------------------- loot (upstream loot modifiers)
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void loot(LootTableLoadEvent e) {
        ResourceLocation n = e.getName();
        String add = null;
        float chance = NTConfig.mobDropChance;
        if (n.equals(net.minecraft.world.storage.loot.LootTableList.ENTITIES_GUARDIAN)) add = "entities/guardian";
        else if (n.equals(net.minecraft.world.storage.loot.LootTableList.ENTITIES_ELDER_GUARDIAN)) {
            add = "entities/elder_guardian";
            chance = 1;
        } else if (n.equals(net.minecraft.world.storage.loot.LootTableList.ENTITIES_SQUID)) add = "entities/dolphin"; // 1.12 has no dolphin
        else if (n.equals(net.minecraft.world.storage.loot.LootTableList.ENTITIES_ZOMBIE)) {
            add = "entities/drowned"; // 1.12 has no drowned
            chance = chance / 4;
        }
        if (add == null) return;
        e.getTable().addPool(new LootPool(new LootEntry[]{new LootEntryTable(new ResourceLocation(Nautec.MODID, add), 1, 0, new LootCondition[0], "nautec_" + add)},
                new LootCondition[]{new RandomChance(chance)}, new RandomValueRange(1), new RandomValueRange(0), "nautec_" + add));
    }
}
