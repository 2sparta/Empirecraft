package ua.empirecraft.registry;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Settings;
import ua.empirecraft.townyforge.api.Countries;

/**
 * An accepted hospital slowly heals the wounded recruits around it: those of its country and of its allies. Not in a
 * fight, and not the ones lying knocked out: those have to be raised first.
 */
final class Hospitals {
    private static final String TYPE = "hospital";
    /** Set by townyrecruits on a knocked out recruit. */
    private static final String DOWNED = "TRDowned";
    private static int ticks;

    private Hospitals() {}

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = EmpireRegistry.server();
        int every = Math.max(1, EmpireRegistry.settings().hospitalSeconds) * 20;
        if (server == null || ++ticks % every != 0 || !Countries.ready() || EmpireRegistry.frozen() != null) return;
        try {
            heal(server);
        } catch (RuntimeException ex) {
            EmpireRegistry.LOG.error("Hospital step failed", ex);
        }
    }

    /** One round of care in every hospital whose chunk is loaded. Returns how many recruits got better. */
    static int heal(MinecraftServer server) {
        Settings settings = EmpireRegistry.settings();
        if (settings.hospitalRadius <= 0 || settings.hospitalHealth <= 0) return 0;
        int healed = 0;
        for (Application a : EmpireRegistry.ledger().applications) {
            if (a.kind != Application.Kind.BUILDING || a.status != Application.Status.ACCEPTED || !TYPE.equals(a.buildingType)) continue;
            ServerLevel level = Villages.level(server, a.dimension);
            BlockPos at = new BlockPos(a.x, a.y, a.z);
            if (level == null || !level.isLoaded(at)) continue;
            Optional<Countries.Country> country = Countries.byId(a.holder());
            if (country.isEmpty()) continue;
            for (Mob recruit : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(settings.hospitalRadius), Hospitals::wounded)) {
                if (!ours(recruit, country.get())) continue;
                recruit.heal((float) settings.hospitalHealth);
                level.sendParticles(ParticleTypes.HEART, recruit.getX(), recruit.getY() + recruit.getBbHeight() + 0.3, recruit.getZ(), 1, 0.2, 0.1, 0.2, 0);
                healed++;
            }
        }
        return healed;
    }

    private static boolean wounded(Mob mob) {
        return "recruits".equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace())
                && mob.isAlive() && mob.getHealth() < mob.getMaxHealth()
                && !mob.getPersistentData().contains(DOWNED)
                && mob.getTarget() == null && mob.getLastHurtByMob() == null; // the game forgets the attacker after five quiet seconds
    }

    private static boolean ours(Mob recruit, Countries.Country hospital) {
        UUID owner = owner(recruit);
        if (owner == null) return false;
        return Countries.of(owner).filter(c -> c.id().equals(hospital.id())
                || c.nation() != null && c.nation().equals(hospital.nation())).isPresent();
    }

    private static UUID owner(Mob recruit) {
        try {
            return (UUID) recruit.getClass().getMethod("getOwnerUUID").invoke(recruit);
        } catch (ReflectiveOperationException | ClassCastException notOwned) {
            return null;
        }
    }
}
