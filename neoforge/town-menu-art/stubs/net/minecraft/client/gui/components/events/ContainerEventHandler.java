package net.minecraft.client.gui.components.events;

public interface ContainerEventHandler extends GuiEventListener {
    java.util.List<? extends GuiEventListener> children();
    boolean isDragging();
    void setDragging(boolean dragging);
    GuiEventListener getFocused();
    void setFocused(GuiEventListener listener);
}
