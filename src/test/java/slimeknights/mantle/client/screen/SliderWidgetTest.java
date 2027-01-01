package slimeknights.mantle.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import slimeknights.mantle.Mantle;

import static org.assertj.core.api.Assertions.assertThat;

/** Mantle's slider through the mouse buttons of {@link InputConstants}: only the left one may move it */
class SliderWidgetTest {
  private static final Identifier TEXTURE = Mantle.getResource("test");

  /** Clicks the bar below the slider and returns the value after it */
  private static int clickBar(int button) {
    ElementScreen part = new ElementScreen(TEXTURE, 0, 0, 10, 10, 256, 256);
    SliderWidget slider = new SliderWidget(part, part, part, part, part, new ScalableElementScreen(TEXTURE, 0, 0, 10, 100, 256, 256));
    slider.setSliderParameters(0, 5, 1);
    slider.handleMouseClicked(5, 80, button);
    slider.update(5, 80);
    return slider.getValue();
  }

  @Test
  void leftClickOnTheBarMovesTheSlider() {
    assertThat(clickBar(InputConstants.MOUSE_BUTTON_LEFT)).isEqualTo(1);
  }

  @Test
  void otherButtonsDoNothing() {
    assertThat(clickBar(InputConstants.MOUSE_BUTTON_RIGHT)).isZero();
    assertThat(clickBar(InputConstants.MOUSE_BUTTON_MIDDLE)).isZero();
  }
}
