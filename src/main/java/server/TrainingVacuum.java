package server;

import client.Character;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import server.life.Monster;
import server.maps.Foothold;
import server.maps.MapleMap;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;

/** Full-map, online-only pulling. Ordinary pulls and in-place boss pins have separate map owners. */
public final class TrainingVacuum implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(TrainingVacuum.class);
    private final boolean bosses;
    private final Character player;
    private final MapleMap map;
    private final Point origin;
    private final Point target;
    private final int foothold;
    private final Object pinLock = new Object();
    private final Set<Monster> pinned = ConcurrentHashMap.newKeySet();
    private volatile boolean active;
    private volatile ScheduledFuture<?> task;

    public TrainingVacuum(Character player, MapleMap map) {
        this(player, map, false);
    }

    public TrainingVacuum(Character player, MapleMap map, boolean bosses) {
        this.bosses = bosses;
        this.player = player;
        this.map = map;
        this.origin = new Point(player.getPosition());
        Point grounded = bosses ? null : map.getTrainingPullPosition(new Point(origin));
        Foothold floor = grounded == null ? null
                : map.getFootholds().findBelow(new Point(grounded.x, grounded.y - 1));
        this.target = grounded == null ? null : new Point(grounded);
        this.foothold = floor == null ? 0 : floor.getId();
        this.active = bosses || (target != null && floor != null && !floor.isWall());
    }

    public void start() {
        task = TimerManager.getInstance().register(this, 1000, 1000);
    }

    public boolean isActive() { return active; }

    public void stop() {
        if (!active && task == null && pinned.isEmpty()) {
            map.releaseTrainingVacuum(this, bosses);
            return;
        }
        active = false;
        if (task != null) task.cancel(false);
        synchronized (pinLock) {
            for (Monster monster : pinned) {
                try {
                    monster.releaseTrainingPosition();
                } catch (RuntimeException ex) {
                    log.warn("Could not resume monster {} after training vacuum", monster.getObjectId(), ex);
                }
            }
            pinned.clear();
        }
        map.releaseTrainingVacuum(this, bosses);
    }

    @Override
    public void run() {
        if (!active) return;
        if (!player.isAlive() || !player.isLoggedin() || player.isChangingMaps()
                || player.getMap() != map || !TrainingAssist.isAllowed(map)) {
            stop();
            return;
        }
        try {
            for (Monster monster : new ArrayList<>(pinned)) {
                if (!monster.isAlive() || monster.getMap() != map) {
                    pinned.remove(monster);
                    monster.releaseTrainingPosition();
                }
            }

            // No distance filter or population cap: every eligible monster in
            // this map instance is pinned, including later spawns. Bosses stay in place.
            List<Monster> candidates = map.getAllMonsters().stream()
                    .filter(m -> m.getMap() == map && m.isAlive() && (bosses ? m.isBoss() : !m.isBoss() && m.isMobile()))
                    .filter(m -> !m.isTrainingPositionPinned())
                    .toList();
            for (Monster monster : candidates) {
                if (!active || player.getMap() != map || !player.isAlive() || !player.isLoggedin()) break;
                if (!monster.isAlive() || monster.getMap() != map) continue;
                synchronized (pinLock) {
                    if (!active) break;
                    pinned.add(monster);
                    monster.pinTrainingPosition(bosses ? new Point(monster.getPosition()) : target,
                            bosses ? monster.getFh() : foothold);
                }
            }
            TrainingAssist.sendVacuumCount(player);
        } catch (RuntimeException ex) {
            stop();
            log.warn("Stopped training vacuum for character {}", player.getId(), ex);
            player.yellowMessage("Training vacuum stopped: map/monster update failed.");
        }
    }
}
