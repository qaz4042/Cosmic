/*
This file is part of the OdinMS Maple Story Server
Copyright (C) 2008 Patrick Huy <patrick.huy@frz.cc>
Matthias Butz <matze@odinms.de>
Jan Christian Meyer <vimes@odinms.de>

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU Affero General Public License as
published by the Free Software Foundation version 3 as published by
the Free Software Foundation. You may not use, modify or distribute
this program under any other version of the GNU Affero General Public
License.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU Affero General Public License for more details.

You should have received a copy of the GNU Affero General Public License
along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.server.channel.handlers;

import client.Character;
import client.Client;
import client.Skill;
import client.SkillFactory;
import client.autoban.AutobanFactory;
import client.inventory.InventoryType;
import client.inventory.Item;
import client.inventory.WeaponType;
import client.status.MonsterStatusEffect;
import constants.skills.Bowmaster;
import constants.skills.Outlaw;
import net.packet.InPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import server.ItemInformationProvider;
import server.StatEffect;
import server.life.Element;
import server.life.Monster;
import server.life.MonsterInformationProvider;
import server.maps.Summon;
import tools.PacketCreator;
import tools.Randomizer;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SummonDamageHandler extends AbstractDealDamageHandler {
    private static final Logger log = LoggerFactory.getLogger(SummonDamageHandler.class);

    public record SummonAttackTarget(int monsterOid, int damage, short delay) {}

    @Override
    public void handlePacket(InPacket p, Client c) {
        int oid = p.readInt();
        Character player = c.getPlayer();
        if (!player.isAlive()) {
            return;
        }
        Summon summon = null;
        for (Summon sum : player.getSummonsValues()) {
            if (sum.getObjectId() == oid) {
                summon = sum;
            }
        }
        if (summon == null) {
            return;
        }
        Skill summonSkill = SkillFactory.getSkill(summon.getSkill());
        StatEffect summonEffect = summonSkill.getEffect(summon.getSkillLevel());
        boolean phoenix = summon.getSkill() == Bowmaster.PHOENIX;
        boolean archerBird = summon.isArcherBird();
        p.skip(4);
        List<SummonAttackTarget> targets = new ArrayList<>();
        byte direction = p.readByte();
        int numAttacked = p.readByte();
        if (archerBird && (numAttacked < 1 || numAttacked > (phoenix ? 4 : 1))) {
            return;
        }
        p.skip(8); // I failed lol (mob x,y and summon x,y), Thanks Gerald
        for (int x = 0; x < numAttacked; x++) {
            int monsterOid = p.readInt(); // attacked oid
            p.skip(8);
            Point curPos = p.readPos();
            Point nextPos = p.readPos();
            short delay = p.readShort();
            int damage = p.readInt();
            targets.add(new SummonAttackTarget(monsterOid, damage, delay));
        }
        if (!archerBird) {
            player.getMap().broadcastMessage(player, PacketCreator.summonAttack(player.getId(), summon.getObjectId(),
                    direction, targets), summon.getPosition());
        }
        if (player.getMap().isOwnershipRestricted(player)) {
            return;
        }

        if (archerBird) {
            // Clients that read the spawn marker request an authoritative damage reply.
            boolean replyToOwner = targets.stream().allMatch(target -> target.damage() == 0);
            Set<Integer> seen = new HashSet<>();
            List<SummonAttackTarget> resolved = new ArrayList<>(targets.size());
            for (SummonAttackTarget target : targets) {
                Monster mob = player.getMap().getMonsterByOid(target.monsterOid());
                if (mob == null || !mob.isAlive() || !seen.add(target.monsterOid())) {
                    continue;
                }
                double elemental = phoenix ? switch (mob.getElementalEffectiveness(Element.FIRE)) {
                    case IMMUNE -> 0.0;
                    case STRONG -> 0.5;
                    case WEAK -> 1.5;
                    default -> 1.0;
                } : 1.0;
                int damage = rollBirdDamage(player.getTotalDex(), player.getTotalStr(), summonEffect.getWatk(),
                        Randomizer.nextDouble(), elemental);
                resolved.add(new SummonAttackTarget(target.monsterOid(), damage, target.delay()));
            }
            if (resolved.isEmpty() || !summon.tryBirdAttack(System.nanoTime())) {
                return;
            }
            targets = resolved;
            var attack = PacketCreator.summonAttack(player.getId(), summon.getObjectId(), direction, targets);
            player.getMap().broadcastMessage(player, attack, summon.getPosition());
            if (replyToOwner) {
                player.sendPacket(attack);
            }
        }

        boolean magic = summonEffect.getWatk() == 0;
        int maxDmg = archerBird ? Integer.MAX_VALUE : calcMaxDamage(summonEffect, player, magic);
        for (SummonAttackTarget target : targets) {
            int damage = target.damage();
            Monster mob = player.getMap().getMonsterByOid(target.monsterOid());
            if (mob == null || (archerBird && damage == 0)) {
                continue;
            }

            if (damage > maxDmg) {
                AutobanFactory.DAMAGE_HACK.alert(c.getPlayer(), "Possible packet editing summon damage exploit.");
                final String mobName = MonsterInformationProvider.getInstance().getMobNameFromId(mob.getId());
                log.info("Possible exploit - chr {} used a summon of skillId {} to attack {} with damage {} (max: {})",
                        c.getPlayer().getName(), summon.getSkill(), mobName, damage, maxDmg);
                damage = maxDmg;
            }

            if (damage > 0 && summonEffect.getMonsterStati().size() > 0) {
                if (summonEffect.makeChanceResult()) {
                    mob.applyStatus(player, new MonsterStatusEffect(summonEffect.getMonsterStati(), summonSkill, null, false), summonEffect.isPoison(), 4000);
                }
            }
            player.getMap().damageMonster(player, mob, damage, target.delay());

        }

        if (summon.getSkill() == Outlaw.GAVIOTA) {  // thanks Periwinks for noticing Gaviota not cancelling after grenade toss
            player.cancelEffect(summonEffect, false, -1);
        }
    }

    static int rollBirdDamage(int dex, int str, int attack, double roll, double elemental) {
        double dexMultiplier = 2.5 * (0.7 + roll * 0.3);
        return (int) ((dex * dexMultiplier + str) * attack / 100.0 * elemental);
    }

    private static int calcMaxDamage(StatEffect summonEffect, Character player, boolean magic) {
        double maxDamage;

        if (magic) {
            int matk = Math.max(player.getTotalMagic(), 14);
            maxDamage = player.calculateMaxBaseMagicDamage(matk) * (0.05 * summonEffect.getMatk());
        } else {
            int watk = Math.max(player.getTotalWatk(), 14);
            Item weapon_item = player.getInventory(InventoryType.EQUIPPED).getItem((short) -11);

            int maxBaseDmg;  // thanks Conrad, Atoot for detecting some summons legitimately hitting over the calculated limit
            if (weapon_item != null) {
                maxBaseDmg = player.calculateMaxBaseDamage(watk, ItemInformationProvider.getInstance().getWeaponType(weapon_item.getItemId()));
            } else {
                maxBaseDmg = player.calculateMaxBaseDamage(watk, WeaponType.SWORD1H);
            }

            float summonDmgMod = (maxBaseDmg >= 438) ? 0.054f : 0.077f;
            maxDamage = maxBaseDmg * (summonDmgMod * summonEffect.getWatk());
        }

        return (int) maxDamage;
    }
}
