package com.ssscript.taczfixes.common.mixin.gun;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ssscript.taczfixes.common.data.CustomFireModeManager;
import com.ssscript.taczfixes.common.network.ServerMessageOffhandActionResult;
import com.ssscript.taczfixes.common.util.ClientOnlyDispatch;
import com.ssscript.taczfixes.common.util.CustomSlotStorage;
import com.ssscript.taczfixes.common.util.DualReloadTimeController;
import com.ssscript.taczfixes.common.util.OffhandGunPropertyResolver;
import com.ssscript.taczfixes.common.util.OffhandShooterManager;
import com.ssscript.taczfixes.common.util.GunArchive;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.config.common.GunConfig;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.network.message.ServerMessageSound;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.sound.SoundManager;
import com.tacz.guns.util.CycleTaskHelper;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@SuppressWarnings({"target", "mapping", "public-target", "unresolvable-target", "visibility", "constraints", "overwrite", "default-package", "raw-types"})
@Mixin(value = {ModernKineticGunScriptAPI.class}, remap = false)
public abstract class MixinModernKineticGunScriptAPI {

    @Shadow(remap = false)
    private ItemStack itemStack;

    @Shadow(remap = false)
    private LivingEntity shooter;

    @Shadow(remap = false)
    private ShooterDataHolder dataHolder;

    @Unique
    public String tfGetCustomAttachment(String slotId) {
        ResourceLocation id = CustomSlotStorage.getAttachmentId(itemStack, slotId);
        return id == null ? "tacz:empty" : id.toString();
    }

    /** lua: api:getMainhandGun() 返回主手枪械 id, 主手不是枪械时返回 tacz:empty。 */
    @Unique
    public String getMainhandGun() {
        return taczfixes$handGunId(true);
    }

    /** lua: api:getOffhandGun() 返回副手枪械 id, 副手不是枪械时返回 tacz:empty。 */
    @Unique
    public String getOffhandGun() {
        return taczfixes$handGunId(false);
    }

    @Unique
    private String taczfixes$handGunId(boolean mainhand) {
        if (shooter == null) {
            return com.tacz.guns.api.DefaultAssets.EMPTY_GUN_ID.toString();
        }
        ItemStack stack = mainhand ? shooter.getMainHandItem() : shooter.getOffhandItem();
        IGun gun = stack == null ? null : IGun.getIGunOrNull(stack);
        if (gun == null) {
            return com.tacz.guns.api.DefaultAssets.EMPTY_GUN_ID.toString();
        }
        ResourceLocation id = gun.getGunId(stack);
        if (id == null || id.equals(com.tacz.guns.api.DefaultAssets.EMPTY_GUN_ID)) {
            return com.tacz.guns.api.DefaultAssets.EMPTY_GUN_ID.toString();
        }
        return id.toString();
    }

    /** lua: gun:getLevel() 获取枪械当前经验等级。 */
    @Unique
    public int getLevel() {
        if (itemStack == null || itemStack.isEmpty()) return 0;
        return itemStack.getOrCreateTag().getInt("GunLevel");
    }

    /** lua: gun:getExp() 获取枪械当前经验值。 */
    @Unique
    public int getExp() {
        if (itemStack == null || itemStack.isEmpty()) return 0;
        return itemStack.getOrCreateTag().getInt("GunLevelExp");
    }

    /** lua: gun:setExp(int) 设置枪械经验值并同步重算等级。 */
    @Unique
    public void setExp(int exp) {
        if (itemStack == null || itemStack.isEmpty()) return;
        int oldLevel = GunArchive.level(itemStack);
        if (exp < 0) exp = 0;
        CompoundTag tag = itemStack.getOrCreateTag();
        tag.putInt("GunLevelExp", exp);
        IGun gun = IGun.getIGunOrNull(itemStack);
        if (gun != null) {
            tag.putInt("GunLevel", gun.getLevel(exp));
        }
        if (shooter instanceof ServerPlayer player) {
            GunArchive.levelChanged(itemStack, player, oldLevel, GunArchive.level(itemStack));
        }
    }

