package ys.zhfix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Caxton 在 StringSplitter.splitLines 里会烘焙并上传字形纹理（OpenGL 调用）。
 * 退出单人世界时，服务端线程会执行 IntegratedServer.teardownPublishedState
 * → LocalPlayer.refreshChatAbilities → ChatComponent.setVisibleMessageFilter
 * → refreshTrimmedMessages → 文字换行，于是在非渲染线程触碰 OpenGL，抛出
 * “Rendersystem called from wrong thread”，中断 stopServer 并跳过最终存档。
 * <p>
 * 这里把非渲染线程的聊天重排推迟到客户端线程执行，避免跨线程渲染。
 */
@Mixin(ChatComponent.class)
public abstract class ChatThreadSafetyMixin {

    @Inject(method = "refreshTrimmedMessages", at = @At("HEAD"), cancellable = true)
    private void zhfix$deferOffThreadRefresh(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isSameThread()) return;
        ci.cancel();
        ChatComponentInvoker invoker = (ChatComponentInvoker) this;
        mc.execute(invoker::zhfix$refreshTrimmedMessages);
    }
}
