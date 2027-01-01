package slimeknights.tconstruct.library.tools.helper;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The transform abilities keep the names NeoForge 26.2 gave them ({@code ItemAbilities}), since modifier JSON (Tinkers' and datapacks') names
 * them in {@code tool_action}. 26.3 removed those constants, so Tinkers declares them itself; a renamed one would break every
 * {@code tool_action} using it without an error at load.
 */
class ToolActionTransformsTest {
  @Test
  void abilitiesKeepTheNeoForge262Names() {
    assertThat(ToolActionTransforms.AXE_STRIP.name()).isEqualTo("axe_strip");
    assertThat(ToolActionTransforms.AXE_SCRAPE.name()).isEqualTo("axe_scrape");
    assertThat(ToolActionTransforms.AXE_WAX_OFF.name()).isEqualTo("axe_wax_off");
    assertThat(ToolActionTransforms.SHOVEL_FLATTEN.name()).isEqualTo("shovel_flatten");
    // NeoForge 26.2 ItemAbilities.HOE_TILL = ItemAbility.get("till"), not "hoe_till"
    assertThat(ToolActionTransforms.HOE_TILL.name()).isEqualTo("till");
  }
}
