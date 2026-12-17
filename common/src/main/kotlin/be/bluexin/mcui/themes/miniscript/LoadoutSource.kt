package be.bluexin.mcui.themes.miniscript

import java.lang.reflect.Method

/**
 * Habilidades equipadas do Epic Fight, lidas do Aincrad Market (client.ClientLoadout) por reflexão.
 * Sem o Market (ou sem o Epic Fight), [available] é false e o menu não mostra a aba.
 */
object LoadoutSource {
    data class Slot(val id: String, val label: String, val skillId: String, val skillName: String, val description: String)
    data class Option(val id: String, val name: String, val description: String, val state: String) {
        val equipped get() = state == "equipped"
        val elsewhere get() = state == "other"
    }

    private var checked = false
    private var mAvailable: Method? = null
    private var mSlots: Method? = null
    private var mOptions: Method? = null
    private var mCooldown: Method? = null
    private var mEquip: Method? = null
    private var mClear: Method? = null
    private var mOpen: Method? = null

    private fun init(): Boolean {
        if (!checked) {
            checked = true
            try {
                val c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientLoadout")
                mAvailable = c.getMethod("available")
                mSlots = c.getMethod("slots")
                mOptions = c.getMethod("options", String::class.java)
                mCooldown = c.getMethod("cooldown", String::class.java)
                mEquip = c.getMethod("equip", String::class.java, String::class.java)
                mClear = c.getMethod("clear", String::class.java)
                mOpen = runCatching { c.getMethod("open") }.getOrNull()
            } catch (e: ReflectiveOperationException) {
                mAvailable = null
            } catch (e: LinkageError) {
                mAvailable = null
            }
        }
        return mAvailable != null
    }

    val available: Boolean
        get() = init() && runCatching { mAvailable!!.invoke(null) as Boolean }.getOrDefault(false)

    @Suppress("UNCHECKED_CAST")
    fun slots(): List<Slot> = if (!init()) emptyList() else runCatching {
        (mSlots!!.invoke(null) as List<Array<String>>).map { Slot(it[0], it[1], it[2], it[3], it[4]) }
    }.getOrDefault(emptyList())

    @Suppress("UNCHECKED_CAST")
    fun options(slot: String): List<Option> = if (!init()) emptyList() else runCatching {
        (mOptions!!.invoke(null, slot) as List<Array<String>>).map { Option(it[0], it[1], it[2], it[3]) }
    }.getOrDefault(emptyList())

    fun cooldown(slot: String): Int = if (!init()) 0 else runCatching { mCooldown!!.invoke(null, slot) as Int }.getOrDefault(0)

    fun equip(slot: String, skill: String) {
        if (init()) runCatching { mEquip!!.invoke(null, slot, skill) }
    }

    /** Abre a tela no estilo SAO do Market (versões novas). False se não houver. */
    fun open(): Boolean = init() && mOpen != null && runCatching { mOpen!!.invoke(null) as Boolean }.getOrDefault(false)

    fun clear(slot: String) {
        if (init()) runCatching { mClear!!.invoke(null, slot) }
    }

    /** Quebra a descrição em linhas curtas para o tooltip do menu. */
    fun wrap(text: String, width: Int = 42): MutableList<String> {
        val lines = mutableListOf<String>()
        text.split('\n').forEach { para ->
            var line = StringBuilder()
            para.split(' ').forEach { word ->
                if (line.isNotEmpty() && line.length + 1 + word.length > width) {
                    lines += line.toString()
                    line = StringBuilder()
                }
                if (line.isNotEmpty()) line.append(' ')
                line.append(word)
            }
            if (line.isNotEmpty()) lines += line.toString()
        }
        return lines
    }
}
