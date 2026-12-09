package server.guide;

import org.junit.jupiter.api.Test;
import provider.DataProviderFactory;
import provider.DataTool;
import provider.wz.WZFiles;
import server.ItemInformationProvider;
import tools.DatabaseConnection;
import tools.Pair;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class ItemGuideSearchTest {
    @Test
    void filtersWeaponsAndSkillBooksByTypeJobAndName() throws Exception {
        try (var database = mockStatic(DatabaseConnection.class);
             var connection = mock(Connection.class);
             var statement = mock(PreparedStatement.class);
             var rows = mock(ResultSet.class)) {
            database.when(DatabaseConnection::getConnection).thenReturn(connection);
            when(connection.prepareStatement("SELECT cardid, mobid FROM monstercarddata")).thenReturn(statement);
            when(statement.executeQuery()).thenReturn(rows);
            var books = List.of(2280010, 2290084, 2290085);
            var consume = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Consume.img");
            try (var provider = mockStatic(ItemInformationProvider.class)) {
                var items = mock(ItemInformationProvider.class);
                provider.when(ItemInformationProvider::getInstance).thenReturn(items);
                var catalog = new ArrayList<Pair<Integer, String>>();
                for (int id : List.of(2000000, 2280002, 2280006, 2280010, 2290060, 2290061, 2290084, 2290085)) {
                    catalog.add(new Pair<>(id, DataTool.getString(id + "/name", consume)));
                }
                catalog.add(new Pair<>(1302000, "Sword"));
                catalog.add(new Pair<>(1432000, "Spear"));
                catalog.add(new Pair<>(1442000, "Pole Arm"));
                when(items.getAllItems()).thenReturn(catalog);

                for (String query : List.of("三", "三飞", "三連環", "Triple Throw")) {
                    assertEquals(books, ItemGuide.search(2, 23, query), query);
                    assertTrue(ItemGuide.search(2, 22, query).isEmpty(), query);
                }
                for (String query : List.of("暴风箭雨", "Hurricane")) {
                    assertEquals(List.of(2290060, 2290061), ItemGuide.search(2, 23, query), query);
                }
                assertEquals(List.of(2000000), ItemGuide.search(2, 21, "红色药水"));
                assertEquals(List.of(2280010), ItemGuide.search(2, 23, "2280010"));
                assertEquals(books, ItemGuide.search(2, 23, 412, "三"));
                assertEquals(books, ItemGuide.search(2, 23, 400, "三"));
                assertTrue(ItemGuide.search(2, 23, 422, "三").isEmpty());
                assertTrue(ItemGuide.search(2, 23, 412, "").containsAll(List.of(2280002, 2280006)));
                assertTrue(ItemGuide.search(2, 23, 422, "").contains(2280006));
                assertEquals(List.of(2280002), ItemGuide.search(2, 23, -1, ""));
                assertEquals(List.of(1302000), ItemGuide.search(1, 11, 130, ""));
                assertEquals(List.of(1432000), ItemGuide.search(1, 11, 143, "spear"));
                assertEquals(List.of(1442000), ItemGuide.search(1, 11, 144, ""));
                assertEquals("技能书", ItemGuide.bookLabel(2280010));
                assertEquals("精通手册 20", ItemGuide.bookLabel(2290084));
                assertEquals("精通手册 30", ItemGuide.bookLabel(2290085));
            }
        }
    }
}
