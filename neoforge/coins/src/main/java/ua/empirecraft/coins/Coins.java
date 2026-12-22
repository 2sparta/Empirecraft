package ua.empirecraft.coins;

import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Three coins: gold, silver and bronze, 1 gold = 10 silver = 100 bronze. Right-click changes one coin into ten of
 * the next smaller kind, Shift + right-click joins ten into one of the next larger kind. Recruits are hired for
 * gold coins (townyrecruits sets Villager Recruits' currency to {@link #GOLD_ID} when this mod is loaded).
 * Minting from ingots comes later; until then the admin hands coins out with {@code /coins give}.
 */
@Mod(Coins.ID)
public final class Coins {
    public static final String ID = "empirecraft_coins";
    public static final String GOLD_ID = ID + ":gold_coin";
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<CoinItem> GOLD = ITEMS.register("gold_coin", () -> new CoinItem(Kind.GOLD, new Item.Properties()));
    public static final DeferredItem<CoinItem> SILVER = ITEMS.register("silver_coin", () -> new CoinItem(Kind.SILVER, new Item.Properties()));
    public static final DeferredItem<CoinItem> BRONZE = ITEMS.register("bronze_coin", () -> new CoinItem(Kind.BRONZE, new Item.Properties()));

    /** The coins from largest to smallest; each is worth ten of the next. */
    public enum Kind {
        GOLD(100, "золота", "золоті", "золотих"),
        SILVER(10, "срібна", "срібні", "срібних"),
        BRONZE(1, "бронзова", "бронзові", "бронзових");

        /** Value in bronze coins. */
        public final int value;
        private final String one, few, many;

        Kind(int value, String one, String few, String many) {
            this.value = value;
            this.one = one;
            this.few = few;
            this.many = many;
        }

        public Item item() {
            return switch (this) {
                case GOLD -> Coins.GOLD.get();
                case SILVER -> Coins.SILVER.get();
                case BRONZE -> Coins.BRONZE.get();
            };
        }

        /** The next smaller coin, or null for bronze. */
        public Kind smaller() {
            return this == GOLD ? SILVER : this == SILVER ? BRONZE : null;
        }

        /** The next larger coin, or null for gold. */
        public Kind larger() {
            return this == BRONZE ? SILVER : this == SILVER ? GOLD : null;
        }

        /** "1 золота", "3 золоті", "5 золотих", "21 золота" (Ukrainian plural). */
        public String count(long n) {
            return n + " " + plural(n, one, few, many);
        }

        /** "1 золота монета", "3 золоті монети", "5 золотих монет". */
        public String coins(long n) {
            return count(n) + " " + plural(n, "монета", "монети", "монет");
        }
    }

    static String plural(long n, String one, String few, String many) {
        long t = n % 100, u = n % 10;
        return t >= 11 && t <= 14 ? many : u == 1 ? one : u >= 2 && u <= 4 ? few : many;
    }

    public Coins(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey().location().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("ingredients"))) {
                event.accept(GOLD.get());
                event.accept(SILVER.get());
                event.accept(BRONZE.get());
            }
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> CoinCommands.register(event.getDispatcher()));
    }
}
