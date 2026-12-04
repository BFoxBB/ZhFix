package ys.zhfix.rei.mixin;

import java.util.List;
import me.shedaniel.clothconfig2.api.animator.ValueAnimator;
import me.shedaniel.clothconfig2.api.scroll.ScrollingContainer;
import me.shedaniel.math.FloatingRectangle;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.favorites.FavoriteMenuEntry;
import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import me.shedaniel.rei.impl.client.gui.modules.AbstractMenuEntry;
import me.shedaniel.rei.impl.client.gui.modules.Menu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ys.zhfix.ZhFix;

/**
 * REI 的弹出菜单只按锚点计算位置，从不夹取屏幕边界。
 * 二级菜单（SubMenuEntry）更特殊：它在 render 里每帧重算位置并写回 menuStartPoint，
 * 所以只在构造器里夹取会被覆盖。
 * 这里在每次绘制前把菜单夹回屏幕内；一旦发生夹取，就直接让动画器落位，
 * 避免先画到屏幕外再滑进来。
 */
@Mixin(Menu.class)
public abstract class ReiMenuClampMixin {

    @Shadow
    @Final
    public Point menuStartPoint;

    @Shadow
    @Final
    public ValueAnimator<FloatingRectangle> bounds;

    @Shadow
    public abstract Rectangle createBounds();

    @Shadow
    public abstract Rectangle getInnerBounds();

    @Shadow
    @Final
    public ScrollingContainer scrolling;

    @Shadow
    public abstract List<FavoriteMenuEntry> children();

    /** 每个菜单实例只打印一次诊断信息，便于确认注入是否生效。 */
    @Unique
    private boolean zhfix$loggedClamp;

    @Unique
    private boolean zhfix$loggedRender;

    @Inject(method = "render", at = @At("HEAD"))
    private void zhfix$clampMenuToScreen(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (screen == null) return;

        Rectangle menuBounds = createBounds();
        int originalX = menuStartPoint.x;
        int originalY = menuStartPoint.y;
        int maxX = Math.max(0, screen.width - menuBounds.width);
        int maxY = Math.max(0, screen.height - menuBounds.height);
        int clampedX = Math.max(0, Math.min(originalX, maxX));
        int clampedY = Math.max(0, Math.min(originalY, maxY));
        if (!zhfix$loggedClamp) {
            zhfix$loggedClamp = true;
            ZhFix.LOGGER.info("REI menu {}x{} at ({},{}), screen {}x{}, clamped to ({},{})",
                    menuBounds.width, menuBounds.height, originalX, originalY,
                    screen.width, screen.height, clampedX, clampedY);
        }
        if (clampedX == originalX && clampedY == originalY) return;

        menuStartPoint.x = clampedX;
        menuStartPoint.y = clampedY;
        this.bounds.setAs(createBounds().getFloatingBounds());
    }

    /** 每个菜单实例在首次绘制后打印一次条目布局，用于确认条目确实被绘制以及裁剪范围。 */
    @Inject(method = "render", at = @At("TAIL"))
    private void zhfix$logMenuRender(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (zhfix$loggedRender) return;
        zhfix$loggedRender = true;
        Rectangle inner = getInnerBounds();
        Rectangle scissor = scrolling.getScissorBounds();
        StringBuilder entries = new StringBuilder();
        for (FavoriteMenuEntry child : this.children()) {
            entries.append('[').append(child.getClass().getSimpleName())
                    .append(" x=").append(child instanceof AbstractMenuEntry entry ? entry.getX() : -1)
                    .append(" y=").append(child instanceof AbstractMenuEntry entry ? entry.getY() : -1)
                    .append(" w=").append(child.getEntryWidth())
                    .append(" h=").append(child.getEntryHeight())
                    .append(" rendering=").append(!(child instanceof AbstractMenuEntry entry) || entry.isRendering())
                    .append(']');
        }
        ZhFix.LOGGER.info("REI menu render inner={} scissor={} scrollBar={} entries={}",
                inner, scissor, scrolling.hasScrollBar(), entries);
    }
}
