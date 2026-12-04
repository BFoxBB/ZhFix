package ys.zhfix.mixin;

import java.lang.reflect.Field;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ys.zhfix.ZhFix;

/**
 * No Chat Reports puts its 20px button in the multiplayer footer at height - 40, while In-Game
 * Account Switcher uses height - 30. The buttons therefore overlap by 10px. Run after both mods
 * and place NCR four pixels above IAS, preserving NCR's separate top-right layout on narrow screens.
 */
@Mixin(value = JoinMultiplayerScreen.class, priority = 2000)
public abstract class MultiplayerButtonLayoutMixin {

    private static final int ZHFIX_BUTTON_GAP = 4;

    private static boolean zhfix$logged;

    @Inject(method = "repositionElements", at = @At("RETURN"))
    private void zhfix$stackMultiplayerButtons(CallbackInfo ci) {
        AbstractWidget ncr = zhfix$getWidget("ncrButton");
        AbstractWidget ias = zhfix$getWidget("ias_button");
        if (ncr == null || ias == null || !ncr.visible || !ias.visible || ncr.getY() <= 6) {
            return;
        }

        ncr.setY(ias.getY() - ncr.getHeight() - ZHFIX_BUTTON_GAP);
        ias.setX(ncr.getX());

        if (!zhfix$logged) {
            zhfix$logged = true;
            ZhFix.LOGGER.info("multiplayer buttons arranged: No Chat Reports above In-Game Account Switcher");
        }
    }

    private AbstractWidget zhfix$getWidget(String fieldName) {
        try {
            Field field = JoinMultiplayerScreen.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(this);
            return value instanceof AbstractWidget widget ? widget : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Either optional mod is absent or its button has not been created yet.
            return null;
        }
    }
}
