package com.ssscript.taczfixes.common.compat.tlm;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.client.animation.HardcodedAnimationManger;

@LittleMaidExtension
public final class TlmDualWieldExtension implements ILittleMaid {
    @Override
    public void addHardcodeAnimation(HardcodedAnimationManger manger) {
        manger.addMaidAnimation(new TlmDualWieldAnimation());
    }
}
