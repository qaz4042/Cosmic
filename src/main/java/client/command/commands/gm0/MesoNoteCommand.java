package client.command.commands.gm0;

import client.Client;
import client.command.Command;
import client.inventory.InventoryType;
import server.MesoNotes;

public class MesoNoteCommand extends Command {
    public MesoNoteCommand() {
        setDescription("金币超限自动兑换1亿凭证；@mesonote 查看并领取，mint/redeem 数量手动兑换。");
    }

    @Override
    public void execute(Client client, String[] params) {
        var chr = client.getPlayer();
        if (chr == null) return;
        if (params.length == 1 && "ui".equals(params[0])) {
            if (!chr.isAlive() || chr.isChangingMaps() || chr.getShop() != null || chr.getTrade() != null
                    || chr.getPlayerShop() != null || chr.getHiredMerchant() != null || chr.getMiniGame() != null
                    || chr.getCashShop().isOpened() || client.getCM() != null || client.getQM() != null) {
                chr.dropMessage(5, "请先关闭商店、交易或对话，再打开金币兑换。");
                return;
            }
            client.getAbstractPlayerInteraction().openNpc(9209000, "meso_notes");
            return;
        }
        if (params.length == 0) {
            chr.deliverPendingMesoNotes();
            chr.dropMessage(5, "1亿金币凭证：持有 "
                    + chr.getInventory(InventoryType.ETC).countById(MesoNotes.ITEM_ID)
                    + " 张，待领取 " + chr.getPendingMesoNotes() + " 张，金币 " + chr.getMeso()
                    + "。兑换：@mesonote mint 数量；兑回：@mesonote redeem 数量（1至20，无手续费）。");
            return;
        }
        try {
            if (params.length != 2 || !("mint".equals(params[0]) || "redeem".equals(params[0]))) {
                throw new IllegalArgumentException();
            }
            int count = Integer.parseInt(params[1]);
            chr.dropMessage(5, chr.exchangeMesoNotes("mint".equals(params[0]), count));
        } catch (IllegalArgumentException ex) {
            chr.dropMessage(5, "用法：@mesonote mint 数量 或 @mesonote redeem 数量（1至20）。");
        }
    }
}
