package be.bluexin.mcui.forge.aincrad;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

/**
 * Barra de vida curva em volta dos mobs e cristal colorido em cima deles.
 * Port do StaticRenderer do SAO UI (doRenderHealthBar / doRenderColorCursor).
 */
public final class MobBarRenderer {
    static final ResourceLocation ENTITIES = new ResourceLocation("saoui", "textures/sao/entities.png");

    // Constantes do original.
    private static final int HEALTH_COUNT = 32;       // segmentos do arco
    private static final float HEALTH_OFFSET = 0.75f; // altura, relativa à altura do mob
    private static final float CRYSTAL_SCALE = 0.016666668f * 1.6f;

    // Medidas fixas (os padrões do Aincrad UI): as opções do MCUI são só liga/desliga.
    private static final double RANGE = 8.0, SIDE_ANGLE = 8.0, ARC = 80.0, RADIUS = 1.5, EXTRA_RADIUS = 0.25, THICKNESS = 0.25;

    private static double arcCenter, arcSize; // em graus, atualizados a cada frame

    private MobBarRenderer() {}

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.options.hideGui) return;

        boolean anyBar = false, anyCrystal = false;
        for (OptionCore o : OptionCore.ENTITY_HEALTH_BARS.getSubOptions()) anyBar |= o.isEnabled();
        for (OptionCore o : OptionCore.ENTITY_CRYSTALS.getSubOptions()) anyCrystal |= o.isEnabled();
        if (!anyBar && !anyCrystal) return;

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        float pt = event.getPartialTick();
        double range = RANGE;
        double rangeSq = range * range;
        Entity viewer = camera.getEntity();

        // Arco voltado para a câmera. yaw - 90 aponta direto para ela; o original usava yaw - 135
        // (45° de lado). O quanto fica de lado vem da config.
        arcCenter = camera.getYRot() - 90 - SIDE_ANGLE;
        arcSize = ARC;

        PoseStack pose = event.getPoseStack();
        Matrix4f matrix = pose.last().pose();

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, ENTITIES);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living == viewer || living == mc.player || living instanceof ArmorStand) continue;
            if (!living.isAlive() || living.getHealth() <= 0) continue;
            if (living.isInvisibleTo(mc.player)) continue;
            if (living.distanceToSqr(cam) > rangeSq) continue;

            double x = Mth.lerp(pt, living.xo, living.getX()) - cam.x;
            double y = Mth.lerp(pt, living.yo, living.getY()) - cam.y;
            double z = Mth.lerp(pt, living.zo, living.getZ()) - cam.z;
            float light = light(level, living, pt);

            boolean bars = anyBar && enabled(living, true), crystals = anyCrystal && enabled(living, false);
            if (bars && living.getVehicle() != mc.player && living.getHealth() <= living.getMaxHealth()) {
                renderHealthBar(matrix, living, x, y, z, light);
            }
            if (crystals && living.getVehicle() == null) {
                renderCrystal(matrix, living, x, y, z, light, level.getGameTime() + pt);
            }
        }

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void renderHealthBar(Matrix4f m, LivingEntity living, double x, double y, double z, float light) {
        float size = living.isBaby() ? 0.5f : 1.0f;
        double width = size * living.getBbWidth() * RADIUS + EXTRA_RADIUS;
        double y0 = y + size * living.getBbHeight() * HEALTH_OFFSET;
        double y1 = y0 + THICKNESS;

        float real = SaoColors.healthPct(living);
        float shown = real, ghost = real;
        if (OptionCore.SMOOTH_HEALTH.isEnabled()) {
            HealthAnim.State s = HealthAnim.update(living.getId(), real);
            shown = s.shown;
            ghost = s.ghost;
        }
        float fill = healthFactor(shown);
        float ghostFill = healthFactor(ghost);

        // Dano recente: faixa clara entre a vida atual e a anterior.
        if (ghostFill > fill + 0.003f) {
            color(0xFF6A5A, light, 0.9f);
            arc(m, x, y0, y1, z, width, 1f - ghostFill, 1f - fill, 0f, 0.125f);
        }
        // Preenchimento, na cor da vida restante.
        if (fill > 0.001f) {
            color(SaoColors.healthStep(living), light, 1f);
            arc(m, x, y0, y1, z, width, 1f - fill, 1f, 0f, 0.125f);
        }
        // Moldura, sempre inteira.
        color(0xFFFFFF, light, 1f);
        arc(m, x, y0, y1, z, width, 0f, 1f, 0.125f, 0.25f);
    }

    /**
     * Desenha o trecho [tStart, tEnd] do arco (0..1 ao longo do arco). A textura começa em u = 1
     * no início do trecho, como no original.
     */
    private static void arc(Matrix4f m, double x, double y0, double y1, double z, double radius,
                            float tStart, float tEnd, float vTop, float vBottom) {
        int steps = Math.max(1, (int) Math.ceil((tEnd - tStart) * HEALTH_COUNT));
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX);
        for (int i = 0; i <= steps; i++) {
            float t = tStart + (tEnd - tStart) * i / steps;
            double rad = Math.toRadians(arcCenter + (t - 0.5) * arcSize);
            float px = (float) (x + radius * Math.cos(rad));
            float pz = (float) (z + radius * Math.sin(rad));
            float u = 1f - (t - tStart);
            buf.vertex(m, px, (float) y1, pz).uv(u, vTop).endVertex();
            buf.vertex(m, px, (float) y0, pz).uv(u, vBottom).endVertex();
        }
        Tesselator.getInstance().end();
    }

    private static void renderCrystal(Matrix4f m, LivingEntity living, double x, double y, double z, float light, float time) {
        float size = living.isBaby() ? 0.5f : 1.0f;
        float s = CRYSTAL_SCALE * size;
        float cx = (float) x;
        float cz = (float) z;
        float base = (float) (y + size * living.getBbHeight() + size * 1.1f);
        float top = base + s;          // y = -1 no original (o eixo Y era invertido)
        float bottom = base - 17 * s;  // y = 17
        float half = 9 * s;

        double angle;
        if (OptionCore.SPINNING_CRYSTALS.isEnabled()) {
            angle = (time % 40) / 20.0 * Math.PI;
        } else {
            // De frente para a câmera.
            angle = Math.toRadians(Minecraft.getInstance().gameRenderer.getMainCamera().getYRot());
        }
        float c = (float) Math.cos(angle) * half;
        float sn = (float) Math.sin(angle) * half;

        color(SaoColors.colorState(living), light, 1f);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        quad(buf, m, cx - c, cz - sn, cx + c, cz + sn, top, bottom);
        if (OptionCore.SPINNING_CRYSTALS.isEnabled()) {
            quad(buf, m, cx + sn, cz - c, cx - sn, cz + c, top, bottom);
        }
        Tesselator.getInstance().end();
    }

    private static void quad(BufferBuilder buf, Matrix4f m, float x0, float z0, float x1, float z1, float top, float bottom) {
        buf.vertex(m, x0, bottom, z0).uv(0f, 0.375f).endVertex();
        buf.vertex(m, x0, top, z0).uv(0f, 0.25f).endVertex();
        buf.vertex(m, x1, top, z1).uv(0.125f, 0.25f).endVertex();
        buf.vertex(m, x1, bottom, z1).uv(0.125f, 0.375f).endVertex();
    }

    /** Opção do tipo do mob (inocente, violento, assassino, chefe, criativo) no menu do MCUI. */
    private static boolean enabled(LivingEntity e, boolean bar) {
        if (e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator()))
            return (bar ? OptionCore.CREATIVE_HEALTH : OptionCore.CREATIVE_CRYSTAL).isEnabled();
        int state = SaoColors.colorState(e);
        if (state == SaoColors.BOSS) return (bar ? OptionCore.BOSS_HEALTH : OptionCore.BOSS_CRYSTAL).isEnabled();
        if (state == SaoColors.KILLER) return (bar ? OptionCore.KILLER_HEALTH : OptionCore.KILLER_CRYSTAL).isEnabled();
        if (state == SaoColors.VIOLENT) return (bar ? OptionCore.VIOLENT_HEALTH : OptionCore.VIOLENT_CRYSTAL).isEnabled();
        return (bar ? OptionCore.INNOCENT_HEALTH : OptionCore.INNOCENT_CRYSTAL).isEnabled();
    }

    /** Fator de vida do original: cai mais devagar perto do cheio. */
    private static float healthFactor(float normal) {
        float delta = 1f - normal;
        return Math.min(1f, normal + delta * delta / 2 * normal);
    }

    /**
     * Brilho: o original usava só a luz do céu, o que deixava tudo preto em cavernas.
     * Aqui conta também a luz de blocos e há um mínimo para continuar legível.
     */
    private static float light(ClientLevel level, LivingEntity living, float pt) {
        BlockPos pos = BlockPos.containing(living.getEyePosition(pt));
        float sun = Mth.clamp(Mth.cos(level.getSunAngle(pt)) * 2f + 0.2f, 0f, 1f);
        float sky = level.getBrightness(LightLayer.SKY, pos) / 15f * sun;
        float block = level.getBrightness(LightLayer.BLOCK, pos) / 15f;
        return Math.max(0.45f, Math.max(sky, block));
    }

    private static void color(int rgb, float light, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255f * light;
        float g = ((rgb >> 8) & 0xFF) / 255f * light;
        float b = (rgb & 0xFF) / 255f * light;
        RenderSystem.setShaderColor(r, g, b, alpha);
    }
}
