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
    private val SPAWNS = System.getProperty("aincradui.selftest.spawns") == "true"
    private val BUILDERS = System.getProperty("aincradui.selftest.builders") == "true"

    @SubscribeEvent
    fun onTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val mc = Client.mc
        if (mc.player == null) return
        ticks++
        if (BUILDERS && ticks > 200) {
            builders(mc)
            return
        }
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
            200 -> if (SPAWNS) {
                // Teste das colônias seguras: noite, dificuldade normal, e conta os monstros depois de um tempo.
                mc.singleplayerServer?.let { server ->
                    server.execute {
                        val src = server.createCommandSourceStack()
                        server.commands.performPrefixedCommand(src, "difficulty normal")
                        server.commands.performPrefixedCommand(src, "time set 14000")
                        server.commands.performPrefixedCommand(src, "gamerule doDaylightCycle false")
                        server.commands.performPrefixedCommand(src, "gamemode creative @a")
                    }
                }
            } else mc.pauseGame(false)
            1400 -> if (SPAWNS) mc.singleplayerServer?.let { server ->
                server.execute {
                    val sp = server.playerList.getPlayer(mc.player!!.uuid) ?: return@execute
                    val level = sp.serverLevel()
                    val mgr = Class.forName("com.minecolonies.api.colony.IColonyManager").getMethod("getInstance").invoke(null)
                    val get = mgr.javaClass.getMethod("getIColony", net.minecraft.world.level.Level::class.java, net.minecraft.core.BlockPos::class.java)
                    var inside = 0
                    var outside = 0
                    level.allEntities.forEach { e ->
                        if (e.type.category != net.minecraft.world.entity.MobCategory.MONSTER) return@forEach
                        if (get.invoke(mgr, level, e.blockPosition()) != null) {
                            inside++
                            Constants.LOG.info("SOCIALSHOT inside: ${e.type.descriptionId} at ${e.blockPosition().toShortString()} age=${e.tickCount}")
                        } else outside++
                    }
                    Constants.LOG.info("SOCIALSHOT spawns: inside colony=$inside outside=$outside")
                }
            }
            1420 -> if (SPAWNS) mc.stop()
            230 -> if (!SPAWNS) social()?.open()
            250 -> if (!SPAWNS) child(social(), "Colônia")?.open()
            290 -> if (!SPAWNS) {
                log(); shot("social_colonia.png")
            }
            300 -> if (!SPAWNS) child(social(), "Colônia")?.close()
            310 -> if (!SPAWNS) child(social(), "Aldeia e família")?.open()
            350 -> if (!SPAWNS) {
                log(); shot("social_familia.png")
            }
            360 -> if (!SPAWNS) row("Árvore da família")
            400 -> if (!SPAWNS) shot("mca_arvore.png")
            410 -> if (!SPAWNS) row("Aldeia")
            450 -> if (!SPAWNS) shot("mca_aldeia.png")
            460 -> if (!SPAWNS) row("Chamar família")
            500 -> if (!SPAWNS) shot("mca_chamar.png")
            520 -> if (!SPAWNS) {
                Constants.LOG.info("SOCIALSHOT done")
                mc.stop()
            }
        }
    }

    /** Só no teste de spawns: registra todo mob hostil que o jogo deixou nascer dentro da colônia, e por quê. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    fun onFinalize(e: net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn) {
        if (!SPAWNS || e.isSpawnCancelled || e.entity.type.category != net.minecraft.world.entity.MobCategory.MONSTER) return
        runCatching {
            val mgr = Class.forName("com.minecolonies.api.colony.IColonyManager").getMethod("getInstance").invoke(null)
            val inside = mgr.javaClass.getMethod("getIColony", net.minecraft.world.level.Level::class.java, net.minecraft.core.BlockPos::class.java)
                .invoke(mgr, e.level.level, net.minecraft.core.BlockPos.containing(e.x, e.y, e.z)) != null
            if (inside) Constants.LOG.info("SOCIALSHOT allowed inside: ${e.entity.type.descriptionId} type=${e.spawnType}")
        }
    }

    @SubscribeEvent
    fun onJoin(e: net.minecraftforge.event.entity.EntityJoinLevelEvent) {
        if (!SPAWNS || e.level.isClientSide || e.loadedFromDisk() || e.entity.type.category != net.minecraft.world.entity.MobCategory.MONSTER) return
        runCatching {
            val mgr = Class.forName("com.minecolonies.api.colony.IColonyManager").getMethod("getInstance").invoke(null)
            val inside = mgr.javaClass.getMethod("getIColony", net.minecraft.world.level.Level::class.java, net.minecraft.core.BlockPos::class.java)
                .invoke(mgr, e.level, e.entity.blockPosition()) != null
            if (inside) Constants.LOG.info("SOCIALSHOT joined inside: ${e.entity.type.descriptionId} at ${e.entity.blockPosition().toShortString()}")
        }
    }

    /** Teste da tela dos construtores (-PbuilderShot -PwithColony): cabana real e depois uma lista de exemplo. */
    private fun builders(mc: net.minecraft.client.Minecraft) {
        when (ticks) {
            210 -> mc.singleplayerServer?.let { server ->
                server.execute {
                    val sp = server.playerList.getPlayer(mc.player!!.uuid) ?: return@execute
                    val level = sp.serverLevel()
                    val pos = sp.blockPosition().offset(4, 0, 0)
                    runCatching {
                        val item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(net.minecraft.resources.ResourceLocation("minecolonies", "blockhutbuilder"))!!
                        val block = (item as net.minecraft.world.item.BlockItem).block
                        val state = block.defaultBlockState()
                        level.setBlockAndUpdate(pos, state)
                        block.setPlacedBy(level, pos, state, sp, net.minecraft.world.item.ItemStack(item))
                        Constants.LOG.info("SOCIALSHOT builder hut placed at ${pos.toShortString()}")
                    }.onFailure { Constants.LOG.warn("SOCIALSHOT builder hut failed", it) }
                }
            }
            300 -> {
                val real = be.bluexin.mcui.forge.aincrad.ColonyCompat.builders()
                Constants.LOG.info("SOCIALSHOT builders real=" + real.joinToString { "${it.worker()} @${it.pos().toShortString()} order=${it.order()} res=${it.resources().size}" })
                log()
                mc.setScreen(be.bluexin.mcui.forge.aincrad.SaoBuilderScreen(null))
            }
            340 -> {
                be.bluexin.mcui.forge.aincrad.ColonyCompat.builders()
                Constants.LOG.info("SOCIALSHOT server stages=" + be.bluexin.mcui.forge.aincrad.ColonyCompat.debugStages())
                shot("builders_real.png")
            }
            350 -> {
                fun st(i: net.minecraft.world.item.Item) = net.minecraft.world.item.ItemStack(i)
                val res = listOf(
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.OAK_PLANKS), 64, 10, 0, 64),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.COBBLESTONE), 120, 20, 0, 30),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.GLASS_PANE), 16, 0, 0, 0),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.OAK_STAIRS), 24, 0, 24, 0),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.TORCH), 8, 8, 0, 0),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Resource(st(net.minecraft.world.item.Items.OAK_DOOR), 2, 0, 0, 0),
                ).sortedWith(compareBy({ if (it.missing() == 0) 2 else if (it.player() > 0) 0 else 1 }, { -it.missing() }))
                val data = listOf(
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Builder(net.minecraft.core.BlockPos(1, 64, 1), "Kirito Kirigaya", "Casa do cidadão nível 2", 42, 1, 3, res, listOf(
                        be.bluexin.mcui.forge.aincrad.ColonyCompat.Stage(2, true, res.take(3)),
                        be.bluexin.mcui.forge.aincrad.ColonyCompat.Stage(3, false, res.drop(3)),
                    ), null),
                    be.bluexin.mcui.forge.aincrad.ColonyCompat.Builder(net.minecraft.core.BlockPos(9, 64, 1), "Asuna Yuuki", null, 0, 0, 0, emptyList(), null, null),
                )
                be.bluexin.mcui.forge.aincrad.ColonyCompat.testBuilders = java.util.function.Supplier { data }
                mc.setScreen(be.bluexin.mcui.forge.aincrad.SaoBuilderScreen(null))
            }
            400 -> shot("builders_sample.png")
            420 -> {
                be.bluexin.mcui.forge.aincrad.ColonyCompat.testBuilders = null
                mc.setScreen(null)
                mc.pauseGame(false)
            }
            440 -> social()?.open()
            450 -> child(social(), "Colônia")?.open()
            510 -> shot("builders_menu.png")
            530 -> {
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
