package be.bluexin.mcui.forge

import be.bluexin.mcui.Constants
import be.bluexin.mcui.deprecated.api.elements.CategoryButton
import be.bluexin.mcui.deprecated.api.elements.IconLabelElement
import be.bluexin.mcui.deprecated.screens.menus.IngameMenu
import be.bluexin.mcui.themes.miniscript.SocialSource
import be.bluexin.mcui.util.Client
import net.minecraft.client.Screenshot
import net.minecraftforge.event.TickEvent
import net.minecraftforge.eventbus.api.SubscribeEvent

/**
 * Dev only, com -Daincradui.selftest.social=true (gradlew runClient -Pselftest -PsocialShot -PwithColony):
 * funda uma colônia, abre a aba Social do menu SAO (Colônia, Aldeia e família) e as telas do MCA, e tira prints.
 * Usa o mundo criado pelo SelfTest.
 */
object SocialShot {
    val enabled = System.getProperty("aincradui.selftest.social") == "true"
    private var ticks = 0

    @SubscribeEvent
    fun onTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val mc = Client.mc
        if (mc.player == null) return
        ticks++
        when (ticks) {
            100 -> mc.singleplayerServer?.let { server ->
                server.execute {
                    val sp = server.playerList.getPlayer(mc.player!!.uuid) ?: return@execute
                    server.commands.performPrefixedCommand(server.createCommandSourceStack(), "time set 6000")
                    runCatching {
                        val mgr = Class.forName("com.minecolonies.api.colony.IColonyManager").getMethod("getInstance").invoke(null)
                        mgr.javaClass.methods.first { it.name == "createColony" && it.parameterCount == 5 }
                            .invoke(mgr, sp.level(), sp.blockPosition(), sp, "Vila de Kirito", "Medieval Oak")
                    }.onFailure { Constants.LOG.warn("SOCIALSHOT colony failed", it) }
                    // Casa o jogador de teste com uma aldeã, para o print do casamento.
                    runCatching {
                        val tree = Class.forName("forge.net.mca.server.world.data.FamilyTree")
                            .getMethod("get", net.minecraft.server.level.ServerLevel::class.java).invoke(null, sp.serverLevel())
                        val me = tree.javaClass.getMethod("getOrCreate", net.minecraft.world.entity.Entity::class.java).invoke(tree, sp)
                        val gender = Class.forName("forge.net.mca.entity.ai.relationship.Gender").enumConstants.first { it.toString() == "FEMALE" }
                        val partner = tree.javaClass.getMethod("getOrCreate", java.util.UUID::class.java, String::class.java, gender.javaClass)
                            .invoke(tree, java.util.UUID.randomUUID(), "Asuna", gender)
                        me.javaClass.getMethod("updatePartner", me.javaClass).invoke(me, partner)
                        val married = Class.forName("forge.net.mca.entity.ai.relationship.RelationshipState").enumConstants.first { it.toString() == "MARRIED_TO_VILLAGER" }
                        me.javaClass.methods.first { it.name == "setRelationshipState" }.invoke(me, married)
                        partner.javaClass.methods.first { it.name == "setRelationshipState" }.invoke(partner, married)
                    }.onFailure { Constants.LOG.warn("SOCIALSHOT marriage failed", it) }
                }
            }
            190 -> if (mc.screen != null) {
                // Fecha a tela "Quem é você?" do MCA, que abre no primeiro login.
                Constants.LOG.info("SOCIALSHOT closing ${mc.screen?.javaClass?.simpleName}")
                runCatching {
                    val dm = Class.forName("forge.net.mca.MCAClient").getMethod("getDestinyManager").invoke(null)
                    dm.javaClass.getMethod("allowClosing").invoke(dm)
                }
                mc.setScreen(null)
            }
            200 -> mc.pauseGame(false)
            230 -> social()?.open()
            250 -> child(social(), "Colônia")?.open()
            290 -> {
                log(); shot("social_colonia.png")
            }
            300 -> child(social(), "Colônia")?.close()
            310 -> child(social(), "Aldeia e família")?.open()
            350 -> {
                log(); shot("social_familia.png")
            }
            360 -> row("Árvore da família")
            400 -> shot("mca_arvore.png")
            410 -> row("Aldeia")
            450 -> shot("mca_aldeia.png")
            460 -> row("Chamar família")
            500 -> shot("mca_chamar.png")
            520 -> {
                Constants.LOG.info("SOCIALSHOT done")
                mc.stop()
            }
        }
    }

    private fun log() = Constants.LOG.info("SOCIALSHOT colony=" + SocialSource.rows(SocialSource.colony).joinToString { it.label } +
        " | family=" + SocialSource.rows(SocialSource.family).joinToString { it.label })

    private fun social(): CategoryButton? = (Client.mc.screen as? IngameMenu)?.elements?.getOrNull(1) as? CategoryButton

    private fun child(parent: CategoryButton?, label: String): CategoryButton? =
        parent?.elements?.filterIsInstance<CategoryButton>()?.firstOrNull { (it.delegate as? IconLabelElement)?.label == label }

    private fun row(label: String) {
        val r = SocialSource.rows(SocialSource.family).firstOrNull { it.label == label }
        Constants.LOG.info("SOCIALSHOT open $label: ${r != null}")
        r?.action?.run()
    }

    private fun shot(name: String) {
        val mc = Client.mc
        Screenshot.grab(mc.gameDirectory, name, mc.mainRenderTarget) { Constants.LOG.info("SOCIALSHOT ${it.string}") }
    }
}
