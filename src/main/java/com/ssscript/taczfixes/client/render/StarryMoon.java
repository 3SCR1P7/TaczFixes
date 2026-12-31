package com.ssscript.taczfixes.client.render;

import com.tacz.guns.client.model.bedrock.BedrockPart;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** One receiver frame for all the fragments looking into the same gun. */
final class StarryMoon {
    // Render types may be batched until both hands have been submitted. A slot has
    // stable identity in the material cache, even as its transform changes every frame.
    private static final List<StarryMoon> slots = new ArrayList<>();
    private static int used;

    final Matrix4f frame = new Matrix4f();
    private boolean foundReceiver;

    static void beginFrame() {
        used = 0;
    }

    static StarryMoon acquire() {
        if (used == slots.size()) slots.add(new StarryMoon());
        StarryMoon moon = slots.get(used++);
        moon.frame.zero();
        moon.foundReceiver = false;
        return moon;
    }

    void sample(BedrockPart part, Matrix4f toRest, FinishPlacement placement) {
        if (foundReceiver || !FinishGeometry.canAnchor(part)) return;
        var mount = placement.mount();
        if (part.name == null && part.getParent() != null) part = part.getParent();
        boolean receiver = mount != null && mount.receiver() != null && mount.receiver().equals(part.name);
        // An LOD model can omit the measured bone. Keep the first rigid body part
        // as a fallback, never a separate transform for each bevel or moving bolt.
        if (!receiver && frame.m33() != 0) return;
        toRest.invertAffine(frame);
        placement.applyTo(frame);
        if (!frame.isFinite()) frame.zero();
        else foundReceiver = receiver;
    }
}
