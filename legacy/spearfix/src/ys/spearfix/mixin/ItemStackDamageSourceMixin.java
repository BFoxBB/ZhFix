package ys.spearfix.mixin;

import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Item components that carry a registry Holder (currently only the spear's DAMAGE_TYPE) are baked
 * once from the registry instance that was live while server resources loaded. If the world later
 * runs on another damage_type registry instance, the baked Holder cannot be resolved back to a
 * network id, and every clientbound damage packet fails to encode (player gets kicked).
 *
 * Re-resolving the Holder by its ResourceKey against the attacker's live registry keeps the network
 * encoding consistent without touching any other vanilla logic.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackDamageSourceMixin {

    private static final Logger spearfix$log = LoggerFactory.getLogger("SpearFix");

    private static boolean spearfix$reported;

    private static boolean spearfix$seen;

    @Inject(method = "getDamageSource", at = @At("HEAD"), cancellable = true)
    private void spearfix$resolveDamageTypeHolder(LivingEntity attacker, CallbackInfoReturnable<DamageSource> cir) {
        if (attacker == null) {
            return;
        }
        ItemStack stack = (ItemStack) (Object) this;
        Holder<DamageType> baked = stack.get(DataComponents.DAMAGE_TYPE);
        if (baked == null) {
            return;
        }
        if (!spearfix$seen) {
            spearfix$seen = true;
            spearfix$log.info("damage-type component observed on an item: {}", baked);
        }
        Optional<ResourceKey<DamageType>> key = baked.unwrapKey();
        if (key.isEmpty()) {
            return;
        }
        Registry<DamageType> registry = attacker.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        Optional<Holder.Reference<DamageType>> live = registry.get(key.get());
        if (live.isEmpty()) {
            if (!spearfix$reported) {
                spearfix$reported = true;
                spearfix$log.warn("damage_type {} is missing from the live world registry", key.get());
            }
            return;
        }
        if (live.get() == baked) {
            return;
        }
        if (!spearfix$reported) {
            spearfix$reported = true;
            spearfix$log.warn("stale damage_type holder for {}: baked={}, live={}", key.get(), baked, live.get());
        }
        cir.setReturnValue(new DamageSource(live.get(), attacker));
    }
}
