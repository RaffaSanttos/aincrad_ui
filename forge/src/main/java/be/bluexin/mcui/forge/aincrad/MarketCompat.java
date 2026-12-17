package be.bluexin.mcui.forge.aincrad;

import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Saldo em Col do Aincrad Market, lido por reflexão: o HUD não depende do mercado.
 * Sem o mercado instalado, {@link #available()} é false e nada aparece.
 */
public final class MarketCompat {
    private static final NumberFormat FMT = NumberFormat.getIntegerInstance(new Locale("pt", "BR"));
    private static Method balance;
    private static boolean checked;

    private MarketCompat() {}

    /** Mercado instalado e o saldo ligado na config. */
    public static boolean shown() {
        return be.bluexin.mcui.config.OptionCore.MARKET_BALANCE.isEnabled() && available();
    }

    public static boolean available() {
        if (!checked) {
            checked = true;
            if (ModList.get().isLoaded("aincradmarket")) {
                try {
                    balance = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientMarket").getMethod("balance");
                } catch (ReflectiveOperationException | LinkageError e) {
                    balance = null;
                }
            }
        }
        return balance != null;
    }

    public static long balance() {
        if (!available()) return 0;
        try {
            return (long) balance.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    // ---- LV próprio e Atributos (Aincrad Market 0.2+: client.ClientProgression) ----
    private static Method lvActive, lvLevel, lvProgress, openAttributes, canSkills, openSkills;
    private static boolean lvChecked;

    private static void checkLevel() {
        if (lvChecked) return;
        lvChecked = true;
        if (!ModList.get().isLoaded("aincradmarket")) return;
        try {
            Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientProgression");
            lvActive = c.getMethod("active");
            lvLevel = c.getMethod("level");
            lvProgress = c.getMethod("progress");
            try {
                openAttributes = c.getMethod("openAttributes");
            } catch (NoSuchMethodException e) {
                openAttributes = null;
            }
            try {
                canSkills = c.getMethod("canOpenSkills");
                openSkills = c.getMethod("openSkills");
            } catch (NoSuchMethodException e) {
                canSkills = openSkills = null;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            lvActive = lvLevel = lvProgress = openAttributes = canSkills = openSkills = null;
        }
    }

    /** O mercado mandou o LV próprio (sistema ligado no mundo). */
    public static boolean levelActive() {
        checkLevel();
        if (lvActive == null) return false;
        try {
            return (boolean) lvActive.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static int level() {
        checkLevel();
        if (lvLevel == null) return 0;
        try {
            return (int) lvLevel.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** Progresso dentro do nível, de 0 a 1. */
    public static float progress() {
        checkLevel();
        if (lvProgress == null) return 0;
        try {
            return (float) lvProgress.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    public static boolean canOpenAttributes() {
        checkLevel();
        return openAttributes != null;
    }

    public static void openAttributes() {
        checkLevel();
        if (openAttributes == null) return;
        try {
            openAttributes.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // mercado antigo ou erro na tela: o menu simplesmente não abre nada
        }
    }

    /** O mercado tem a tela de árvores de habilidade (0.4+), com ou sem árvores já recebidas. */
    public static boolean hasSkillsScreen() {
        checkLevel();
        return openSkills != null;
    }

    /** Há árvores recebidas do servidor agora. */
    public static boolean canOpenSkills() {
        checkLevel();
        if (canSkills == null || openSkills == null) return false;
        try {
            return (boolean) canSkills.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static void openSkills() {
        checkLevel();
        if (openSkills == null) return;
        try {
            openSkills.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // sem resposta: o menu não abre nada
        }
    }

    public static String formatted() {
        return format(balance());
    }

    public static String format(long col) {
        return FMT.format(col) + " Col";
    }
}