    /** lua: api:runCommand("cmd ...") 以开火者身份在服务端执行命令, 命令整体为一个字符串, 参数以空格拼接。
     *  如 api:runCommand("kill @s") / api:runCommand("summon minecraft:lightning_bolt -34 68 -121")。
     *  仅服务端执行, 成功返回 true, 未执行或失败返回 false。 */
    @Unique
    public boolean runCommand(String command) {
        if (command == null) return false;
        String s = command.trim();
        if (s.isEmpty()) return false;
        if (shooter == null) return false;
        if (shooter.level() != null && shooter.level().isClientSide) return false;
        MinecraftServer server = shooter.getServer();
        if (server == null) return false;
        CommandSourceStack source = shooter.createCommandSourceStack().withSuppressedOutput().withPermission(4);
        try {
            return server.getCommands().performPrefixedCommand(source, s) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** 射击流程内激活当前自定义模式, 使 GunData 的 adjust/burst 查询按该 id 精确取用。
     *  激活/清空由外层 LivingEntityShoot 统一管理; 此处仅为 Lua 直调 shootOnce 兜底。 */
    @Inject(method = "shootOnce(Z)V", at = @At("HEAD"), remap = false)
    private void taczfixes$activateCustomModeHead(boolean needConsumeAmmo, CallbackInfo ci) {
        CustomFireModeManager.activateFor(itemStack);
    }

    /** 散布混合: 按配置把同时满足的多个状态(瞄准/移动/潜行/趴下)的散布混合后开火。 */
    @Redirect(method = {"shootOnce"}, at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"), require = 0, remap = false)
    private Object taczfixes$blendSpread(java.util.Map<com.tacz.guns.resource.pojo.data.gun.InaccuracyType, Float> values, Object state) {
        return com.ssscript.taczfixes.common.util.SpreadBlend.select(this.shooter, values);
    }

    /** lua: api:getScoreboardValue("aaaa") 获取开火者玩家在名称 "aaaa"(或任意名字)的计分板上的值。
     *  计分板不存在或开火者无该值返回 0; 仅服务端生效。 */
    @Unique
    public int getScoreboardValue(String objectiveName) {
        if (objectiveName == null || objectiveName.isEmpty()) return 0;
        if (shooter == null) return 0;
        if (shooter.level() != null && shooter.level().isClientSide) return 0;
        MinecraftServer server = shooter.getServer();
        if (server == null) return 0;
        net.minecraft.world.scores.Objective objective =
                server.getScoreboard().getObjective(objectiveName);
        if (objective == null) return 0;
        net.minecraft.world.scores.Score score =
                server.getScoreboard().getOrCreatePlayerScore(shooter.getScoreboardName(), objective);
        return score == null ? 0 : score.getScore();
    }

    /** lua: api:getPlayerFacing() 开火者面向方向 {偏航, 俯仰} (MC 角度, 俯仰正值朝上)。 */
    @Unique
    public org.luaj.vm2.LuaValue getPlayerFacing() {
        return com.ssscript.taczfixes.common.util.ShooterLuaHelper.facing(shooter);
    }

    /** lua: api:getPlayerTarget() 开火者视线指向的方块坐标 {X, Y, Z}(未命中返回 {0,0,0})。 */
    @Unique
    public org.luaj.vm2.LuaValue getPlayerTarget() {
        return com.ssscript.taczfixes.common.util.ShooterLuaHelper.target(shooter);
    }

    /** lua: api:getPlayerPosition() 开火者当前坐标 {X, Y, Z}。 */
    @Unique
    public org.luaj.vm2.LuaValue getPlayerPosition() {
        return com.ssscript.taczfixes.common.util.ShooterLuaHelper.position(shooter);
    }

    /** lua: api:getInput() 开火者(本地玩家)当前按下的所有按键, 列表如 {"key.mouse.left","key.keyboard.1","key.keyboard.down"}。
     *  仅本地客户端玩家有效, 其他情况返回空表。*/
    @Unique
    public org.luaj.vm2.LuaValue getInput() {
        return com.ssscript.taczfixes.common.util.ShooterLuaHelper.input(shooter);
    }

    /** lua: api:getDualWieldState() 当前枪械在双持中的位置: "right"(主手), "left"(副手), "none"(未双持)。 */
    @Unique
    public org.luaj.vm2.LuaValue getDualWieldState() {
        if (shooter == null || !com.ssscript.taczfixes.common.util.DualWieldEligibility.isDualWielding(shooter)) {
            return org.luaj.vm2.LuaValue.valueOf("none");
        }
        if (com.ssscript.taczfixes.common.util.OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return org.luaj.vm2.LuaValue.valueOf("left");
        }
        return org.luaj.vm2.LuaValue.valueOf("right");
    }

    /** lua: api:getChargePower() 当前电量(FE)。 */
    @Unique
    public int getChargePower() {
        return com.ssscript.taczfixes.common.util.ChargeStorage.get(this.itemStack);
    }

    /** lua: api:setChargePower(int) 设置当前电量(FE), 自动截断到 [0, 上限]。 */
    @Unique
    public void setChargePower(int value) {
        com.ssscript.taczfixes.common.util.ChargeStorage.set(this.itemStack, value);
    }

    /** lua: api:getChargePowerMax() 电量上限(FE)。 */
    @Unique
    public int getChargePowerMax() {
        return com.ssscript.taczfixes.common.util.ChargeStorage.getMax(this.itemStack);
    }

    /** lua: api:getDurability() 当前耐久值(未配置耐久的枪械返回 0)。 */
    @Unique
    public int getDurability() {
        return com.ssscript.taczfixes.common.util.DurabilityStorage.get(this.itemStack);
    }

    /** lua: api:getDurabilityMax() 最大耐久值(未配置耐久的枪械返回 0)。 */
    @Unique
    public int getDurabilityMax() {
        return com.ssscript.taczfixes.common.util.DurabilityStorage.getMax(this.itemStack);
    }

    /** lua: api:setDurability(int) 设置当前耐久值, 自动截断到 [0, 上限]。 */
    @Unique
    public void setDurability(int value) {
        com.ssscript.taczfixes.common.util.DurabilityStorage.set(this.itemStack, value);
    }

    /** lua: api:setRecoilMultiplier(float) 此枪械开火时的后坐力乘以此数值。 */
    @Unique
    public void setRecoilMultiplier(float value) {
        com.ssscript.taczfixes.common.util.RecoilMultiplierStorage.set(this.itemStack, value);
    }

    /** lua: api:getEnchantments() 返回此枪械全部附魔及等级, 如 {{"taczfixes:abyssgazer",1},{"taczfixes:pandora_paradox",2}}。 */
    @Unique
    public org.luaj.vm2.LuaValue getEnchantments() {
        org.luaj.vm2.LuaTable result = new org.luaj.vm2.LuaTable();
        if (itemStack == null || itemStack.isEmpty()) {
            return result;
        }
        net.minecraft.nbt.ListTag list = itemStack.getEnchantmentTags();
        int index = 1;
        for (int i = 0; i < list.size(); i++) {
            net.minecraft.nbt.CompoundTag entry = list.getCompound(i);
            String id = entry.getString("id");
            if (id.isEmpty()) {
                continue;
            }
            org.luaj.vm2.LuaTable pair = new org.luaj.vm2.LuaTable();
            pair.set(1, org.luaj.vm2.LuaValue.valueOf(id));
            pair.set(2, org.luaj.vm2.LuaValue.valueOf(entry.getInt("lvl")));
            result.set(index++, pair);
        }
        return result;
    }

    /** lua: api:textShow("Ssscript","vvvv") 将语言文件中的 %vvvv% 占位符替换为 Ssscript。 */
    @Unique
    public void textShow(String value, String name) {
        String key = com.ssscript.taczfixes.common.util.TextShowStorage.normalizeName(name);
        if (key.isEmpty()) {
            return;
        }
        com.ssscript.taczfixes.common.util.TextShowStorage.set(this.itemStack, key, value);
        if (this.shooter != null && this.shooter.level() != null && this.shooter.level().isClientSide) {
            ClientOnlyDispatch.registerTextShow(key);
        }
    }

    /** lua: api:setHudParam("energy", 4200) 发布一个自定义 HUD 参数, HTML HUD 页面按 key 显示。
     *  value 支持 number / string / boolean; 传 nil 删除该参数。仅服务端主手逻辑机生效。 */
    @Unique
    public void setHudParam(String key, org.luaj.vm2.LuaValue value) {
        String name = key == null ? "" : key.trim();
        if (name.isEmpty()) {
            return;
        }
        String text = com.ssscript.taczfixes.common.util.HudParamValues.toText(value);
        java.util.Map<String, String> values = new java.util.HashMap<>();
        java.util.Set<String> removed = new java.util.HashSet<>();
        if (text == null) {
            removed.add(name);
        } else {
            values.put(name, text);
        }
        taczfixes$publishHudParams(values, removed, false);
    }

    /** lua: api:setHudParams({ energy = 4200, mode = "burst" }) 批量发布自定义 HUD 参数。 */
    @Unique
    public void setHudParams(org.luaj.vm2.LuaValue params) {
        if (params == null || !params.istable()) {
            return;
        }
        java.util.Map<String, String> values = new java.util.HashMap<>();
        org.luaj.vm2.LuaTable table = params.checktable();
        org.luaj.vm2.LuaValue key = org.luaj.vm2.LuaValue.NIL;
        while (true) {
            key = table.next(key).arg1();
            if (key.isnil()) {
                break;
            }
            if (!key.isstring()) {
                continue;
            }
            String name = key.tojstring().trim();
            String text = com.ssscript.taczfixes.common.util.HudParamValues.toText(table.get(key));
            if (name.isEmpty() || text == null) {
                continue;
            }
            values.put(name, text);
        }
        if (!values.isEmpty()) {
            taczfixes$publishHudParams(values, java.util.Set.of(), false);
        }
    }

    /** lua: api:clearHudParams() 清空该枪械发布过的全部自定义 HUD 参数。 */
    @Unique
    public void clearHudParams() {
        taczfixes$publishHudParams(java.util.Map.of(), java.util.Set.of(), true);
    }

    /** 把参数变更同步给主手枪械的主人; 副手/非玩家/客户端调用不发布。 */
    @Unique
    private void taczfixes$publishHudParams(java.util.Map<String, String> values,
                                           java.util.Set<String> removed, boolean clear) {
        if (this.itemStack == null || this.itemStack.isEmpty()) {
            return;
        }
        if (this.shooter == null || this.shooter.level() == null || this.shooter.level().isClientSide) {
            return;
        }
        if (!(this.shooter instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return;
        }
        if (com.ssscript.taczfixes.common.util.OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return;
        }
        com.tacz.guns.api.item.IGun gun = com.tacz.guns.api.item.IGun.getIGunOrNull(this.itemStack);
        net.minecraft.resources.ResourceLocation gunId = gun == null ? null : gun.getGunId(this.itemStack);
        if (gunId == null) {
            return;
        }
        int slot = serverPlayer.getInventory().selected;
        com.ssscript.taczfixes.common.network.NetworkHandler.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> serverPlayer),
                new com.ssscript.taczfixes.common.network.ServerMessageHudParam(
                        slot, gunId.toString(), clear, values, removed));
    }

    /** 水下开火拦截: 眼部在水下且按配置/data 禁止时取消整个 shootOnce。 */
    @Inject(method = "shootOnce(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$blockUnderwater(boolean needConsumeAmmo, CallbackInfo ci) {
        if (com.ssscript.taczfixes.common.util.UnderwaterShooting.isBlocked(this.shooter, this.itemStack)) {
            ci.cancel();
        }
    }

    /** blocking.disable_fire: 距前方障碍过近时取消整个 shootOnce。 */
    @Inject(method = "shootOnce(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$blockTooClose(boolean needConsumeAmmo, CallbackInfo ci) {
        if (this.shooter instanceof net.minecraft.world.entity.player.Player player
                && com.ssscript.taczfixes.common.util.GunBlocking.isFireDisabled(player, this.itemStack)) {
            ci.cancel();
        }
    }

    /** burst 连发中途入水/被方块阻挡: 终止本轮连发的后续子弹(不再消耗弹药/生成子弹/播第三人称枪声)。 */
    @Inject(method = "lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$blockBurstPerBullet(boolean needConsumeAmmo, AttachmentCacheProperty cache, int bulletAmount,
                                               GunData gunData, BulletData bulletData, IGunOperator operator,
                                               float damageMultiplier, float bulletSpeed, float inaccuracy,
                                               int soundDistance, boolean silenced, CallbackInfoReturnable<Boolean> cir) {
        if (com.ssscript.taczfixes.common.util.UnderwaterShooting.isBlocked(this.shooter, this.itemStack)) {
            cir.setReturnValue(false);
            return;
        }
        if (this.shooter instanceof net.minecraft.world.entity.player.Player player
                && com.ssscript.taczfixes.common.util.GunBlocking.isFireDisabled(player, this.itemStack)) {
            cir.setReturnValue(false);
        }
    }

    /** 开火前预检查电量; 电量不足且 blocking_fire 时取消整个连发并播放 dry_fire(实际消耗在每发子弹开火时)。 */
    @Inject(method = "shootOnce(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$checkCharge(boolean needConsumeAmmo, CallbackInfo ci) {
        com.ssscript.taczfixes.common.data.GunTaczFixesData.ChargeConfig cfg =
                com.ssscript.taczfixes.common.util.ChargeStorage.config(this.itemStack);
        if (cfg == null || cfg.fire_consumption == null || cfg.fire_consumption.intValue() <= 0) {
            return;
        }
        if (com.ssscript.taczfixes.common.util.ChargeStorage.getMax(this.itemStack) <= 0) {
            return;
        }
        if (com.ssscript.taczfixes.common.util.ChargeStorage.get(this.itemStack) < cfg.fire_consumption.intValue()
                && Boolean.TRUE.equals(cfg.blocking_fire)) {
            taczfixes$playDryFire();
            ci.cancel();
        }
    }

    /** 每发实际开火(含 burst 连发的每一发)消耗一次电量; 中途电量不足且 blocking_fire 时终止本轮连发。 */
    @Inject(method = "lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z",
            at = @At(value = "NEW", target = "com/tacz/guns/network/message/event/ServerMessageGunFire"),
            cancellable = true, remap = false)
    private void taczfixes$consumeChargePerShot(boolean needConsumeAmmo, AttachmentCacheProperty cache, int bulletAmount,
                                                GunData gunData, BulletData bulletData, IGunOperator operator,
                                                float damageMultiplier, float bulletSpeed, float inaccuracy,
                                                int soundDistance, boolean silenced, CallbackInfoReturnable<Boolean> cir) {
        com.ssscript.taczfixes.common.data.GunTaczFixesData.ChargeConfig cfg =
                com.ssscript.taczfixes.common.util.ChargeStorage.config(this.itemStack);
        if (cfg == null || cfg.fire_consumption == null || cfg.fire_consumption.intValue() <= 0) {
            return;
        }
        if (com.ssscript.taczfixes.common.util.ChargeStorage.getMax(this.itemStack) <= 0) {
            return;
        }
        // 本注入早于 reduceAmmoOnce: 空仓/弹药被抢时原版不会消耗弹药, 因此也不应扣电
        if (!taczfixes$hasConsumableAmmo(needConsumeAmmo)) {
            return;
        }
        if (!com.ssscript.taczfixes.common.util.ChargeStorage.consume(this.itemStack, cfg.fire_consumption.intValue())
                && Boolean.TRUE.equals(cfg.blocking_fire)) {
            taczfixes$playDryFire();
            cir.setReturnValue(false);
        }
    }

    /** 空仓反馈: 服务端通过 TaCZ 已有的 ServerMessageSound 包把 dry_fire 声音发给开火玩家, 由客户端解析
     *  枪械 display 音效后播放。旧实现要求 level().isClientSide, 但 shootOnce 只在服务端执行, 空仓音效永远不播。 */
    @Unique
    private void taczfixes$playDryFire() {
        if (this.shooter == null || this.shooter.level() == null || this.shooter.level().isClientSide) {
            return;
        }
        if (!(this.shooter instanceof ServerPlayer serverPlayer)) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(this.itemStack);
        if (gun == null) {
            return;
        }
        ResourceLocation gunId = gun.getGunId(this.itemStack);
        ResourceLocation displayId = gun.getGunDisplayId(this.itemStack);
        if (gunId == null || displayId == null) {
            return;
        }
        // 与 ClientOnlyDispatch.playDryFireFeedback 语义一致: 只让开火玩家自己听到空仓音效
        com.tacz.guns.network.NetworkHandler.sendToClientPlayer(
                new ServerMessageSound(serverPlayer.getId(), gunId, displayId, SoundManager.DRY_FIRE_SOUND,
                        1.0F, 1.0F, GunConfig.DEFAULT_GUN_OTHER_SOUND_DISTANCE.get().intValue()),
                serverPlayer);
    }

    /** 耐久为 0 时的开火前处理: disable 阻拦开火(播放 dry_fire), remove 移除枪械。 */
    @Inject(method = "shootOnce(Z)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void taczfixes$checkDurability(boolean needConsumeAmmo, CallbackInfo ci) {
        com.ssscript.taczfixes.common.data.GunTaczFixesData.DurabilityConfig cfg =
                com.ssscript.taczfixes.common.util.DurabilityStorage.config(this.itemStack);
        if (cfg == null || com.ssscript.taczfixes.common.util.DurabilityStorage.getMax(this.itemStack) <= 0) {
            return;
        }
        if (com.ssscript.taczfixes.common.util.DurabilityStorage.get(this.itemStack) > 0) {
            return;
        }
        String action = com.ssscript.taczfixes.common.util.DurabilityStorage.damageAction(cfg);
        if ("none".equals(action)) {
            return;
        }
        if ("remove".equals(action)) {
            taczfixes$removeBrokenGun();
        } else {
            taczfixes$playDryFire();
        }
        ci.cancel();
    }

    /** 每发实际开火消耗一次耐久; 归零时按 damage_action 移除枪械(disable 由开火前检查拦截)。 */
    @Inject(method = "lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z",
            at = @At(value = "NEW", target = "com/tacz/guns/network/message/event/ServerMessageGunFire"),
            cancellable = true, remap = false)
    private void taczfixes$consumeDurabilityPerShot(boolean needConsumeAmmo, AttachmentCacheProperty cache, int bulletAmount,
                                                    GunData gunData, BulletData bulletData, IGunOperator operator,
                                                    float damageMultiplier, float bulletSpeed, float inaccuracy,
                                                    int soundDistance, boolean silenced, CallbackInfoReturnable<Boolean> cir) {
        if (this.itemStack == null || this.itemStack.isEmpty()) {
            // 归零后被移除的枪械(remove): 终止本轮连发的后续子弹
            cir.setReturnValue(false);
            return;
        }
        com.ssscript.taczfixes.common.data.GunTaczFixesData.DurabilityConfig cfg =
                com.ssscript.taczfixes.common.util.DurabilityStorage.config(this.itemStack);
        if (cfg == null || com.ssscript.taczfixes.common.util.DurabilityStorage.getMax(this.itemStack) <= 0) {
            return;
        }
        int consumption = cfg.fire_consumption == null ? 0 : cfg.fire_consumption;
        if (consumption <= 0) {
            return;
        }
        // 与电量同理: 本发不会被 reduceAmmoOnce 消耗弹药时不扣耐久(空仓/手动枪无膛内弹等)
        if (!taczfixes$hasConsumableAmmo(needConsumeAmmo)) {
            return;
        }
        int remaining = com.ssscript.taczfixes.common.util.DurabilityStorage.consume(this.itemStack, consumption);
        if (remaining <= 0 && "remove".equals(com.ssscript.taczfixes.common.util.DurabilityStorage.damageAction(cfg))) {
            taczfixes$removeBrokenGun();
        }
    }

    /** 本发是否真的会消耗一发弹药。按 reduceAmmoOnce 的判定复刻(无副作用): 空仓/弹药被抢/手动枪无膛内弹时
     *  原版开火会中止且不消耗, 因此电量与耐久都不应被扣。needConsumeAmmo 为 false(Lua/无限弹药)时按原逻辑放行。 */
    @Unique
    private boolean taczfixes$hasConsumableAmmo(boolean needConsumeAmmo) {
        if (!needConsumeAmmo) {
            return true;
        }
        IGun gun = IGun.getIGunOrNull(this.itemStack);
        if (gun == null) {
            return false;
        }
        ResourceLocation gunId = gun.getGunId(this.itemStack);
        if (gunId == null) {
            return false;
        }
        GunData gunData = TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getGunData()).orElse(null);
        Bolt bolt = gunData == null ? null : gunData.getBolt();
        if (bolt == null) {
            return false;
        }
        // 手动枪(reduceAmmoOnce 只消耗膛内那发)必须膛内有弹; 开膛枪不消耗膛内弹
        boolean hasAmmoInBarrel = gun.hasBulletInBarrel(this.itemStack) && bolt != Bolt.OPEN_BOLT;
        if (bolt == Bolt.MANUAL_ACTION) {
            return hasAmmoInBarrel;
        }
        boolean hasInventoryAmmo;
        if (!gun.useInventoryAmmo(this.itemStack)) {
            hasInventoryAmmo = false;
        } else {
            boolean needCheck = gunData.getReloadData() == null
                    || IGunOperator.fromLivingEntity(this.shooter).needCheckAmmo() && !gunData.getReloadData().isInfinite();
            hasInventoryAmmo = gun.hasInventoryAmmo(this.shooter, this.itemStack, needCheck);
        }
        boolean noAmmo = gun.useInventoryAmmo(this.itemStack)
                ? !hasInventoryAmmo
                : gun.getCurrentAmmoCount(this.itemStack) < 1;
        if (!noAmmo) {
            return true;
        }
        // 弹匣/背包无弹时, 闭膛枪只有膛内还留有一发才会被 reduceAmmoOnce 消耗
        return bolt == Bolt.CLOSED_BOLT && hasAmmoInBarrel;
    }

    /** 移除损坏的枪械并播放原版损坏音效(仅服务端)。 */
    @Unique
    private void taczfixes$removeBrokenGun() {
        this.itemStack.shrink(this.itemStack.getCount());
        if (this.shooter != null && this.shooter.level() != null && !this.shooter.level().isClientSide) {
            this.shooter.level().playSound(null, this.shooter.getX(), this.shooter.getY(), this.shooter.getZ(),
                    net.minecraft.sounds.SoundEvents.ITEM_BREAK, this.shooter.getSoundSource(), 0.8f,
                    0.8f + this.shooter.level().random.nextFloat() * 0.4f);
        }
    }

    /** lua: api:replaceData("tacz:ak47_data") 将此枪械的 data 替换为指定 id 的枪械数据, 成功返回 true。 */
    @Unique
    public boolean replaceData(String dataId) {
        return replaceGunId(dataId, false);
    }

    /** lua: api:replaceDisplay("tacz:minigun_display") 将此枪械的 display 替换为指定 id, 成功返回 true。 */
    @Unique
    public boolean replaceDisplay(String displayId) {
        return replaceGunId(displayId, true);
    }

    @Unique
    private boolean replaceGunId(String idStr, boolean display) {
        if (idStr == null || idStr.isEmpty()) return false;
        if (itemStack == null || itemStack.isEmpty()) return false;
        if (shooter == null) return false;
        if (shooter.level() != null && shooter.level().isClientSide) return false;
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(idStr.trim());
        if (id == null) return false;
        IGun gun = IGun.getIGunOrNull(itemStack);
        if (gun == null) return false;
        if (!display) {
            // gun data 为共享(服务端)资源, 校验存在性; display 是客户端资源, 服务端无索引, 不校验。
            com.tacz.guns.resource.ICommonResourceProvider provider = com.tacz.guns.resource.CommonAssetsManager.get();
            if (provider == null || provider.getGunIndex(id) == null) return false;
        }
        net.minecraft.resources.ResourceLocation current = display ? gun.getGunDisplayId(itemStack) : gun.getGunId(itemStack);
        boolean same = id.equals(current);
        if (display) {
            gun.setGunDisplayId(itemStack, id);
        } else {
            gun.setGunId(itemStack, id);
        }
        if (!same && shooter instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            // 直推客户端手持物品同步 NBT, 保证下一帧立即使用新的 data/display 渲染
            com.ssscript.taczfixes.common.network.NetworkHandler.CHANNEL.send(
                    net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> serverPlayer),
                    new com.ssscript.taczfixes.common.network.ClientMessageReplaceGun(id.toString(), display));
            serverPlayer.inventoryMenu.broadcastChanges();
        }
        return true;
    }

