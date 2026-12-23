package com.mojang.blaze3d.platform;

public interface WindowEventHandler {
    void setWindowActive(boolean active);
    void resizeDisplay();
    void cursorEntered();
}
