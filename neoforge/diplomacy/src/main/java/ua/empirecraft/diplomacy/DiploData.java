package ua.empirecraft.diplomacy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Signatures, advisers and treaty papers, saved with the overworld as {@code data/empirecraft_diplomacy.dat}. */
public final class DiploData extends SavedData {
    public static final String KEY = "empirecraft_diplomacy";

    /** One treaty paper. The item only carries {@link #id}; everything else lives here, so it cannot be forged. */
    public static final class Doc {
        public final UUID id;
        public UUID a, b, author;
        public String kind = "", text = "";
        public byte[] sigA, sigB;
        public UUID signerA, signerB;
        public String nameA = "", nameB = "";
        public long created;
        public boolean done;
        /** Joining an alliance: each member country that signed, with the signer's name. */
        public final Map<UUID, String> approvals = new LinkedHashMap<>();
        /** The sides' names kept once in force: joining dissolves the newcomer's own nation. */
        public String titleA = "", titleB = "";

        Doc(UUID id) {
            this.id = id;
        }
    }

    public final Map<UUID, byte[]> signatures = new LinkedHashMap<>();
    /** Nation → adviser → their name when appointed. */
    public final Map<UUID, Map<UUID, String>> advisers = new LinkedHashMap<>();
    public final Map<UUID, Doc> docs = new LinkedHashMap<>();

    public static final Factory<DiploData> FACTORY = new Factory<>(DiploData::new, DiploData::load);

    Doc newDoc() {
        Doc doc = new Doc(UUID.randomUUID());
        docs.put(doc.id, doc);
        setDirty();
        return doc;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag signs = new CompoundTag();
        signatures.forEach((player, ink) -> signs.putByteArray(player.toString(), ink));
        tag.put("Signatures", signs);
        CompoundTag counsel = new CompoundTag();
        advisers.forEach((nation, people) -> {
            CompoundTag names = new CompoundTag();
            people.forEach((player, name) -> names.putString(player.toString(), name));
            counsel.put(nation.toString(), names);
        });
        tag.put("Advisers", counsel);
        ListTag papers = new ListTag();
        for (Doc doc : docs.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", doc.id);
            if (doc.a != null) entry.putUUID("A", doc.a);
            if (doc.b != null) entry.putUUID("B", doc.b);
            if (doc.author != null) entry.putUUID("Author", doc.author);
            entry.putString("Kind", doc.kind);
            entry.putString("Text", doc.text);
            if (doc.sigA != null) entry.putByteArray("SigA", doc.sigA);
            if (doc.sigB != null) entry.putByteArray("SigB", doc.sigB);
            if (doc.signerA != null) entry.putUUID("SignerA", doc.signerA);
            if (doc.signerB != null) entry.putUUID("SignerB", doc.signerB);
            entry.putString("NameA", doc.nameA);
            entry.putString("NameB", doc.nameB);
            entry.putLong("Created", doc.created);
            entry.putBoolean("Done", doc.done);
            CompoundTag approvals = new CompoundTag();
            doc.approvals.forEach((country, name) -> approvals.putString(country.toString(), name));
            entry.put("Approvals", approvals);
            entry.putString("TitleA", doc.titleA);
            entry.putString("TitleB", doc.titleB);
            papers.add(entry);
        }
        tag.put("Docs", papers);
        return tag;
    }

    static DiploData load(CompoundTag tag, HolderLookup.Provider registries) {
        DiploData data = new DiploData();
        CompoundTag signs = tag.getCompound("Signatures");
        for (String key : signs.getAllKeys()) {
            byte[] ink = signs.getByteArray(key);
            if (ink.length == Ink.BYTES) data.signatures.put(UUID.fromString(key), ink);
        }
        CompoundTag counsel = tag.getCompound("Advisers");
        for (String nation : counsel.getAllKeys()) {
            CompoundTag names = counsel.getCompound(nation);
            Map<UUID, String> people = new LinkedHashMap<>();
            for (String player : names.getAllKeys()) people.put(UUID.fromString(player), names.getString(player));
            data.advisers.put(UUID.fromString(nation), people);
        }
        ListTag papers = tag.getList("Docs", Tag.TAG_COMPOUND);
        for (int i = 0; i < papers.size(); i++) {
            CompoundTag entry = papers.getCompound(i);
            Doc doc = new Doc(entry.getUUID("Id"));
            doc.a = entry.hasUUID("A") ? entry.getUUID("A") : null;
            doc.b = entry.hasUUID("B") ? entry.getUUID("B") : null;
            doc.author = entry.hasUUID("Author") ? entry.getUUID("Author") : null;
            doc.kind = entry.getString("Kind");
            doc.text = entry.getString("Text");
            doc.sigA = entry.contains("SigA") ? entry.getByteArray("SigA") : null;
            doc.sigB = entry.contains("SigB") ? entry.getByteArray("SigB") : null;
            doc.signerA = entry.hasUUID("SignerA") ? entry.getUUID("SignerA") : null;
            doc.signerB = entry.hasUUID("SignerB") ? entry.getUUID("SignerB") : null;
            doc.nameA = entry.getString("NameA");
            doc.nameB = entry.getString("NameB");
            doc.created = entry.getLong("Created");
            doc.done = entry.getBoolean("Done");
            CompoundTag approvals = entry.getCompound("Approvals");
            for (String country : approvals.getAllKeys()) doc.approvals.put(UUID.fromString(country), approvals.getString(country));
            doc.titleA = entry.getString("TitleA");
            doc.titleB = entry.getString("TitleB");
            data.docs.put(doc.id, doc);
        }
        return data;
    }
}
