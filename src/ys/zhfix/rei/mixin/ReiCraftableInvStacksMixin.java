package ys.zhfix.rei.mixin;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import me.shedaniel.rei.impl.client.gui.craftable.CraftableFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 修复 26.2 移植版 REI 可合成筛选项“一点就全空”。
 * <p>
 * 根因之一：{@code CraftableFilterCalculator.chooseHandler} 在遇到非
 * {@code TransferHandlerMeta} 的处理器（例如 {@code DefaultRecipeBookHandler}）时，
 * 直接返回 {@code CraftableFilter.INSTANCE.getInvStacks()} 这同一个 map 实例；
 * 随后 {@code checkCraftable} 会调用 {@code ingredients.put(hash, 剩余数量)} 就地扣减库存。
 * 于是搜索线程把 CraftableFilter 内部保存的库存快照改掉了，主线程 {@code CraftableFilter.tick()}
 * 每 5 tick 比较一次库存，发现“变化”就 markDirty，渲染线程随即重新发起搜索，
 * 新搜索又取消上一次尚未完成（约 3.4s）的搜索，结果永远无法应用 → 面板常空。
 * <p>
 * 这里让 getInvStacks() 返回副本：每个 display 都从完整库存重新扣减，
 * 既不会污染 CraftableFilter 的状态，也让合成判定本身恢复正确。
 */
@Mixin(CraftableFilter.class)
public abstract class ReiCraftableInvStacksMixin {

    @Inject(method = "getInvStacks", at = @At("RETURN"), cancellable = true)
    private void zhfix$returnDefensiveCopy(CallbackInfoReturnable<Long2LongMap> cir) {
        Long2LongMap original = cir.getReturnValue();
        if (original != null) {
            cir.setReturnValue(new Long2LongOpenHashMap(original));
        }
    }
}
