package ys.zhfix.rei.mixin;

import me.shedaniel.rei.api.client.gui.config.SearchFieldLocation;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 26.2 未完成移植版里，搜索框位置子菜单用 SearchFieldLocation.toString()（无参）
 * 来生成菜单项文本。但 SearchFieldLocation 只声明了带参重载 toString(boolean right)，
 * 无参版本是从 Object/Enum 继承的默认实现，直接返回枚举常量名 .name()，
 * 于是菜单里显示 CENTER / BOTTOM_SIDE / TOP_SIDE 而不是中文。
 * <p>
 * 这里直接给 SearchFieldLocation 增加一个无参 toString() 覆盖，
 * 让它转发到已有的 toString(false)——后者内部用 I18n.get(key) 查询翻译，
 * zh_cn.json 里全部齐全：居中 / 左下方 / 右下方 / 左上方 / 右上方。
 * <p>
 * 之所以不用 @Redirect 去改 CraftableFilterButtonWidget 里的调用：
 * 那个调用在编译器生成的 lambda（lambda$menuEntries$0）里，而且无参 toString()
 * 是继承方法不在 SearchFieldLocation 的 declared methods 里，Mixin 扫描目标时
 * 找不到，导致注入失败崩溃（"Scanned 0 target(s)"）。直接在枚举上加覆盖方法
 * 最稳健，也能同时修复 REI 里任何其它对无参 toString() 的调用。
 */
@Mixin(SearchFieldLocation.class)
public abstract class ReiSearchFieldLocationMixin {

    public String toString() {
        return ((SearchFieldLocation) (Object) this).toString(false);
    }
}
