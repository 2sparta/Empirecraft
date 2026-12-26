import ua.empirecraft.launcherclient.HomeLayout;

public class HomeLayoutTest {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        int[][] sizes = {{320,240},{427,240},{455,256},{480,270},{640,360},{960,540},{1280,720},{1920,1080},{1067,300},{320,600}};
        for (int[] size : sizes) {
            for(boolean close:new boolean[]{true,false}) {
            var l = HomeLayout.of(size[0], size[1],close);
            String context = size[0]+"x"+size[1];
            require(l.buttonX() >= 0 && l.buttonX()+l.buttonWidth() < l.stageLeft(), context+" navigation overlaps character stage");
            require(l.buttonY(0) >= l.margin()+70, context+" navigation overlaps heading");
            require(l.buttonY(HomeLayout.BUTTONS-1)+l.buttonHeight() < size[1]-l.margin(), context+" navigation clips bottom");
            require(l.buttonY(HomeLayout.BUTTONS-1)+l.buttonHeight() < l.addressY()-12, context+" address label overlaps quit button");
            require(l.addressY()+18 < size[1]-l.margin(), context+" address field clips bottom");
            require(l.feetY()-l.scale()*2.2 >= l.clipTop()-2, context+" head clips top");
            require(l.characterX()-l.scale()*.65 >= l.stageLeft(), context+" model overlaps navigation");
            require(l.characterX()+l.scale()*.65 <= l.stageRight(), context+" model clips right");
            require(l.clipBottom() < l.appearanceY()-48, context+" portrait overlaps appearance controls");
            require(!close || l.feetY()>l.clipBottom(),context+" waist portrait must crop lower body");
            require(close || l.feetY()<l.clipBottom(),context+" full body feet must be visible");
            require(l.characterX()-l.appearanceWidth()-3 >= l.stageLeft(), context+" skin button clips left");
            require(l.characterX()+l.appearanceWidth()+3 <= l.stageRight(), context+" cape button clips right");
            require(l.appearanceY()+22 <= size[1]-8, context+" appearance controls clip bottom");
            require(l.onCharacter(l.characterX(), (l.clipTop()+l.clipBottom())/2), context+" drag misses torso");
            for (boolean cape : new boolean[] {false, true}) {
              for (int offset : new int[] {-200, size[0] + size[1]}) {
                var preview = HomeLayout.editorPreview(size[0], size[1], cape, offset, offset, 200);
                require(preview.feet()-preview.scale()*2.2 >= (cape ? 27 : 51), context+" editor head clips top");
                require(preview.x()+preview.scale()*.65 <= size[0]-7, context+" editor model clips right");
                require(preview.feet() <= size[1]-(cape ? 43 : 122), context+" editor model covers toolbar");
                require(preview.scale() <= 200, context+" editor enlarges user's scale");
                require(preview.x()-preview.scale()*.65 >= size[0]*3/4-1, context+" editor model covers library");
              }
            }
            require(!l.onCharacter(l.buttonX(), l.buttonY(0)), context+" navigation starts a model drag");
        }
        }
        System.out.println("HOME_LAYOUT_PASS "+sizes.length+" sizes");
    }
}
