package be.bluexin.mcui.themes.miniscript

import be.bluexin.mcui.effects.StatusEffect
import be.bluexin.mcui.themes.miniscript.api.MiniscriptLivingEntity
import be.bluexin.mcui.themes.miniscript.api.MiniscriptLivingEntityImpl
import be.bluexin.mcui.themes.miniscript.api.MiniscriptPlayer
import be.bluexin.mcui.themes.miniscript.api.MiniscriptPlayerInventoryImpl
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.HealthStep
import net.minecraft.world.entity.HumanoidArm
import net.minecraft.world.entity.LivingEntity
import java.util.function.Supplier

/** Um membro da equipe que não é jogador (ex.: guerreiro do Epic Vanguard), com nome e nível próprios. */
data class PartyMember(val entity: LivingEntity, val name: String, val level: Int)

/**
 * De onde vem a equipe mostrada pelo tema (fragmento "party"). Outros mods/pontes trocam o [provider];
 * sem ninguém, a equipe é vazia como antes.
 */
object PartySource {
    @JvmField
    var provider: Supplier<List<PartyMember>> = Supplier { emptyList() }

    private var cache: List<MiniscriptPartyMember> = emptyList()

    internal fun members(): List<MiniscriptPlayer> {
        val now = runCatching { provider.get() }.getOrDefault(emptyList())
        if (now.size != cache.size || now.indices.any { now[it] != cache[it].member }) {
            cache = now.map(::MiniscriptPartyMember)
        }
        return cache
    }
}

/** Texto do saldo de Col mostrado pelo tema (vazio = não mostra). Preenchido pela ponte com o Aincrad Market. */
object ColSource {
    @JvmField
    var provider: Supplier<String> = Supplier { "" }

    fun text(): String = runCatching { provider.get() }.getOrDefault("")
}

/** Painel Status (efeitos e durabilidade) mostrado ao lado do Perfil no ESC; preenchido pelo módulo forge. */
object StatusPanelSource {
    fun interface Renderer {
        /** Desenha com o topo centralizado na tela, a partir de [x]. */
        fun render(g: net.minecraft.client.gui.GuiGraphics, x: Int, screenH: Int, alpha: Float, mouseX: Int, mouseY: Int)
    }

    @JvmField
    var renderer: Renderer? = null
}

/** Popup de confirmação SAO (módulo forge). Sem ele, usa o popup antigo do menu. */
object ConfirmSource {
    fun interface Confirm {
        fun open(title: String, text: String, confirmLabel: String, onConfirm: Runnable)
    }

    @JvmField
    var provider: Confirm? = null
}

/** Mob como membro da equipe: vida, nome e armadura reais; o que só jogador tem fica neutro. */
internal class MiniscriptPartyMember(val member: PartyMember) : MiniscriptPlayer,
    MiniscriptLivingEntity by MiniscriptLivingEntityImpl(member.entity) {
    private val entity get() = member.entity

    override fun displayName() = member.name
    override fun absorption() = entity.absorptionAmount
    override fun healthStep() = HealthStep.getStep(healthPercent())
    override fun selectedSlot() = 0
    override fun isOffhandEmpty(slot: Int) = entity.offhandItem.isEmpty
    override fun level() = member.level
    override fun experience() = 0f
    override fun statusEffects(): List<StatusEffect> = emptyList()
    override fun food() = 20f
    override fun saturation() = 20f
    override fun horseJump() = 0f
    override fun inventory() = MiniscriptPlayerInventoryImpl(Client.mc.player!!.inventory)
    override fun mainArm() = HumanoidArm.RIGHT
    override fun toLua() = super<MiniscriptPlayer>.toLua()
}
