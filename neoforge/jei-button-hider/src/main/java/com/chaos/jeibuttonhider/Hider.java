package com.chaos.jeibuttonhider;

import mezz.jei.common.Internal;
import mezz.jei.gui.overlay.ConfigButtonController;
import mezz.jei.gui.overlay.bookmarks.BookmarkButtonController;
import mezz.jei.gui.overlay.bookmarks.history.LookupHistoryButtonController;

public final class Hider {
    private Hider() {}

    public static boolean alwaysHidden() {
        try {
            return JeiButtonHider.MODE.get() == JeiButtonHider.Mode.ALWAYS;
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static boolean hide(Object controller) {
        if (!(controller instanceof ConfigButtonController
                || controller instanceof BookmarkButtonController
                || controller instanceof LookupHistoryButtonController)) {
            return false;
        }
        JeiButtonHider.Mode mode;
        try {
            mode = JeiButtonHider.MODE.get();
        } catch (IllegalStateException e) {
            mode = JeiButtonHider.Mode.WHEN_OVERLAY_HIDDEN;
        }
        switch (mode) {
            case ALWAYS:
                return true;
            case NEVER:
                return false;
            default:
                try {
                    return !Internal.getClientToggleState().isOverlayEnabled();
                } catch (RuntimeException e) {
                    return false;
                }
        }
    }
}
