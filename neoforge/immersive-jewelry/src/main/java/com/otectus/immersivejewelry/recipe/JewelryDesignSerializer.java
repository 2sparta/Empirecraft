package com.otectus.immersivejewelry.recipe;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.otectus.immersivejewelry.data.Json;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.List;

/**
 * Reads a design from {@code data/<namespace>/recipe/designs/*.json}.
 *
 * <p>1.21.1: {@code RecipeSerializer} is a codec and a stream codec, and the recipe id no longer reaches the serializer
 * (the holder carries it), so the file names its own {@code id}. {@code assumeMapUnsafe} keeps the established JSON shape
 * instead of the field-by-field codec the vanilla recipes use.</p>
 */
public final class JewelryDesignSerializer implements RecipeSerializer<JewelryDesignRecipe> {
    public static final JewelryDesignSerializer INSTANCE = new JewelryDesignSerializer();

    public static final MapCodec<JewelryDesignRecipe> CODEC = MapCodec.assumeMapUnsafe(Codec.PASSTHROUGH.xmap(
            dynamic -> fromJson(dynamic.convert(com.mojang.serialization.JsonOps.INSTANCE).getValue().getAsJsonObject()),
            recipe -> new com.mojang.serialization.Dynamic<>(com.mojang.serialization.JsonOps.INSTANCE, toJson(recipe))));

    public static final StreamCodec<RegistryFriendlyByteBuf, JewelryDesignRecipe> STREAM_CODEC = StreamCodec.of(
            JewelryDesignSerializer::toNetwork, JewelryDesignSerializer::fromNetwork);

    static JewelryDesignRecipe fromJson(JsonObject o) {
        ResourceLocation id = ResourceLocation.parse(GsonHelper.getAsString(o, "id"));
        JsonObject setting = o.has("setting") ? GsonHelper.getAsJsonObject(o, "setting") : new JsonObject();
        SettingStyle style = SettingStyle.byId(Json.string(setting, "style", "prong"));
        int stones = Json.integer(o, "stones", Json.integer(o, "gem_slots", 1, 1, 8), 1, 8);
        String key = id.getNamespace() + "." + id.getPath().replace('/', '.').replace("designs.", "");
        return new JewelryDesignRecipe(id, Json.id(o, "form"), stones, style,
                Json.integer(setting, "points", style == SettingStyle.BEZEL ? 6 : 4, 2, 12),
                Json.num(setting, "tightness", 1F, 0.25F, 4F),
                Json.num(o, "protection", style == SettingStyle.BEZEL ? 1.3F : 1F, 0.1F, 5F),
                List.copyOf(Json.ids(o, "allowed_cuts")),
                o.has("allowed_gems") && o.get("allowed_gems").isJsonArray() ? List.copyOf(Json.ids(o, "allowed_gems")) : List.of(),
                List.copyOf(Json.ids(o, "allowed_finishes")),
                Json.bool(o, "sketch", false),
                Json.integer(o, "sort_order", 100, -1000, 1000),
                Json.name(o, "name", "design." + key, Json.titleCase(id)),
                Json.optionalId(o, "work_profile"));
    }

    static JsonObject toJson(JewelryDesignRecipe r) {
        JsonObject o = new JsonObject();
        o.addProperty("id", r.id().toString());
        o.addProperty("form", r.form().toString());
        o.addProperty("stones", r.stones());
        JsonObject setting = new JsonObject();
        setting.addProperty("style", r.style().id());
        setting.addProperty("points", r.pointsPerStone());
        setting.addProperty("tightness", r.tightness());
        o.add("setting", setting);
        o.addProperty("protection", r.protection());
        o.add("allowed_cuts", Json.writeIds(r.allowedCuts()));
        o.add("allowed_gems", Json.writeIds(r.allowedGems()));
        o.add("allowed_finishes", Json.writeIds(r.allowedFinishes()));
        o.addProperty("sketch", r.sketch());
        o.addProperty("sort_order", r.sortOrder());
        o.add("name", Json.serializeName(r.name()));
        if (r.workProfile() != null) o.addProperty("work_profile", r.workProfile().toString());
        return o;
    }

    private static JewelryDesignRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
        return new JewelryDesignRecipe(buf.readResourceLocation(), buf.readResourceLocation(), buf.readVarInt(),
                buf.readEnum(SettingStyle.class), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
                buf.readList(FriendlyByteBuf::readResourceLocation), buf.readList(FriendlyByteBuf::readResourceLocation),
                buf.readList(FriendlyByteBuf::readResourceLocation), buf.readBoolean(), buf.readVarInt(),
                ComponentSerialization.STREAM_CODEC.decode(buf), buf.readNullable(FriendlyByteBuf::readResourceLocation));
    }

    private static void toNetwork(RegistryFriendlyByteBuf buf, JewelryDesignRecipe r) {
        buf.writeResourceLocation(r.id());
        buf.writeResourceLocation(r.form());
        buf.writeVarInt(r.stones());
        buf.writeEnum(r.style());
        buf.writeVarInt(r.pointsPerStone());
        buf.writeFloat(r.tightness());
        buf.writeFloat(r.protection());
        buf.writeCollection(r.allowedCuts(), FriendlyByteBuf::writeResourceLocation);
        buf.writeCollection(r.allowedGems(), FriendlyByteBuf::writeResourceLocation);
        buf.writeCollection(r.allowedFinishes(), FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(r.sketch());
        buf.writeVarInt(r.sortOrder());
        ComponentSerialization.STREAM_CODEC.encode(buf, r.name());
        buf.writeNullable(r.workProfile(), FriendlyByteBuf::writeResourceLocation);
    }

    @Override
    public MapCodec<JewelryDesignRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, JewelryDesignRecipe> streamCodec() {
        return STREAM_CODEC;
    }
}
