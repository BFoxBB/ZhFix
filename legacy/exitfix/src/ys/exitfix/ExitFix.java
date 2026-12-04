package ys.exitfix;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExitFix implements ClientModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("ExitFix");

    @Override
    public void onInitializeClient() {
        LOGGER.info("ExitFix loaded: the client will not wait forever for leftover non-daemon threads");
    }
}
