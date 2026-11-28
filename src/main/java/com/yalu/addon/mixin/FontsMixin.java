package com.yalu.addon.mixin;


import com.yalu.addon.TranslateAddon;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.renderer.Fonts;
import meteordevelopment.meteorclient.renderer.text.FontFamily;
import meteordevelopment.meteorclient.renderer.text.FontInfo;
import meteordevelopment.meteorclient.renderer.text.SystemFontFace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Installs a CJK system font as Meteor's default font.
 *
 * <p>26.3's {@code Fonts.refresh()} resolves the default family through
 * {@code FontUtils.getBuiltinFontInfo(BUILTIN_FONTS[1])}, so swapping the builtin name crashes
 * in PreInit. The bundled TTF from the upstream addon additionally crashes STB natively
 * (stbtt_GetFontNameString / stbtt_PackFontRanges access violations), so this mixin uses a
 * plain single-face TrueType CJK font from the Windows font directory instead and registers
 * the face manually (no STB name-table parsing).</p>
 */
@Mixin(value = Fonts.class, remap = false)
public class FontsMixin {

    private static final String[] SYSTEM_CJK_FONTS = {
            "C:/Windows/Fonts/simhei.ttf",
            "C:/Windows/Fonts/Deng.ttf",
            "C:/Windows/Fonts/simfang.ttf",
    };

    @Inject(method = "refresh", at = @At("HEAD"))
    private static void markerHead(CallbackInfo ci) {
        TranslateAddon.LOG.info("Fonts.refresh HEAD reached - i18n mixin active");
    }

    @Inject(method = "refresh", at = @At("RETURN"))
    private static void installCjkFont(CallbackInfo ci) {
        try {
            Path dir = MeteorClient.FOLDER.toPath().resolve("fonts");
            Files.createDirectories(dir);

            // Remove the stale font from the earlier bundled-font attempt.
            Files.deleteIfExists(dir.resolve("WenQuanWeiMiHei.ttf"));

            Path target = dir.resolve("simhei.ttf");
            if (!Files.exists(target)) {
                Path source = null;
                for (String p : SYSTEM_CJK_FONTS) {
                    if (Files.exists(Paths.get(p))) {
                        source = Paths.get(p);
                        break;
                    }
                }
                if (source == null) {
                    TranslateAddon.LOG.error("No CJK system font found (simhei/Deng/simfang)");
                    return;
                }
                Files.copy(source, target);
            }

            // Register the face manually: never let STB parse name tables.
            FontInfo info = new FontInfo("SimHei", FontInfo.Type.Regular);
            FontFamily family = Fonts.getFamily(info.family());
            if (family == null) {
                family = new FontFamily(info.family());
                Fonts.FONT_FAMILIES.add(family);
            }
            if (!family.hasType(FontInfo.Type.Regular)) {
                family.addFont(new SystemFontFace(info, target));
            }

            Fonts.DEFAULT_FONT_FAMILY = info.family();
            Fonts.DEFAULT_FONT = family.get(FontInfo.Type.Regular);
            Fonts.load(Fonts.DEFAULT_FONT);
            TranslateAddon.LOG.info("CJK font active: {}", info.family());
        } catch (Throwable t) {
            TranslateAddon.LOG.error("Failed to install CJK font", t);
        }
    }
}
