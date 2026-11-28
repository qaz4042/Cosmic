package server;

import config.YamlConfig;
import server.maps.MapleMap;

/** Shared opt-in policy. No persistence and no changes to ordinary maps. */
public final class TrainingAssist {
    private TrainingAssist() {}

    public static void sendVacuumCount(client.Character player) {
        MapleMap map = player.getMap();
        if (map == null) return;
        int eligible = 0, pinned = 0;
        for (server.life.Monster monster : map.getAllMonsters()) {
            if (monster.getMap() == map && monster.isAlive() && !monster.isBoss() && monster.isMobile()) {
                ++eligible;
                if (monster.isTrainingPositionPinned()) ++pinned;
            }
        }
        player.sendPacket(tools.PacketCreator.serverNotice(5,
                "[TrainingAssist:vac-count:v1] " + map.getId() + " " + pinned + " " + eligible));
    }

    public static boolean isAllowed(MapleMap map) {
        if (map == null) return false;
        String configured = YamlConfig.config.server.TRAINING_ASSIST_MAPS;
        if (configured == null) return false;
        String id = Integer.toString(map.getId());
        for (String token : configured.split(",")) {
            if ("*".equals(token.trim()) || id.equals(token.trim())) return true;
        }
        return false;
    }
}
