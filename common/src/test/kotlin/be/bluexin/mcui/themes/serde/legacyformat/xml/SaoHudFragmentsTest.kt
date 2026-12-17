package be.bluexin.mcui.themes.serde.legacyformat.xml

import kotlinx.serialization.decodeFromString
import nl.adaptivity.xmlutil.serialization.XML
import kotlin.test.Test
import kotlin.test.assertEquals

/** Os fragmentos da HUD do tema SAO (caixa de vida, LV, XP vanilla e Col) continuam válidos. */
class SaoHudFragmentsTest {
    private val xml = XML { autoPolymorphic = true }

    private fun load(name: String): FragmentXml = requireNotNull(
        javaClass.getResourceAsStream("/assets/saoui/themes/sao/fragments/$name.xml")
    ) { "fragmento $name não encontrado" }.use { xml.decodeFromString<FragmentXml>(it.bufferedReader().readText()) }

    @Test
    fun `experience fragment has LV and vanilla XP boxes`() {
        val f = load("experience")
        assertEquals(listOf("lv", "vanilla xp"), f.children?.elements.orEmpty().map { (it as GroupXml).name })
    }

    @Test
    fun `health box still loads`() {
        load("health_box")
    }
}
