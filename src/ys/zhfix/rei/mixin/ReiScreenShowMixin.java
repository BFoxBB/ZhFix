package ys.zhfix.rei.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 消除在 REI 配方界面之间切换时“背景先变清晰、再模糊一下”的闪动。
 * <p>
 * REI 打开/切换配方界面走的是 {@code Minecraft.setScreenAndShow(screen)}，
 * 而它在 {@code gui.setScreen(screen)} 之后还会调用一次
 * {@code renderFrame(false)} 强制渲染一帧。该帧里
 * {@code GameRenderer.render(deltaTracker, advanceGameTime=false)}
 * 会判定 {@code shouldRenderLevel=false}，于是先清空主渲染目标、并且完全跳过世界渲染，
 * 随后才把 GUI 画上去。Blur 类模组在这一帧采样到的背景是空的，
 * 所以背景会“突然清晰”（没有世界/模糊），下一正常帧世界与模糊才回来 → 视觉闪烁。
 * <p>
 * 这里在 REI 界面（切换前或切换后是 {@code me.shedaniel.rei.*} 的 Screen）时，
 * 只做 {@code gui.setScreen(screen)}、跳过那次强制渲染：
 * 屏幕会在同一 tick 稍后的正常渲染帧里显示，不会有可见延迟，也不会出现空背景帧。
 */
@Mixin(Minecraft.class)
public abstract class ReiScreenShowMixin {

    @Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
    private void zhfix$skipForcedFrameForReiScreens(Screen screen, CallbackInfo ci) {
        Minecraft self = (Minecraft) (Object) this;
        // 只处理“已经在世界内”的界面切换。标题界面、存档列表、创建/进入世界、
        // 断线回到菜单等流程中 level 为 null，必须完全保留原版行为，
        // 避免本修复以任何方式介入启动与联机流程。
        if (self.level == null) {
            return;
        }
        Screen current = self.gui.screen();
        if (zhfix$isReiScreen(screen) || zhfix$isReiScreen(current)) {
            self.gui.setScreen(screen);
            ci.cancel();
        }
    }

    private static boolean zhfix$isReiScreen(Screen screen) {
        return screen != null && screen.getClass().getName().startsWith("me.shedaniel.rei.");
    }
}
