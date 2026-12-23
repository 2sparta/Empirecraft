package ua.empirecraft.registry;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Places;

/**
 * Bandit lairs are secret: no map and no list shows them. A country finds one by walking up to it, helped by what its
 * villagers say after each raid. A found lair can be raided; when it falls for the last time the band is destroyed.
 */
final class Lairs {
    /** "player/lair" to seconds spent near it. */
    private static final Map<String, Integer> NEAR = new HashMap<>();

    private Lairs() {}

    static void clear() {
        NEAR.clear();
    }

    static Application of(UUID band) {
        List<Application> lairs = EmpireRegistry.ledger().settlements(band, "lair");
        return lairs.isEmpty() ? null : lairs.get(0);
    }

    static boolean found(UUID band, UUID country) {
        Raids.Band known = EmpireRegistry.ledger().bands.get(band);
        return known != null && known.foundBy.contains(country);
    }

    /** Every second: who stands near a lair on foot, and bands whose defeats are forgotten. */
    static void watch(MinecraftServer server, long now) {
        Map<String, Integer> near = new HashMap<>();
        Raids.Config config = Raiding.config();
        for (Application lair : EmpireRegistry.ledger().find(a -> a.kind == Application.Kind.SETTLEMENT && "lair".equals(a.settlementType)
                && a.status == Application.Status.ACCEPTED)) {
            Countries.Country band = Countries.byId(lair.holder()).orElse(null);
            if (band == null) continue;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isFallFlying() || p.getAbilities().flying) continue;
                if (!Raiding.inside(p, lair, config.lairFindRadius)) continue;
                Countries.Country country = Countries.of(p.getUUID()).orElse(null);
                if (country == null || Raiding.bandit(country) || country.id().equals(band.id()) || found(band.id(), country.id())) continue;
                String key = p.getUUID() + "/" + lair.id;
                int seconds = NEAR.getOrDefault(key, 0) + 1;
                if (seconds >= config.lairFindSeconds) discover(server, p, country, band);
                else near.put(key, seconds);
            }
        }
        NEAR.clear();
        NEAR.putAll(near);
        for (Raids.Band band : EmpireRegistry.ledger().bands.values()) if (Raids.heal(config, band, now)) EmpireRegistry.dirty();
    }

    static void discover(MinecraftServer server, ServerPlayer finder, Countries.Country country, Countries.Country band) {
        EmpireRegistry.ledger().band(band.id()).foundBy.add(country.id());
        EmpireRegistry.dirty();
        RaidShow.title(finder, "Ви знайшли лігво банди!", "«" + band.name() + "»", ChatFormatting.GOLD, true);
        Raiding.tellCountry(server, country.id(), finder.getGameProfile().getName() + " знаходить лігво банди «" + band.name()
                + "». Запам'ятайте місце: на мапі його не буде. Напасти: /t menu → «Дипломатія» → «Лігва банд».");
        if (Raiding.has(band.id(), Raiding.LOOKOUT))
            Raiding.tellCountry(server, band.id(), "Біля лігва бачили чужих. Чекайте гостей.");
    }

    /** After a band has been in a village its people tell which way it left, better each time. */
    static void rumour(MinecraftServer server, Raid r, Application village) {
        if (!r.band || r.defender == null || !r.came) return;
        Application lair = of(r.attacker);
        if (lair == null || !lair.dimension.equals(village.dimension) || found(r.attacker, r.defender)) return;
        Raids.Band band = EmpireRegistry.ledger().band(r.attacker);
        int n = band.clues.merge(r.defender, 1, Integer::sum);
        String said = "Селяни з «" + r.villageName + "» кажуть: " + Raids.clue(n, lair.x - village.x, lair.z - village.z) + ".";
        band.rumours.put(r.defender, said);
        Raiding.tellCountry(server, r.defender, said);
    }

    /** The attackers have won at the lair: half of the band's fresh loot goes back, and the last time the band is gone. */
    static void fallen(MinecraftServer server, Raid r, Application lair, List<ServerPlayer> attackers, long now) {
        Raids.Config config = Raiding.config();
        Raids.Band band = EmpireRegistry.ledger().band(r.defender);
        Raids.add(r.loot, Raids.lootBack(config, EmpireRegistry.ledger().raids, r.defender, now));
        boolean last = Raids.defeat(config, band, now);
        if (last) Raids.add(r.loot, Raiding.roll(config.lairReward));
        Raiding.give(attackers, r.loot);
        Raiding.tellCountry(server, r.attacker, Raiding.line("Лігво банди «" + r.defenderName + "» взято! Здобич: ", Raiding.text(r.loot), "."));
        if (!last) {
            int left = config.lairDefeats - band.defeats;
            Raiding.tellCountry(server, r.attacker, "Банда ще жива: до повного розгрому лишилось перемог: " + left + ".");
            Raiding.tellCountry(server, r.defender, "Лігво розграбували. Поразок " + band.defeats + " з " + config.lairDefeats + ": наступна знищить лігво. "
                    + "Рейдів не буде " + config.bandRestHours + " год. Поразка забудеться, якщо відбити напад або протриматися " + config.defeatHealDays + " дні.");
            RaidShow.title(server, r.attacker, "Лігво взято!", "До розгрому банди лишилось: " + left, true);
            RaidShow.title(server, r.defender, "Лігво розграбували", "Поразок " + band.defeats + " з " + config.lairDefeats, false);
            return;
        }
        destroy(server, r, lair, band);
    }

    private static void destroy(MinecraftServer server, Raid r, Application lair, Raids.Band band) {
        String why = "лігво розгромила держава «" + r.attackerName + "»";
        for (Application a : EmpireRegistry.ledger().find(a -> a.kind == Application.Kind.BUILDING && a.settlement == lair.id && a.status.live()))
            EmpireRegistry.raze(a, r.attackerName, why);
        EmpireRegistry.raze(lair, r.attackerName, why);
        boolean everything = EmpireRegistry.ledger().settlements(r.defender).isEmpty();
        int freed = Places.release(r.defender, lair.dimension, lair.x, lair.z, Raiding.config().lairLandRadius, everything);
        Raids.forget(band);
        StatsSync.syncAll();
        RaidShow.title(server, r.defender, "Лігво знищено", "Збудуйте нове деінде", true);
        RaidShow.title(server, r.attacker, "Банду розгромлено!", "«" + r.defenderName + "» більше не має лігва", true);
        Raiding.tellCountry(server, r.defender, "Лігво знищено: його будівлі більше нічого не дають, звільнено земель: " + freed
                + ". Банда жива, поки живі її люди: збудуйте нове лігво в іншому місці.");
        String news = "Держава «" + r.attackerName + "» розгромила банду «" + r.defenderName + "»!";
        server.getPlayerList().broadcastSystemMessage(Component.literal("★ " + news).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), false);
        EmpireRegistry.LOG.info("Lair #{} of {} destroyed by {}, {} chunks freed", lair.id, r.defenderName, r.attackerName, freed);
        if (!r.test) {
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("Банда", r.defenderName);
            fields.put("Переможці", r.attackerName);
            Discord.send(server, EmpireRegistry.settings().discordChannel, "Банду розгромлено", news, fields);
        }
    }
}
