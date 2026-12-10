package com.portingdeadmods.nautec.net;

import com.portingdeadmods.nautec.Nautec;
import com.portingdeadmods.nautec.augment.Augments;
import com.portingdeadmods.nautec.tile.TilesAug;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Upstream payloads: augment sync (S->C), keybind pressed (C->S), augmentation station start (C->S). */
public final class NTNet {
    private NTNet() {
    }

    public static final SimpleNetworkWrapper CH = NetworkRegistry.INSTANCE.newSimpleChannel(Nautec.MODID);

    public static void init() {
        CH.registerMessage(SyncHandler.class, Sync.class, 0, Side.CLIENT);
        CH.registerMessage(KeyHandler.class, Key.class, 1, Side.SERVER);
        CH.registerMessage(StartHandler.class, Start.class, 2, Side.SERVER);
    }

    public static void sendAugments(EntityPlayerMP p, NBTTagCompound root) {
        if (p.connection != null) CH.sendTo(new Sync(root), p);
    }

    public static void sendKey(Augments.Key k) {
        CH.sendToServer(new Key(k.ordinal()));
    }

    public static void sendStart(BlockPos pos, Augments.Slot s) {
        CH.sendToServer(new Start(pos, s.ordinal()));
    }

    public static class Sync implements IMessage {
        NBTTagCompound tag;

        public Sync() {
        }

        Sync(NBTTagCompound t) {
            tag = t;
        }

        @Override
        public void fromBytes(ByteBuf b) {
            tag = ByteBufUtils.readTag(b);
        }

        @Override
        public void toBytes(ByteBuf b) {
            ByteBufUtils.writeTag(b, tag);
        }
    }

    public static class SyncHandler implements IMessageHandler<Sync, IMessage> {
        @Override
        public IMessage onMessage(Sync m, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                Augments.CLIENT.clear();
                Augments.CLIENT_COOLDOWN.clear();
                if (m.tag == null) return;
                for (Augments.Slot s : Augments.Slot.values()) {
                    if (!m.tag.hasKey(s.id())) continue;
                    NBTTagCompound t = m.tag.getCompoundTag(s.id());
                    Augments.Type ty = Augments.Type.byId(t.getString("type"));
                    if (ty == null) continue;
                    Augments.CLIENT.put(s, ty);
                    Augments.CLIENT_COOLDOWN.put(s, t.getInteger("cooldown"));
                }
            });
            return null;
        }
    }

    public static class Key implements IMessage {
        int key;

        public Key() {
        }

        Key(int k) {
            key = k;
        }

        @Override
        public void fromBytes(ByteBuf b) {
            key = b.readByte();
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeByte(key);
        }
    }

    public static class KeyHandler implements IMessageHandler<Key, IMessage> {
        @Override
        public IMessage onMessage(Key m, MessageContext ctx) {
            EntityPlayerMP p = ctx.getServerHandler().player;
            if (m.key >= 0 && m.key < Augments.Key.values().length)
                p.getServerWorld().addScheduledTask(() -> Augments.onKey(p, Augments.Key.values()[m.key]));
            return null;
        }
    }

    public static class Start implements IMessage {
        BlockPos pos;
        int slot;

        public Start() {
        }

        Start(BlockPos p, int s) {
            pos = p;
            slot = s;
        }

        @Override
        public void fromBytes(ByteBuf b) {
            pos = BlockPos.fromLong(b.readLong());
            slot = b.readByte();
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeLong(pos.toLong());
            b.writeByte(slot);
        }
    }

    public static class StartHandler implements IMessageHandler<Start, IMessage> {
        @Override
        public IMessage onMessage(Start m, MessageContext ctx) {
            EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> {
                if (m.slot < 0 || m.slot >= Augments.Slot.values().length || p.getDistanceSq(m.pos) > 64) return;
                TileEntity te = p.world.getTileEntity(m.pos);
                if (!(te instanceof TilesAug.Station)) return;
                String err = ((TilesAug.Station) te).start(p, Augments.Slot.values()[m.slot]);
                if (err != null) p.sendStatusMessage(new TextComponentString("§c" + err), false);
            });
            return null;
        }
    }
}
