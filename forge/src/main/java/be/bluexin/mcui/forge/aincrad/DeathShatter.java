package be.bluexin.mcui.forge.aincrad;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Morte no estilo SAO: o corpo some e vira fragmentos de cristal (verde, ciano e azul escuro)
 * que sobem e desaparecem, com o som particles_death. Port do DeathParticles do SAO UI.
 * As partículas são próprias (não usam o registro de partículas), para o mod seguir só de cliente.
 */
public final class DeathShatter {
    private static final int[] COLORS = {0x9AFE2E, 0x01FFFF, 0x08088A};
    private static final int MAX_SHARDS = 2000;

    private static final List<Shard> SHARDS = new ArrayList<>();
    private static final Set<Integer> SHATTERED = new HashSet<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private DeathShatter() {}

    private static final class Shard {
        double x, y, z, xo, yo, zo, mx, my, mz;
        float rot, rotO, spin, size, r, g, b;
        int age, maxAge;
    }

    /** Esconde o corpo caindo (a animação vermelha do Minecraft). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (!OptionCore.DEATH_SHATTER.isEnabled() || !OptionCore.HIDE_CORPSE.isEnabled()) return;
        LivingEntity e = event.getEntity();
        if (e.deathTime > 0 && !(e instanceof ArmorStand)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) {
            if (level == null) { SHARDS.clear(); SHATTERED.clear(); }
            return;
        }

        if (OptionCore.DEATH_SHATTER.isEnabled()) {
            Set<Integer> present = new HashSet<>();
            for (Entity entity : level.entitiesForRendering()) {
                if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand) continue;
                if (!living.isDeadOrDying()) continue;
                present.add(living.getId());
                if (SHATTERED.add(living.getId())) shatter(living);
            }
            SHATTERED.retainAll(present);
        }

        Iterator<Shard> it = SHARDS.iterator();
        while (it.hasNext()) {
            Shard s = it.next();
            s.xo = s.x; s.yo = s.y; s.zo = s.z; s.rotO = s.rot;
            if (s.age++ >= s.maxAge) { it.remove(); continue; }
            s.my += 0.004;
            s.x += s.mx; s.y += s.my; s.z += s.mz;
            s.mx *= 0.9; s.my *= 0.9; s.mz *= 0.9;
            s.rot += s.spin;
        }
    }

    private static void shatter(LivingEntity living) {
        float w = living.getBbWidth();
        float h = living.getBbHeight();
        int pieces = (int) Mth.clamp(w * h * 64, 8, 128);
        for (int i = 0; i < pieces && SHARDS.size() < MAX_SHARDS; i++) {
            Shard s = new Shard();
            s.x = s.xo = living.getX() + w * (RANDOM.nextDouble() * 2 - 1) * 0.75;
            s.y = s.yo = living.getY() + h * RANDOM.nextDouble();
            s.z = s.zo = living.getZ() + w * (RANDOM.nextDouble() * 2 - 1) * 0.75;
            s.mx = (RANDOM.nextFloat() * 2 - 1) * 0.05;
            s.my = (RANDOM.nextFloat() * 2 - 1) * 0.05;
            s.mz = (RANDOM.nextFloat() * 2 - 1) * 0.05;
            s.rot = s.rotO = RANDOM.nextFloat() * Mth.TWO_PI;
            s.spin = (RANDOM.nextFloat() + 2f) / 16f * Mth.PI * (RANDOM.nextBoolean() ? 1 : -1);
            s.size = 0.05f + RANDOM.nextFloat() * 0.07f;
            s.maxAge = (int) (8.0 / (RANDOM.nextDouble() * 0.8 + 0.2)) + 6;
            int c = COLORS[i % COLORS.length];
            s.r = ((c >> 16) & 0xFF) / 255f;
            s.g = ((c >> 8) & 0xFF) / 255f;
            s.b = (c & 0xFF) / 255f;
            SHARDS.add(s);
        }
        SaoSounds.at(SaoSounds.PARTICLES_DEATH, living.getX(), living.getY() + h / 2, living.getZ(), 1f);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || SHARDS.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        float pt = event.getPartialTick();
        Matrix4f m = event.getPoseStack().last().pose();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        // Mistura aditiva: os fragmentos brilham.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Shard s : SHARDS) {
            float life = (s.age + pt) / s.maxAge;
            float grow = Mth.clamp(life * 32f, 0f, 1f);  // nasce rápido, como no original
            float alpha = life > 0.6f ? Mth.clamp((1f - life) / 0.4f, 0f, 1f) : 1f;
            float size = s.size * grow;
            float x = (float) (Mth.lerp(pt, s.xo, s.x) - cam.x);
            float y = (float) (Mth.lerp(pt, s.yo, s.y) - cam.y);
            float z = (float) (Mth.lerp(pt, s.zo, s.z) - cam.z);
            float rot = Mth.lerp(pt, s.rotO, s.rot);
            float rx = Mth.cos(rot) * size, rz = Mth.sin(rot) * size;
            float up = size * 1.6f;
            // Losango vertical girando no eixo Y.
            buf.vertex(m, x, y + up, z).color(s.r, s.g, s.b, alpha).endVertex();
            buf.vertex(m, x + rx, y, z + rz).color(s.r, s.g, s.b, alpha * 0.85f).endVertex();
            buf.vertex(m, x, y - up, z).color(s.r, s.g, s.b, alpha).endVertex();
            buf.vertex(m, x - rx, y, z - rz).color(s.r, s.g, s.b, alpha * 0.85f).endVertex();
        }
        Tesselator.getInstance().end();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
