package ys.zhfix;

import net.fabricmc.api.ClientModInitializer;
import ys.zhfix.cui.CuiSelectionSync;

public class ZhFixClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        try {
            CuiSelectionSync.register();
        } catch (Throwable t) {
            ZhFix.LOGGER.warn("ZhFix client features could not be initialized", t);
        }
    }
}
