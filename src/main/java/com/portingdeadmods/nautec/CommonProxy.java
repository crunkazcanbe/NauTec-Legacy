package com.portingdeadmods.nautec;

import net.minecraft.util.math.BlockPos;

public class CommonProxy {
    public void preInit() {
    }

    public void init() {
    }

    public void openStationScreen(BlockPos pos) {
    }

    /** Client returns the diving helmet model; generic so the server never sees ModelBiped. */
    public <T> T divingHelmetModel(T def) {
        return null;
    }
}
