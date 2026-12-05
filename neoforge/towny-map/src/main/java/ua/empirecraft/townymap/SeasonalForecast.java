package ua.empirecraft.townymap;

import java.util.*;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

final class SeasonalForecast {
    private static final String[] MONTHS = {"Січень","Лютий","Березень","Квітень","Травень","Червень",
        "Липень","Серпень","Вересень","Жовтень","Листопад","Грудень"};
    private static final String[] LEVELS = {"низький","середній","високий"};
    private static final String[] DIRECTIONS = {"схід","південний схід","південь","південний захід",
        "захід","північний захід","північ","північний схід"};
    private SeasonalForecast() {}

    /** TFC's calendar drives the seasons now; other dimensions keep the overworld monthless. */
    static int month(ServerLevel level) {
        if (level == null || !ModList.get().isLoaded("tfc")) return -1;
        if (level.dimension() != Level.OVERWORLD) return -1;
        try { return Calendars.get(level).getAbsoluteCalendarMonthOfYear().ordinal(); }
        catch (LinkageError unavailable) { return -1; }
    }

    static ClaimKnowledge.Label observedTfc(String dimension, float temperature, float rain) {
        return new ClaimKnowledge.Label(MapMode.SEASONS, "tfc/"+Math.round(temperature)+"/"+Math.round(rain),
            "", dimension, 0, 16, "", 0);
    }

    static List<ClaimKnowledge.Label> at(ClaimKnowledge history, ClaimKnowledge.Chunk chunk, int x, int z, int month) {
        if (month < 0) return List.of();
        var seasonal = history.labelsAt(chunk, MapMode.SEASONS, x, z);
        if (!seasonal.isEmpty())
            return seasonal.stream().map(label -> project(label, x, z, month)).filter(Objects::nonNull).toList();
        return history.labelsAt(chunk, MapMode.CLIMATE, x, z).stream()
                .map(label -> project(label, x, z, month)).filter(Objects::nonNull).toList();
    }

    static List<Claims> claims(ClaimKnowledge.Snapshot snapshot, String dimension, int month) {
        if (month < 0) return List.of();
        Map<ClaimKnowledge.Label, Set<ClaimGeometry.Cell>> grouped = new HashMap<>();
        for (var observation : snapshot.observations()) {
            if (!observation.chunk().dimension().equals(dimension)) continue;
            var surveyed = new HashSet<ClaimGeometry.Cell>();
            for (var fragment : observation.fragments()) {
                if (fragment.label().mode() != MapMode.SEASONS) continue;
                for (var cell : fragment.cells()) {
                    surveyed.add(cell);
                    group(grouped, fragment.label(), cell, month);
                }
            }
            for (var fragment : observation.fragments()) {
                var label = fragment.label();
                if (label.mode() != MapMode.CLIMATE) continue;
                for (var cell : fragment.cells()) if (!surveyed.contains(cell)) group(grouped,label,cell,month);
            }
        }
        return grouped.entrySet().stream().map(entry -> {
            var label=entry.getKey();
            return new Claims(label.overlayId(),label.name(),label.dimension(),label.color(),
                label.cellSize(),entry.getValue(),label.detail(),label.layer(),"",label.profile());
        }).sorted(Comparator.comparing(Claims::id)).toList();
    }

    private static void group(Map<ClaimKnowledge.Label, Set<ClaimGeometry.Cell>> grouped,
                              ClaimKnowledge.Label label, ClaimGeometry.Cell cell, int month) {
        int size = label.cellSize();
        var forecast = project(label,cell.x()*size+size/2,cell.z()*size+size/2,month);
        if (forecast != null) grouped.computeIfAbsent(forecast,ignored -> new HashSet<>()).add(cell);
    }

    private static ClaimKnowledge.Label project(ClaimKnowledge.Label label, int x, int z, int month) {
        String id = label.id();
        if (id.startsWith("sea/"))
            return new ClaimKnowledge.Label(MapMode.SEASONS,id,label.name(),label.dimension(),label.color(),label.cellSize(),
                "Морська акваторія",0);
        double temperature, rain;
        if (id.startsWith("tfc/")) {
            String[] values=id.split("/");
            temperature=Integer.parseInt(values[1])+9*Math.cos((month-6)*Math.PI/6);
            rain=Integer.parseInt(values[2])/4.0;
        } else return null;
        var risk=risk(temperature,rain);
        var detail=MONTHS[month]+" · кліматична оцінка\nЗаморозки · "+LEVELS[risk.frost()]
                +"\nПосуха · "+LEVELS[risk.drought()]+"\nСніг · "+LEVELS[risk.snow()];
        return new ClaimKnowledge.Label(MapMode.SEASONS,"risk/"+risk.frost()+"/"+risk.drought()+"/"+risk.snow(),
            risk.title(),label.dimension(),risk.color(),label.cellSize(),detail,0);
    }

    record Risk(int frost,int drought,int snow) {
        String title() {
            if (snow==2) return "Високий ризик снігу";
            if (frost==2&&drought==2) return "Заморозки й посуха";
            if (frost==2) return "Високий ризик заморозків";
            if (drought==2) return "Високий ризик посухи";
            return frost+drought+snow==0 ? "Низькі сезонні ризики" : "Помірні сезонні ризики";
        }
        int color() {
            if (snow==2) return 0xc0e7f4;
            if (frost==2&&drought==2) return 0xa88ea8;
            if (frost==2) return 0x88a4e8;
            if (drought==2) return 0xe3a04a;
            return frost+drought+snow==0 ? 0x7eb382 : 0xaab577;
        }
    }

    static Risk risk(double temperature, double rain) {
        int frost=temperature<3?2:temperature<9?1:0;
        int snow=rain<8||temperature>5?0:temperature<=0&&rain>=20?2:1;
        double drying=Math.max(12, 17+1.7*temperature);
        int drought=rain<drying*.55?2:rain<drying?1:0;
        return new Risk(frost,drought,snow);
    }
}
