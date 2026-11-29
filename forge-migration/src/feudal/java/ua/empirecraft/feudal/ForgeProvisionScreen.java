package ua.empirecraft.feudal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import ua.empirecraft.townyforge.TownyForge;

import static ua.empirecraft.feudal.Database.number;
import static ua.empirecraft.feudal.Database.string;
import static ua.empirecraft.feudal.Model.require;

final class ForgeProvisionScreen {
    private static final Gson JSON = new Gson();
    private final ForgeFeudal feudal;

    ForgeProvisionScreen(ForgeFeudal feudal) { this.feudal = feudal; }

    private record Slot(int slot, int count, String item, String name, String snapshot, boolean food) {}
    private record View(String page, String mode, String town, int slots, String reserve, long chunks,
                        boolean pending, boolean withdraw, List<Slot> stock, List<Slot> inventory, String notice) {}

    JsonObject reply(ForgeFeudalCommands.User user, String page, String action, JsonObject query) throws SQLException, IOException {
        require(Set.of("provisions", "provision-status", "provision-deposit", "provision-withdraw").contains(page), "Невідома вкладка.");
        require(Set.of("view", "store", "take").contains(action), "Невідома дія.");
        String mode = page.startsWith("provision-") ? page.substring("provision-".length()) : "";
        String city = feudal.hometown(user.actor().id());
        if (city == null) {
            require(action.equals("view"), "Ви більше не належите до міста.");
            return asJson(new View("provisions", mode, "", ProvisionService.SLOTS, "0", 0, false, false,
                    List.of(), List.of(), "Ви ще не належите до міста."));
        }
        long chunks = TownyForge.view().territory().values().stream().filter(e -> city.equals(ForgeFeudal.townId(e.town()))).count();
        feudal.settleTown(UUID.fromString(city.substring(2)), chunks, feudal.realms.now());
        var record = feudal.provisions.town(city);
        if (record == null) {
            require(action.equals("view"), "Календар провізії ще не готовий.");
            return asJson(new View("provisions", mode, city, ProvisionService.SLOTS, "0", chunks, false, false,
                    List.of(), List.of(), "Календар провізії ще не готовий."));
        }
        String notice = "";
        if (!action.equals("view")) {
            require(city.equals(value(query, "town")), "Ваше місто змінилося. Оновіть екран.");
            transfer(user, city, action.equals("take"), query);
            notice = action.equals("take") ? "Їжу видано." : "Їжу внесено.";
        }
        var estate = feudal.realms.estate(city);
        boolean canWithdraw;
        try {
            feudal.realms.controlTreasury(user.actor(), estate);
            canWithdraw = true;
        } catch (IllegalArgumentException unavailable) {
            canWithdraw = false;
        }
        var stock = new ArrayList<Slot>();
        var inventory = new ArrayList<Slot>();
        for (var row : feudal.provisions.stock(city)) stock.add(stockSlot(row));
        for (int i = 0; i < ForgeFeudalItems.SLOTS; i++) {
            var item = playerSlot(user.player(), i);
            if (!item.m_41619_()) inventory.add(display(i, item, item.m_41613_(),
                    identity(item, item.m_41613_()), item.getFoodProperties(user.player()) != null));
        }
        return asJson(new View("provisions", mode, city, ProvisionService.SLOTS,
                feudal.provisions.reserve(city).divide(ProvisionClock.UNIT).toString(), number(record, "chunks"),
                feudal.provisions.pending(city), canWithdraw, stock, inventory, notice));
    }

