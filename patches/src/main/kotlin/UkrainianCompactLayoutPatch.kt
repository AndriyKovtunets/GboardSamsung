package app.morphe.patches.gboard.layout.uk

import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

@Suppress("unused")
val ukrainianCompactLayoutPatch = resourcePatch(
    name = "Compact Ukrainian layout (11-11-9)",
    description = "Moves ї, ґ, ' under long-press of і, г, я and switches the Ukrainian grid from 12-12-10 to 11-11-9 without empty gaps (Gboard 18.5.4).",
    default = false,
) {
    compatibleWith(
        Compatibility(
            name = "Gboard",
            packageName = "com.google.android.inputmethod.latin",
        )
    )

    execute {
        // 1. Перемикаємо сітку української клавіатури (12-12-10 -> 11-11-9),
        //    підказки цифр на верхньому ряді та сітку з увімкненим цифровим рядом
        val layoutReplacements = mapOf(
            "@layout/layout_0x7f0e0442" to "@layout/layout_0x7f0e0416", // normal 11-11-9
            "@layout/layout_0x7f0e0443" to "@layout/layout_0x7f0e0418", // split 11-11-9
            "@layout/layout_0x7f0e0464" to "@layout/layout_0x7f0e042e", // tablet 11-11-9
        )
        val includeReplacements = mapOf(
            "@xml/xml_0x7f170caf" to "@xml/xml_0x7f170cae", // secondary digits 1-0 on D01..D10
            "@xml/xml_0x7f17078a" to "@xml/xml_0x7f17076e", // number row 11-11-9
        )

        var mainDefChanges = 0
        document("res/xml/xml_0x7f1708eb.xml").use { doc ->
            val views = doc.getElementsByTagName("view")
            for (i in 0 until views.length) {
                val el = views.item(i) as? Element ?: continue
                val replacement = layoutReplacements[el.getAttribute("layout")]
                if (replacement != null) {
                    el.setAttribute("layout", replacement)
                    mainDefChanges++
                }
            }

            val includes = doc.getElementsByTagName("include")
            for (i in 0 until includes.length) {
                val el = includes.item(i) as? Element ?: continue
                val replacement = includeReplacements[el.getAttribute("href")]
                if (replacement != null) {
                    el.setAttribute("href", replacement)
                    mainDefChanges++
                }
            }
        }
        check(mainDefChanges == 5) {
            "Expected 5 replacements in res/xml/xml_0x7f1708eb.xml, but applied $mainDefChanges."
        }

        // 2. Додаємо ї, ґ, ' у long-press для і, г, я (першими у списку)
        //    та переносимо г / Г у softkey_list із підтримкою long_press_data
        val longPressAdditions = mapOf(
            "і" to "ї",
            "І" to "Ї",
            "г" to "ґ",
            "Г" to "Ґ",
            "я" to "'",
            "Я" to "'",
        )
        val updatedPressKeys = mutableSetOf<String>()

        document("res/xml/xml_0x7f1711cd.xml").use { doc ->
            val softkeyLists = doc.getElementsByTagName("softkey_list")
            val longPressList = (0 until softkeyLists.length)
                .mapNotNull { softkeyLists.item(it) as? Element }
                .firstOrNull { it.getAttribute("template_id") == "@id/id_0x7f0b2682" }
                ?: error("Long-press softkey_list (@id/id_0x7f0b2682) not found in res/xml/xml_0x7f1711cd.xml")

            val allSoftkeysNodeList = doc.getElementsByTagName("softkey")
            val allSoftkeys = (0 until allSoftkeysNodeList.length)
                .mapNotNull { allSoftkeysNodeList.item(it) as? Element }

            for (softkey in allSoftkeys) {
                val pressData = softkey.getAttribute("press_data")
                val addition = longPressAdditions[pressData] ?: continue

                if (softkey.parentNode !== longPressList) {
                    longPressList.appendChild(softkey)
                }

                val currentLongPress = softkey.getAttribute("long_press_data")
                val newLongPress = when {
                    currentLongPress.isNullOrEmpty() -> addition
                    currentLongPress.split(",").contains(addition) -> currentLongPress
                    else -> "$addition,$currentLongPress"
                }
                softkey.setAttribute("long_press_data", newLongPress)
                updatedPressKeys.add(pressData)
            }
        }
        check(updatedPressKeys.size == longPressAdditions.size) {
            "Expected to update ${longPressAdditions.size} softkeys in xml_0x7f1711cd.xml, updated: $updatedPressKeys"
        }

        // 3. Прибираємо прив'язку видалених крайніх правих клавіш (Ї -> D12, ' -> C12, Ґ -> B10)
        val slotsToRemove = setOf("@id/D12", "@id/C12", "@id/B10")
        var removedMappings = 0

        document("res/xml/xml_0x7f170e9d.xml").use { doc ->
            val mappingsNodeList = doc.getElementsByTagName("mapping")
            val mappings = (0 until mappingsNodeList.length)
                .mapNotNull { mappingsNodeList.item(it) as? Element }

            for (mapping in mappings) {
                if (mapping.getAttribute("view_id") in slotsToRemove) {
                    mapping.parentNode?.removeChild(mapping)
                    removedMappings++
                }
            }
        }
        check(removedMappings >= 6) {
            "Expected to remove at least 6 mappings in res/xml/xml_0x7f170e9d.xml, removed: $removedMappings"
        }
    }
}
