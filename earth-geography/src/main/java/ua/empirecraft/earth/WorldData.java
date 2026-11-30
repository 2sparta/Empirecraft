package ua.empirecraft.earth;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/*
 * Real-world reference data shipped with the mod (see build_world_data.py):
 *  - earth-water.bin.gz    land/water from Natural Earth 10m ocean+lakes rasterised at 1/8 deg,
 *                          plus distance to the nearest ocean at 1/4 deg (continentality input)
 *  - earth-climate.bin.gz  measured monthly temperature and precipitation (Beck et al. 1991-2020,
 *                          0.5 deg) reduced to 1 deg cells: mean, half-range, annual rain, warm-half rain share
 * The curated polygons stay authoritative; this fills the ground they do not cover.
 */
final class WorldData {
    private static volatile WorldData instance;
    private static volatile boolean attempted;

    final double waterStep;
    final int waterCols, waterRows;
    final long[] waterBits;
    final double distStep;
    final int distCols, distRows;
    final byte[] dist;
    final double climateStep;
    final int climateCols, climateRows;
    final byte[] climate;

    private WorldData(JsonObject waterHeader, byte[] waterBody, JsonObject climateHeader, byte[] climateBody){
        waterStep=waterHeader.get("step").getAsDouble();
        waterCols=waterHeader.get("ncols").getAsInt();
        waterRows=waterHeader.get("nrows").getAsInt();
        int cells=waterCols*waterRows;
        waterBits=new long[(cells+63)/64];
        for(int i=0;i<cells;i++)if((waterBody[i>>3]&(0x80>>>(i&7)))!=0)waterBits[i>>6]|=1L<<(i&63);
        distStep=waterHeader.get("dist_step").getAsDouble();
        distCols=waterHeader.get("dist_ncols").getAsInt();
        distRows=waterHeader.get("dist_nrows").getAsInt();
        int waterBytes=(cells+7)/8;
        dist=new byte[distCols*distRows];
        System.arraycopy(waterBody,waterBytes,dist,0,dist.length);
        climateStep=climateHeader.get("step").getAsDouble();
        climateCols=climateHeader.get("ncols").getAsInt();
        climateRows=climateHeader.get("nrows").getAsInt();
        climate=climateBody;
    }

    static WorldData get(){
        WorldData local=instance;
        if(local!=null||attempted)return local;
        synchronized(WorldData.class){
            if(instance!=null)return instance;
            if(attempted)return null;
            attempted=true;
            try{
                var water=read("earth-water.bin.gz");
                var climate=read("earth-climate.bin.gz");
                instance=new WorldData(water.header,water.body,climate.header,climate.body);
                return instance;
            }catch(Exception e){
                // Missing or unreadable reference data degrades to the old latitude model.
                org.slf4j.LoggerFactory.getLogger(WorldData.class).warn("Earth reference data unavailable: {}",e.toString());
                return null;
            }
        }
    }

    private record Blob(JsonObject header, byte[] body) {}

    private static Blob read(String name)throws IOException{
        try(var in=WorldData.class.getResourceAsStream("/"+name)){
            if(in==null)throw new FileNotFoundException(name);
            try(var gz=new GZIPInputStream(in)){
                var head=new ByteArrayOutputStream();
                int b;
                while((b=gz.read())!=-1&&b!='\n')head.write(b);
                if(b==-1)throw new IOException("Truncated header in "+name);
                var header=JsonParser.parseString(head.toString(StandardCharsets.UTF_8)).getAsJsonObject();
                return new Blob(header,gz.readAllBytes());
            }
        }
    }

    // ---- land / sea -------------------------------------------------------

    boolean isWater(double lon,double lat){
        return waterAt((int)Math.floor((90-lat)/waterStep),(int)Math.floor((lon+180)/waterStep));
    }

    private boolean waterAt(int row,int col){
        if(row<0||row>=waterRows)return false;
        col=Math.floorMod(col,waterCols);
        long bits=waterBits[row*waterCols+col>>6];
        return (bits&(1L<<(row*waterCols+col&63)))!=0;
    }

    /** Distance in degrees to the nearest ocean cell; 0 on the coast and at sea. */
    double seaDistance(double lon,double lat){
        double u=(lon+180)/distStep-0.5, v=(90-lat)/distStep-0.5;
        int c0=(int)Math.floor(u), r0=(int)Math.floor(v);
        double tx=u-c0, ty=v-r0;
        double a=distAt(r0,c0), b=distAt(r0,c0+1), c=distAt(r0+1,c0), d=distAt(r0+1,c0+1);
        return (a*(1-tx)+b*tx)*(1-ty)+(c*(1-tx)+d*tx)*ty;
    }

    private double distAt(int row,int col){
        if(row<0)row=0; else if(row>=distRows)row=distRows-1;
        return (dist[row*distCols+Math.floorMod(col,distCols)]&0xFF)/4.0;
    }

    // ---- measured climate -------------------------------------------------

    record Grid(double mean,double amplitude,double rain,double warmShare) {}

    /** Measured climate at the point, or null where the dataset has no data (ice sheets, open ocean). */
    Grid climate(double lon,double lat){
        double u=(lon+180)/climateStep-0.5, v=(90-lat)/climateStep-0.5;
        int c0=(int)Math.floor(u), r0=(int)Math.floor(v);
        double tx=u-c0, ty=v-r0;
        double[][] w={{ (1-tx)*(1-ty),0,c0,r0 },{ tx*(1-ty),0,c0+1,r0 },{ (1-tx)*ty,0,c0,r0+1 },{ tx*ty,0,c0+1,r0+1 }};
        double[] sum=new double[4]; double total=0;
        for(var corner:w){
            if(cell((int)corner[3],(int)corner[2],0)==NO_DATA)continue;
            double weight=(double)corner[0];
            for(int f=0;f<4;f++)sum[f]+=weight*cell((int)corner[3],(int)corner[2],f);
            total+=weight;
        }
        if(total<=1e-9)return null;
        return new Grid(sum[0]/total,Math.max(0,sum[1]/total),Math.max(0,sum[2]/total),Math.min(1,sum[3]/total));
    }

    private static final int NO_DATA=-128;

    private double cell(int row,int col,int field){
        if(row<0)row=0; else if(row>=climateRows)row=climateRows-1;
        int base=(row*climateCols+Math.floorMod(col,climateCols))*5;
        return switch(field){
            case 0 -> climate[base];
            case 1 -> climate[base+1]&0xFF;
            case 2 -> (climate[base+2]&0xFF)|((climate[base+3]&0xFF)<<8);
            default -> (climate[base+4]&0xFF)/255.0;
        };
    }
}
