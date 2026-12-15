package be.bluexin.mcui.deprecated.api.elements

import be.bluexin.mcui.deprecated.screens.util.toIcon
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.IconCore
import net.minecraft.client.resources.language.I18n
import net.minecraft.world.entity.player.StackedContents
import net.minecraft.world.inventory.ClickType
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.item.crafting.RecipeType

/**
 * Crafting do Perfil: lista tudo que dá para fazer na grade 2x2 do inventário com os itens da mochila.
 * Ao escolher, o servidor coloca a receita na grade (como o livro de receitas) e o resultado vai para a mochila.
 */
class CraftingElement : IconLabelElement(IconCore.CRAFTING, I18n.get("guiCrafting")) {

    /** Ticks até atualizar a lista depois de um craft (espera o servidor devolver o inventário). */
    private var refreshIn = -1

    override fun show() {
        super.show()
        rebuild()
        // A lista só aparece ao clicar em Crafting (abrir o Perfil chama show() aqui também).
        if (!highlighted) elementsSequence.forEach { it.hide() }
    }

    override fun update() {
        if (refreshIn > 0 && --refreshIn == 0) {
            rebuild()
            if (highlighted) elementsSequence.forEach { it.show() }
        }
        super.update()
    }

    private fun craftable(): List<CraftingRecipe> {
        val mc = Client.mc
        val player = mc.player ?: return emptyList()
        val level = mc.level ?: return emptyList()
        val contents = StackedContents()
        player.inventory.fillStackedContents(contents)
        val book = player.recipeBook
        return level.recipeManager.getAllRecipesFor(RecipeType.CRAFTING)
            .asSequence()
            .filter { it.canCraftInDimensions(2, 2) && !it.isSpecial && book.contains(it) }
            .filter { !it.getResultItem(level.registryAccess()).isEmpty && contents.canCraft(it, null) }
            .sortedBy { it.getResultItem(level.registryAccess()).hoverName.string.lowercase() }
            .toList()
    }

    private fun rebuild() {
        elements.clear()
        val mc = Client.mc
        val level = mc.level
        val recipes = craftable()
        if (recipes.isEmpty() || level == null) {
            +IconLabelElement(IconCore.NONE, "Nada para craftar").apply { disabled = true }
            return
        }
        recipes.forEach { recipe ->
            val out = recipe.getResultItem(level.registryAccess()).copy()
            val name = (if (out.count > 1) "${out.count}x " else "") + out.hoverName.string
            +IconLabelElement(out.toIcon(), name).onClick { _, _ ->
                craft(recipe)
                true
            }
        }
    }

    private fun craft(recipe: CraftingRecipe) {
        val mc = Client.mc
        val player = mc.player ?: return
        val gameMode = mc.gameMode ?: return
        val menu = player.inventoryMenu
        // Mesmo caminho do livro de receitas: o servidor tira os itens da mochila e monta a grade 2x2...
        gameMode.handlePlaceRecipe(menu.containerId, recipe, false)
        // ...e Shift no resultado manda o item pronto para a mochila.
        gameMode.handleInventoryMouseClick(menu.containerId, 0, 0, ClickType.QUICK_MOVE, player)
        refreshIn = 4
    }
}
