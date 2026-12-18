package com.ssscript.taczfixes.client.util.refit;

import com.ssscript.taczfixes.common.util.ItemNbt;
import com.ssscript.taczfixes.common.data.CustomSlotDefinition;
import com.ssscript.taczfixes.common.data.CustomSlotManager;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.ZeroingHelper;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import com.tacz.guns.api.modifier.JsonProperty;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.resource.CommonAssetsManager;
import com.tacz.guns.resource.modifier.AttachmentPropertyManager;
import com.tacz.guns.resource.modifier.custom.AdsModifier;
import com.tacz.guns.resource.pojo.data.attachment.AttachmentData;
import com.tacz.guns.resource.pojo.data.attachment.Modifier;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ScopeSwitchState {
    private static final Map<ResourceLocation, String> ACTIVE = new HashMap<>();

    public static float aimingProgressValue = 0f;

    private ScopeSwitchState() {
    }

    /** 退出世界/登出时清理, 避免旧枪 id 状态跨世界残留。 */
    public static void clear() {
        ACTIVE.clear();
        aimingProgressValue = 0f;
        CustomSlotAimMatrix.reset();
    }

    public static String getActiveSlot(ItemStack gun) {
        ResourceLocation gunId = gunId(gun);
        if (gunId == null) return null;
        if (ZeroingHelper.hasSavedSlot(gun)) {
            String saved = ZeroingHelper.activeSlot(gun);
            return saved != null && isCandidateInstalled(gun, saved) ? saved : null;
        }
        String active = ACTIVE.get(gunId);
        if (active != null && !isCandidateInstalled(gun, active)) {
            // 瞄具已被拆除: 失效并回到默认(标准槽瞄具/机瞄)视角。
            ACTIVE.remove(gunId);
            return null;
        }
        return active;
    }

    /** 槽位里是否装有可用的瞄具(不限制槽位定义类型, 兼容 type=custom 的自定义槽)。 */
    private static boolean isCandidateInstalled(ItemStack gun, String slotId) {
        return isScopeLikeInstalled(gun, slotId);
    }

    private static boolean isScopeLikeInstalled(ItemStack gun, String slotId) {
        CustomSlotDefinition def = CustomSlotManager.getSlots(gun).get(slotId);
        if (def == null) return false;
        ItemStack item = CustomSlotStorage.get(gun, slotId);
        if (item.isEmpty()) return false;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
        if (attachment == null) return false;
        ResourceLocation id = attachment.getAttachmentId(item);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) return false;
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.isScope() || index.isSight())
                .orElse(false);
    }

    public static void cycle(ItemStack gun) {
        ResourceLocation gunId = gunId(gun);
        if (gunId == null) return;
        List<String> candidates = collectCandidates(gun);
        String active = getActiveSlot(gun);
        if (active != null && !candidates.contains(active)) {
            active = null;
        }
        String next;
        if (active == null) {
            next = candidates.isEmpty() ? null : candidates.get(0);
        } else {
            int idx = candidates.indexOf(active);
            if (idx + 1 < candidates.size()) {
                next = candidates.get(idx + 1);
            } else {
                next = null;
            }
        }
        if (next == null) {
            ACTIVE.remove(gunId);
        } else {
            ACTIVE.put(gunId, next);
        }
        com.ssscript.taczfixes.client.handler.ZeroingHandler.syncOptic(gun, active, next);
    }

    public static float aimingZoom(IGun iGun, ItemStack gun) {
        String active = getActiveSlot(gun);
        Float custom = null;
        if (active != null) {
            ItemStack scope = CustomSlotStorage.get(gun, active);
            if (!scope.isEmpty()) {
                IAttachment attachment = IAttachment.getIAttachmentOrNull(scope);
                ResourceLocation id = attachment == null ? DefaultAssets.EMPTY_ATTACHMENT_ID : attachment.getAttachmentId(scope);
                if (!DefaultAssets.isEmptyAttachmentId(id)) {
                    float[] zooms = TimelessAPI.getClientAttachmentIndex(id).map(ClientAttachmentIndex::getZoom).orElse(null);
                    if (zooms != null) {
                        int zoomNumber = AttachmentItemDataAccessor.getZoomNumberFromTag(ItemNbt.get(scope));
                        custom = zooms[zoomNumber % zooms.length];
                    }
                }
            }
        }
        return custom != null ? custom : iGun.getAimingZoom(gun);
    }

    public static boolean isCustomScopeSlotActive(ItemStack gun) {
        String active = getActiveSlot(gun);
        if (active == null) return false;
        return isScopeLikeInstalled(gun, active);
    }

    /** 当前自定义槽瞄具处于 scope 视图时返回 id; 组合瞄具的 sight 视图返回 null。 */
    public static ResourceLocation activeCustomScopeViewId(ItemStack gun) {
        String active = getActiveSlot(gun);
        if (active == null) return null;
        ItemStack item = CustomSlotStorage.get(gun, active);
        if (item.isEmpty()) return null;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
        if (attachment == null) return null;
        ResourceLocation id = attachment.getAttachmentId(item);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) return null;
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.isScope() && ScopeViewHelper.isScopeView(index, ItemNbt.get(item)) ? id : null)
                .orElse(null);
    }

    /** 当前自定义槽瞄具的 id(scope 或 sight 均可), 用于复刻原生瞄具的开镜定位路径。 */
    public static ResourceLocation activeCustomOpticId(ItemStack gun) {
        String active = getActiveSlot(gun);
        if (active == null) return null;
        ItemStack item = CustomSlotStorage.get(gun, active);
        if (item.isEmpty()) return null;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
        if (attachment == null) return null;
        ResourceLocation id = attachment.getAttachmentId(item);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) return null;
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.isScope() || index.isSight() ? id : null)
                .orElse(null);
    }

    /** 当前自定义槽瞄具的 id, 仅当其类型是 scope(不是 sight)时返回。 */
    public static ResourceLocation activeCustomScopeId(ItemStack gun) {
        String active = getActiveSlot(gun);
        if (active == null) return null;
        ItemStack item = CustomSlotStorage.get(gun, active);
        if (item.isEmpty()) return null;
        IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
        if (attachment == null) return null;
        ResourceLocation id = attachment.getAttachmentId(item);
        if (id == null || DefaultAssets.isEmptyAttachmentId(id)) return null;
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(index -> index.isScope() ? id : null)
                .orElse(null);
    }



    /** 枪上是否还装有除 exclude 之外的其它可切换瞄具(自定义槽里的 scope/sight)。 */
    public static boolean hasOtherOptics(ItemStack gun, ResourceLocation exclude) {
        if (gun == null || gun.isEmpty()) return false;
        for (String slotId : collectCandidates(gun)) {
            ItemStack item = CustomSlotStorage.get(gun, slotId);
            if (item.isEmpty()) continue;
            IAttachment attachment = IAttachment.getIAttachmentOrNull(item);
            if (attachment == null) continue;
            ResourceLocation id = attachment.getAttachmentId(item);
            if (id != null && !DefaultAssets.isEmptyAttachmentId(id) && !id.equals(exclude)) {
                return true;
            }
        }
        return false;
    }

    public static Optional<Float> customScopeAimTime(ItemStack gun) {
        return customScopeAimTime(gun, -1.0F);
    }

    public static Optional<Float> customScopeAimTime(ItemStack gun, float baseAimTime) {
        if (!isCustomScopeSlotActive(gun)) return Optional.empty();
        String active = getActiveSlot(gun);
        ResourceLocation gunId = gunId(gun);
        if (active == null || gunId == null) return Optional.empty();
        ItemStack scope = CustomSlotStorage.get(gun, active);
        if (scope.isEmpty()) return Optional.empty();
        IAttachment attachment = IAttachment.getIAttachmentOrNull(scope);
        if (attachment == null) return Optional.empty();
        // base: 传入全配件修饰后的开镜时间; 无传入时退化为枪械基础值
        float base = baseAimTime >= 0.0F ? baseAimTime
                : TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getGunData().getAimTime())
                .orElse(1.0f);
        double result = base;
        ResourceLocation attachmentId = attachment.getAttachmentId(scope);
        AttachmentData data = CommonAssetsManager.get().getAttachmentData(attachmentId);
        if (data == null) {
            data = TimelessAPI.getCommonAttachmentIndex(attachmentId)
                    .map(CommonAttachmentIndex::getData)
                    .orElse(null);
        }
        if (data != null && data.getModifier() != null) {
            JsonProperty<?> property = data.getModifier().get(AdsModifier.ID);
            if (property != null && property.getValue() instanceof Modifier modifier) {
                result = AttachmentPropertyManager.eval(modifier, result);
            }
        }
        return Optional.of((float) Math.max(0, result));
    }

    public static ResourceLocation attachmentId(IGun iGun, ItemStack gun, AttachmentType type) {
        if (type == AttachmentType.SCOPE) {
            String active = getActiveSlot(gun);
            if (active != null) {
                ItemStack scope = CustomSlotStorage.get(gun, active);
                if (!scope.isEmpty()) {
                    IAttachment attachment = IAttachment.getIAttachmentOrNull(scope);
                    if (attachment != null) return attachment.getAttachmentId(scope);
                }
            }
        }
        return iGun.getAttachmentId(gun, type);
    }

    public static CompoundTag attachmentTag(IGun iGun, ItemStack gun, AttachmentType type) {
        if (type == AttachmentType.SCOPE) {
            String active = getActiveSlot(gun);
            if (active != null) {
                ItemStack scope = CustomSlotStorage.get(gun, active);
                if (!scope.isEmpty() && ItemNbt.get(scope) != null) return ItemNbt.get(scope);
            }
        }
        return iGun.getAttachmentTag(gun, type);
    }

    private static List<String> collectCandidates(ItemStack gun) {
        List<String> list = new ArrayList<>();
        IGun igun = IGun.getIGunOrNull(gun);
        if (igun == null) return list;
        ResourceLocation gunId = igun.getGunId(gun);
        Map<String, CustomSlotDefinition> slots = CustomSlotManager.getSlots(gun);
        for (Map.Entry<String, CustomSlotDefinition> entry : slots.entrySet()) {
            CustomSlotDefinition def = entry.getValue();
            if (def == null) continue;
            if (!isScopeLikeInstalled(gun, entry.getKey())) continue;
            if (!CustomSlotManager.isDependenceMet(gunId, gun, def)) continue;
            list.add(entry.getKey());
        }
        return list;
    }

    private static ResourceLocation gunId(ItemStack gun) {
        IGun igun = IGun.getIGunOrNull(gun);
        return igun == null ? null : igun.getGunId(gun);
    }
}
