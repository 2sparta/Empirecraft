package ua.empirecraft.diplomacy;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Signatures, seals and papers, saved with the overworld as {@code data/empirecraft_diplomacy.dat}. */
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
        /** Seals pressed on the paper. */
        public final java.util.List<Stamp> stamps = new java.util.ArrayList<>();
        /** Personal papers ({@link Deeds}): whom the paper is about and the land it asks for or gives. */
        public UUID who;
        public String whoName = "", landName = "";
        public int land;
        /** A passport's lines as last seen while it was valid, and the bearer's looks. */
        public String snapshot = "", skin = "", skinSignature = "";
        /** Countries whose archive keeps a copy. */
        public final java.util.Set<UUID> archives = new java.util.LinkedHashSet<>();

        Doc(UUID id) {
            this.id = id;
        }
    }

    /** {@code country}: whose true seal it was when pressed; null for any other seal. The paper never says which. */
    public record Stamp(byte[] seal, int x, int y, UUID country) {}

    /** A country's seal: the sign and how many times it was cut. Only the seal cut last is true. */
    public record Cut(byte[] seal, int serial) {}

    public final Map<UUID, Cut> seals = new LinkedHashMap<>();
    /** Player → their valid passport. */
    public final Map<UUID, UUID> passports = new LinkedHashMap<>();
    /** Country → the chest its archive opens from, {@code BlockPos.asLong} and the dimension. */
    public final Map<UUID, String> chests = new LinkedHashMap<>();
    /** Player → the name they carry in the world, see {@link People}. */
    public final Map<UUID, People.Name> people = new LinkedHashMap<>();
    /** Player → which parts of the name stand over their head, {@link People#SURNAME} and {@link People#PATRONYMIC}. */
    public final Map<UUID, Integer> shown = new LinkedHashMap<>();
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
        CompoundTag names = new CompoundTag();
        people.forEach((player, name) -> {
            CompoundTag one = new CompoundTag();
            one.putString("Surname", name.surname());
            one.putString("Name", name.name());
            one.putString("Patronymic", name.patronymic());
            if (shown.containsKey(player)) one.putInt("Shown", shown.get(player));
            names.put(player.toString(), one);
        });
        tag.put("People", names);
        CompoundTag counsel = new CompoundTag();
        advisers.forEach((nation, people) -> {
            CompoundTag called = new CompoundTag();
            people.forEach((player, name) -> called.putString(player.toString(), name));
            counsel.put(nation.toString(), called);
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
            ListTag stamps = new ListTag();
            for (Stamp stamp : doc.stamps) {
                CompoundTag mark = new CompoundTag();
                mark.putByteArray("Seal", stamp.seal);
                mark.putInt("X", stamp.x);
                mark.putInt("Y", stamp.y);
                if (stamp.country != null) mark.putUUID("Country", stamp.country);
                stamps.add(mark);
            }
            entry.put("Stamps", stamps);
            if (doc.who != null) entry.putUUID("Who", doc.who);
            entry.putString("WhoName", doc.whoName);
            entry.putInt("Land", doc.land);
            entry.putString("LandName", doc.landName);
            entry.putString("Snapshot", doc.snapshot);
            entry.putString("Skin", doc.skin);
            entry.putString("SkinSignature", doc.skinSignature);
            entry.putString("Archives", join(doc.archives));
            papers.add(entry);
        }
        tag.put("Docs", papers);
        CompoundTag cuts = new CompoundTag();
        seals.forEach((country, cut) -> {
            CompoundTag one = new CompoundTag();
            one.putByteArray("Seal", cut.seal);
            one.putInt("Serial", cut.serial);
            cuts.put(country.toString(), one);
        });
        tag.put("Seals", cuts);
        CompoundTag passes = new CompoundTag();
        passports.forEach((player, doc) -> passes.putString(player.toString(), doc.toString()));
        tag.put("Passports", passes);
        CompoundTag boxes = new CompoundTag();
        chests.forEach((country, at) -> boxes.putString(country.toString(), at));
        tag.put("ArchiveChests", boxes);
        return tag;
    }

    private static String join(java.util.Collection<UUID> ids) {
        return ids.stream().map(UUID::toString).collect(java.util.stream.Collectors.joining(" "));
    }

    private static void split(String ids, java.util.Collection<UUID> out) {
        for (String id : ids.split(" ")) if (!id.isEmpty()) out.add(UUID.fromString(id));
    }

    static DiploData load(CompoundTag tag, HolderLookup.Provider registries) {
        DiploData data = new DiploData();
        CompoundTag signs = tag.getCompound("Signatures");
        for (String key : signs.getAllKeys()) {
            byte[] ink = signs.getByteArray(key);
            if (ink.length == Ink.BYTES) data.signatures.put(UUID.fromString(key), ink);
        }
        CompoundTag called = tag.getCompound("People");
        for (String key : called.getAllKeys()) {
            CompoundTag one = called.getCompound(key);
            data.people.put(UUID.fromString(key), new People.Name(one.getString("Surname"), one.getString("Name"), one.getString("Patronymic")));
            if (one.contains("Shown")) data.shown.put(UUID.fromString(key), one.getInt("Shown"));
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
            ListTag stamps = entry.getList("Stamps", Tag.TAG_COMPOUND);
            for (int k = 0; k < stamps.size(); k++) {
                CompoundTag mark = stamps.getCompound(k);
                byte[] seal = mark.getByteArray("Seal");
                if (seal.length == Seal.BYTES)
                    doc.stamps.add(new Stamp(seal, mark.getInt("X"), mark.getInt("Y"), mark.hasUUID("Country") ? mark.getUUID("Country") : null));
            }
            doc.who = entry.hasUUID("Who") ? entry.getUUID("Who") : null;
            doc.whoName = entry.getString("WhoName");
            doc.land = entry.getInt("Land");
            doc.landName = entry.getString("LandName");
            doc.snapshot = entry.getString("Snapshot");
            doc.skin = entry.getString("Skin");
            doc.skinSignature = entry.getString("SkinSignature");
            split(entry.getString("Archives"), doc.archives);
            data.docs.put(doc.id, doc);
        }
        CompoundTag cuts = tag.getCompound("Seals");
        for (String country : cuts.getAllKeys()) {
            byte[] seal = cuts.getCompound(country).getByteArray("Seal");
            if (seal.length == Seal.BYTES) data.seals.put(UUID.fromString(country), new Cut(seal, cuts.getCompound(country).getInt("Serial")));
        }
        CompoundTag passes = tag.getCompound("Passports");
        for (String player : passes.getAllKeys()) data.passports.put(UUID.fromString(player), UUID.fromString(passes.getString(player)));
        CompoundTag boxes = tag.getCompound("ArchiveChests");
        for (String country : boxes.getAllKeys()) data.chests.put(UUID.fromString(country), boxes.getString(country));
        return data;
    }
}
