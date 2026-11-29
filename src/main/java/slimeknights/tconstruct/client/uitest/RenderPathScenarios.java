package slimeknights.tconstruct.client.uitest;

import com.google.common.collect.Ordering;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.ARGB;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import slimeknights.mantle.client.uitest.UiTestContext;
import slimeknights.mantle.client.uitest.UiTestScenario;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.gadgets.TinkerGadgets;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.tools.item.armor.ModifiableArmorItem;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.MaterialIds;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import static slimeknights.mantle.client.uitest.UiTestTags.GUI;
import static slimeknights.mantle.client.uitest.UiTestTags.RENDER;
import static slimeknights.mantle.client.uitest.UiTestTags.WORLD;

/**
 * Part of the 26.2 render path scenarios backported with the post-M8 patch: the frame region helpers {@link ClientExtensionScenarios} uses, and the
 * Tinkers mob effect icons in the HUD and the inventory (the carry and helmet charging extensions, registered on this line by the patch). 26.1.2 draws
 * them through the deprecated {@code render*} hooks, which NeoForge's {@code extract*} bridge calls with an offset position ({@code -3, -3} in the
 * HUD, {@code y - 7} in the inventory) that the extensions add back.
 */
final class RenderPathScenarios {
  private RenderPathScenarios() {}

  static void register(Consumer<UiTestScenario> register) {
    register.accept(new EffectIconsHudScenario());
    register.accept(new EffectIconsInventoryScenario());
  }


  /* Frame helpers */

  /** Pixel counts of a frame region */
  record RegionStats(int matching, int total, int distinctColors, double redDeviation, int averageColor) {
    double share() {
      return matching / (double) total;
    }

    @Override
    public String toString() {
      return String.format(Locale.ROOT, "%d of %d pixels match (%.1f%%), %d distinct colors, red deviation %.2f, average #%06X",
                           matching, total, share() * 100, distinctColors, redDeviation, averageColor & 0xFFFFFF);
    }
  }

  /** Fewest pixels a checked region may have: a smaller one (e.g. a face projected edge on) would pass a "no pixels match" control trivially */
  static final int MIN_REGION_PIXELS = 16;

  /**
   * Pixel bounds {@code x0, y0, x1, y1} (exclusive ends) of a region given in fractions of a frame of the given size
   * @throws IllegalStateException  if the region covers fewer than {@link #MIN_REGION_PIXELS} pixels
   */
  static int[] pixelBounds(float[] region, int width, int height, String description) {
    int x0 = Math.round(region[0] * width), y0 = Math.round(region[1] * height);
    int x1 = Math.round(region[2] * width), y1 = Math.round(region[3] * height);
    long area = (long) Math.max(0, x1 - x0) * Math.max(0, y1 - y0);
    if (area < MIN_REGION_PIXELS) {
      throw new IllegalStateException(String.format(Locale.ROOT, "%s: the region [%d,%d..%d,%d] covers %d pixels, fewer than %d, so its check proves nothing",
                                                    description, x0, y0, x1, y1, area, MIN_REGION_PIXELS));
    }
    return new int[] {x0, y0, x1, y1};
  }

