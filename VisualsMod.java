package visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

public class VisualsMod implements ClientModInitializer {
    private Properties config = new Properties();
    private final long start = System.currentTimeMillis();
    private int ticks;
    private Integer oldFov;
    private boolean wasOnGround = true;
    private boolean loaded;
    private KeyMapping zoomKey;

    private boolean on(String key) {
        return Boolean.parseBoolean(config.getProperty(key));
    }

    @Override
    public void onInitializeClient() {
        zoomKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.visuals.zoom", InputConstants.KEY_C, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("visuals", "hud"),
                (graphics, delta) -> render(graphics));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            Minecraft mc = Minecraft.getInstance();
            if (level.isClientSide()) {
                if (on("hitsound")) mc.getSoundManager().play(
                        SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.6f));
                if (on("hitparticles")) {
                    for (int i = 0; i < 12; i++) {
                        particle(mc, ParticleTypes.CRIT, entity.getX(),
                                entity.getY() + entity.getBbHeight() / 2, entity.getZ(),
                                Math.random() - 0.5, Math.random() - 0.5, Math.random() - 0.5);
                    }
                }
            }
            return InteractionResult.PASS;
        });
    }

    private void particle(Minecraft mc, ParticleOptions type, double x, double y, double z,
                          double dx, double dy, double dz) {
        if (mc.level != null) mc.level.addParticle(type, x, y, z, dx, dy, dz);
    }

    private void load(Minecraft mc) {
        var file = FabricLoader.getInstance().getConfigDir().resolve("visuals.properties");
        try (Reader r = Files.newBufferedReader(file)) {
            Properties p = new Properties();
            p.load(r);
            boolean changed = loaded && !p.equals(config);
            config = p;
            loaded = true;
            if (changed && on("uisound")) mc.getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f));
        } catch (IOException ignored) { }
    }

    private void tick(Minecraft mc) {
        if (ticks++ % 10 == 0) load(mc);

        boolean zoom = on("zoom") && zoomKey.isDown();
        if (zoom && oldFov == null) {
            oldFov = mc.options.fov().get();
            mc.options.fov().set(30);
        } else if (!zoom && oldFov != null) {
            mc.options.fov().set(oldFov);
            oldFov = null;
        }

        var p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) return;
        double x = p.getX(), y = p.getY(), z = p.getZ();
        if (on("trail") && ticks % 2 == 0) {
            particle(mc, ParticleTypes.END_ROD, x, y + 0.1, z, 0, 0, 0);
        }
        if (on("jumpcircle") && wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0) {
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16;
                particle(mc, ParticleTypes.END_ROD, x, y + 0.05, z,
                        Math.cos(a) * 0.12, 0, Math.sin(a) * 0.12);
            }
        }
        wasOnGround = p.onGround();
        if (on("chinahat") && ticks % 4 == 0) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                particle(mc, ParticleTypes.WAX_ON, x + Math.cos(a) * 0.55,
                        y + p.getBbHeight() + 0.1, z + Math.sin(a) * 0.55, 0, 0, 0);
            }
        }
        if (on("aura")) {
            double a = ticks * 0.3;
            particle(mc, ParticleTypes.WITCH, x + Math.cos(a), y + 1, z + Math.sin(a), 0, 0, 0);
        }
    }

    private void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.level == null) return;
        int y = 4;
        if (on("watermark")) y = line(g, "MyVisuals", y);
        if (on("fps")) y = line(g, "FPS: " + mc.getFps(), y);
        if (on("ping") && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(p.getUUID());
            if (info != null) y = line(g, "Пинг: " + info.getLatency() + " мс", y);
        }
        if (on("coords")) y = line(g, String.format("XYZ: %.1f %.1f %.1f",
                p.getX(), p.getY(), p.getZ()), y);
        if (on("direction")) y = line(g, "Направление: " + p.getDirection().getName(), y);
        if (on("speed")) y = line(g, String.format("Скорость: %.1f б/с",
                Math.hypot(p.getX() - p.xOld, p.getZ() - p.zOld) * 20), y);
        if (on("biome")) {
            String biome = mc.level.getBiome(p.blockPosition()).unwrapKey()
                    .map(k -> k.identifier().getPath()).orElse("?");
            y = line(g, "Биом: " + biome, y);
        }
        if (on("session")) {
            long s = (System.currentTimeMillis() - start) / 1000;
            y = line(g, String.format("Сессия: %d:%02d:%02d", s / 3600, s / 60 % 60, s % 60), y);
        }
        if (on("clock")) y = line(g,
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), y);
        if (on("armor")) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
                ItemStack s = p.getItemBySlot(slot);
                if (!s.isEmpty() && s.isDamageableItem()) {
                    y = line(g, s.getHoverName().getString() + ": "
                            + (s.getMaxDamage() - s.getDamageValue()) + "/" + s.getMaxDamage(), y);
                }
            }
        }
        if (on("effects")) {
            for (MobEffectInstance e : p.getActiveEffects()) {
                String left = e.isInfiniteDuration() ? "∞" : e.getDuration() / 20 + " с";
                y = line(g, e.getEffect().value().getDisplayName().getString() + ": " + left, y);
            }
        }
        if (on("crosshair")) {
            int x = g.guiWidth() / 2, cy = g.guiHeight() / 2;
            g.fill(x - 6, cy, x - 2, cy + 1, 0xFF00FF88);
            g.fill(x + 3, cy, x + 7, cy + 1, 0xFF00FF88);
            g.fill(x, cy - 6, x + 1, cy - 2, 0xFF00FF88);
            g.fill(x, cy + 3, x + 1, cy + 7, 0xFF00FF88);
        }
    }

    private int line(GuiGraphicsExtractor g, String text, int y) {
        g.text(Minecraft.getInstance().font, text, 4, y, 0xFFFFFFFF);
        return y + 11;
    }
}
