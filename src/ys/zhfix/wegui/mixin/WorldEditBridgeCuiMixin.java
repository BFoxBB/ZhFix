package ys.zhfix.wegui.mixin;

import com.sow.wegui.WeStatus;
import com.sow.wegui.client.WorldEditBridge;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ys.zhfix.cui.CuiSelectionSync;

/**
 * WE_GUI 的选区数据只来自进程内的 WorldEdit LocalSession，多人服务器上恒为 null。
 * 这两个注入在 WE_GUI 原有逻辑返回“无选区”时，用 CUI 协议收到的服务端选区兜底。
 * 单人/集成服务器仍走原始逻辑，行为不变。
 */
@Mixin(WorldEditBridge.class)
public abstract class WorldEditBridgeCuiMixin {

    @Inject(method = "getPartialSelectionCorners", at = @At("RETURN"), cancellable = true)
    private static void zhfix$cuiCorners(Minecraft mc,
                                         CallbackInfoReturnable<WorldEditBridge.PartialCornerPositions> cir) {
        if (cir.getReturnValue() != null) return;
        if (mc.getSingleplayerServer() != null) return;
        CuiSelectionSync.Corners corners = CuiSelectionSync.getPartialCorners();
        if (corners != null) {
            cir.setReturnValue(new WorldEditBridge.PartialCornerPositions(corners.pos1(), corners.pos2()));
        }
    }

    @Inject(method = "capture", at = @At("RETURN"), cancellable = true)
    private static void zhfix$cuiStatus(Minecraft mc, CallbackInfoReturnable<WeStatus> cir) {
        WeStatus status = cir.getReturnValue();
        if (status == null || status.type() != WeStatus.Type.NO_SELECTION) return;
        if (mc.getSingleplayerServer() != null) return;
        CuiSelectionSync.Bounds bounds = CuiSelectionSync.getBounds();
        if (bounds == null) return;
        cir.setReturnValue(WeStatus.ready(status.version(), "CuboidRegion(CUI)",
                bounds.w(), bounds.h(), bounds.l(), (long) bounds.w() * bounds.h() * bounds.l(),
                status.hasClipboard(), status.clipboardWidth(), status.clipboardHeight(),
                status.clipboardLength()));
    }
}
