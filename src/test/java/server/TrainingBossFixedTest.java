package server;

import client.Character;
import config.YamlConfig;
import org.junit.jupiter.api.Test;
import server.life.Monster;
import server.maps.MapleMap;
import java.awt.Point;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrainingBossFixedTest {
    @Test void pinsExistingAndLaterBossesInPlaceAndReleasesOnStop() {
        String previous = YamlConfig.config.server.TRAINING_ASSIST_MAPS;
        YamlConfig.config.server.TRAINING_ASSIST_MAPS = "*";
        try {
            Character p = mock(Character.class);
            MapleMap map = mock(MapleMap.class);
            when(p.getPosition()).thenReturn(new Point(9, 9));
            when(p.getMap()).thenReturn(map);
            when(p.isAlive()).thenReturn(true);
            when(p.isLoggedin()).thenReturn(true);
            Monster boss = monster(map, true, new Point(123, -45), 7);
            Monster later = monster(map, true, new Point(-100, 20), 0);
            Monster ordinary = monster(map, false, new Point(0, 0), 8);
            when(map.getAllMonsters()).thenReturn(List.of(boss, ordinary));
            TrainingVacuum session = new TrainingVacuum(p, map, true);
            assertTrue(session.isActive());
            session.run();
            verify(boss).pinTrainingPosition(new Point(123, -45), 7);
            verify(ordinary, never()).pinTrainingPosition(any(), anyInt());
            when(boss.isTrainingPositionPinned()).thenReturn(true);
            when(map.getAllMonsters()).thenReturn(List.of(boss, ordinary, later));
            session.run();
            verify(boss, times(1)).pinTrainingPosition(any(), anyInt());
            verify(later).pinTrainingPosition(new Point(-100, 20), 0);
            session.stop();
            assertFalse(session.isActive());
            verify(boss).releaseTrainingPosition();
            verify(later).releaseTrainingPosition();
            verify(map).releaseTrainingVacuum(session, true);
        } finally { YamlConfig.config.server.TRAINING_ASSIST_MAPS = previous; }
    }

    @Test void deathLogoutWarpAndDisallowedMapStopTheSession() {
        String previous = YamlConfig.config.server.TRAINING_ASSIST_MAPS;
        try {
            for (int reason = 0; reason < 5; ++reason) {
                YamlConfig.config.server.TRAINING_ASSIST_MAPS = reason == 4 ? "" : "*";
                Character p = mock(Character.class);
                MapleMap map = mock(MapleMap.class);
                when(p.getPosition()).thenReturn(new Point());
                when(p.getMap()).thenReturn(reason == 3 ? mock(MapleMap.class) : map);
                when(p.isAlive()).thenReturn(reason != 0);
                when(p.isLoggedin()).thenReturn(reason != 1);
                when(p.isChangingMaps()).thenReturn(reason == 2);
                TrainingVacuum session = new TrainingVacuum(p, map, true);
                session.run();
                assertFalse(session.isActive());
                verify(map).releaseTrainingVacuum(session, true);
                verify(map, never()).getAllMonsters();
            }
        } finally { YamlConfig.config.server.TRAINING_ASSIST_MAPS = previous; }
    }

    private Monster monster(MapleMap map, boolean boss, Point point, int fh) {
        Monster m = mock(Monster.class);
        when(m.getMap()).thenReturn(map);
        when(m.isAlive()).thenReturn(true);
        when(m.isBoss()).thenReturn(boss);
        when(m.getPosition()).thenReturn(point);
        when(m.getFh()).thenReturn(fh);
        return m;
    }
}
