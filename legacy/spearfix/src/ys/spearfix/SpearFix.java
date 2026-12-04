package ys.spearfix;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SpearFix implements ModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("SpearFix");

    @Override
    public void onInitialize() {
        LOGGER.info("SpearFix loaded: damage type ids will be resolved against the live world registry");
    }
}
