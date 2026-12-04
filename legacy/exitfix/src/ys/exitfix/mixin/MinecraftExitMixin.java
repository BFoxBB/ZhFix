package ys.exitfix.mixin;

import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Some mods (for example the outdated Baritone 1.19 build) keep non-daemon worker threads alive
 * after the game loop has finished. The JVM then waits for them forever, the client shutdown
 * watchdog fires and a "Client shutdown from post-main" crash report is written.
 *
 * Once the game loop returns everything the game needs has already been saved, so ending the
 * process here is safe; a daemon backstop guarantees the JVM never hangs inside shutdown hooks.
 */
@Mixin(Minecraft.class)
public class MinecraftExitMixin {

    private static final Logger exitfix$log = LoggerFactory.getLogger("ExitFix");

    @Inject(method = "run", at = @At("RETURN"))
    private void exitfix$forceShutdown(CallbackInfo ci) {
        exitfix$log.info("game loop returned, finishing the process");
        Thread backstop = new Thread(() -> {
            try {
                Thread.sleep(8000L);
            } catch (InterruptedException ignored) {
                // halting anyway
            }
            Runtime.getRuntime().halt(0);
        }, "ExitFix-backstop");
        backstop.setDaemon(true);
        backstop.start();
        System.exit(0);
    }
}
