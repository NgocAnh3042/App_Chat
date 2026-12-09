package com.example.social_network_application.Client.UI;

import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;

/**
 * Cấu hình hỗ trợ cuộn chuột mượt cho các ScrollPane trong JavaFX.
 */
public final class ScrollPaneHelper {
    private ScrollPaneHelper() {}

    public static void configureMouseWheelScroll(ScrollPane sp) {
        if (sp == null) return;
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (sp.getContent() == null || event.getDeltaY() == 0) return;
            double contentHeight = sp.getContent().getBoundsInLocal().getHeight();
            double viewportHeight = sp.getViewportBounds().getHeight();
            if (contentHeight > viewportHeight && viewportHeight > 0) {
                double scrollable = contentHeight - viewportHeight;
                double delta = -event.getDeltaY() * 2.5 / scrollable;
                double next = Math.max(0.0, Math.min(1.0, sp.getVvalue() + delta));
                sp.setVvalue(next);
                event.consume();
            }
        });
    }
}