    private void transfer(ForgeFeudalCommands.User user, String city, boolean take, JsonObject query) throws SQLException, IOException {
        int storage = slot(query, "storage", ProvisionService.SLOTS);
        int inventory = slot(query, "inventory", ForgeFeudalItems.SLOTS);
        var row = feudal.db.one("SELECT * FROM provision_stock WHERE town=? AND slot=?", city, storage);
        int stored = row == null ? 0 : Math.toIntExact(number(row, "quantity"));
        var personal = playerSlot(user.player(), inventory);
        require(value(query, "storageSnapshot").equals(stored == 0 ? "" : stockSlot(row).snapshot)
                && value(query, "inventorySnapshot").equals(identity(personal, personal.m_41613_())),
                "Вміст комірки змінився. Оновіть екран.");
        if (take) {
            feudal.realms.controlTreasury(user.actor(), feudal.realms.estate(city));
            require(stored > 0, "Комірка складу порожня.");
        } else require(!personal.m_41619_(), "Оберіть їжу в інвентарі.");
        ItemStack item = take ? ForgeFeudalItems.prototype(string(row, "item")) : personal;
        require(!item.m_41619_(), "Предмет недоступний у поточній збірці.");
        String encoded = take ? string(row, "item") : ForgeFeudalItems.prototype(item);
        if (take) require(personal.m_41619_() || ForgeFeudalItems.prototype(item).equals(ForgeFeudalItems.prototype(personal)),
                "В інвентарі має бути порожня комірка або така сама їжа.");
        else require(stored == 0 || encoded.equals(string(row, "item")), "На складі оберіть порожню комірку або таку саму їжу.");
        var food = item.getFoodProperties(user.player());
        require(take || food != null && food.m_38744_() > 0, "До провізії можна внести лише їжу, що відновлює ситість.");
        int max = take ? Math.toIntExact(number(row, "max_stack")) : item.m_41741_();
        int capacity = take ? item.m_41741_() - personal.m_41613_() : max - stored;
        int count = Math.min(take ? stored : personal.m_41613_(), capacity);
        if ("true".equals(value(query, "single"))) count = Math.min(1, count);
        require(count > 0, "У комірці немає місця.");
        var transfer = ForgeFeudalItems.changeSlot(user.player(), inventory, item, count, take);
        String operation = feudal.provisions.transfer(user.actor(), city, storage, row == null ? 0 : number(row, "version"),
                encoded, take ? -count : count, take ? Math.toIntExact(number(row, "nutrition")) : food.m_38744_(), max, transfer.intent());
        ForgeFeudalItems.commit(user.player(), feudal.commerce, operation, transfer);
    }

    private static Slot stockSlot(Map<String, Object> row) {
        int slot = Math.toIntExact(number(row, "slot"));
        int quantity = Math.toIntExact(number(row, "quantity"));
        String encoded = string(row, "item");
        String snapshot = CityMarketService.hash(encoded + "#" + quantity + "#" + number(row, "version"));
        try {
            var item = ForgeFeudalItems.prototype(encoded);
            if (!item.m_41619_()) return display(slot, item, quantity, snapshot, true);
        } catch (IllegalArgumentException unavailable) {
            // Keep old Bukkit and removed-mod entries visible in the ledger.
        }
        return new Slot(slot, quantity, "", "Предмет зі старої збірки", snapshot, false);
    }

    private static Slot display(int slot, ItemStack item, int count, String snapshot, boolean food) {
        String name = item.m_41786_().getString();
        if (name.length() > 96) name = name.substring(0, 96);
        return new Slot(slot, count, String.valueOf(ForgeRegistries.ITEMS.getKey(item.m_41720_())), name, snapshot, food);
    }

    private static String identity(ItemStack item, int count) {
        return item.m_41619_() ? "" : CityMarketService.hash(ForgeFeudalItems.prototype(item) + "#" + count);
    }

    private static ItemStack playerSlot(ServerPlayer player, int slot) { return player.m_150109_().f_35974_.get(slot); }

    private static int slot(JsonObject query, String key, int size) {
        String raw = value(query, key);
        require(raw.matches("[0-9]{1,2}"), "Неправильна комірка.");
        int slot = Integer.parseInt(raw);
        require(slot < size, "Комірка поза межами інвентарю.");
        return slot;
    }

    private static String value(JsonObject query, String key) {
        var entry = query.get(key);
        return entry == null || !entry.isJsonPrimitive() ? "" : entry.getAsString();
    }

    private static JsonObject asJson(View view) { return JSON.toJsonTree(view).getAsJsonObject(); }
}
