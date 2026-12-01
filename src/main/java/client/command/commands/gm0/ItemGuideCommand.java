package client.command.commands.gm0;

import client.Client;
import client.command.Command;

public class ItemGuideCommand extends Command {
    public ItemGuideCommand() {
        setDescription("打开物品图鉴，查看掉落怪物和出现地图。");
    }

    @Override
    public void execute(Client client, String[] params) {
        var player = client.getPlayer();
        if (player == null || !player.isAlive() || player.isChangingMaps()
                || client.getCM() != null || client.getQM() != null
                || player.getTrade() != null || player.getCashShop().isOpened()
                || player.getShop() != null || player.getPlayerShop() != null
                || player.getMiniGame() != null || player.getHiredMerchant() != null) {
            return;
        }
        Integer itemId = null;
        if (params.length == 1) {
            itemId = parseItemId(params[0]);
        } else if (params.length >= 2 && "detail".equalsIgnoreCase(params[0])) {
            itemId = parseItemId(params[1]);
        }
        client.getAbstractPlayerInteraction().openNpc(9209000, "item_guide",
                itemId == null ? null : Integer.toString(itemId));
    }

    private Integer parseItemId(String value) {
        try {
            int itemId = Integer.parseInt(value);
            return itemId > 0 ? itemId : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
