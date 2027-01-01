package slimeknights.tconstruct;

import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.MultiRegistryBootstrap;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.SingleRegistryBootstrap;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.data.event.DatapackRegistryGatherer;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import slimeknights.mantle.data.DatagenCacheKeeper;
import slimeknights.mantle.data.DatagenComponents;
import slimeknights.tconstruct.common.TinkerModule;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.common.config.Config;
import slimeknights.tconstruct.library.recipe.ingredient.TinkerIngredients;
import slimeknights.tconstruct.common.data.AdvancementsProvider;
import slimeknights.tconstruct.common.data.ConfigurationDataProvider;
import slimeknights.tconstruct.common.data.DamageTypeProvider;
import slimeknights.tconstruct.common.data.loot.GlobalLootModifiersProvider;
import slimeknights.tconstruct.common.data.loot.LootTableInjectionProvider;
import slimeknights.tconstruct.common.data.loot.TConstructLootTableProvider;
import slimeknights.tconstruct.common.data.tags.BiomeTagProvider;
import slimeknights.tconstruct.common.data.tags.BlockEntityTypeTagProvider;
import slimeknights.tconstruct.common.data.tags.BlockTagProvider;
import slimeknights.tconstruct.common.data.tags.DamageTypeTagProvider;
import slimeknights.tconstruct.common.data.tags.EnchantmentTagProvider;
import slimeknights.tconstruct.common.data.tags.EntityTypeTagProvider;
import slimeknights.tconstruct.common.data.tags.FluidTagProvider;
import slimeknights.tconstruct.common.data.tags.ItemTagProvider;
import slimeknights.tconstruct.common.data.tags.MenuTypeTagProvider;
import slimeknights.tconstruct.common.data.tags.PotionTagProvider;
import slimeknights.tconstruct.common.network.TinkerNetwork;
import slimeknights.tconstruct.fluids.TinkerFluids;
import slimeknights.tconstruct.gadgets.TinkerGadgets;
import slimeknights.tconstruct.gadgets.capability.PiggybackCapability;
import slimeknights.tconstruct.gametest.TinkerGameTestRegistration;
import slimeknights.tconstruct.library.json.predicate.tool.TinkerItemPredicates;
import slimeknights.tconstruct.library.TinkerItemDisplays;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability.ComputableDataKey;
import slimeknights.tconstruct.library.tools.capability.TinkerDataCapability.TinkerDataKey;
import slimeknights.tconstruct.library.tools.definition.ToolDefinitionLoader;
import slimeknights.tconstruct.library.tools.layout.StationSlotLayoutLoader;
import slimeknights.tconstruct.library.utils.Util;
import slimeknights.tconstruct.plugin.craftingtweaks.CraftingTweaksPlugin;
import slimeknights.tconstruct.shared.TinkerAttributes;
import slimeknights.tconstruct.shared.TinkerClient;
import slimeknights.tconstruct.shared.TinkerCommons;
import slimeknights.tconstruct.shared.TinkerEffects;
import slimeknights.tconstruct.shared.TinkerMaterials;
import slimeknights.tconstruct.smeltery.TinkerSmeltery;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tools.TinkerModifiers;
import slimeknights.tconstruct.tools.TinkerToolParts;
import slimeknights.tconstruct.tools.TinkerTools;
import slimeknights.tconstruct.tools.data.material.TrimMaterialProvider;
import slimeknights.tconstruct.world.TinkerStructures;
import slimeknights.tconstruct.world.TinkerWorld;
import slimeknights.tconstruct.world.data.VillagerTradeProvider;
import slimeknights.tconstruct.world.data.VillagerTradeTagProvider;
import slimeknights.tconstruct.world.data.WorldgenProvider;

import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * TConstruct, the tool mod. Craft your tools with style, then modify until the original is gone!
 *
 * @author mDiyo
 */

@Mod(TConstruct.MOD_ID)
@EventBusSubscriber(modid = TConstruct.MOD_ID)
public class TConstruct {

  public static final String MOD_ID = "tconstruct";
  public static final Logger LOG = LogManager.getLogger(MOD_ID);
  public static final Random RANDOM = new Random();

