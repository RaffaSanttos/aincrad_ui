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

    public static String formatted() {
        return format(balance());
    }

    public static String format(long col) {
        return FMT.format(col) + " Col";
    }
}
