package ys.zhfix.cui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import ys.zhfix.ZhFix;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * 多人服务器选区同步：通过 WorldEdit 自带的 CUI 协议（worldedit:cui）接收服务端选区。
 * <p>
 * WorldEdit 的 LocalSession 只存在于单人/集成服务器进程内，多人服务器上恒为 null，
 * 导致 WE_GUI 无法读取选区。本类在进服后发送 CUI 握手，并解析服务端下发的
 * s / p / p2 / mm 事件，把选区包围盒交给 Mixin 回填给 WE_GUI。
 * <p>
 * 协议实现位于 WorldEdit 内嵌的 worldeditcui_protocol 模组，这里通过反射调用，
 * 避免增加编译期与运行期强依赖。
 */
public final class CuiSelectionSync {

    private static final String PROTOCOL_MOD_ID = "worldeditcui_protocol";
    private static final String WEGUI_MOD_ID = "wegui";
    private static final String PACKET_CLASS = "org.enginehub.worldeditcui.protocol.CUIPacket";
    private static final String HANDLER_CLASS = "org.enginehub.worldeditcui.protocol.CUIPacketHandler";
    /** WorldEdit 7.x 支持的 CUI 协议版本。 */
    private static final String PROTOCOL_VERSION = "4";

    private static Method eventTypeMethod;
    private static Method argsMethod;
    private static Method multiMethod;
    private static boolean available;

    /** 握手状态：服务端回包后停止重试，避免频道协商未完成时只发一次导致收不到选区。 */
    private static final int MAX_HANDSHAKE_ATTEMPTS = 20;
    private static volatile boolean acknowledged;
    private static int handshakeAttempts;
    private static int handshakeCooldown;
    private static ClientLevel lastLevel;

    private static volatile boolean hasSelection;
    private static volatile int pointCount;
    private static volatile BlockPos corner1;
    private static volatile BlockPos corner2;
    private static volatile int minX, minY, minZ, maxX, maxY, maxZ;
    /** 2D 形状（多边形等）的 y 范围，由 mm 事件提供，可能晚于顶点到达。 */
    private static volatile int pendingMinY = Integer.MAX_VALUE;
    private static volatile int pendingMaxY = Integer.MIN_VALUE;

    private CuiSelectionSync() {
    }

    /** 选区角点；未设置的一侧为 null。 */
    public record Corners(BlockPos pos1, BlockPos pos2) {
    }

    /** 选区包围盒（w/h/l 为方块数量，不是坐标差）。 */
    public record Bounds(int minX, int minY, int minZ, int w, int h, int l) {
    }

    public static void register() {
        if (!FabricLoader.getInstance().isModLoaded(WEGUI_MOD_ID)) return;
        if (!FabricLoader.getInstance().isModLoaded(PROTOCOL_MOD_ID)) {
            ZhFix.LOGGER.info("worldeditcui_protocol not installed; multiplayer selection sync is disabled");
            return;
        }
        try {
            Class<?> handlerClass = Class.forName(HANDLER_CLASS);
            Class<?> packetClass = Class.forName(PACKET_CLASS);
            eventTypeMethod = packetClass.getMethod("eventType");
            argsMethod = packetClass.getMethod("args");
            multiMethod = packetClass.getMethod("multi");

            Object handler = handlerClass.getMethod("instance").invoke(null);
            BiConsumer<Object, Object> listener = (packet, context) -> handlePacket(packet);
            handlerClass.getMethod("registerClientboundHandler", BiConsumer.class).invoke(handler, listener);

            ClientPlayConnectionEvents.JOIN.register((connectionHandler, sender, client) -> {
                resetHandshake();
                sendHandshake();
            });
            ClientPlayConnectionEvents.DISCONNECT.register((connectionHandler, client) -> {
                clear();
                lastLevel = null;
                resetHandshake();
            });
            // 频道协商可能晚于 JOIN，换维度后服务端也会重新下发选区
            ClientTickEvents.END_CLIENT_TICK.register(CuiSelectionSync::onClientTick);
            available = true;
            ZhFix.LOGGER.info("WorldEdit CUI selection sync enabled for multiplayer servers");
        } catch (Throwable t) {
            ZhFix.LOGGER.warn("Failed to initialize WorldEdit CUI selection sync", t);
        }
    }

    private static void resetHandshake() {
        acknowledged = false;
        handshakeAttempts = 0;
        handshakeCooldown = 0;
    }

    private static void onClientTick(Minecraft mc) {
        if (!available || mc.player == null || mc.level == null) return;
        // 单人/集成服务器的本地 session 可用，无需 CUI
        if (mc.getSingleplayerServer() != null) return;

        // 切换维度/世界后服务端选区需要重新下发
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            clear();
            resetHandshake();
        }

