package be.bluexin.mcui.forge.aincrad;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ponte opcional com o Epic Vanguard. Não depende do jar dele: se o mod estiver instalado,
 * lê pelos métodos públicos do guerreiro (dados que o próprio Vanguard já sincroniza com o
 * cliente) quem é do jogador e está no modo Seguir. Sem o mod, tudo aqui devolve vazio.
 */
public final class VanguardCompat {
    private static final String WARRIOR = "io.github.raffasanttos.epicvanguard.entity.WarriorCompanionEntity";
    private static final int MODE_FOLLOW = 0;

    private static boolean tried, ok;
    private static Class<?> warriorClass;
    private static Method ownerUUID, combatMode, recruited, warriorName, warriorLevel;

    private VanguardCompat() {}

    /** Um membro da equipe para o HUD. */
    public record Member(LivingEntity entity, String name, int level) {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("epicvanguard")) return false;
        try {
            warriorClass = Class.forName(WARRIOR);
            ownerUUID = warriorClass.getMethod("getOwnerUUID");
            combatMode = warriorClass.getMethod("getCombatMode");
            recruited = warriorClass.getMethod("isRecruited");
            warriorName = warriorClass.getMethod("getWarriorName");
            warriorLevel = warriorClass.getMethod("getWarriorLevel");
            ok = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false; // versão do Vanguard sem esses métodos: só não mostra a equipe
        }
        return ok;
    }

    public static boolean present() {
        return init();
    }

    /** Guerreiros do jogador em modo Seguir que o cliente tem carregados. */
    public static List<Member> followers() {
        List<Member> list = new ArrayList<>();
        if (!init()) return list;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) return list;
        UUID me = player.getUUID();
        try {
            for (Entity e : level.entitiesForRendering()) {
                if (!warriorClass.isInstance(e) || !(e instanceof LivingEntity living) || !living.isAlive()) continue;
                if (!(Boolean) recruited.invoke(e)) continue;
                Optional<?> owner = (Optional<?>) ownerUUID.invoke(e);
                if (owner.isEmpty() || !me.equals(owner.get())) continue;
                if ((Integer) combatMode.invoke(e) != MODE_FOLLOW) continue;
                String name = (String) warriorName.invoke(e);
                if (name == null || name.isBlank()) name = living.getName().getString();
                list.add(new Member(living, name, (Integer) warriorLevel.invoke(e)));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false; // algo mudou no Vanguard: desliga a ponte em vez de quebrar o HUD
            return new ArrayList<>();
        }
        list.sort(Comparator.comparing(Member::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }
}
