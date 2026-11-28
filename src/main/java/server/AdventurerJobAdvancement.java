package server;

import client.Character;
import java.util.List;

public final class AdventurerJobAdvancement {
    private AdventurerJobAdvancement() {}

    public static List<Integer> targets(int source) {
        return switch (source) {
            case 100 -> List.of(110, 120, 130);
            case 200 -> List.of(210, 220, 230);
            case 300 -> List.of(310, 320);
            case 400 -> List.of(410, 420);
            case 500 -> List.of(510, 520);
            default -> AdventurerJobSwitch.branch(source) && source % 10 < 2
                    ? List.of(source + 1) : List.of();
        };
    }

    public static int requiredLevel(int target) {
        return switch (target % 10) {
            case 0 -> 30;
            case 1 -> 70;
            case 2 -> 120;
            default -> throw new IllegalArgumentException("Invalid advancement target: " + target);
        };
    }

    public static String rejection(Character player, int expectedJob, int target) {
        if (player.getJob().getId() != expectedJob || !targets(expectedJob).contains(target)) {
            return "当前职业无法进行这次转职，请重新打开快速转职。";
        }
        int level = requiredLevel(target);
        if (player.getLevel() < level) {
            return "达到 " + level + " 级后才能进行" + (target % 10 + 2) + "转。";
        }
        var map = player.getMap();
        if (!player.isLoggedinWorld() || !player.isAlive() || player.isChangingMaps()
                || map == null || map.getEventInstance() != null
                || player.getEventInstance() != null || player.getTrade() != null
                || player.getShop() != null || player.getPlayerShop() != null
                || player.getMiniGame() != null || player.getHiredMerchant() != null
                || player.getCashShop().isOpened()) {
            return "请在角色存活且完成换图后使用快速转职，并先退出交易、商店或活动。";
        }
        return null;
    }
}
