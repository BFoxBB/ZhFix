package ys.zhfix;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ZhFix implements ModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("ZhFix");

    @Override
    public void onInitialize() {
        LOGGER.info("ZhFix loaded: damage-type ids follow the live world registry, and the client no longer hangs on exit");
    }
}
