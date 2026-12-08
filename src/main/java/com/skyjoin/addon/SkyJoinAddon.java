package com.skyjoin.addon;

import com.skyjoin.addon.modules.AutoSkyblock;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SkyJoinAddon extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("SkyJoin");

    @Override
    public void onInitialize() {
        LOG.info("SkyJoin loaded");
        Modules.get().add(new AutoSkyblock());
    }

    @Override
    public String getPackage() {
        return "com.skyjoin.addon";
    }
}
