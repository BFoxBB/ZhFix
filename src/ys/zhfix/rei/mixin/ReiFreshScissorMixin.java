package ys.zhfix.rei.mixin;

import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * REI 的二级菜单在绘制前会调用 withFreshScissorStack，用一个全新的裁剪栈屏蔽父菜单的裁剪。
 * 这个新裁剪栈的根矩形用的是 ScreenRectangle.empty()，即 0x0。
 * 26.2 的 ScissorStack.push 会和根矩形求交集，0x0 交集必然为空，
 * 于是二级菜单里所有走 enableScissor 的内容（文字、物品图标、选中高亮）全被裁掉，
 * 只有裁剪开启前的背景板能显示——表现为“二级菜单只有框、没有图标和文字”。
 * 这里把根矩形换成整个屏幕，裁剪栈的作用仍是屏蔽父级裁剪，但不会再裁掉自身内容。
 */
@Mixin(GuiGraphics.class)
public abstract class ReiFreshScissorMixin {

    @Redirect(
            method = "withFreshScissorStack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/navigation/ScreenRectangle;empty()Lnet/minecraft/client/gui/navigation/ScreenRectangle;"
            )
    )
    private ScreenRectangle zhfix$fullScreenScissorRoot() {
        Minecraft minecraft = Minecraft.getInstance();
        return new ScreenRectangle(0, 0, minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
    }
}
