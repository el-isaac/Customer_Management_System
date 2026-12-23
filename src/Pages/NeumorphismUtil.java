package Pages;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.effect.InnerShadow;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/**
 * Soft-UI ("neumorphism") shadows for JavaFX nodes.
 *
 * <p>The shadows are designed for the base color {@code -main-color: #E0E5EC} from styles.css.
 * If you change that color, adjust DARK below as well.
 *
 * <p>Important: do not set {@code -fx-effect} in the stylesheet for nodes that use this class.
 * An effect from CSS wins over an effect set from code.
 */
public final class NeumorphismUtil {

    // =====================================================================
    //  Design tokens - tune the whole look here
    // =====================================================================
    private static final Color DARK = Color.web("#A3B1C6");   // shadow side
    private static final Color LIGHT = Color.WHITE;           // highlight side

    private static final double DARK_ALPHA = 0.50;            // strength of the dark shadow
    private static final double LIGHT_ALPHA = 0.80;           // strength of the highlight

    // raised (buttons, cards, panels)
    private static final double RAISED_OFFSET = 4;
    private static final double RAISED_RADIUS = 10;

    // extra size of the raised shadow while hovering ("lift")
    private static final double LIFT_OFFSET = 1.5;
    private static final double LIFT_RADIUS = 3;

    // inset (inputs, tables, pressed state)
    private static final double INSET_OFFSET = 2;
    private static final double INSET_RADIUS = 6;

    /**
     * false: hover lifts the element slightly, pressing the mouse button pushes it in (recommended).
     * true : hover already pushes it in (the previous behaviour).
     */
    private static final boolean HOVER_PRESSES_IN = false;

    private static final Duration ANIMATION_TIME = Duration.millis(160);

    private NeumorphismUtil() {
    }

    // =====================================================================
    //  Public API
    // =====================================================================

    /**
     * Static (not animated) effect: raised or inset.
     */
    public static void apply(Node node, boolean isInset) {
        node.setEffect(isInset ? insetEffect() : raisedEffect());
    }

    /**
     * Raised element that reacts to the mouse: lifts on hover and is pushed in while pressed.
     */
    public static void applyWithHover(Node node) {
        // inner shadows: invisible at rest, fade in while pressed
        InnerShadow lightInner = new InnerShadow(BlurType.GAUSSIAN, withAlpha(LIGHT, 0), 0, 0, 0, 0);
        InnerShadow darkInner = new InnerShadow(BlurType.GAUSSIAN, withAlpha(DARK, 0), 0, 0, 0, 0);
        darkInner.setInput(lightInner);

        // outer shadows: both are calculated from the element itself (not from each other)
        DropShadow darkOuter = new DropShadow(BlurType.GAUSSIAN, withAlpha(DARK, DARK_ALPHA),
                RAISED_RADIUS, 0, RAISED_OFFSET, RAISED_OFFSET);
        DropShadow lightOuter = new DropShadow(BlurType.GAUSSIAN, withAlpha(LIGHT, LIGHT_ALPHA),
                RAISED_RADIUS, 0, -RAISED_OFFSET, -RAISED_OFFSET);
        darkOuter.setInput(darkInner);
        lightOuter.setInput(darkInner);

        node.setEffect(new Blend(BlendMode.SRC_OVER, lightOuter, darkOuter));

        Animator hover = new Animator();
        Animator press = new Animator();

        Runnable update = () -> {
            double h = hover.value.get();    // 0 = idle,    1 = mouse over
            double p = press.value.get();    // 0 = released, 1 = pressed

            double sink = HOVER_PRESSES_IN ? Math.max(h, p) : p;     // how far the element is pushed in
            double raised = 1 - sink;                                // how much outer shadow is left
            double lift = HOVER_PRESSES_IN ? 0 : h * raised;         // slightly bigger shadow on hover

            double offset = (RAISED_OFFSET + LIFT_OFFSET * lift) * raised;
            double radius = (RAISED_RADIUS + LIFT_RADIUS * lift) * raised;

            darkOuter.setColor(withAlpha(DARK, DARK_ALPHA * raised));
            darkOuter.setOffsetX(offset);
            darkOuter.setOffsetY(offset);
            darkOuter.setRadius(radius);

            lightOuter.setColor(withAlpha(LIGHT, LIGHT_ALPHA * raised));
            lightOuter.setOffsetX(-offset);
            lightOuter.setOffsetY(-offset);
            lightOuter.setRadius(radius);

            darkInner.setColor(withAlpha(DARK, DARK_ALPHA * sink));
            darkInner.setOffsetX(INSET_OFFSET * sink);
            darkInner.setOffsetY(INSET_OFFSET * sink);
            darkInner.setRadius(INSET_RADIUS * sink);

            lightInner.setColor(withAlpha(LIGHT, LIGHT_ALPHA * sink));
            lightInner.setOffsetX(-INSET_OFFSET * sink);
            lightInner.setOffsetY(-INSET_OFFSET * sink);
            lightInner.setRadius(INSET_RADIUS * sink);
        };

        hover.value.addListener((obs, oldVal, newVal) -> update.run());
        press.value.addListener((obs, oldVal, newVal) -> update.run());

        node.hoverProperty().addListener((obs, wasHovered, isHovered) -> hover.to(isHovered ? 1 : 0));
        node.pressedProperty().addListener((obs, wasPressed, isPressed) -> press.to(isPressed ? 1 : 0));
    }

    // =====================================================================
    //  Effects
    // =====================================================================
    private static Effect raisedEffect() {
        DropShadow dark = new DropShadow(BlurType.GAUSSIAN, withAlpha(DARK, DARK_ALPHA),
                RAISED_RADIUS, 0, RAISED_OFFSET, RAISED_OFFSET);
        DropShadow light = new DropShadow(BlurType.GAUSSIAN, withAlpha(LIGHT, LIGHT_ALPHA),
                RAISED_RADIUS, 0, -RAISED_OFFSET, -RAISED_OFFSET);
        // Blend instead of chaining: the dark shadow must not be cast by the white highlight
        return new Blend(BlendMode.SRC_OVER, light, dark);
    }

    private static Effect insetEffect() {
        InnerShadow dark = new InnerShadow(BlurType.GAUSSIAN, withAlpha(DARK, DARK_ALPHA),
                INSET_RADIUS, 0, INSET_OFFSET, INSET_OFFSET);
        InnerShadow light = new InnerShadow(BlurType.GAUSSIAN, withAlpha(LIGHT, LIGHT_ALPHA),
                INSET_RADIUS, 0, -INSET_OFFSET, -INSET_OFFSET);
        dark.setInput(light);
        return dark;
    }

    // =====================================================================
    //  Helpers
    // =====================================================================
    private static Color withAlpha(Color color, double alpha) {
        double a = Math.max(0, Math.min(1, alpha));
        return Color.color(color.getRed(), color.getGreen(), color.getBlue(), a);
    }

    /** A value that glides to a target (0..1); a new target interrupts the running animation. */
    private static final class Animator {
        final DoubleProperty value = new SimpleDoubleProperty(0);
        private Timeline timeline;

        void to(double target) {
            if (timeline != null) timeline.stop();
            timeline = new Timeline(new KeyFrame(ANIMATION_TIME,
                    new KeyValue(value, target, Interpolator.EASE_BOTH)));
            timeline.play();
        }
    }
}
