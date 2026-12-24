package dev.lanthoor.spendly.testing

import dev.lanthoor.spendly.R
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own texts from strings.xml, trimmed the way Android trims them. */
object RealStrings {
    val all: Map<String, String> = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/values/strings.xml"))
        .getElementsByTagName("string")
        .let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }
        .associate { it.getAttribute("name") to it.textContent }

    fun get(id: Int, args: Array<Any>): String {
        val name = R.string::class.java.fields.first { it.getInt(null) == id }.name
        return all.getValue(name).trim().format(*args)
    }
}
