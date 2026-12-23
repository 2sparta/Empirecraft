package ua.empirecraft.diplomacy;

import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.townyforge.api.Countries;

/**
 * Seals: things in the pocket with a hand-drawn sign. The leader of a country cuts the country's
 * seal, first of all in its set-up; cutting it anew takes the force from every earlier one. Anybody may cut a seal of their own, also one that
 * looks like somebody else's: nothing on the seal or on the paper tells them apart, but only a country's true seal
 * makes a treaty binding.
 */
public final class Seals {
    public static final String TAG = "EmpireSeal";

    private Seals() {}

    public static boolean has(UUID country) {
        DiploData data = Papers.data();
        return data != null && data.seals.containsKey(country);
    }

    /** Whether the country this player leads has its seal. */
    static boolean mine(ServerPlayer player) {
        Countries.Country country = led(player);
        return country != null && has(country.id());
    }

    private static Countries.Country led(ServerPlayer player) {
        return Countries.of(player.getUUID()).filter(c -> c.isLeader(player.getUUID())).orElse(null);
    }

    /** Opens the cutting table: the country's seal for its leader, a handmade one for anybody. */
    public static void open(ServerPlayer player, boolean state) {
        Countries.Country country = led(player);
        if (state && country == null) {
            Papers.say(player, "§cДержавну печатку ріже лише глава держави.");
            return;
        }
        if (!Net.reachable(player, Net.OpenSeal.TYPE)) {
            Papers.say(player, "§cЩоб намалювати печатку, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy).");
            return;
        }
        DiploData.Cut cut = state ? Papers.data().seals.get(country.id()) : null;
        player.closeContainer();
        PacketDistributor.sendToPlayer(player, new Net.OpenSeal(cut == null ? new byte[0] : cut.seal(), state));
    }

    /** Checks the sign and gives the seal. Returns the message the player was told. */
    public static String save(ServerPlayer player, byte[] seal, boolean state) {
        DiploData data = Papers.data();
        String problem = data == null ? "Світ ще не готовий." : Seal.problem(seal);
        if (problem != null) return Papers.say(player, "§c" + problem);
        Countries.Country country = led(player);
        if (state && country == null) return Papers.say(player, "§cДержавну печатку ріже лише глава держави.");
        int serial = 0;
        if (state) {
            DiploData.Cut old = data.seals.get(country.id());
            serial = old == null ? 1 : old.serial() + 1;
            data.seals.put(country.id(), new DiploData.Cut(seal.clone(), serial));
            data.setDirty();
        }
        ItemStack stack = item(seal, state ? country.id() : null, serial);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        Sounds.stamp(player);
        return Papers.say(player, state ? "§aДержавну печатку вирізано" + (serial > 1 ? ": попередня більше не має сили" : "")
                + ". Бережіть її: без неї договору не укласти." : "§aВи вирізали власну печатку.");
    }

    static ItemStack item(byte[] seal, UUID country, int serial) {
        ItemStack stack = new ItemStack(Diplomacy.SEAL.get());
        CompoundTag in = new CompoundTag(), tag = new CompoundTag();
        in.putByteArray("Seal", seal);
        if (country != null) in.putUUID("Country", country);
        in.putInt("Serial", serial);
        tag.put(TAG, in);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Печатка").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
        // the same words on every seal: whose it is, people find out from the sign
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Відкрийте аркуш і натисніть «Печатка»").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)),
                Component.literal("ПКМ: роздивитися знак").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.DARK_GRAY)))));
        return stack;
    }

    private static CompoundTag tag(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (stack.isEmpty() || data == null) return null;
        CompoundTag tag = data.copyTag();
        return tag.contains(TAG) && tag.getCompound(TAG).getByteArray("Seal").length == Seal.BYTES ? tag.getCompound(TAG) : null;
    }

    public static boolean is(ItemStack stack) {
        return tag(stack) != null;
    }

    /** The country whose true seal this is, or null. */
    private static UUID country(CompoundTag seal) {
        if (seal == null || !seal.hasUUID("Country")) return null;
        DiploData.Cut cut = Papers.data().seals.get(seal.getUUID("Country"));
        return cut != null && cut.serial() == seal.getInt("Serial") ? seal.getUUID("Country") : null;
    }

    /** The seal to press with: the one in a hand, then the player's own country's, then any in the inventory. */
    private static CompoundTag held(ServerPlayer player) {
        for (ItemStack hand : List.of(player.getMainHandItem(), player.getOffhandItem())) if (is(hand)) return tag(hand);
        UUID mine = Countries.of(player.getUUID()).map(Countries.Country::id).orElse(null);
        CompoundTag any = null;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            CompoundTag seal = tag(player.getInventory().getItem(i));
            if (seal == null) continue;
            if (mine != null && mine.equals(country(seal))) return seal;
            if (any == null) any = seal;
        }
        return any;
    }

    static byte[] sign(ServerPlayer player) {
        CompoundTag seal = held(player);
        return seal == null ? new byte[0] : seal.getByteArray("Seal");
    }

    /** A mark of the player's seal at this spot of the sheet, or null without a seal. */
    static DiploData.Stamp mark(ServerPlayer player, int x, int y) {
        CompoundTag seal = held(player);
        return seal == null ? null : new DiploData.Stamp(seal.getByteArray("Seal"), Math.max(24, Math.min(226, x)), Math.max(24, Math.min(292, y)), country(seal));
    }

    /** The country's true seal as a mark if the player carries it, for papers stamped on the spot (passports). */
    static DiploData.Stamp own(ServerPlayer player, UUID country, int x, int y) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            CompoundTag seal = tag(player.getInventory().getItem(i));
            if (seal != null && country.equals(country(seal))) return new DiploData.Stamp(seal.getByteArray("Seal"), x, y, country);
        }
        return null;
    }

    static boolean stamped(DiploData.Doc doc, UUID country) {
        return country != null && doc.stamps.stream().anyMatch(stamp -> country.equals(stamp.country()));
    }
}
