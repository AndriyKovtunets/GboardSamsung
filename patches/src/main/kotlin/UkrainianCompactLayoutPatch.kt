package app.morphe.patches.gboard.layout.uk

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

@Suppress("unused")
val ukrainianCompactLayoutPatch = resourcePatch(
    name = "Compact Ukrainian layout (11-11-9)",
    description = "Moves ї, ґ, ' under long-press of і, г, я and switches the grid from 12-12-10 to 11-11-9 without empty gaps.",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "Gboard",
            packageName = "com.google.android.inputmethod.latin",
        )
    )

    execute {
        val xmlDir = get("res/xml")
        if (!xmlDir.exists()) return@execute

        val longPressAdditions = mapOf(
            "і" to "ї",
            "І" to "Ї",
            "г" to "ґ",
            "Г" to "Ґ",
            "я" to "'",
            "Я" to "'"
        )

        val rightmostSlotsToRemove = setOf(
            "@id/key_pos_0_11", // Ї
            "@id/key_pos_1_11", // '
            "@id/key_pos_2_10"  // Ґ
        )

        val keyIdsToRemove = setOf(
            "softkey_cyrillic_small_letter_yi",
            "softkey_cyrillic_capital_letter_yi",
            "softkey_cyrillic_small_letter_ghe_with_upturn",
            "softkey_cyrillic_capital_letter_ghe_with_upturn",
            "softkey_apostrophe"
        )

        // 1. Додаємо ї, ґ, ' у long-press для і, г, я
        xmlDir.listFiles { _, name ->
            name.contains("softkeys") && name.contains("uk") && name.endsWith(".xml")
        }?.forEach { file ->
            document("res/xml/${file.name}").use { doc ->
                val softkeys = doc.getElementsByTagName("softkey")
                for (i in 0 until softkeys.length) {
                    val softkey = softkeys.item(i) as? Element ?: continue

                    // Варіант А: шаблонні клавіші з <param name="press_data" .../>
                    val params = softkey.getElementsByTagName("param")
                    var pressDataValue: String? = null
                    var longPressParam: Element? = null

                    for (j in 0 until params.length) {
                        val param = params.item(j) as? Element ?: continue
                        when (param.getAttribute("name")) {
                            "press_data" -> pressDataValue = param.getAttribute("value")
                            "long_press_data" -> longPressParam = param
                        }
                    }

                    val additionFromParam = longPressAdditions[pressDataValue]
                    if (additionFromParam != null) {
                        if (longPressParam != null) {
                            val current = longPressParam.getAttribute("value")
                            if (!current.contains(additionFromParam)) {
                                longPressParam.setAttribute("value", "$additionFromParam,$current")
                            }
                        } else {
                            val newParam = doc.createElement("param").apply {
                                setAttribute("name", "long_press_data")
                                setAttribute("value", additionFromParam)
                            }
                            softkey.appendChild(newParam)
                        }
                        continue
                    }

                    // Варіант Б: прямі клавіші з <action type="PRESS" data="..." />
                    val actions = softkey.getElementsByTagName("action")
                    var pressActionData: String? = null
                    var longPressAction: Element? = null

                    for (j in 0 until actions.length) {
                        val action = actions.item(j) as? Element ?: continue
                        when (action.getAttribute("type")) {
                            "PRESS" -> pressActionData = action.getAttribute("data")
                            "LONG_PRESS" -> longPressAction = action
                        }
                    }

                    val additionFromAction = longPressAdditions[pressActionData]
                    if (additionFromAction != null) {
                        if (longPressAction != null) {
                            val current = longPressAction.getAttribute("data")
                            if (!current.contains(additionFromAction)) {
                                longPressAction.setAttribute("data", "$additionFromAction,$current")
                            }
                        } else {
                            val newAction = doc.createElement("action").apply {
                                setAttribute("type", "LONG_PRESS")
                                setAttribute("data", additionFromAction)
                                setAttribute("intention", "COMMIT")
                                setAttribute("popup_layout", "@attr/PopupBubbleRectangularLayout")
                            }
                            softkey.appendChild(newAction)
                        }
                    }
                }
            }
        }

        // 2. Видаляємо крайні праві слоти та мапінг клавіш Ї, ', Ґ
        xmlDir.listFiles { _, name ->
            name.contains("keymapping") && name.contains("uk") && name.endsWith(".xml")
        }?.forEach { file ->
            document("res/xml/${file.name}").use { doc ->
                val mappings = doc.getElementsByTagName("mapping")
                val toDelete = mutableListOf<Element>()

                for (i in 0 until mappings.length) {
                    val mapping = mappings.item(i) as? Element ?: continue
                    val viewId = mapping.getAttribute("view_id")
                    val keyId = mapping.getAttribute("key_id")

                    if (viewId in rightmostSlotsToRemove || keyIdsToRemove.any { keyId.endsWith(it) }) {
                        toDelete.add(mapping)
                    }
                }
                toDelete.forEach { it.parentNode?.removeChild(it) }
            }
        }

        // 3. Перемикаємо сітку української клавіатури з 12_12_10 на 11_11_9
        xmlDir.listFiles { _, name ->
            name.contains("uk") && name.endsWith(".xml")
        }?.forEach { file ->
            val content = file.readText()
            if (content.contains("12_12_10")) {
                file.writeText(content.replace("12_12_10", "11_11_9"))
            }
        }
    }
}
