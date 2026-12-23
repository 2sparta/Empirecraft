package net.minecraft.client.gui.components.events;

public abstract class AbstractContainerEventHandler implements ContainerEventHandler {
    public final boolean isDragging() { return false; }
    public final void setDragging(boolean dragging) {}
    public GuiEventListener getFocused() { return null; }
    public void setFocused(GuiEventListener listener) {}
    public void setFocused(boolean focused) {}
    public boolean isFocused() { return false; }
}
