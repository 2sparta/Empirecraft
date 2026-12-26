package ua.empirecraft.townymap.client;

/** Shared drawing and hit bounds at each GUI scale. */
public record StrategyLayout(int width,int height,int panelWidth,int panelTop,int panelBottom) {
    public static final int LEFT = 6;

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

    public boolean panel(double x,double y){return x>=LEFT&&x<panelWidth+LEFT&&y>=panelTop&&y<panelBottom;}
    public int rows(int start,int spacing){return Math.max(1,(panelBottom-start-8)/spacing);}
}
