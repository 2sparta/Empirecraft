package ua.empirecraft.townymap.client;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.util.*;
import net.minecraft.network.Connection;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.empirecraft.townymap.*;
import static ua.empirecraft.townymap.client.ClientAccess.*;

/** The card about a place (key I), drawn over the EmpireCraft atlas map screen. */
@EventBusSubscriber(modid=EmpireTownyMap.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class StrategyMapUi {
    private enum Panel { NONE, COUNTRY }
    private record Hit(int x,int y,int width,int height,Runnable action) {
        boolean contains(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    }
    private static final Gson JSON=new Gson();
    private static Object country;
    private static final List<Hit> hits=new ArrayList<>();
    private static Object bound;
    private static Panel panel=Panel.NONE;
    private static MapMode mode=MapMode.CLIMATE;
    private static String message="";
    private static final MapCardSelection cards=new MapCardSelection();
    private static MapHistoryNetwork.Reply reply;
    private static long nextQueryAt;
    private static int scroll,entry,ticks,retries;
    private static String cardDimension="";
    private static String lastDimension="minecraft:overworld";
    private static List<ShipObservation> observations=List.of();
    private static Connection observationConnection;
    private static Connection sessionConnection;
    private static final ShipObservation.Pages pages=new ShipObservation.Pages();

    public static void opened(Object screen) {
        if(!isMap(screen))return;bound=screen;hits.clear();
        cards.cancel();
        if(connected())net.neoforged.neoforge.network.PacketDistributor.sendToServer(new CurrencyNetwork.MapQuery());
        Object player=player();if(player!=null){Object level=field(client(),"level");Object key=call(level,"dimension");lastDimension=Objects.toString(call(key,"location"));}
    }
    private static boolean connected() { return Net.serverPresent(); }
    public static void selected(MapMode next) {
        if (next==mode) return;
        mode=next;
        cards.cancel();
        if (panel==Panel.COUNTRY) showPanel(Panel.NONE);
    }
    public static void mapClick(String dimension,int x,int z) {
        query(dimension,x,z);
    }

    private static void query(String dimension,int x,int z) {
        if (!connected()) return;
        cards.select(dimension,x,z);
        retries=0;
    }

    public static void receive(MapHistoryNetwork.Reply next) {
        if (!isMap(screen()) || !cards.accept(next)) return;
        panel=Panel.COUNTRY;
        reply=next;
        entry=scroll=0;
    }

    private static void showPanel(Panel next) {
        cards.cancel();
        panel=next;
        scroll=0;
    }

    private static StrategyLayout layout(Object screen) {
        int contentHeight = panel!=Panel.COUNTRY ? 0 : mode==MapMode.SEASONS ? 160 : mode.environmental() ? 132 : 0;
        return StrategyLayout.of(width(screen),height(screen),contentHeight);
    }
    public static void observations(String json,long selected,long batch,int part,int total,Connection source) {
        try {
            Object connection=call(client(),"getConnection");
            if(connection==null||call(connection,"getConnection")!=source)return;
            session(source);
            if(observationConnection!=source){pages.clear();observationConnection=source;observations=List.of();ShipMapLayer.observations(List.of());}
            List<ShipObservation> rows=JSON.fromJson(json,new TypeToken<List<ShipObservation>>(){}.getType());
            pages.accept(batch,part,total,rows).ifPresent(view->{observations=view;ShipMapLayer.observations(observations);});
        }catch(RuntimeException invalid){message="Пошкоджені відомості про кораблі";}
    }
    public static void attachConnection(Connection source){session(source);}
    public static void reconView(List<ShipObservation> rows){observations=List.copyOf(rows);}
    private static void act(Runnable action){try{message="";action.run();}catch(RuntimeException failure){message=Objects.toString(failure.getMessage(),"Дія недоступна");}}
    private static void button(Object g,String label,int x,int y,int width,boolean active,Runnable action,int mx,int my) {
        boolean hover=mx>=x&&mx<x+width&&my>=y&&my<y+18;
        fill(g,x,y,x+width,y+18,active?0xff5f431f:hover?0xff4a3720:0xff30241a);
        int edge=active||hover?0xffe8c77e:0xff8a6a3e;
        fill(g,x,y,x+width,y+1,edge);fill(g,x,y+17,x+width,y+18,edge);fill(g,x,y,x+1,y+18,edge);fill(g,x+width-1,y,x+width,y+18,edge);
        text(g,trim(label,width-8),x+4,y+5,active?0xffe9d5a5:0xffd5cfbe);
        hits.add(new Hit(x,y,width,18,action));
    }
    private static void label(Object g,String value,int y,int width,int color){text(g,trim(value,width-20),16,y,color);}
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        Object screen=call(event,"getScreen");if(!isMap(screen))return;if(bound!=screen)opened(screen);
        Object g=call(event,"getGuiGraphics");int mx=event.getMouseX(),my=event.getMouseY();var layout=layout(screen);hits.clear();
        // a country's card opens in the same corner: these panels make room for it
        Object chosen=call(screen,"selected");
        if(chosen!=null&&!chosen.equals(country)&&panel!=Panel.NONE)showPanel(Panel.NONE);
        country=chosen;
        if (panel!=Panel.NONE) drawPanel(g,layout,mx,my);
        if(!message.isEmpty()) {
            int y=layout.height()-45;fill(g,6,y-3,Math.min(layout.width()-6,480),y+14,0xe02d2020);text(g,trim(message,layout.width()-30),12,y,0xffdfb28e);
        }
    }
    private static void drawPanel(Object g,StrategyLayout layout,int mx,int my) {
        int left=StrategyLayout.LEFT, top=layout.panelTop(), right=left+layout.panelWidth(), bottom=layout.panelBottom();
        if (bottom<=top+26) return;
        fill(g,left,top,right,bottom,0xff1c1511);
        fill(g,left,top,right,top+27,0xff2c2118);
        fill(g,left,top,right,top+1,0xffb99a61);
        fill(g,left,top+26,right,top+27,0xff5c4730);
        String title=mode.environmental()?mode.label:"Володіння та правителі";
        label(g,title,top+10,layout.panelWidth()-34,0xffe5ca92);
        button(g,"×",right-25,top+4,20,false,()->showPanel(Panel.NONE),mx,my);
        int first=hits.size();
        call(g,"enableScissor",left,top+27,right,bottom);
        try {
            country(g,layout,mx,my);
        } finally {
            call(g,"disableScissor");
            hits.subList(first,hits.size()).removeIf(hit->hit.y()<top+27 || hit.y()+hit.height()>bottom);
        }
    }

    private static void country(Object g,StrategyLayout layout,int mx,int my) {
        int w=layout.panelWidth();
        if (reply==null) return;
        entry=Math.min(entry,reply.entries().size()-1);var selected=reply.entries().get(entry);
        if (mode.environmental()) {
            fill(g,14,68,w-2,91,0xff33271b);
            label(g,selected.name(),75,w,0xffefdca9);
            var lines=new ArrayList<String>();
            for(String paragraph:selected.detail().split("\\R")) lines.addAll(wrap(paragraph,w-22));
            int y=101, rows=layout.rows(y,15);
            scroll=Math.min(scroll,Math.max(0,lines.size()-rows));
            for(int i=scroll;i<lines.size()&&i<scroll+rows;i++){label(g,lines.get(i),y,w,0xffd8ccb2);y+=15;}
            return;
        }
        if(reply.entries().size()>1)button(g,(entry+1)+"/"+reply.entries().size()+" ›",w-63,62,61,false,()->{entry=(entry+1)%reply.entries().size();scroll=0;},mx,my);
        JsonObject profile;
        try{profile=selected.profile().isBlank()?new JsonObject():JsonParser.parseString(selected.profile()).getAsJsonObject();}
        catch(RuntimeException malformed){profile=new JsonObject();}
        label(g,selected.name(),67,w-60,0xffefdcaa);
        int color=profile.has("color")?profile.get("color").getAsInt():0xa68d57;
        var flag=profile.has("flag")?profile.getAsJsonObject("flag"):null;
        if(!HeraldryIcon.flag(g,flag,16,86,3)) {
            fill(g,19,88,49,126,0xff000000|color);fill(g,23,92,45,122,0xff263137);
            text(g,flag==null?"◆":"⚑",29,103,0xff000000|color);
        }
        text(g,trim(value(profile,"rank",mode.label),w-80),69,90,0xffdbca9b);
        text(g,trim(government(value(profile,"government","")),w-80),69,105,0xffa9c6c4);
        text(g,flag==null?"Колір володіння":"Державне знамено",69,120,0xff9eaa9f);
        var lines=new ArrayList<String>();
        if(profile.has("leaders")) {
            lines.add("КЕРІВНИЦТВО");
            for(var element:profile.getAsJsonArray("leaders")){var leader=element.getAsJsonObject();lines.add("@"+value(leader,"uuid","")+"|"+value(leader,"name","?")+"|"+value(leader,"role","Правитель"));}
            lines.add("");lines.add("Країна: "+value(profile,"country",selected.name()));
            lines.add("Столиця: "+value(profile,"capital","—"));lines.add("Сюзерен: "+value(profile,"overlord","—"));
            if(profile.has("towns"))lines.add("Міст: "+profile.get("towns").getAsString());
            if(profile.has("residents"))lines.add("Мешканців: "+profile.get("residents").getAsString());
            lines.add("Території: "+territory(value(profile,"territory","")));
        }
        lines.add("");lines.add("ВІДОМОСТІ СПОСТЕРЕЖЕННЯ");lines.addAll(wrap(selected.detail(),w-22));
        int y=143;scroll=Math.min(scroll,Math.max(0,lines.size()-1));
        for(int i=scroll;i<lines.size()&&y<layout.panelBottom()-18;i++) {
            String line=lines.get(i);
            if(line.startsWith("@")){String[] person=line.substring(1).split("\\|",3);if(person.length==3){
                HeraldryIcon.head(g,person[0],person[1],16,y);text(g,trim(person[1],w-48),37,y,0xffe8d4ac);
                text(g,trim(person[2],w-48),37,y+10,0xff96b1af);y+=27;continue;}}
            label(g,line,y,w,line.equals(line.toUpperCase(Locale.ROOT))?0xffb99a61:0xffc6cebf);y+=17;
        }
    }
    private static String value(JsonObject row,String key,String fallback){return row.has(key)&&!row.get(key).isJsonNull()?row.get(key).getAsString():fallback;}
    private static String government(String key){return switch(key){case "REPUBLIC"->"Республіка";case "TRIBAL_COUNCIL"->"Племінна рада";case "MONARCHY"->"Монархія";case "ABSOLUTE_MONARCHY"->"Абсолютна монархія";case "SULTANATE"->"Султанат";case "MILITARY_ORDER"->"Військовий орден";default->key.isEmpty()?"Збережена розвідка":key;};}
    private static String territory(String key){return switch(key){case "FEUDAL"->"Феодальні";case "DIRECT"->"Пряме управління";case "AUTONOMOUS"->"Автономні";case "FEDERAL"->"Федеративні";default->key;};}
    private static List<String> wrap(String value,int width){
        var lines=new ArrayList<String>();for(String paragraph:value.replace('§',' ').split("\\n")) {
            String remaining=paragraph;while(!remaining.isEmpty()){String part=trim(remaining,width);if(part.isEmpty())break;
                int space=part.lastIndexOf(' ');if(part.length()<remaining.length()&&space>part.length()/2)part=part.substring(0,space);
                lines.add(part);remaining=remaining.substring(part.length()).stripLeading();}
        }return lines;
    }
    @SubscribeEvent public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        Object screen=call(event,"getScreen");if(!isMap(screen))return;
        double x=event.getMouseX(),y=event.getMouseY();
        if(event.getButton()==0)for(int i=hits.size()-1;i>=0;i--)if(hits.get(i).contains(x,y)) {
            var action=hits.get(i).action();
            hits.clear();
            act(action);
            event.setCanceled(true);
            return;
        }
        var layout=layout(screen);
        if (panel!=Panel.NONE && layout.panel(x,y)) event.setCanceled(true);
    }
    @SubscribeEvent public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        Object screen=call(event,"getScreen");if(!isMap(screen))return;
        var layout=layout(screen);
        int direction=event.getScrollDeltaY()>0?-1:1;
        if (panel!=Panel.NONE&&layout.panel(event.getMouseX(),event.getMouseY())) {
            scroll=Math.max(0,scroll+direction);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre event) {
        if(!isMap(call(event,"getScreen")))return;
        if (event.getKeyCode()!=256 || panel==Panel.NONE) return;
        showPanel(Panel.NONE);
        event.setCanceled(true);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        
        Object connection=call(client(),"getConnection");
        session(connection==null?null:(Connection)call(connection,"getConnection"));
        if(connection==null)return;
        Object level=field(client(),"level");
        if(level!=null) {
            String dimension=Objects.toString(call(call(level,"dimension"),"location"));
            if(!cardDimension.equals(dimension)) {
                cardDimension=dimension;lastDimension=dimension;
                showPanel(Panel.NONE);cards.clear();reply=null;
            }
        }
        if (!isMap(screen())) cards.cancel();
        var pending=cards.pending();
        long now=System.currentTimeMillis();
        if (pending!=null && now>=nextQueryAt) {
            if (retries>=3 || !connected()) cards.cancel();
            else {
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(pending);
                retries++;
                nextQueryAt=now+900;
            }
        }
        ShipReconClient.tick();
        if(++ticks%5==0)ShipMapLayer.refresh();
    }
    private static void session(Connection next) {
        if(sessionConnection==next)return;
        bound=null;showPanel(Panel.NONE);cards.clear();nextQueryAt=0;reply=null;observations=List.of();message="";
        pages.clear();observationConnection=null;hits.clear();cardDimension="";retries=0;
        ShipMapLayer.clear();ShipReconClient.clear();HeraldryIcon.clear();sessionConnection=next;
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {ShipReconClient.hud(event);}
}
