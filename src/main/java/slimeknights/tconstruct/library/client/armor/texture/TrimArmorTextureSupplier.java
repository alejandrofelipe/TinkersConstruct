package slimeknights.tconstruct.library.client.armor.texture;

import com.mojang.blaze3d.vertex.PoseStack;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.palette.Palette;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import org.jetbrains.annotations.ApiStatus.Internal;
import slimeknights.mantle.data.loadable.common.ColorLoadable;
import slimeknights.mantle.data.loadable.record.RecordLoadable;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.modules.cosmetic.TrimModule;

import java.util.HashMap;
import java.util.Map;

/** Handles fetching textures for armor trims */
public record TrimArmorTextureSupplier(ModifierId modifier, Identifier patternKey, Identifier materialKey) implements ArmorTextureSupplier {
  /** Default instant using the tinkers modifier */
  public static TrimArmorTextureSupplier INSTANCE = new TrimArmorTextureSupplier(TinkerModifiers.trim.getId());
  public static final RecordLoadable<TrimArmorTextureSupplier> LOADER = RecordLoadable.create(ModifierId.PARSER.defaultField("modifier", TinkerModifiers.trim.getId(), TrimArmorTextureSupplier::modifier), TrimArmorTextureSupplier::new);

  /* Caches */
  private static final Map<String,ArmorTexture> ARMOR_CACHE = new HashMap<>();
  private static final Map<String,ArmorTexture> LEGGING_CACHE = new HashMap<>();
  /** Listener to clear caches associated with trim textures */
  public static final ResourceManagerReloadListener CACHE_INVALIDATOR = manager -> {
    ARMOR_CACHE.clear();
    LEGGING_CACHE.clear();
  };

  /** @apiNote use {@link #TrimArmorTextureSupplier(ModifierId)} */
  @Internal
  public TrimArmorTextureSupplier {}

  public TrimArmorTextureSupplier(ModifierId modifier) {
    this(modifier, TrimModule.patternKey(modifier), TrimModule.materialKey(modifier));
  }

  @Override
  public ArmorTexture getArmorTexture(ItemStack stack, TextureType textureType, RegistryAccess access) {
    if (textureType != TextureType.WINGS) {
      String patternId = ModifierUtil.getPersistentString(stack, patternKey);
      String materialId = ModifierUtil.getPersistentString(stack, materialKey);
      if (!patternId.isEmpty() && !materialId.isEmpty()) {
        String key = patternId + '#' + materialId;
        Map<String,ArmorTexture> cache = textureType == TextureType.LEGGINGS ? LEGGING_CACHE : ARMOR_CACHE;
        ArmorTexture texture = cache.get(key);
        if (texture != null) {
          return texture;
        }
        TrimPattern pattern = access.lookupOrThrow(Registries.TRIM_PATTERN).getValue(Identifier.tryParse(patternId));
        TrimMaterial material = access.lookupOrThrow(Registries.TRIM_MATERIAL).getValue(Identifier.tryParse(materialId));
        texture = ArmorTexture.EMPTY;
        if (pattern != null && material != null) {
          Identifier patternAsset = pattern.assetId();
          // 1.21.4: vanilla moved the worn trim textures from trims/models/armor/<pattern>(_leggings) to trims/entity/humanoid(_leggings)/<pattern>
          texture = TrimArmorTexture.create(patternAsset.withPath("trims/entity/" + (textureType == TextureType.LEGGINGS ? "humanoid_leggings/" : "humanoid/") + patternAsset.getPath()), material, pattern.decal());
        }
        cache.put(key, texture);
        return texture;
      }
    }
    return ArmorTexture.EMPTY;
  }

  @Override
  public RecordLoadable<TrimArmorTextureSupplier> getLoader() {
    return LOADER;
  }

  /**
   * Implementation of an armor texture for armor trims.
   * 26.3: the armor trims atlas is gone; worn trims are the pattern texture recoloured at runtime from the material's palette
   * ({@link PalettedTextureManager}), drawn like vanilla's {@code EquipmentLayerRenderer} with the handle as UV mapping.
   */
  @RequiredArgsConstructor
  public static class TrimArmorTexture implements ArmorTexture {
    /** Paletted copy of the pattern texture for the material */
    @Getter
    private final PalettedTextureManager.Handle trimTexture;
    /** If true, the trim pattern is a decal, drawn with vanilla's decal trim render type */
    private final boolean decal;

    /** Creates the trim texture for the given root texture and material */
    private static ArmorTexture create(Identifier root, TrimMaterial material, boolean decal) {
      // start by trying and finding the material palette
      Identifier palette = material.paletteId();
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.getResourceManager().getResource(Palette.ID_CONVERTER.idToFile(palette)).isPresent()) {
        return new TrimArmorTexture(minecraft.getPalettedTextureManager().getOrPrepare(root, palette), decal);
      }
      // failed to find the palette, go for tinting the base (the palette manager would draw the uncoloured base palette)
      int color = -1;
      TextColor textColor = material.description().getStyle().getColor();
      if (textColor != null) {
        color = textColor.getValue() | 0xFF000000;
      }
      TConstruct.LOG.error("Missing trim palette {} for {}, defaulting to tinting base texture #{}", palette, root, ColorLoadable.NO_ALPHA.getString(color));
      return new TintedArmorTexture(root.withPath("textures/" + root.getPath() + ".png"), color);
    }

    @Override
    public <S> int submit(Model<? super S> model, S state, PoseStack matrices, SubmitNodeCollector collector, int order, int packedLight, int outlineColor, boolean hasGlint) {
      // ignoring glint as odds are very low trim texture is the first one
      collector.order(order).submitModel(model, state, matrices, RenderTypes.armorTrim(trimTexture.textureLocation(), decal), packedLight, OverlayTexture.NO_OVERLAY, -1, trimTexture, outlineColor);
      return order + 1;
    }
  }
}