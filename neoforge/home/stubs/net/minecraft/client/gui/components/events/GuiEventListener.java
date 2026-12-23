package net.minecraft.client.gui.components.events;

import net.minecraft.client.gui.components.TabOrderedElement;

public interface GuiEventListener extends TabOrderedElement {
    default void mouseMoved(double mouseX, double mouseY) {}
    default boolean mouseClicked(double mouseX, double mouseY, int button) { return false; }
    default boolean mouseReleased(double mouseX, double mouseY, int button) { return false; }
    default boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) { return false; }
    default boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) { return false; }
    default boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    default boolean keyReleased(int keyCode, int scanCode, int modifiers) { return false; }
    default boolean charTyped(char codePoint, int modifiers) { return false; }
    void setFocused(boolean focused);
    boolean isFocused();
}
