package li.cil.oc.common;

import li.cil.oc.api.internal.Colored;
import li.cil.oc.api.network.Environment;
import li.cil.oc.api.network.SidedComponent;
import li.cil.oc.api.network.SidedEnvironment;
import li.cil.oc.common.capabilities.CapabilitySidedComponent;
import li.cil.oc.common.blockentity.BlockEntityTypes;
import li.cil.oc.common.init.OCItems;
import li.cil.oc.common.item.traits.Chargeable;
import li.cil.oc.common.capabilities.TankUpgradeFluidHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.fml.ModList;
import li.cil.oc.integration.extremereactors.ExtremeReactorsPorts;

public final class EventHandlerHelper {
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // NeoForge 1.21 no longer discovers capabilities implemented directly by
        // block entities. Register providers for every OC block entity type so
        // the network can discover adjacent environments again.
        BlockEntityTypes.BLOCK_ENTITY_TYPES.getEntries().forEach(type ->
                registerOpenComputersCapabilities(event, type.get()));

        if (ModList.get().isLoaded("bigreactors") && !ExtremeReactorsPorts.hasNativeIntegration()) {
            for (String name : new String[]{"reactorcomputerport", "turbinecomputerport", "energizercomputerport"}) {
                BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("bigreactors", name));
                if (type != null) registerExternalEnvironmentCapability(event, type);
            }
        }

        /*
        event.registerBlockEntity(NeoCapabilities.FluidHandler.BLOCK, TileEntityTypes.ROBOT.get(),
      (be, _) => be match {
        case fh: IFluidHandler => fh
        case _ => null
      })
         */
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                BlockEntityTypes.ROBOT.get(),
                (be, ignored) -> be
        );
        event.registerItem(
                Capabilities.FluidHandler.ITEM,
                (stack, ignored) -> new TankUpgradeFluidHandler(stack),
                OCItems.TankUpgrade().get()
        );
        BuiltInRegistries.ITEM.forEach(item -> {
            if (item instanceof Chargeable chargeable) {
                event.registerItem(
                        Capabilities.EnergyStorage.ITEM,
                        (stack, ignored) -> new Chargeable.Provider(stack, chargeable),
                        item
                );
            }
        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerExternalEnvironmentCapability(RegisterCapabilitiesEvent event, BlockEntityType<?> type) {
        event.registerBlockEntity(li.cil.oc.common.Capabilities.EnvironmentCapability(), (BlockEntityType) type,
                (blockEntity, side) -> ExtremeReactorsPorts.get(blockEntity));
    }

    private static <BE extends BlockEntity> void registerOpenComputersCapabilities(
            RegisterCapabilitiesEvent event, BlockEntityType<BE> type) {
        event.registerBlockEntity(
                li.cil.oc.common.Capabilities.EnvironmentCapability(),
                type,
                (blockEntity, side) -> blockEntity instanceof Environment environment ? environment : null
        );
        event.registerBlockEntity(
                li.cil.oc.common.Capabilities.SidedEnvironmentCapability(),
                type,
                (blockEntity, side) -> {
                    if (blockEntity instanceof SidedEnvironment environment) {
                        return environment;
                    }
                    if (blockEntity instanceof Environment environment && blockEntity instanceof SidedComponent) {
                        return new CapabilitySidedComponent.SidedEnvironmentAdapter(environment);
                    }
                    return null;
                }
        );
        event.registerBlockEntity(
                li.cil.oc.common.Capabilities.ColoredCapability(),
                type,
                (blockEntity, side) -> blockEntity instanceof Colored colored ? colored : null
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                type,
                (blockEntity, side) -> itemHandler(blockEntity, side)
        );
    }

    private static IItemHandler itemHandler(BlockEntity blockEntity, Direction side) {
        if (!(blockEntity instanceof Container inventory)) {
            return null;
        }
        if (inventory instanceof WorldlyContainer sidedInventory && side != null) {
            return new SidedInvWrapper(sidedInventory, side);
        }
        return new InvWrapper(inventory);
    }
}
