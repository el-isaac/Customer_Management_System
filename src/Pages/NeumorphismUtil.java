package Pages;

import javafx.scene.Node;
import javafx.scene.effect.*;
import javafx.scene.paint.Color;

public class NeumorphismUtil {

    public static void apply(Node node, boolean isInset){
        if(isInset){
            // Inner dark shadow
            InnerShadow darkInner = new InnerShadow();
            darkInner.setBlurType(BlurType.THREE_PASS_BOX);
            darkInner.setOffsetX(3);
            darkInner.setOffsetY(3);
            darkInner.setRadius(8);
            darkInner.setColor(Color.web("#A3B1C6", 0.8));

            // Inner Light Highlight
            InnerShadow lightInner = new InnerShadow();
            lightInner.setBlurType(BlurType.THREE_PASS_BOX);
            lightInner.setOffsetX(-2);
            lightInner.setOffsetY(-2);
            lightInner.setRadius(5);
            lightInner.setColor(Color.WHITE);

            darkInner.setInput(lightInner);
            node.setEffect(darkInner);

        }else {
            // Outer dark shadow (Raised effect)
            DropShadow darkOuter = new DropShadow(
                    BlurType.THREE_PASS_BOX,
                    Color.web("#A3B1C6", 0.8),
                    10, 0, 5, 5
            );

            DropShadow lightOuter = new DropShadow(
                    BlurType.THREE_PASS_BOX,
                    Color.WHITE,
                    10, 0, -5,-5
            );

            darkOuter.setInput(lightOuter);
            node.setEffect(darkOuter);
        }
    }
}
