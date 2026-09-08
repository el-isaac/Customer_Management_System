package Pages;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.paint.Color;
import javafx.util.Duration;

public class NeumorphismUtil {

    /**
     * Applies a smooth animated transition between raised and inset neumorphism on hover.
     */
    public static void applyWithHover(Node node) {
        // DoubleProperty tracking animation progress: 0.0 = Raised, 1.0 = Inset
        DoubleProperty progress = new SimpleDoubleProperty(0.0);

        // 1. Prepare Shadow Effects
        // Outer Raised Shadows
        DropShadow darkOuter = new DropShadow(BlurType.GAUSSIAN, Color.web("#9AA9BA", 0.35), 10, 0, 4, 4);

        DropShadow lightOuter = new DropShadow(BlurType.GAUSSIAN, Color.web("#FFFFFF", 0.75), 10, 0, -4, -4);

        // Inner Inset Shadows
        InnerShadow darkInner = new InnerShadow(BlurType.GAUSSIAN, Color.web("#9AA9BA", 0.0), 0, 0, 0, 0);
        InnerShadow lightInner = new InnerShadow(BlurType.GAUSSIAN, Color.web("#FFFFFF", 0.0), 0, 0, 0, 0);

        // Chain the 4 shadow layers into a single effect stack
        darkInner.setInput(lightInner);
        lightOuter.setInput(darkInner);
        darkOuter.setInput(lightOuter);
        node.setEffect(darkOuter);

        // 2. Setup Animation Timelines (200ms duration for responsive feel)
        Timeline hoverOn = new Timeline(
                new KeyFrame(Duration.millis(200), new KeyValue(progress, 1.0))
        );
        Timeline hoverOff = new Timeline(
                new KeyFrame(Duration.millis(200), new KeyValue(progress, 0.0))
        );

        // 3. Listener: Dynamically cross-fade parameters as progress shifts (0.0 -> 1.0)
        progress.addListener((obs, oldVal, newVal) -> {
            double p = newVal.doubleValue(); // 0.0 (Raised) -> 1.0 (Inset)

            // Fade OUT outer shadows
            darkOuter.setColor(Color.web("#9AA9BA", 0.35 * (1 - p)));
            darkOuter.setOffsetX(4 * (1 - p));
            darkOuter.setOffsetY(4 * (1 - p));
            darkOuter.setRadius(10 * (1 - p));

            lightOuter.setColor(Color.web("#FFFFFF", 0.55 * (1 - p)));
            lightOuter.setOffsetX(-4 * (1 - p));
            lightOuter.setOffsetY(-4 * (1 - p));
            lightOuter.setRadius(10 * (1 - p));

            // Fade IN inner shadows
            darkInner.setColor(Color.web("#9AA9BA", 0.35 * p));
            darkInner.setOffsetX(2 * p);
            darkInner.setOffsetY(2 * p);
            darkInner.setRadius(6 * p);

            lightInner.setColor(Color.web("#FFFFFF", 0.55 * p));
            lightInner.setOffsetX(-2 * p);
            lightInner.setOffsetY(-2 * p);
            lightInner.setRadius(6 * p);
        });

        // 4. Trigger Timelines on Hover
        node.hoverProperty().addListener((obs, wasHovered, isHovered) -> {
            if (isHovered) {
                hoverOff.stop();
                hoverOn.playFromStart();
            } else {
                hoverOn.stop();
                hoverOff.playFromStart();
            }
        });
    }

    /**
     * Static non-animated fall-back method.
     */
    public static void apply(Node node, boolean isInset) {
        if (isInset) {
            InnerShadow darkInner = new InnerShadow(BlurType.GAUSSIAN, Color.web("#9AA9BA", 0.35), 6, 0, 2, 2);
            InnerShadow lightInner = new InnerShadow(BlurType.GAUSSIAN, Color.web("#FFFFFF", 0.55), 6, 0, -2, -2);
            darkInner.setInput(lightInner);
            node.setEffect(darkInner);
        } else {
            DropShadow darkOuter = new DropShadow(BlurType.GAUSSIAN, Color.web("#9AA9BA", 0.35), 10, 0, 4, 4);
            DropShadow lightOuter = new DropShadow(BlurType.GAUSSIAN, Color.web("#FFFFFF", 0.55), 10, 0, -4, -4);
            darkOuter.setInput(lightOuter);
            node.setEffect(darkOuter);
        }
    }
}