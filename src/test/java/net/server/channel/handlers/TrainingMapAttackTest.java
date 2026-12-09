package net.server.channel.handlers;

import client.Character;
import client.Job;
import client.inventory.Inventory;
import client.inventory.InventoryType;
import client.inventory.Item;
import io.netty.buffer.Unpooled;
import net.packet.ByteBufInPacket;
import org.junit.jupiter.api.Test;
import server.life.Monster;
import server.life.MonsterStats;
import server.maps.MapleMap;

import java.awt.Point;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TrainingMapAttackTest {
    private final CloseRangeDamageHandler handler = new CloseRangeDamageHandler();
    private final Character player = mock(Character.class);
    private final MapleMap map = mock(MapleMap.class);

    private void enable() {
        when(player.getMap()).thenReturn(map);
        when(player.getJob()).thenReturn(Job.BEGINNER);
        when(player.getPosition()).thenReturn(new Point(0, 0));
        when(player.getTrainingAutoSkill()).thenReturn(0);
        when(player.isTrainingMapAttackEnabled()).thenReturn(true);
        when(player.admitTrainingMapAttack()).thenReturn(true);
        when(player.calculateMaxBaseDamage(0)).thenReturn(1000);
        Inventory equipment = mock(Inventory.class);
        when(player.getInventory(InventoryType.EQUIPPED)).thenReturn(equipment);
        when(equipment.getItem((short) -11)).thenReturn(mock(Item.class));
    }

    private Monster monster(int oid, int x, boolean boss, boolean alive) {
        Monster monster = mock(Monster.class);
        when(monster.getObjectId()).thenReturn(oid);
        when(monster.getMap()).thenReturn(map);
        when(monster.getPosition()).thenReturn(new Point(x, 0));
        when(monster.isBoss()).thenReturn(boss);
        when(monster.isAlive()).thenReturn(alive);
        when(monster.getStats()).thenReturn(mock(MonsterStats.class));
        return monster;
    }

    private AbstractDealDamageHandler.AttackInfo parse(boolean marked, int counts) {
        var bytes = Unpooled.buffer();
        try {
            bytes.writeByte(0).writeByte(counts).writeIntLE(0);
            bytes.writeIntLE(marked ? 0x4D41504C : 0).writeIntLE(marked ? 0x4154544B : 0);
            bytes.writeZero(9);
            return handler.parseDamage(new ByteBufInPacket(bytes), player, false, false);
        } finally {
            bytes.release();
        }
    }

    @Test
    void normalAttackSelectsOneNearestLivingOrdinaryMonsterAcrossTheMap() {
        enable();
        var monsters = List.of(
                monster(10, 20, true, true), monster(11, 30, false, false),
                monster(12, 3000, false, true), monster(13, 2000, false, true));
        when(map.getAllMonsters()).thenReturn(monsters);

        var attack = parse(true, 0x03);
        assertNotNull(attack);
        assertEquals(0x11, attack.numAttackedAndDamage);
        assertEquals(List.of(13), List.copyOf(attack.targets.keySet()));
        assertTrue(attack.targets.get(13).damageLines().getFirst() > 0);
    }

    @Test
    void markedPacketsRequireTheOptionAndCannotSupplyTargetIds() {
        enable();
        assertNull(parse(true, 0x11));
        when(player.isTrainingMapAttackEnabled()).thenReturn(false);
        assertNull(parse(true, 0x01));
        assertNotNull(parse(false, 0x01));
        verify(map, never()).getAllMonsters();
    }
}
