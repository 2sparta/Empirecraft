package ua.townyrecruits.mixin;

import com.talhanation.recruits.Main;
import com.talhanation.recruits.network.MessageBackToMountEntity;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Siegeworks beta.11 sends "return to the siege engine" through {@code com.talhanation.recruits.network.RecruitsNetwork}
 * and its {@code Message} interface, which our Villager Recruits fork does not have: the bridge class fails
 * verification on first use and the click throws NoClassDefFoundError on the client. The message itself
 * ({@code MessageBackToMountEntity(recruit, group)}) is there, so the body is replaced (not injected into: the old
 * body alone breaks verification) with a send through the fork's own channel. {@link Pseudo}: without Siegeworks
 * nothing is applied. {@code validation/verify_neoforge_pack.py} watches the target's shape.
 */
@Pseudo
@Mixin(targets = "me.mss1r.siegeworks.platform.neoforge.SiegeClientPlatformImpl$RecruitsBridge", remap = false)
public abstract class SiegeMountMixin {
    /**
     * @author EmpireCraft
     * @reason RecruitsNetwork does not exist in our Villager Recruits fork
     */
    @Overwrite
    public static void returnToMount(UUID recruit, UUID group) {
        Main.SIMPLE_CHANNEL.sendToServer(new MessageBackToMountEntity(recruit, group));
    }
}