  /* Instance of this mod, used for grabbing prototype fields */
  public static TConstruct instance;
  /** Mod event bus, used for registration */
  public static IEventBus modBus;

  /**
   * Registers a module on the mod bus, but only if it declares any {@code @SubscribeEvent} methods.
   * NeoForge 1.21 throws {@code IllegalArgumentException} when registering a listener with no event methods
   * (Forge silently ignored it). Constructing the module already triggers its static deferred-register
   * initializers, so pure-registration modules (e.g. TinkerToolParts) need no bus listener.
   */
  private static void registerModule(IEventBus modBus, Object module) {
    for (Class<?> c = module.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
      for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
        SubscribeEvent ann = m.getAnnotation(SubscribeEvent.class);
        if (ann != null && m.getParameterCount() == 1) {
          Class<?> eventType = m.getParameterTypes()[0];
          // mod-bus events implement IModBusEvent; everything else (gameplay, RegisterBrewingRecipesEvent, ...) is the game bus
          IEventBus target = net.neoforged.fml.event.IModBusEvent.class.isAssignableFrom(eventType)
                             ? modBus : net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
          addReflectiveListener(target, ann, eventType, module, m);
        }
      }
    }
  }

  @SuppressWarnings("unchecked")
  private static void addReflectiveListener(IEventBus bus, SubscribeEvent ann, Class<?> eventType, Object module, java.lang.reflect.Method m) {
    m.setAccessible(true);
    bus.addListener(ann.priority(), ann.receiveCanceled(), (Class<net.neoforged.bus.api.Event>) eventType, event -> {
      try {
        m.invoke(module, event);
      } catch (ReflectiveOperationException e) {
        throw new RuntimeException("Failed to dispatch " + event + " to " + m, e);
      }
    });
  }

  public TConstruct(IEventBus modBus, ModContainer container) {
    instance = this;
    IEventBus bus = modBus;
    TConstruct.modBus = bus;

    Config.init(container);
    TinkerItemDisplays.init();
    MaterialRegistry.init();

    // PORT M3: central capability + ingredient-type registration
    TinkerIngredients.init(bus);
    TinkerItemPredicates.init(bus);

    // initialize modules, done this way rather than with annotations to give us control over the order
    // PORT: MissingMappingsEvent removed in NeoForge (no legacy remap)
    // base
    registerModule(bus, new TinkerCommons());
    registerModule(bus, new TinkerMaterials());
    registerModule(bus, new TinkerEffects());
    registerModule(bus, new TinkerGadgets());
    registerModule(bus, new TinkerAttributes());
    // world
    registerModule(bus, new TinkerWorld());
    registerModule(bus, new TinkerStructures());
    // tools
    registerModule(bus, new TinkerTables());
    registerModule(bus, new TinkerModifiers());
    registerModule(bus, new TinkerToolParts());
    registerModule(bus, new TinkerTools());
    // smeltery
    registerModule(bus, new TinkerSmeltery());
    registerModule(bus, new TinkerFluids());

    // init deferred registers
    TinkerModule.initRegisters();
    PiggybackCapability.init(bus);
    // PORT 1.21.5: gametests are registry entries now (no @GameTestHolder scan)
    TinkerGameTestRegistration.init(bus);
    TinkerNetwork.setup();
    // wire payload registration onto the mod bus (RegisterPayloadHandlersEvent); without this no Tinkers packet is
    // registered and any send throws "Payload ... may not be sent to the client"
    bus.addListener(TinkerNetwork::registerPayloads);
    TinkerTags.init();
    // init client logic
    // PORT: DistExecutor removed in NeoForge 1.21; guard with FMLEnvironment.getDist() instead
    if (FMLEnvironment.getDist() == Dist.CLIENT) {
      TinkerClient.onConstruct();
    }

    // compat
    ModList modList = ModList.get();
    // EXCLUDED since 1.21.4 (no IE build for the current MC version) — re-add when one exists:
    // Immersive Engineering: chemthrower fluid effects + shield disabling
    // if (modList.isLoaded("immersiveengineering")) {
    //   bus.register(new ImmersiveEngineeringPlugin());
    // }
    // EXCLUDED since 26.3 (no JSON Things build for the current MC version) — re-add when one exists:
    // JSON Things: data-driven Tinkers items/blocks via thingpacks
    // if (modList.isLoaded("jsonthings")) {
    //   JsonThingsPlugin.onConstruct();
    // }
    // Crafting Tweaks: convenience buttons on the crafting station
    if (modList.isLoaded("craftingtweaks")) {
      CraftingTweaksPlugin.onConstruct();
    }
  }

  @SubscribeEvent
  static void commonSetup(final FMLCommonSetupEvent event) {
    ToolDefinitionLoader.init();
    StationSlotLayoutLoader.init();
  }

  /** Both data runs write to src/generated, keep the outputs of the server run (after every provider is registered) */
  @SubscribeEvent(priority = EventPriority.LOWEST)
  static void keepServerDataOutputs(final GatherDataEvent.Client event) {
    DatagenCacheKeeper.keepOtherRunOutputs(event);
  }

  /** Both data runs write to src/generated, keep the outputs of the client run (after every provider is registered) */
  @SubscribeEvent(priority = EventPriority.LOWEST)
  static void keepClientDataOutputs(final GatherDataEvent.Server event) {
    DatagenCacheKeeper.keepOtherRunOutputs(event);
  }

  // PORT 1.21.4: GatherDataEvent split into nested Server/Client events; ExistingFileHelper + includeServer/includeClient
  // were removed. All of Tinkers' core datagen here is server-side (datapack registries, tags, loot, advancements).
  /**
   * 26.3 (D-DATAGEN): datapack registry entries are generated through registry bootstraps gathered by this event, in both data runs:
   * the world layer (damage types, worldgen, trim materials, villager trades) and the reloadable layer (loot tables, advancements; the
   * module recipe providers register themselves). NeoForge writes them and adds them to the lookups of {@link GatherDataEvent}.
   */
  @SubscribeEvent
  static void gatherDataRegistryEntries(final GatherDataRegistryEntriesEvent event) {
    // the providers below are written against RegistrySetBuilder#add, which has the same shape as the gatherer's
    RegistrySetBuilder registrySetBuilder = forwardTo(event);
    DamageTypeProvider.register(registrySetBuilder);
    WorldgenProvider.register(registrySetBuilder);
    TrimMaterialProvider.register(registrySetBuilder);
    VillagerTradeProvider.register(registrySetBuilder);
    event.add(Registries.LOOT_TABLE, new TConstructLootTableProvider());
    event.advancement(AdvancementsProvider::new);
  }

  /** Creates a registry set builder that hands every bootstrap added to it to the given gatherer */
  private static RegistrySetBuilder forwardTo(DatapackRegistryGatherer gatherer) {
    return new RegistrySetBuilder() {
      @Override
      public <T> RegistrySetBuilder add(ResourceKey<? extends Registry<T>> key, SingleRegistryBootstrap<T> bootstrap) {
        gatherer.add(key, bootstrap);
        return this;
      }

      @Override
      public RegistrySetBuilder add(MultiRegistryBootstrap bootstrap) {
        gatherer.add(bootstrap);
        return this;
      }
    };
  }

  @SubscribeEvent
  static void gatherDataServer(final GatherDataEvent.Server event) {
    PackOutput packOutput = event.getGenerator().getPackOutput();
    // 26.3: the world lookup holds Tinkers' own world layer entries (gathered above)
    CompletableFuture<Provider> lookupProvider = event.getWorldLookupProvider();
    // 26.1 (D-DATAGEN): display stacks (tool render stacks, filled tanks) need bound default components; Tinkers items reference its own
    // datapack entries (trim materials), so bind from the full registry provider. Every data provider runs after this event (the registry
    // bootstraps do not: AdvancementsProvider and BaseRecipeProvider bind for themselves).
    DatagenComponents.bind(lookupProvider);

    // tags
    BlockTagProvider blockTags = new BlockTagProvider(packOutput, lookupProvider);
    event.addProvider(blockTags);
    event.addProvider(new ItemTagProvider(packOutput, lookupProvider, blockTags.contentsGetter()));
    event.addProvider(new FluidTagProvider(packOutput, lookupProvider));
    event.addProvider(new EntityTypeTagProvider(packOutput, lookupProvider));
    event.addProvider(new BlockEntityTypeTagProvider(packOutput, lookupProvider));
    event.addProvider(new BiomeTagProvider(packOutput, lookupProvider));
    event.addProvider(new EnchantmentTagProvider(packOutput, lookupProvider));
    event.addProvider(new MenuTypeTagProvider(packOutput, lookupProvider));
    event.addProvider(new PotionTagProvider(packOutput, lookupProvider));
    event.addProvider(new DamageTypeTagProvider(packOutput, lookupProvider));
    event.addProvider(new VillagerTradeTagProvider(packOutput, lookupProvider));

    // other datagen
    event.addProvider(new GlobalLootModifiersProvider(packOutput, lookupProvider));
    event.addProvider(new LootTableInjectionProvider(packOutput));
    event.addProvider(new ConfigurationDataProvider(packOutput));
  }

  // PORT: MissingMappingsEvent removed in NeoForge (no legacy remap)

  /* Utils */

  /**
   * Gets a resource location for Tinkers
   * @param name  Resource path
   * @return  Location for tinkers
   */
  @SuppressWarnings("removal")
  public static Identifier getResource(String name) {
    return Identifier.fromNamespaceAndPath(MOD_ID, name);
  }

  /**
   * Gets a data key for the capability, mainly used for modifier markers
   * @param name  Resource path
   * @return  Location for tinkers
   */
  public static <T> TinkerDataKey<T> createKey(String name) {
    return TinkerDataKey.of(getResource(name));
  }

  /**
   * Gets a data key for the capability, mainly used for modifier markers
   * @param name         Resource path
   * @param constructor  Constructor for compute if absent
   * @return  Location for tinkers
   */
  public static <T> ComputableDataKey<T> createKey(String name, Supplier<T> constructor) {
    return ComputableDataKey.of(getResource(name), constructor);
  }

  /**
   * Returns the given Resource prefixed with tinkers resource location. Use this function instead of hardcoding
   * resource locations.
   */
  public static String resourceString(String res) {
    return String.format("%s:%s", MOD_ID, res);
  }

  /**
   * Prefixes the given unlocalized name with tinkers prefix. Use this when passing unlocalized names for a uniform
   * namespace.
   */
  public static String prefix(String name) {
    return MOD_ID + "." + name.toLowerCase(Locale.US);
  }

  /** Makes a Tinker's description ID */
  public static String makeDescriptionId(String type, String name) {
    return type + "." + MOD_ID + "." + name;
  }

  /**
   * Makes a translation key for the given name
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translation key
   */
  public static String makeTranslationKey(String base, String name) {
    return Util.makeTranslationKey(base, getResource(name));
  }

  /**
   * Makes a translation text component for the given name
   * @param base  Base name, such as "block" or "gui"
   * @param name  Object name
   * @return  Translation key
   */
  public static MutableComponent makeTranslation(String base, String name) {
    return Component.translatable(makeTranslationKey(base, name));
  }

  /**
   * Makes a translation text component for the given name
   * @param base       Base name, such as "block" or "gui"
   * @param name       Object name
   * @param arguments  Additional arguments to the translation
   * @return  Translation key
   */
  public static MutableComponent makeTranslation(String base, String name, Object... arguments) {
    return Component.translatable(makeTranslationKey(base, name), arguments);
  }

  /**
   * This function is called in the constructor in some internal classes that are a common target for addons to wrongly extend.
   * These classes will cause issues if blindly used by the addon, and are typically trivial for the addon to implement
   * the parts they need if they just put in some effort understanding the code they are copying.
   *
   * As a reminder for addon devs, anything that is not in the library package can and will change arbitrarily. If you need to use a feature outside library, request it on our github.
   * @param self  Class to validate
   */
  public static void sealTinkersClass(Object self, String base, String solution) {
    // note for future maintainers: this does not use Java 9's sealed classes as unless you use modules those are restricted to the same package.
    // Dumb restriction but not like we can change it.
    String name = self.getClass().getName();
    if (!name.startsWith("slimeknights.tconstruct.")) {
      throw new IllegalStateException(base + " being extended from invalid package " + name + ". " + solution);
    }
  }
}
