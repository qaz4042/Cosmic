package server;

import constants.skills.Hunter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import provider.Data;
import provider.wz.XMLDomMapleData;

import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatEffectTest {
    @TempDir
    Path tempDir;

    @Test
    void arrowBombUsesXAsDamagePercentWhenDamageIsMissing() throws Exception {
        StatEffect effect = loadEffect("""
                <imgdir name="1">
                    <int name="x" value="72"/>
                    <int name="mpCon" value="14"/>
                    <int name="mobCount" value="6"/>
                    <int name="bulletCount" value="1"/>
                </imgdir>
                """);

        assertEquals(72, effect.getDamagePercent());
    }

    @Test
    void explicitDamageStillWinsOverX() throws Exception {
        StatEffect effect = loadEffect("""
                <imgdir name="1">
                    <int name="x" value="72"/>
                    <int name="damage" value="130"/>
                </imgdir>
                """);

        assertEquals(130, effect.getDamagePercent());
    }

    private StatEffect loadEffect(String xml) throws Exception {
        Path sourceFile = tempDir.resolve("skill.img.xml");
        Files.writeString(sourceFile, xml);
        try (FileInputStream input = new FileInputStream(sourceFile.toFile())) {
            Data source = new XMLDomMapleData(input, tempDir);
            return StatEffect.loadSkillEffectFromData(source, Hunter.ARROW_BOMB, false);
        }
    }
}
