package li.cil.oc.mixin;

import li.cil.oc.integration.extremereactors.ExtremeReactorsPorts;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Supplies the block entity lifecycle needed by legacy ER2 computer ports. */
@Mixin(BlockEntity.class)
public abstract class ExtremeReactorsPortLifecycleMixin {
    @Inject(method = "onLoad", at = @At("TAIL"))
    private void oc$onLoad(CallbackInfo ci) {
        ExtremeReactorsPorts.onLoad((BlockEntity) (Object) this);
    }

    @Inject(method = "onChunkUnloaded", at = @At("HEAD"))
    private void oc$onChunkUnloaded(CallbackInfo ci) {
        ExtremeReactorsPorts.onChunkUnloaded((BlockEntity) (Object) this);
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void oc$onRemoved(CallbackInfo ci) {
        ExtremeReactorsPorts.onRemoved((BlockEntity) (Object) this);
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void oc$load(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        ExtremeReactorsPorts.load((BlockEntity) (Object) this, data, registries);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void oc$save(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        ExtremeReactorsPorts.save((BlockEntity) (Object) this, data, registries);
    }
}
