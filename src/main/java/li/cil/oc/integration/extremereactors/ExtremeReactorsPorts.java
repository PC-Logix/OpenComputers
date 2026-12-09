package li.cil.oc.integration.extremereactors;

import li.cil.oc.api.Network;
import li.cil.oc.api.UnrecoverablePersistanceException;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.Environment;
import li.cil.oc.api.network.ManagedPeripheral;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Node;
import li.cil.oc.api.network.Visibility;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;

/** Direct OC nodes for ER2 releases predating ER2's native OC integration. */
public final class ExtremeReactorsPorts {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ExtremeReactorsPorts.class);
    private static final String NATIVE_PORT =
            "it.zerono.mods.extremereactors.gamecontent.compat.opencomputers.OCComputerPort";
    private static final String NODE_TAG = "opencomputersNode";
    private static final Map<BlockEntity, Port> PORTS = new IdentityHashMap<>();

    private ExtremeReactorsPorts() {
    }

    public static boolean hasNativeIntegration() {
        try {
            Class.forName(NATIVE_PORT, false, ExtremeReactorsPorts.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException ignored) {
            return false;
        }
    }

    public static boolean isLegacyPort(BlockEntity entity) {
        if (entity == null || entity instanceof Environment || hasNativeIntegration()) return false;
        String name = entity.getClass().getName();
        return name.equals("it.zerono.mods.extremereactors.gamecontent.multiblock.reactor.part.ReactorComputerPortEntity")
                || name.equals("it.zerono.mods.extremereactors.gamecontent.multiblock.turbine.part.TurbineComputerPortEntity")
                || name.equals("it.zerono.mods.extremereactors.gamecontent.multiblock.energizer.part.EnergizerComputerPortEntity");
    }

    public static Environment get(BlockEntity entity) {
        if (!isLegacyPort(entity) || entity.getLevel() == null || entity.getLevel().isClientSide) return null;
        synchronized (PORTS) {
            return PORTS.computeIfAbsent(entity, Port::new);
        }
    }

    public static void onLoad(BlockEntity entity) {
        if (get(entity) != null) Network.joinOrCreateNetwork(entity);
    }

    public static void onChunkUnloaded(BlockEntity entity) {
        synchronized (PORTS) {
            Port port = PORTS.get(entity);
            if (port != null) port.node.remove();
        }
    }

    public static void onRemoved(BlockEntity entity) {
        synchronized (PORTS) {
            Port port = PORTS.remove(entity);
            if (port != null) port.node.remove();
        }
    }

    public static void load(BlockEntity entity, CompoundTag data, HolderLookup.Provider registries) {
        if (!isLegacyPort(entity) || !data.contains(NODE_TAG)) return;
        Port port = port(entity);
        try {
            port.node.loadData(data.getCompound(NODE_TAG), registries);
        } catch (UnrecoverablePersistanceException e) {
            LOGGER.warn("Could not restore Extreme Reactors computer port node", e);
        }
    }

    public static void save(BlockEntity entity, CompoundTag data, HolderLookup.Provider registries) {
        if (!isLegacyPort(entity)) return;
        CompoundTag nodeData = new CompoundTag();
        port(entity).node.saveData(nodeData, registries);
        data.put(NODE_TAG, nodeData);
    }

    private static Port port(BlockEntity entity) {
        synchronized (PORTS) {
            return PORTS.computeIfAbsent(entity, Port::new);
        }
    }

    private static final class Port implements Environment, ManagedPeripheral {
        private final Object peripheral;
        private final Method invoke;
        private final String[] methods;
        private final Node node;

        Port(BlockEntity entity) {
            try {
                Method getter = find(entity.getClass(), "getPeripheral");
                peripheral = getter.invoke(entity);
                methods = (String[]) find(peripheral.getClass(), "getMethodsNames").invoke(peripheral);
                invoke = find(peripheral.getClass(), "invoke", String.class, Object[].class);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Could not access ER2 computer methods", e);
            }
            String name = entity.getClass().getSimpleName();
            String component = name.startsWith("Reactor") ? "br_reactor"
                    : name.startsWith("Turbine") ? "br_turbine" : "br_energizer";
            node = Network.newNode(this, Visibility.Network).withComponent(component, Visibility.Network).create();
        }

        @Override public Node node() { return node; }
        @Override public void onConnect(Node node) { }
        @Override public void onDisconnect(Node node) { }
        @Override public void onMessage(Message message) { }
        @Override public String[] methods() { return methods.clone(); }

        @Override
        public Object[] invoke(String method, Context context, Arguments args) throws Exception {
            Object[] values = new Object[args.count()];
            for (int i = 0; i < values.length; i++) {
                Object value = args.checkAny(i);
                values[i] = value instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : value;
            }
            try {
                return (Object[]) invoke.invoke(peripheral, method, values);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof Exception exception) throw exception;
                throw new RuntimeException(e.getCause());
            }
        }

        private static Method find(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                try {
                    Method method = current.getDeclaredMethod(name, parameters);
                    method.setAccessible(true);
                    return method;
                } catch (NoSuchMethodException ignored) { }
            }
            throw new NoSuchMethodException(name);
        }
    }
}
