package net.perelom.init;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;
import net.perelom.item.AlcoholItem;
import net.perelom.item.BandageItem;
import net.perelom.item.ClothItem;
import net.perelom.item.PlasterItem;
import net.perelom.item.PoppyTinctureItem;
import net.perelom.item.PoulticeItem;
import net.perelom.item.TourniquetItem;

public class PerelomModItems {
   public static final Items REGISTRY = DeferredRegister.createItems("perelom");
   public static final DeferredItem<Item> BANDAGE = REGISTRY.register("bandage", () -> new BandageItem(new Properties()));
   public static final DeferredItem<Item> PLASTER = REGISTRY.register("plaster", () -> new PlasterItem(new Properties()));
   public static final DeferredItem<Item> CLOTH = REGISTRY.register("cloth", () -> new ClothItem(new Properties()));
   public static final DeferredItem<Item> ALCOHOL = REGISTRY.register("alcohol", () -> new AlcoholItem(new Properties()));
   public static final DeferredItem<Item> TOURNIQUET = REGISTRY.register("tourniquet", () -> new TourniquetItem(new Properties()));
   public static final DeferredItem<Item> POPPY_TINCTURE = REGISTRY.register("poppy_tincture", () -> new PoppyTinctureItem(new Properties()));
   public static final DeferredItem<Item> POULTICE = REGISTRY.register("poultice", () -> new PoulticeItem(new Properties()));
   public static final DeferredItem<Item> FORCEPS = REGISTRY.register("forceps", () -> new Item((new Properties()).stacksTo(64)));
}