    @Inject(method = {"getReloadTime"}, at = {@At("RETURN")}, cancellable = true)
    private void dualWield$slowReloadClock(CallbackInfoReturnable<Long> callback) {
        callback.setReturnValue(Long.valueOf(DualReloadTimeController.toVirtualDuration(this.dataHolder, this.itemStack, callback.getReturnValue().longValue())));
    }

    @ModifyVariable(method = {"adjustReloadTime"}, at = @At("HEAD"), argsOnly = true, ordinal = ServerMessageOffhandActionResult.ACTION_SHOOT)
    private long dualWield$compensateReloadAdjustment(long alpha) {
        return DualReloadTimeController.toRealAdjustment(this.dataHolder, this.itemStack, alpha);
    }

    @Redirect(method = {"safeAsyncTask"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/util/CycleTaskHelper;addCycleTask(Ljava/util/function/BooleanSupplier;JJI)V"), require = 0)
    private void dualWield$guardSafeAsyncTask(BooleanSupplier task, long delayMillis, long periodMillis, int cycles) {
        CycleTaskHelper.addCycleTask(dualWield$wrapManualSafeAsyncTask(task, cycles), delayMillis, periodMillis, cycles);
    }

    @WrapOperation(method = {"shootOnce"}, at = {@At(value = "INVOKE", target = "Lcom/tacz/guns/util/CycleTaskHelper;addCycleTask(Ljava/util/function/BooleanSupplier;JI)V")}, require = 0)
    private void dualWield$guardShootOnceTask(BooleanSupplier task, long periodMillis, int cycles, Operation<Void> original) {
        original.call(new Object[]{dualWield$wrapManualGenerationTask(task), Long.valueOf(periodMillis), Integer.valueOf(cycles)});
    }

    @Unique
    private BooleanSupplier dualWield$wrapManualGenerationTask(BooleanSupplier task) {
        if (!OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return task;
        }
        long generation = OffhandShooterManager.captureManualAsyncTaskGeneration(this.dataHolder, this.itemStack);
        if (generation == Long.MIN_VALUE) {
            // 非手动枪(BURST/AUTO 连发)也要在异步周期任务里压入副手上下文:
            // TaCZ 的连发 lambda 与 GunScriptGuard 都会读 getMainHandItem(), 不压上下文时
            // 主手空手/换枪就会让副手连发在第 2 发前中断。
            return dualWield$wrapOffhandContextOnly(task);
        }
        return () -> {
            if (!OffhandShooterManager.isCurrentOffhandContext(this.shooter, this.dataHolder)) {
                return false;
            }
            if (!OffhandShooterManager.isManualAsyncTaskGenerationCurrent(this.shooter, this.dataHolder, this.itemStack, generation)) {
                return false;
            }
            OffhandShooterManager.pushActiveData(this.dataHolder);
            try {
                return task.getAsBoolean();
            } finally {
                OffhandShooterManager.popActiveData();
            }
        };
    }

    /** 非手动枪的副手异步任务: 只校验"仍是当前副手上下文", 并在执行期压入副手上下文。 */
    @Unique
    private BooleanSupplier dualWield$wrapOffhandContextOnly(BooleanSupplier task) {
        return () -> {
            if (!OffhandShooterManager.isCurrentOffhandContext(this.shooter, this.dataHolder)) {
                return false;
            }
            OffhandShooterManager.pushActiveData(this.dataHolder);
            try {
                return task.getAsBoolean();
            } finally {
                OffhandShooterManager.popActiveData();
            }
        };
    }

    @Unique
    private BooleanSupplier dualWield$wrapManualSafeAsyncTask(BooleanSupplier task, int cycles) {
        if (!OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return task;
        }
        long generation = OffhandShooterManager.captureManualAsyncTaskGeneration(this.dataHolder, this.itemStack);
        if (generation == Long.MIN_VALUE) {
            return dualWield$wrapOffhandContextOnly(task);
        }
        OffhandShooterManager.recordManualSafeAsyncTask(this.dataHolder, this.itemStack, generation);
        AtomicInteger completedInvocations = new AtomicInteger();
        AtomicBoolean completionReported = new AtomicBoolean();
        return () -> {
            if (!OffhandShooterManager.isManualAsyncTaskGenerationCurrent(this.shooter, this.dataHolder, this.itemStack, generation)) {
                if (completionReported.compareAndSet(false, true)) {
                    OffhandShooterManager.finishManualSafeAsyncTask(this.dataHolder, this.itemStack, generation);
                    return false;
                }
                return false;
            }
            boolean completedNormally = false;
            OffhandShooterManager.pushActiveData(this.dataHolder);
            try {
                boolean continueTask = task.getAsBoolean();
                completedNormally = true;
                OffhandShooterManager.popActiveData();
                int invocationCount = completedInvocations.incrementAndGet();
                boolean reachedCycleLimit = cycles > 0 && invocationCount >= cycles;
                if ((!continueTask || reachedCycleLimit) && completionReported.compareAndSet(false, true)) {
                    OffhandShooterManager.finishManualSafeAsyncTask(this.dataHolder, this.itemStack, generation);
                }
                return continueTask;
            } catch (Throwable th) {
                OffhandShooterManager.popActiveData();
                if (!completedNormally && completionReported.compareAndSet(false, true)) {
                    OffhandShooterManager.finishManualSafeAsyncTask(this.dataHolder, this.itemStack, generation);
                }
                throw th;
            }
        };
    }

    @Redirect(method = {"shootOnce", "getCachedProperty"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/entity/IGunOperator;getCacheProperty()Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;"))
    private AttachmentCacheProperty dualWield$resolveCache(IGunOperator operator) {
        if (OffhandShooterManager.isOffhandData(this.dataHolder) || OffhandGunPropertyResolver.isActive(this.dataHolder)) {
            return this.dataHolder.cacheProperty;
        }
        return operator.getCacheProperty();
    }

    @Inject(method = {"setAmmoInBarrel"}, at = {@At("HEAD")})
    private void dualWield$recordManualActionChamberRefill(boolean hasAmmo, CallbackInfo callback) {
        if (hasAmmo && OffhandShooterManager.isOffhandData(this.dataHolder)) {
            OffhandShooterManager.recordManualActionChamberRefill(this.dataHolder, this.itemStack);
        }
    }

    @Redirect(method = {"lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z"}, at = @At(value = "INVOKE", target = "Ljava/lang/Object;equals(Ljava/lang/Object;)Z"), require = 0)
    private boolean dualWield$matchesBurstGun(Object resolvedMainGun, Object expectedGun) {
        ItemStack itemStack;
        if (!OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return resolvedMainGun != null && resolvedMainGun.equals(expectedGun);
        }
        OffhandShooterManager.recordBulletAttempt(this.dataHolder, this.itemStack);
        if (!OffhandShooterManager.isCurrentOffhandContext(this.shooter, this.dataHolder)) {
            return false;
        }
        if (this.dataHolder.currentGunItem == null) {
            itemStack = ItemStack.EMPTY;
        } else {
            itemStack = this.dataHolder.currentGunItem.get();
        }
        ItemStack liveOffhand = itemStack;
        boolean match = liveOffhand == this.itemStack && !liveOffhand.isEmpty();
        return match;
    }

    @Inject(method = {"lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z"}, at = {@At("RETURN")}, require = 0)
    private void dualWield$finishBulletAttempt(boolean consumeAmmo, AttachmentCacheProperty cacheProperty, int bulletAmount, GunData gunData, BulletData bulletData, IGunOperator operator, float damageMultiplier, float projectileSpeed, float inaccuracy, int soundDistance, boolean silence, CallbackInfoReturnable<Boolean> callback) {
        if (OffhandShooterManager.isOffhandData(this.dataHolder)) {
            OffhandShooterManager.finishBulletAttempt(this.dataHolder, this.itemStack);
        }
    }

    @Redirect(method = {"lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z"}, at = @At(value = "INVOKE", target = "Lcom/tacz/guns/api/entity/IGunOperator;nextBulletIsTracer(I)Z"))
    private boolean dualWield$nextTracer(IGunOperator operator, int interval) {
        if (!OffhandShooterManager.isOffhandData(this.dataHolder)) {
            return operator.nextBulletIsTracer(interval);
        }
        this.dataHolder.shootCount++;
        return interval != -1 && this.dataHolder.shootCount % (interval + 1) == 0;
    }

    @WrapOperation(method = {"lambda$shootOnce$3(ZLcom/tacz/guns/resource/modifier/AttachmentCacheProperty;ILcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;Lcom/tacz/guns/api/entity/IGunOperator;FFFIZ)Z"}, at = {@At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", remap = true)}, require = 0)
    private boolean dualWield$recordAcceptedBullet(Level level, Entity entity, Operation<Boolean> original) {
        boolean added = original.call(new Object[]{level, entity}).booleanValue();
        if (OffhandShooterManager.isOffhandData(this.dataHolder)) {
            if (added) {
                OffhandShooterManager.recordBulletSpawn(this.dataHolder, this.itemStack);
            }
        }
        return added;
    }
}
