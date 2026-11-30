package ua.empirecraft.armor.client;
import net.minecraft.client.gui.components.AbstractWidget;

public final class PanelShift {
    public static final Boolean FALSE = Boolean.FALSE;
    private PanelShift() {}

    public static void shift(Iterable<?> children, int delta) {
        if (delta == 0) return;
        for (Object child : children) {
            if (child instanceof AbstractWidget widget) widget.setX(widget.getX() + delta);
        }
    }
}
