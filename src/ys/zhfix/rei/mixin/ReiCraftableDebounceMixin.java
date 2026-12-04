package ys.zhfix.rei.mixin;

import me.shedaniel.rei.impl.client.gui.craftable.CraftableFilter;
import me.shedaniel.rei.impl.client.gui.widget.entrylist.EntryListSearchManager;
import me.shedaniel.rei.impl.client.search.AsyncSearchManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ys.zhfix.ZhFix;

/**
 * 兜底：可合成筛选的搜索进行中时，不要再因为 dirty 触发更新搜索。
 * <p>
 * REI 的 {@code EntryListWidget.updateSearch(term, true)} 会先 markDirty，
 * 再调用 {@code AsyncSearchManager.getAsync}；只要上一轮搜索还没跑完（last == null），
 * getAsync 就会取消旧 future 再起一轮。可合成搜索很慢（约 3.4s），
 * 任何一次 dirty 都会把它打断，结果永远应用不上。
 * <p>
 * 这里在搜索确实在跑（executor 的 future 未完成）时吞掉 dirty 并返回 false：
 * 让当前搜索顺利跑完并应用结果。dirty 被清掉后 tick() 会继续轮询库存，
 * 真正的变化会在下一轮再触发刷新；按钮切换/输入框打字走 queueReloadSearch / responder，
 * 不经过这里，所以不受影响。
 */
@Mixin(CraftableFilter.class)
public abstract class ReiCraftableDebounceMixin {

    @Shadow
    private boolean dirty;

    @Unique
    private boolean zhfix$loggedSuppress;

    @Inject(method = "wasDirty", at = @At("HEAD"), cancellable = true)
    private void zhfix$skipWhileSearching(CallbackInfoReturnable<Boolean> cir) {
        if (!this.dirty) {
            this.zhfix$loggedSuppress = false;
            return;
        }
        AsyncSearchManager manager = EntryListSearchManager.INSTANCE.getSearchManager();
        if (manager == null) {
            return;
        }
        AsyncSearchManager.ExecutorTuple tuple = manager.executor;
        if (tuple == null || tuple.future().isDone()) {
            this.zhfix$loggedSuppress = false;
            return;
        }
        // 搜索还在跑：吃掉这次 dirty，等它跑完再应用，避免取消风暴
        this.dirty = false;
        if (!this.zhfix$loggedSuppress) {
            this.zhfix$loggedSuppress = true;
            ZhFix.LOGGER.info("REI craftable filter: skipped dirty reload because a search is still running");
        }
        cir.setReturnValue(false);
    }
}