  /** Counts the pixels of a region given in fractions of the frame that pass the test, logging the result to recalibrate */
  static RegionStats regionStats(NativeImage image, float[] region, String description, IntPredicate test) {
    int[] bounds = pixelBounds(region, image.getWidth(), image.getHeight(), description);
    int x0 = bounds[0], y0 = bounds[1], x1 = bounds[2], y1 = bounds[3];
    int matching = 0;
    long red = 0, redSquared = 0, green = 0, blue = 0;
    Set<Integer> colors = new HashSet<>();
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        int color = image.getPixel(x, y);
        int r = ARGB.red(color);
        red += r;
        redSquared += (long) r * r;
        green += ARGB.green(color);
        blue += ARGB.blue(color);
        colors.add(color & 0xFFFFFF);
        if (test.test(color)) {
          matching++;
        }
      }
    }
    int total = (x1 - x0) * (y1 - y0);
    double meanRed = red / (double) total;
    RegionStats stats = new RegionStats(matching, total, colors.size(), Math.sqrt(Math.max(0, redSquared / (double) total - meanRed * meanRed)),
                                        ARGB.color((int) (red / total), (int) (green / total), (int) (blue / total)));
    TConstruct.LOG.info("{} in [{},{}..{},{}]: {}", description, x0, y0, x1, y1, stats);
    return stats;
  }


  /* Effect icons */

  /** Tinkers mob effect icon sprites and the helmet that makes the charging effect draw its bar */
  private static final Identifier CARRY_3 = TConstruct.getResource("textures/gui/sprites/mob_effect/carry_3.png");
  private static final Identifier HELMET_CHARGING = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging.png");
  private static final Identifier HELMET_CHARGING_BAR = TConstruct.getResource("textures/gui/sprites/mob_effect/helmet_charging_bar.png");
  /** Draw time stored on the helmet, and the charging effect duration: the bar covers (220 - duration) * 18 / 200 rows, 5 to 11 while this runs */
  private static final int DRAWTIME = 200, CHARGING_DURATION = 160;
  /** Allowed difference per channel between a sprite texel and the frame */
  private static final int TEXEL_TOLERANCE = 12;

  /** Gives the player the carry effect at level 3 (third icon) and, optionally, the helmet charging effect with a helmet that draws its bar */
  private static void applyEffects(UiTestContext ctx, boolean charging) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      // the helmet must reach the client: no block menu of an earlier scenario left open on the server
      ClientExtensionScenarios.closeServerMenu(player);
      player.removeAllEffects();
      // no particles (the icon shows either way): a colored effect particle in front of the camera could cover the icons
      player.addEffect(new MobEffectInstance(TinkerGadgets.carryEffect, 6000, 2, false, false, true));
      if (charging) {
        ModifiableArmorItem item = TinkerTools.plateArmor.get(ArmorType.HELMET);
        ToolStack helmet = ToolStack.createTool(item, item.getToolDefinition(), MaterialNBT.of(MaterialVariant.of(MaterialIds.iron, ""), MaterialVariant.of(MaterialIds.iron, "")));
        helmet.getPersistentData().putInt(GeneralInteractionModifierHook.KEY_DRAWTIME, DRAWTIME);
        player.setItemSlot(EquipmentSlot.HEAD, helmet.createStack());
        // as HelmetChargingEffect#startUsingHelmet adds it
        player.addEffect(new MobEffectInstance(TinkerModifiers.helmetCharging, CHARGING_DURATION, 0, true, false, true));
      }
    });
  }

  /** Removes the effects and the helmet */
  private static void removeEffects(UiTestContext ctx) {
    ctx.runOnServer(() -> {
      ServerPlayer player = ctx.serverLevel().getServer().getPlayerList().getPlayers().getFirst();
      player.removeAllEffects();
    });
    ctx.clearInventory();
  }

  /** Reads a sprite texture from the resource manager */
  private static NativeImage readSprite(UiTestContext ctx, Identifier texture) {
    Resource resource = ctx.mc().getResourceManager().getResource(texture).orElseThrow(() -> new IllegalStateException("uitest: missing texture " + texture));
    try (InputStream stream = resource.open()) {
      return NativeImage.read(stream);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Compares the opaque texels of the sprite rows [{@code fromRow}, {@code toRow}) with the frame where an 18x18 icon at the GUI position draws them,
   * adding a problem when fewer than 90 % match. The icons draw untinted (white), so an opaque texel shows as itself.
   */
  private static void checkIcon(UiTestContext ctx, NativeImage frame, NativeImage sprite, int guiX, int guiY, int fromRow, int toRow, String description, List<String> problems) {
    double scale = (double) frame.getWidth() / ctx.mc().getWindow().getGuiScaledWidth();
    int texelSize = 18 / sprite.getWidth();
    int compared = 0, matching = 0;
    List<String> mismatches = new ArrayList<>();
    for (int y = fromRow; y < toRow; y++) {
      for (int x = 0; x < sprite.getWidth(); x++) {
        int texel = sprite.getPixel(x, y);
        if (ARGB.alpha(texel) != 255) {
          continue;
        }
        int frameX = (int) ((guiX + (x + 0.5) * texelSize) * scale);
        int frameY = (int) ((guiY + (y + 0.5) * texelSize) * scale);
        int pixel = frame.getPixel(frameX, frameY);
        compared++;
        if (Math.abs(ARGB.red(pixel) - ARGB.red(texel)) <= TEXEL_TOLERANCE && Math.abs(ARGB.green(pixel) - ARGB.green(texel)) <= TEXEL_TOLERANCE
            && Math.abs(ARGB.blue(pixel) - ARGB.blue(texel)) <= TEXEL_TOLERANCE) {
          matching++;
        } else if (mismatches.size() < 4) {
          mismatches.add(String.format(Locale.ROOT, "(%d,%d) #%06X vs #%06X", x, y, texel & 0xFFFFFF, pixel & 0xFFFFFF));
        }
      }
    }
    String stats = String.format(Locale.ROOT, "%d of %d opaque texels of rows %d-%d match at GUI %d,%d (scale %.2f)%s", matching, compared, fromRow, toRow - 1, guiX, guiY, scale,
                                 mismatches.isEmpty() ? "" : ", e.g. texel vs frame " + mismatches);
    TConstruct.LOG.info("{}: {}", description, stats);
    if (compared == 0 || matching * 10 < compared * 9) {
      problems.add(description + " is not drawn: " + stats);
    }
  }

  /** Fails with every problem the icon checks found (each names its scenario), so one run shows each missing icon */
  private static void assertNoProblems(List<String> problems) {
    if (!problems.isEmpty()) {
      throw new IllegalStateException(String.join("; ", problems));
    }
  }

  /**
   * No menu: the HUD effect icons, drawn by Tinkers' {@code IClientMobEffectExtensions#renderGuiIcon} (26.1.2: called by the {@code extractGuiIcon}
   * bridge with the icon position minus 3, which the extensions add back): the carry effect picks its icon by level ({@code carry_3}), the helmet
   * charging effect draws its own icon and, while the helmet charges, the bar over its lower rows. Each icon is compared texel by texel with its
   * sprite where the HUD lays it out (same order and positions as {@code Gui#extractEffects}).
   */
  private static class EffectIconsHudScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_hud";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(WORLD, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      applyEffects(ctx, true);
    }

    @Override
    public int prepareSettleTicks() {
      return 10;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(null);
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      LocalPlayer player = ctx.player();
      MobEffectInstance charging = player.getEffect(TinkerModifiers.helmetCharging);
      if (player.getEffect(TinkerGadgets.carryEffect) == null || charging == null) {
        throw new IllegalStateException(NAME + ": expected the carry and helmet charging effects on the client, found " + player.getActiveEffects());
      }
      // the HUD's layout: right to left in reverse natural order, beneficial effects on the top row, the others below
      int guiWidth = ctx.mc().getWindow().getGuiScaledWidth();
      int beneficial = 0, harmful = 0;
      int[] carryPos = null, chargingPos = null;
      for (MobEffectInstance instance : Ordering.natural().reverse().sortedCopy(player.getActiveEffects())) {
        if (!IClientMobEffectExtensions.of(instance).isVisibleInGui(instance) || !instance.showIcon()) {
          continue;
        }
        Holder<MobEffect> effect = instance.getEffect();
        int x = guiWidth, y = 1;
        if (effect.value().isBeneficial()) {
          x -= 25 * ++beneficial;
        } else {
          x -= 25 * ++harmful;
          y += 26;
        }
        if (effect.is(TinkerGadgets.carryEffect.getKey())) {
          carryPos = new int[] {x + 3, y + 3};
        } else if (effect.is(TinkerModifiers.helmetCharging.getKey())) {
          chargingPos = new int[] {x + 3, y + 3};
        }
      }
      if (carryPos == null || chargingPos == null) {
        throw new IllegalStateException(NAME + ": the HUD shows no icon for carry or helmet charging: " + player.getActiveEffects());
      }
      try (NativeImage frame = ctx.captureFrame();
           NativeImage carry = readSprite(ctx, CARRY_3);
           NativeImage chargingIcon = readSprite(ctx, HELMET_CHARGING);
           NativeImage bar = readSprite(ctx, HELMET_CHARGING_BAR)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, carryPos[0], carryPos[1], 0, 18, NAME + ": carry level 3 icon", problems);
        // the bar covers 5 to 11 of the 18 rows from the bottom while the effect runs down: top rows show the icon, bottom rows the bar
        checkIcon(ctx, frame, chargingIcon, chargingPos[0], chargingPos[1], 0, 6, NAME + ": helmet charging icon above the bar", problems);
        checkIcon(ctx, frame, bar, chargingPos[0], chargingPos[1], 14, 18, NAME + ": helmet charging bar (duration " + charging.getDuration() + ")", problems);
        assertNoProblems(problems);
      }
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      removeEffects(ctx);
    }
  }

  /**
   * The survival inventory's effect list with the carry effect at level 3: Tinkers' {@code IClientMobEffectExtensions#renderInventoryIcon} draws
   * {@code carry_3} at the position the list passes (26.1.2: the {@code extractInventoryIcon} bridge passes it 7 pixels up, the extension adds them back). Compared
   * texel by texel with the sprite at {@code EffectsInInventory}'s first entry. The helmet charging effect is hidden in the inventory.
   */
  private static class EffectIconsInventoryScenario implements UiTestScenario {
    private static final String NAME = "effect_icons_inventory";

    @Override
    public Identifier id() {
      return TConstruct.getResource(NAME);
    }

    @Override
    public Set<String> tags() {
      return Set.of(GUI, RENDER);
    }

    @Override
    public void prepare(UiTestContext ctx) {
      // survival: in creative the inventory screen is replaced by the creative tabs
      ctx.sendCommand("gamemode survival");
      applyEffects(ctx, false);
    }

    @Override
    public int prepareSettleTicks() {
      return 10;
    }

    @Override
    public void open(UiTestContext ctx) {
      ctx.setScreen(new InventoryScreen(ctx.player()));
      ctx.parkMouse();
    }

    @Override
    public int settleTicks() {
      return 10;
    }

    @Override
    public void close(UiTestContext ctx) {
      if (!(ctx.screen() instanceof InventoryScreen screen)) {
        throw new IllegalStateException(NAME + ": the inventory closed before the capture, found " + ctx.screen());
      }
      if (ctx.player().getActiveEffects().size() != 1 || ctx.player().getEffect(TinkerGadgets.carryEffect) == null) {
        throw new IllegalStateException(NAME + ": expected only the carry effect on the client, found " + ctx.player().getActiveEffects());
      }
      // EffectsInInventory: the list starts right of the inventory, the icon 7 pixels into the entry
      int x0 = screen.leftPos + screen.imageWidth + 2;
      try (NativeImage frame = ctx.captureFrame(); NativeImage carry = readSprite(ctx, CARRY_3)) {
        List<String> problems = new ArrayList<>();
        checkIcon(ctx, frame, carry, x0 + 7, screen.topPos + 7, 0, 18, NAME + ": carry level 3 icon in the inventory", problems);
        assertNoProblems(problems);
      }
      ctx.setScreen(null);
    }

    @Override
    public void cleanup(UiTestContext ctx) {
      ctx.setScreen(null);
      removeEffects(ctx);
      ctx.sendCommand("gamemode creative");
    }
  }
}
