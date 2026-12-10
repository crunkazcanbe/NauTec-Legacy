package com.portingdeadmods.nautec.client;

import com.portingdeadmods.nautec.CommonProxy;
import com.portingdeadmods.nautec.NTContent;
import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.augment.Augments;
import com.portingdeadmods.nautec.entity.EntityNTTrident;
import com.portingdeadmods.nautec.item.Items;
import com.portingdeadmods.nautec.net.NTNet;
import com.portingdeadmods.nautec.tile.TileLaser;
import com.portingdeadmods.nautec.tile.Tiles;
import com.portingdeadmods.nautec.tile.TilesAug;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.client.renderer.entity.RenderArrow;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

public class ClientProxy extends CommonProxy {
    public static final KeyBinding[] KEYS = new KeyBinding[Augments.Key.values().length];
    private static Models.DivingHelmet helmet;

    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(this);
        RenderingRegistry.registerEntityRenderingHandler(EntityNTTrident.class, m -> new RenderArrow<EntityNTTrident>(m) {
            @Override
            protected ResourceLocation getEntityTexture(EntityNTTrident e) {
                return new ResourceLocation("textures/entity/projectiles/arrow.png");
            }
        });
    }

    @Override
    public void init() {
        String[] names = {"Open the Augmentation Screen", "Throw Trident", "Leap", "Throw Potion", "Throw Spreading Trident", "Activate Guardian Eye Augment Laser"};
        int[] keys = {Keyboard.KEY_N, Keyboard.KEY_Y, Keyboard.KEY_LMENU, Keyboard.KEY_G, Keyboard.KEY_Y, Keyboard.KEY_L};
        for (int i = 0; i < KEYS.length; i++) ClientRegistry.registerKeyBinding(KEYS[i] = new KeyBinding(names[i], keys[i], "NauTec Legacy"));
        Renderers.LaserTESR laser = new Renderers.LaserTESR();
        for (Class<? extends TileLaser> c : new Class[]{Tiles.Catalyst.class, Tiles.Relay.class, Tiles.LongDistanceLaser.class, Tiles.Junction.class,
                Tiles.CrystalPart.class, Tiles.Charger.class, Tiles.CreativePower.class, Tiles.Mixer.class, Tiles.FishingStation.class,
                Tiles.Incubator.class, Tiles.Mutator.class, Tiles.Analyzer.class, Tiles.Part.class, Tiles.Drain.class, Tiles.EnergyConverter.class,
                TilesAug.Extension.class, TilesAug.BioReactor.class})
            bind(c, laser);
        ClientRegistry.bindTileEntitySpecialRenderer(Tiles.Crystal.class, new Renderers.CrystalTESR());
        ClientRegistry.bindTileEntitySpecialRenderer(Tiles.DecoCrystal.class, new Renderers.CrystalTESR());
        ClientRegistry.bindTileEntitySpecialRenderer(Tiles.Anchor.class, new Renderers.AnchorTESR());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void bind(Class c, net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer r) {
        ClientRegistry.bindTileEntitySpecialRenderer(c, r);
    }

    @Override
    public void openStationScreen(BlockPos pos) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null) mc.displayGuiScreen(new GuiAugments(pos));
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T divingHelmetModel(T def) {
        if (helmet == null) helmet = new Models.DivingHelmet();
        if (def instanceof net.minecraft.client.model.ModelBiped) helmet.setModelAttributes((net.minecraft.client.model.ModelBiped) def);
        return (T) helmet;
    }

    @SubscribeEvent
    public void models(ModelRegistryEvent e) {
        for (Item i : NTContent.ITEMS)
            ModelLoader.setCustomModelResourceLocation(i, 0, new ModelResourceLocation(i.getRegistryName(), "inventory"));
        for (Block b : NTContent.BLOCKS) {
            if (!(b instanceof BlockFluidBase)) continue;
            ModelResourceLocation mrl = new ModelResourceLocation(b.getRegistryName(), "fluid");
            ModelLoader.setCustomStateMapper(b, new StateMapperBase() {
                @Override
                protected ModelResourceLocation getModelResourceLocation(IBlockState s) {
                    return mrl;
                }
            });
        }
    }

    @SubscribeEvent
    public void keys(InputEvent.KeyInputEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.currentScreen != null) return;
        if (KEYS[0].isPressed()) mc.displayGuiScreen(new GuiAugments(null));
        for (int i = 1; i < KEYS.length; i++) {
            Augments.Key k = Augments.Key.values()[i];
            if (KEYS[i].isPressed() && Augments.CLIENT.values().stream().anyMatch(t -> t.key == k)) NTNet.sendKey(k);
        }
    }

    /** Guardian Eye laser is "hold the key" upstream: resend while held (server cooldown limits it). */
    @SubscribeEvent
    public void clientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END && mc.player != null && mc.currentScreen == null
                && KEYS[5].isKeyDown() && mc.player.ticksExisted % 5 == 0 && Augments.CLIENT.containsValue(Augments.Type.GUARDIAN_EYE))
            NTNet.sendKey(Augments.Key.LASER);
    }

    /** Upstream NTClientEvents.onRenderFog: the diving helmet pushes the underwater fog far away. */
    @SubscribeEvent
    public void fog(EntityViewRenderEvent.FogDensity e) {
        Entity en = e.getEntity();
        if (en instanceof EntityPlayer && e.getState().getMaterial() == net.minecraft.block.material.Material.WATER
                && ((EntityPlayer) en).getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == NTContent.DIVING_HELMET) {
            e.setDensity(0.01f);
            e.setCanceled(true);
        }
    }

    /** Upstream PrismMonocleOverlay: wearing the monocle (helmet or Baubles head slot) shows the laser stats of the looked-at block. */
    @SubscribeEvent
    public void monocle(RenderGameOverlayEvent.Text e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer p = mc.player;
        if (p == null || mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) return;
        boolean worn = p.getItemStackFromSlot(EntityEquipmentSlot.HEAD).getItem() == NTContent.PRISM_MONOCLE
                || net.minecraftforge.fml.common.Loader.isModLoaded("baubles") && BaubleCompat.wearing(p, NTContent.PRISM_MONOCLE);
        if (!worn) return;
        net.minecraft.tileentity.TileEntity te = mc.world.getTileEntity(mc.objectMouseOver.getBlockPos());
        if (!(te instanceof TileLaser)) return;
        TileLaser l = (TileLaser) te;
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("\u00a7b" + te.getBlockType().getLocalizedName());
        lines.add("Power: \u00a7a" + Math.max(l.getPower(), l.getPowerToTransfer()) + " AP");
        lines.add(String.format("Purity: \u00a7d%.2f", l.getPurity()));
        if (l.getTank() != null && l.getTank().getFluid() != null)
            lines.add(l.getTank().getFluid().getLocalizedName() + ": " + l.getTank().getFluidAmount() + " mB");
        if (te instanceof Tiles.Catalyst && ((Tiles.Catalyst) te).isActive()) lines.add("Channeling: " + ((Tiles.Catalyst) te).getRemaining() + " ticks left");
        ScaledResolution sr = new ScaledResolution(mc);
        int y = sr.getScaledHeight() / 2 + 10;
        for (String s : lines) {
            mc.fontRenderer.drawStringWithShadow(s, sr.getScaledWidth() / 2 + 10, y, 0xffffff);
            y += 10;
        }
    }

    /** Upstream DivingSuitOverlay: oxygen tank bubbles above the air bar while wearing the chestplate. */
    @SubscribeEvent
    public void overlay(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.AIR) return;
        Minecraft mc = Minecraft.getMinecraft();
        ItemStack chest = mc.player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (chest.getItem() != NTContent.DIVING_CHESTPLATE) return;
        int o = Items.DivingArmor.oxygen(chest);
        ScaledResolution sr = e.getResolution();
        String s = String.format("O₂ %d:%02d", o / 60, o % 60);
        int x = sr.getScaledWidth() / 2 + 91 - mc.fontRenderer.getStringWidth(s), y = sr.getScaledHeight() - 59 - (mc.player.isInsideOfMaterial(net.minecraft.block.material.Material.WATER) ? 10 : 0);
        mc.fontRenderer.drawStringWithShadow(s, x, y, o > 60 ? 0x7fd4ff : 0xff5555);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(Gui.ICONS);
    }
}
