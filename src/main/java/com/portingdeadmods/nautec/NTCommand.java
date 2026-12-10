package com.portingdeadmods.nautec;

import com.portingdeadmods.nautec.augment.Augments;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Upstream /nautec augment set|remove|list (op only). */
public class NTCommand extends CommandBase {
    @Override
    public String getName() {
        return "nautec";
    }

    @Override
    public String getUsage(ICommandSender s) {
        return "/nautec augment <set <slot> <augment>|remove <slot>|clear|list> [player]";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] a) throws CommandException {
        if (a.length < 2 || !a[0].equals("augment")) throw new WrongUsageException(getUsage(sender));
        switch (a[1]) {
            case "set": {
                if (a.length < 4) throw new WrongUsageException(getUsage(sender));
                EntityPlayerMP p = a.length > 4 ? getPlayer(server, sender, a[4]) : getCommandSenderAsPlayer(sender);
                Augments.Slot s = Augments.Slot.byId(a[2]);
                Augments.Type t = Augments.Type.byId(a[3]);
                if (s == null || t == null) throw new CommandException("Unknown slot or augment");
                if (!Augments.set(p, s, t)) throw new CommandException(Augments.name(t) + " does not fit " + a[2]);
                notifyCommandListener(sender, this, "Set " + a[2] + " = " + a[3] + " for " + p.getName());
                break;
            }
            case "remove": {
                if (a.length < 3) throw new WrongUsageException(getUsage(sender));
                EntityPlayerMP p = a.length > 3 ? getPlayer(server, sender, a[3]) : getCommandSenderAsPlayer(sender);
                Augments.Slot s = Augments.Slot.byId(a[2]);
                if (s == null) throw new CommandException("Unknown slot");
                Augments.remove(p, s);
                break;
            }
            case "clear":
                Augments.clear(a.length > 2 ? getPlayer(server, sender, a[2]) : getCommandSenderAsPlayer(sender));
                break;
            case "list": {
                EntityPlayerMP p = a.length > 2 ? getPlayer(server, sender, a[2]) : getCommandSenderAsPlayer(sender);
                Map<Augments.Slot, Augments.Type> m = Augments.get(p);
                sender.sendMessage(new TextComponentString(m.isEmpty() ? "No augments" : m.toString().toLowerCase()));
                break;
            }
            default:
                throw new WrongUsageException(getUsage(sender));
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] a, @Nullable BlockPos pos) {
        if (a.length == 1) return getListOfStringsMatchingLastWord(a, "augment");
        if (a.length == 2) return getListOfStringsMatchingLastWord(a, "set", "remove", "clear", "list");
        List<String> l = new ArrayList<>();
        if (a.length == 3 && (a[1].equals("set") || a[1].equals("remove"))) for (Augments.Slot s : Augments.Slot.values()) l.add(s.id());
        else if (a.length == 4 && a[1].equals("set")) for (Augments.Type t : Augments.Type.values()) l.add(t.id());
        else return a.length >= 3 ? getListOfStringsMatchingLastWord(a, server.getOnlinePlayerNames()) : Collections.emptyList();
        return getListOfStringsMatchingLastWord(a, l);
    }
}
