package com.inxups.inxvscore;

import net.fabricmc.api.ModInitializer;
import net.xiaoyu233.fml.ModResourceManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class InxvsCore implements ModInitializer {
    public static final String MOD_ID = "inxvscore";
    public static final Logger LOGGER = LogManager.getLogger("InxvsCore");

    @Override
    public void onInitialize() {
        ModResourceManager.addResourcePackDomain(MOD_ID);
        LOGGER.info("InxvsCore initialized");
    }
}
