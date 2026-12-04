package ys.zhfix.rei.mixin;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.impl.client.gui.widget.CraftableFilterButtonWidget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ys.zhfix.ZhFix;

/**
 * 26.2 未完成移植版的 CraftableFilterButtonWidget：
 * 合成筛选按钮只 setTint 了按钮底色，overlay 的工作台 ItemStack 渲染被漏掉了，
 * 结果搜索框右边只剩一个 20x20 的暗红色方块。这里在 create() 返回时外面包一层
 * overlay widget，绘制 Items.CRAFTING_TABLE.getDefaultInstance()。
 * <p>
 * 坐标对齐：直接 @Shadow REI 自己的 getCraftableFilterBounds() 拿真实按钮位置
 * （不硬编码 searchBounds 推导，避免 REI 改公式后错位）。按钮是 20x20，
 * 而 renderItem 渲染的是 16x16 物品，要在按钮里居中需各偏移 2 —— 注意不能照搬
 * ConfigButtonWidget 的偏移 3,3，那个是给 14x14 的 CHEST_GUI_TEXTURE 纹理用的
 * （(20-14)/2=3），照搬会让 16x16 物品偏右下角。
 * <p>
 * 另一个问题（搜索框位置子菜单显示 CENTER/BOTTOM_SIDE/TOP_SIDE）已改由
 * ReiSearchFieldLocationMixin 在枚举上加 toString() 覆盖解决，
 * 不再在这里 @Redirect（那个调用在 lambda 里且目标方法是继承来的，
 * Mixin 扫不到，会导致注入失败崩溃）。
 */
@Mixin(CraftableFilterButtonWidget.class)
public abstract class ReiCraftableFilterFixMixin {

    /** REI 自己算按钮 bounds 的 private static 方法，直接拿真实位置。 */
    @Shadow
    private static Rectangle getCraftableFilterBounds() {
        throw new AssertionError();
    }

    @Inject(method = "create", at = @At("RETURN"), cancellable = true)
    private static void zhfix$addCraftingTableIcon(CallbackInfoReturnable<Widget> cir) {
        Widget base = cir.getReturnValue();
        if (base == null) return;
        // 不在 create() 时取按钮 bounds / 构造 ItemStack：
        // - 此时是 Minecraft 初始化阶段（Screen.postInit），物品数据组件还没绑定，
        //   Items.CRAFTING_TABLE.getDefaultInstance() 会抛 "Components not bound yet"；
        // - 搜索框此时可能尚未布局完成，getCraftableFilterBounds() 里的 getBounds()
        //   会是 0,0,0,0，取早了图标会画到错误位置。
        // 两者都延迟到渲染时：bounds 每帧重算（和 REI 原用法一致），
        // ItemStack 首次渲染时构造并缓存。
        ItemStack[] cached = new ItemStack[1];
        Widget overlay = Widgets.createDrawableWidget(
                (GuiGraphics graphics, int mouseX, int mouseY, float delta) -> {
                    Rectangle bounds = getCraftableFilterBounds();
                    int x = bounds.x + 2; // 16x16 物品在 20x20 按钮里水平居中
                    int y = bounds.y + 2; // 垂直居中
                    ItemStack stack = cached[0];
                    if (stack == null) {
                        try {
                            stack = Items.CRAFTING_TABLE.getDefaultInstance();
                            cached[0] = stack;
                        } catch (Throwable ignored) {
                            // 注册表尚未就绪，跳过本帧，下一帧再试
                            return;
                        }
                    }
                    graphics.renderItem(stack, x, y);
                });
        cir.setReturnValue(Widgets.concat(base, overlay));
        ZhFix.LOGGER.info("REI craftable filter button patched: crafting table icon restored");
    }
}
