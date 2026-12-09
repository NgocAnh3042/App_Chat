package com.example.social_network_application.Client;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.util.Duration;
import javafx.scene.paint.Paint;
import javafx.beans.property.ObjectProperty;

public class HoverEffectUtil {

    public static void applySmoothColorTransition(Node node,
                                                  Paint startColor,
                                                  Paint hoverColor,
                                                  Duration duration) {
        if (!(node instanceof javafx.scene.shape.Shape shape)) return;

        ObjectProperty<Paint> fillProperty = shape.fillProperty();

        Timeline hoverIn = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(fillProperty, startColor)),
                new KeyFrame(duration, new KeyValue(fillProperty, hoverColor))
        );

        Timeline hoverOut = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(fillProperty, hoverColor)),
                new KeyFrame(duration, new KeyValue(fillProperty, startColor))
        );

        node.setOnMouseEntered(e -> hoverIn.playFromStart());
        node.setOnMouseExited(e -> hoverOut.playFromStart());
    }
}
