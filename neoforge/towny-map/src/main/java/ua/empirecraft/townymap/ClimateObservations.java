package ua.empirecraft.townymap;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.dries007.tfc.util.climate.Climate;
import net.dries007.tfc.util.climate.KoppenClimateClassification;

/** Samples one already loaded chunk from the server-thread local survey. */
final class ClimateObservations {
    // TFC 4.x classifies by Köppen code (AF, BWH, Cfa…), 31 classes in all. Everything is keyed by the
    // code so a class added by a TFC update degrades to a neutral colour instead of running off the end.
    private static final Map<String,String> NAMES = Map.ofEntries(
        Map.entry("AF","Тропічний дощовий ліс"),Map.entry("AM","Тропічний мусонний"),
        Map.entry("AW","Тропічна савана"),Map.entry("AS","Тропічна савана (сухе літо)"),
        Map.entry("BWH","Спекотна пустеля"),Map.entry("BWK","Холодна пустеля"),
        Map.entry("BSH","Спекотний напівпустельний"),Map.entry("BSK","Холодний напівпустельний"),
        Map.entry("CSA","Середземноморський, спекотне літо"),Map.entry("CSB","Середземноморський, тепле літо"),
        Map.entry("CSC","Середземноморський, прохолодне літо"),Map.entry("CWA","Вологий субтропічний, суха зима"),
        Map.entry("CWB","Вологий субтропічний, сухе літо"),Map.entry("CWC","Вологий субтропічний, прохолодний"),
        Map.entry("CFA","Вологий субтропічний"),Map.entry("CFB","Вологий океанічний"),
        Map.entry("CFC","Вологий океанічний, прохолодний"),Map.entry("DSA","Континентальний, сухе спекотне літо"),
        Map.entry("DSB","Континентальний, сухе тепле літо"),Map.entry("DSC","Континентальний, сухе прохолодне літо"),
        Map.entry("DSD","Континентальний, сухе холодне літо"),Map.entry("DWA","Континентальний, суха зима, спекотне літо"),
        Map.entry("DWB","Континентальний, суха зима, тепле літо"),Map.entry("DWC","Континентальний, суха зима, прохолодне літо"),
        Map.entry("DWD","Континентальний, суха зима, холодне літо"),Map.entry("DFA","Континентальний, спекотне літо"),
        Map.entry("DFB","Континентальний, тепле літо"),Map.entry("DFC","Субарктичний"),
        Map.entry("DFD","Субарктичний, холодна зима"),Map.entry("ET","Тундра"),Map.entry("EF","Арктичний"));
    private static final Map<String,Integer> COLORS = Map.ofEntries(
        Map.entry("AF",0x2f7d4f),Map.entry("AM",0x3f8f5a),Map.entry("AW",0xc6b45f),Map.entry("AS",0xa9a95a),
        Map.entry("BWH",0xe7c16f),Map.entry("BWK",0xd9b98a),Map.entry("BSH",0xc9a95f),Map.entry("BSK",0xbfae86),
        Map.entry("CSA",0xb3bc63),Map.entry("CSB",0xa8b07a),Map.entry("CSC",0x9aa383),Map.entry("CWA",0x9fc27a),
        Map.entry("CWB",0x8fb877),Map.entry("CWC",0x86a79e),Map.entry("CFA",0x8eae77),Map.entry("CFB",0x699eb1),
        Map.entry("CFC",0x789eaa),Map.entry("DSA",0x93a86a),Map.entry("DSB",0x87a06a),Map.entry("DSC",0x7d976c),
        Map.entry("DSD",0x74886e),Map.entry("DWA",0x86a4a0),Map.entry("DWB",0x7b9aa0),Map.entry("DWC",0x71909c),
        Map.entry("DWD",0x678597),Map.entry("DFA",0x64ab77),Map.entry("DFB",0x5e9c74),Map.entry("DFC",0x86a79e),
        Map.entry("DFD",0x9fb6ae),Map.entry("ET",0xa7c7bd),Map.entry("EF",0xcce8f4));
    private static final int UNKNOWN_COLOR = 0x8eae77;

    /** The Earth map mod is retired; TFC's climate is the only environmental source now. */
    static Set<String> earthDimensions() { return Set.of(); }

    static boolean displayable(ClaimKnowledge.Label label,Set<String> earthDimensions) {
        return label.mode()==MapMode.SEASONS || !label.mode().environmental() || !earthDimensions.contains(label.dimension())
            || label.id().startsWith("earth/") || label.id().startsWith("sea/");
    }

    static List<ClaimKnowledge.Fragment> sample(ServerLevel level, LevelChunk loaded, ClaimKnowledge.Chunk chunk) {
        return sampleTfc(level,chunk);
    }

    private static List<ClaimKnowledge.Fragment> sampleTfc(ServerLevel level, ClaimKnowledge.Chunk chunk) {
        BlockPos position = new BlockPos(chunk.x()*16+8,64,chunk.z()*16+8);
        if (!level.hasChunkAt(position)) return List.of();
        try {
            float temperature = Climate.getAverageTemperature(level,position), rain = Climate.getAverageRainfall(level,position);
            if (!Float.isFinite(temperature) || !Float.isFinite(rain)) return List.of();
            var classification = KoppenClimateClassification.classify(temperature,rain,temperature-8f,true);
            String code = classification.getSerializedName();
            String name = NAMES.getOrDefault(code,code);
            int rainfallBand = rain < 75 ? 0 : rain < 150 ? 1 : rain < 250 ? 2 : rain < 350 ? 3 : 4;
            String rainName = List.of("Посушлива зона","Суха зона","Помірні опади","Волога зона","Дуже волога зона").get(rainfallBand);
            var cells = Set.of(new ClaimGeometry.Cell(chunk.x(),chunk.z()));
            // Group by climate class so nearby chunks form continuous overlays.
            var climate = new ClaimKnowledge.Label(MapMode.CLIMATE,"climate/"+code,name,chunk.dimension(),
                    COLORS.getOrDefault(code,UNKNOWN_COLOR),16,"Клімат TFC · "+name,0);
            var rainfall = new ClaimKnowledge.Label(MapMode.RAINFALL,"rainfall/"+rainfallBand,rainName,chunk.dimension(),
                    new int[]{0xd6b46c,0xb8bd7b,0x87b7a1,0x529db5,0x3975a8}[rainfallBand],16,"Опади TFC · "+rainName+" · "
                    +List.of("індекс до 75","індекс 75–150","індекс 150–250","індекс 250–350","індекс від 350").get(rainfallBand),0);
            return List.of(new ClaimKnowledge.Fragment(climate,cells),new ClaimKnowledge.Fragment(rainfall,cells),
                new ClaimKnowledge.Fragment(SeasonalForecast.observedTfc(chunk.dimension(),temperature,rain),cells));
        } catch (LinkageError unavailable) { return List.of(); }
    }
}
