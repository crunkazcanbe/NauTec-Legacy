package com.portingdeadmods.nautec;

import com.portingdeadmods.nautec.entity.EntityNTTrident;
import com.portingdeadmods.nautec.net.NTNet;
import com.portingdeadmods.nautec.recipe.NTRecipes;
import com.portingdeadmods.nautec.world.NTWorldGen;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.registries.IForgeRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Nautec.MODID, name = "NauTec Legacy", version = "0.1.0", dependencies = "required-after:forge@[14.23.5.2847,);after:baubles;after:patchouli;after:jei")
@Mod.EventBusSubscriber(modid = Nautec.MODID)
public class Nautec {
    public static final String MODID = "nautec";
    public static final Logger LOGGER = LogManager.getLogger("NauTec");
    public static final int GUI_MIXER = 0, GUI_FISHING = 1, GUI_INCUBATOR = 2, GUI_MUTATOR = 3, GUI_ANALYZER = 4, GUI_CRATE = 5,
            GUI_EXTENSION = 6, GUI_BIOREACTOR = 7;

    static {
        FluidRegistry.enableUniversalBucket();
    }

    @Mod.Instance(MODID)
    public static Nautec instance;

    @SidedProxy(clientSide = "com.portingdeadmods.nautec.client.ClientProxy", serverSide = "com.portingdeadmods.nautec.CommonProxy")
    public static CommonProxy proxy;

    public static final CreativeTabs TAB = new CreativeTabs(MODID) {
        @Override
        public ItemStack getTabIconItem() {
            return new ItemStack(NTContent.AQUARINE_STEEL_INGOT);
        }
    };

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NTContent.initFluids();
        NTContent.registerTiles();
        NTNet.init();
        MinecraftForge.EVENT_BUS.register(NTEvents.class);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        NetworkRegistry.INSTANCE.registerGuiHandler(this, new GuiHandler());
        NTRecipes.load();
        GameRegistry.registerWorldGenerator(new NTWorldGen(), 5);
        proxy.init();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) {
        e.registerServerCommand(new NTCommand());
    }

    @SubscribeEvent
    public static void blocks(RegistryEvent.Register<Block> e) {
        NTContent.initBlocks();
        for (Block b : NTContent.BLOCKS) e.getRegistry().register(b);
    }

    @SubscribeEvent
    public static void items(RegistryEvent.Register<Item> e) {
        NTContent.initItems();
        IForgeRegistry<Item> r = e.getRegistry();
        for (Item i : NTContent.ITEMS) r.register(i);
    }

    @SubscribeEvent
    public static void entities(RegistryEvent.Register<net.minecraftforge.fml.common.registry.EntityEntry> e) {
        e.getRegistry().register(EntityEntryBuilder.create().entity(EntityNTTrident.class).id(new ResourceLocation(MODID, "trident"), 0)
                .name(MODID + ".trident").tracker(64, 20, true).build());
    }

    /** Opens the Patchouli port of upstream's Modonomicon guide. */
    public static void openGuide(EntityPlayerMP p) {
        if (Loader.isModLoaded("patchouli")) vazkii.patchouli.api.PatchouliAPI.instance.openBookGUI(p, new ResourceLocation(MODID, "nautec_guide"));
    }
}
