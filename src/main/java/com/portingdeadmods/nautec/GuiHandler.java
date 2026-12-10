package com.portingdeadmods.nautec;

import com.portingdeadmods.nautec.gui.ContainerNT;
import com.portingdeadmods.nautec.tile.TileBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;

public class GuiHandler implements IGuiHandler {
    @Override
    public Object getServerGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
        TileEntity te = w.getTileEntity(new BlockPos(x, y, z));
        return te instanceof TileBase && ((TileBase) te).getItems() != null ? new ContainerNT(id, p.inventory, (TileBase) te) : null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
        Object c = getServerGuiElement(id, p, w, x, y, z);
        return c == null ? null : new com.portingdeadmods.nautec.client.GuiNT((ContainerNT) c);
    }
}