        if (acknowledged || handshakeAttempts >= MAX_HANDSHAKE_ATTEMPTS) return;
        if (handshakeCooldown > 0) {
            handshakeCooldown--;
            return;
        }
        handshakeCooldown = 20;
        handshakeAttempts++;
        sendHandshake();
    }

    /** 进服/换维度时发送握手，服务端收到后会立即回发当前选区。 */
    private static void sendHandshake() {
        if (!available) return;
        if (Minecraft.getInstance().getSingleplayerServer() != null) return;
        try {
            Class<?> packetClass = Class.forName(PACKET_CLASS);
            // record 规范构造器 (boolean multi, String eventType, List<String> args)
            Object packet = packetClass.getConstructor(boolean.class, String.class, List.class)
                    .newInstance(false, "v", List.of(PROTOCOL_VERSION));
            CustomPacketPayload payload = (CustomPacketPayload) packet;
            if (!ClientPlayNetworking.canSend(payload.type())) return;
            ClientPlayNetworking.send(payload);
            ZhFix.LOGGER.debug("Sent WorldEdit CUI handshake v{} (attempt {})", PROTOCOL_VERSION, handshakeAttempts);
        } catch (Throwable t) {
            ZhFix.LOGGER.debug("Failed to send WorldEdit CUI handshake: {}", t.toString());
        }
    }

    private static void handlePacket(Object packet) {
        try {
            String eventType = (String) eventTypeMethod.invoke(packet);
            @SuppressWarnings("unchecked")
            List<String> args = (List<String>) argsMethod.invoke(packet);
            boolean multi = (boolean) multiMethod.invoke(packet);
            if (eventType == null) return;
            // 收到任意 CUI 事件即视为握手成功，停止重发
            acknowledged = true;
            // 多选区事件会先重置再下发
            if (multi) clear();
            switch (eventType) {
                case "s" -> clear();
                case "p" -> handlePoint3D(args);
                case "p2" -> handlePoint2D(args);
                case "mm" -> handleMinMax(args);
                default -> {
                }
            }
        } catch (Throwable t) {
            ZhFix.LOGGER.debug("Failed to parse WorldEdit CUI event: {}", t.toString());
        }
    }

    /** p|id|x|y|z|area —— 立方体选区的角点（id=0/1）或其他形状的顶点。 */
    private static void handlePoint3D(List<String> args) {
        if (args.size() < 4) return;
        int id = parseInt(args.get(0), -1);
        int x = parseInt(args.get(1), Integer.MIN_VALUE);
        int y = parseInt(args.get(2), Integer.MIN_VALUE);
        int z = parseInt(args.get(3), Integer.MIN_VALUE);
        if (x == Integer.MIN_VALUE || y == Integer.MIN_VALUE || z == Integer.MIN_VALUE) return;

        if (id == 0) corner1 = new BlockPos(x, y, z);
        else if (id == 1) corner2 = new BlockPos(x, y, z);
        expand(x, y, z);
    }

    /** p2|id|x|z|area —— 2D 形状的顶点，y 范围由 mm 事件补充。 */
    private static void handlePoint2D(List<String> args) {
        if (args.size() < 3) return;
        int x = parseInt(args.get(1), Integer.MIN_VALUE);
        int z = parseInt(args.get(2), Integer.MIN_VALUE);
        if (x == Integer.MIN_VALUE || z == Integer.MIN_VALUE) return;
        expandXZ(x, z);
    }

    /** mm|minY|maxY —— 2D 形状的竖直范围。 */
    private static void handleMinMax(List<String> args) {
        if (args.size() < 2) return;
        int minYValue = parseInt(args.get(0), Integer.MIN_VALUE);
        int maxYValue = parseInt(args.get(1), Integer.MIN_VALUE);
        if (minYValue == Integer.MIN_VALUE || maxYValue == Integer.MIN_VALUE) return;
        pendingMinY = minYValue;
        pendingMaxY = maxYValue;
    }

    /** 3D 点：同时扩展三轴。 */
    private static void expand(int x, int y, int z) {
        expandXZ(x, z);
        if (minY == Integer.MAX_VALUE) {
            minY = y;
            maxY = y;
        } else {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
    }

    /** 2D 点：只扩展 X/Z，Y 由 mm 事件决定。 */
    private static void expandXZ(int x, int z) {
        if (!hasSelection) {
            minX = maxX = x;
            minZ = maxZ = z;
            hasSelection = true;
        } else {
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
        }
        pointCount++;
    }

    /** 当前有效的 Y 范围：2D 形状用 mm 事件，3D 形状用顶点；未确定时返回 null。 */
    private static int[] effectiveYRange() {
        int lo = pendingMinY != Integer.MAX_VALUE ? pendingMinY : minY;
        int hi = pendingMinY != Integer.MAX_VALUE ? pendingMaxY : maxY;
        if (lo == Integer.MAX_VALUE || hi == Integer.MIN_VALUE || hi < lo) return null;
        return new int[]{lo, hi};
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void clear() {
        hasSelection = false;
        pointCount = 0;
        corner1 = null;
        corner2 = null;
        minX = minY = minZ = Integer.MAX_VALUE;
        maxX = maxY = maxZ = Integer.MIN_VALUE;
        pendingMinY = Integer.MAX_VALUE;
        pendingMaxY = Integer.MIN_VALUE;
    }

    /**
     * 服务端选区角点（可能只有一个点，未设置的一侧为 null）。
     * 多点形状（多边形等）没有 pos1/pos2 语义，退化为其包围盒的两个角点。
     */
    public static Corners getPartialCorners() {
        if (!hasSelection) return null;
        if (corner1 != null && corner2 != null) {
            return new Corners(corner1, corner2);
        }
        if (pointCount == 1) {
            BlockPos only = corner1 != null ? corner1 : corner2;
            return new Corners(only, null);
        }
        int[] yRange = effectiveYRange();
        if (pointCount >= 2 && yRange != null && maxX >= minX && maxZ >= minZ) {
            return new Corners(new BlockPos(minX, yRange[0], minZ), new BlockPos(maxX, yRange[1], maxZ));
        }
        return null;
    }

    /** 服务端选区包围盒；至少两个点且 Y 范围确定时才有效。 */
    public static Bounds getBounds() {
        if (!hasSelection || pointCount < 2) return null;
        int[] yRange = effectiveYRange();
        if (yRange == null || maxX < minX || maxZ < minZ) return null;
        return new Bounds(minX, yRange[0], minZ,
                maxX - minX + 1, yRange[1] - yRange[0] + 1, maxZ - minZ + 1);
    }
}
