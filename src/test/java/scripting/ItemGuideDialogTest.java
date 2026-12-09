package scripting;

import client.Client;
import org.junit.jupiter.api.Test;
import scripting.npc.NPCConversationManager;
import server.guide.ItemGuide;

import javax.script.Invocable;
import java.util.List;
import java.util.Map;

import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ItemGuideDialogTest {
    @Test
    void rendersMapsOnDropRowsAndOpensTheSelectedMonster() throws Exception {
        var cm = mock(NPCConversationManager.class);
        var client = mock(Client.class);
        when(cm.getClient()).thenReturn(client);
        when(cm.getScriptArgument()).thenReturn("2290060");
        var engine = new AbstractScriptManager() {}.getInvocableScriptEngine("npc/item_guide.js");
        engine.put("cm", cm);
        var script = (Invocable) engine;

        try (var guide = mockStatic(ItemGuide.class)) {
            guide.when(() -> ItemGuide.drops(2290060)).thenReturn(List.of(
                    new ItemGuide.Drop(8190002, "Nest Golem", false),
                    new ItemGuide.Drop(8190005, "Nest Golem", true)));
            guide.when(() -> ItemGuide.locationIds(aryEq(new int[]{8190002, 8190005}), eq(0)))
                    .thenReturn(Map.of(8190002, List.of(240040500, 240040510, 240040520), 8190005, List.of()));
            guide.when(() -> ItemGuide.locations(8190002, 0)).thenReturn(List.of(
                    new ItemGuide.Location(240040500, "Leafre", "Dragon Nest")));

            script.invokeFunction("start");
            verify(cm).sendSimple(argThat(text -> text.contains("#L0##o8190002# · #m240040500#、#m240040510#（另有 1 张）#l")
                    && text.contains("#L1##o8190005#（任务掉落） · 无已知固定刷怪点#l")));
            script.invokeFunction("action", 1, 4, 0);
            verify(cm).sendSimple(argThat(text -> text.contains("#M240040500##m240040500# [240040500]")
                    && text.contains("返回掉落怪物")));
            script.invokeFunction("action", 1, 4, 0);
            verify(cm, times(2)).sendSimple(contains("另有 1 张"));
        }
    }
}
