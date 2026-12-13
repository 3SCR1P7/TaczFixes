package com.ssscript.taczfixes.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ssscript.taczfixes.client.util.refit.StandbySlotBuffer;
import com.ssscript.taczfixes.common.util.AttachmentGroupOffsetHelper;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.BedrockAttachmentModel;
import com.tacz.guns.client.model.BedrockGunModel;
import com.tacz.guns.client.model.bedrock.BedrockModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Locale;

/** Resolves the optional grip_hand locator from an installed attachment model. */
public final class GripHandLocator {
    public static final String NODE = "grip_hand";

    private GripHandLocator() {
    }

    /** Aligns the gun model's lefthand_pos node to the installed grip locator. */
    public static void applyToLeftHand(BedrockGunModel gunModel, ItemStack gunStack) {
        if (gunModel == null || gunStack == null || gunStack.isEmpty()) return;
        IGun gun = IGun.getIGunOrNull(gunStack);
        if (gun == null) return;

        LocatorMount locatorMount = findInstalledLocatorModel(gunStack, gun);
        if (locatorMount == null) return;

        String slotKey = locatorMount.type().name().toLowerCase(Locale.ROOT);
        BedrockPart locator = findLocator(locatorMount.model());
        BedrockPart mount = gunModel.getNode(slotKey + "_pos");
        BedrockPart hand = gunModel.getNode("lefthand_pos");
        if (locator == null) return;
        if (mount == null || hand == null) {
            return;
        }

        Matrix4f target = resolveTarget(gunStack, locatorMount, mount, locator);
        if (target == null) return;

        Matrix4f parent = parentMatrix(hand);
        PoseStack handPose = new PoseStack();
        StandbySlotBuffer.applyNodePathTransform(hand, handPose);
        Vector3f currentPosition = handPose.last().pose().getTranslation(new Vector3f());
        Vector3f targetPosition = target.getTranslation(new Vector3f());
        Vector3f delta = parent.invert().transformDirection(targetPosition.sub(currentPosition));
        if (!delta.isFinite()) return;

        hand.offsetX += delta.x;
        hand.offsetY += delta.y;
        hand.offsetZ += delta.z;
    }

    private static Matrix4f parentMatrix(BedrockPart node) {
        PoseStack pose = new PoseStack();
        ArrayList<BedrockPart> path = new ArrayList<>();
        for (BedrockPart part = node.getParent(); part != null; part = part.getParent()) path.add(part);
        for (int i = path.size() - 1; i >= 0; i--) path.get(i).translateAndRotateAndScale(pose);
        return new Matrix4f(pose.last().pose());
    }

    private static Matrix4f resolveTarget(ItemStack gunStack, LocatorMount locatorMount,
                                          BedrockPart mount, BedrockPart locator) {
        String slotKey = locatorMount.type().name().toLowerCase(Locale.ROOT);
        PoseStack pose = new PoseStack();
        StandbySlotBuffer.applyNodePathTransform(mount, pose);
        // This is the same pivot correction AttachmentRender applies before rendering the attachment model.
        pose.translate(0.0F, -1.5F, 0.0F);
        AttachmentGroupOffsetHelper.applyForGun(pose, gunStack, slotKey);
        StandbySlotBuffer.applyPosAlter(mount, gunStack, pose, slotKey);
        StandbySlotBuffer.applyNodePathTransform(locator, pose);
        Matrix4f result = new Matrix4f(pose.last().pose());
        return finite(result) ? result : null;
    }

    private static BedrockPart findLocator(BedrockModel model) {
        if (model == null) return null;
        BedrockPart node = model.getNode(NODE);
        return node == null ? model.getNode("grip_locator") : node;
    }

    private static LocatorMount findInstalledLocatorModel(ItemStack gunStack, IGun gun) {
        LocatorMount gripAttachment = null;
        for (AttachmentType type : AttachmentType.values()) {
            if (type != AttachmentType.GRIP) continue;
            LocatorMount mount = findLocatorForType(gunStack, gun, type);
            if (mount != null) {
                if (findLocator(mount.model()) != null) return mount;
                gripAttachment = mount;
            }
        }
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.GRIP || type == AttachmentType.NONE) continue;
            LocatorMount mount = findLocatorForType(gunStack, gun, type);
            if (mount != null && findLocator(mount.model()) != null) return mount;
        }
        return gripAttachment;
    }

    private static LocatorMount findLocatorForType(ItemStack gunStack, IGun gun, AttachmentType type) {
        ItemStack attachmentStack = gun.getAttachment(gunStack, type);
        IAttachment attachment = attachmentStack == null || attachmentStack.isEmpty()
                ? null : IAttachment.getIAttachmentOrNull(attachmentStack);
        ResourceLocation id = attachment == null ? null : attachment.getAttachmentId(attachmentStack);
        if (id == null || com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(id)) {
            id = gun.getBuiltInAttachmentId(gunStack, type);
        }
        if (id == null || com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(id)) return null;
        BedrockAttachmentModel model = TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.getAttachmentModel()).orElse(null);
        return model == null ? null : new LocatorMount(model, type, id);
    }

    private static boolean finite(Matrix4f matrix) {
        return matrix != null
                && Float.isFinite(matrix.m00()) && Float.isFinite(matrix.m01()) && Float.isFinite(matrix.m02())
                && Float.isFinite(matrix.m10()) && Float.isFinite(matrix.m11()) && Float.isFinite(matrix.m12())
                && Float.isFinite(matrix.m20()) && Float.isFinite(matrix.m21()) && Float.isFinite(matrix.m22())
                && Float.isFinite(matrix.m30()) && Float.isFinite(matrix.m31()) && Float.isFinite(matrix.m32());
    }

    private record LocatorMount(BedrockAttachmentModel model, AttachmentType type, ResourceLocation id) {
    }
}
