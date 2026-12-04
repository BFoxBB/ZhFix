package ys.zhfix.mixin;

import fi.dy.masa.malilib.util.InfoUtils;
import fi.dy.masa.malilib.util.StringUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MaLiLib sends actionbar messages through Component.translatable directly. Vanilla translation
 * components do not format String.format specifiers such as %d, leaving messages like
 * "Set/moved point %d to %s" unexpanded. Format through MaLiLib first, then send literal text.
 */
@Mixin(InfoUtils.class)
public abstract class InfoUtilsActionbarMixin {

    @Redirect(
        method = "printActionbarMessage(Ljava/lang/String;[Ljava/lang/Object;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"
        )
    )
    private static MutableComponent zhfix$formatActionbarMessage(String key, Object[] args) {
        try {
            return Component.literal(StringUtils.translate(key, args));
        } catch (Throwable ignored) {
            return Component.translatable(key, args);
        }
    }
}
