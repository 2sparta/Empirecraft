package ua.empirecraft.townymap.client;

/** Shared drawing and hit bounds at each GUI scale. */
public record StrategyLayout(int width,int height,int panelWidth,int panelTop,int panelBottom) {
    public static final int LEFT = 6, TOP = 4, ROW = 20, MENU_TOP = 30;
    private static final int GAP = 4;

    public static StrategyLayout of(int width,int height) {
        return of(width,height,0);
    }

    public static StrategyLayout of(int width,int height,int contentHeight) {
        int panelWidth = Math.max(1, Math.min(width-2*LEFT, Math.max(188, Math.min(278, width*2/5))));
        int top = 31;
        int bottom = Math.max(top, height-31);
        if (contentHeight > 0) bottom = Math.min(bottom, top+contentHeight);
        return new StrategyLayout(width,height,panelWidth,top,bottom);
    }

    /** Three buttons; the right part of the bar belongs to the map itself. */
    public int toolWidth(int index) {
        return Math.max(1, Math.min(66, (width-2*LEFT-210-2*GAP)/3));
    }

    public int toolLeft(int index) {
        return LEFT+index*(toolWidth(0)+GAP);
    }

    public int menuWidth() {
        return Math.max(1, Math.min(174, width-2*LEFT));
    }

    public int menuRows(int count) {
        return Math.max(0, Math.min(count, (height-MENU_TOP-LEFT)/ROW));
    }

    public boolean menu(int count,double x,double y) {
        return x>=LEFT&&x<LEFT+menuWidth()&&y>=MENU_TOP&&y<MENU_TOP+menuRows(count)*ROW;
    }

    public boolean panel(double x,double y){return x>=LEFT&&x<panelWidth+LEFT&&y>=panelTop&&y<panelBottom;}
    public boolean toolbar(double x,double y){return x>=LEFT&&x<toolLeft(2)+toolWidth(2)&&y>=TOP&&y<TOP+18;}
    public int rows(int start,int spacing){return Math.max(1,(panelBottom-start-8)/spacing);}
}
