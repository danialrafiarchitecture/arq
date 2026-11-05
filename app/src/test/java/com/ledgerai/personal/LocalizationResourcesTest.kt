package com.ledgerai.personal

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.*
import org.junit.Test

class LocalizationResourcesTest {
    @Test fun dynamicTranslationsKeepAllSlotsAndHaveNoDuplicateEnglishTemplates() {
        val file=File("src/main/assets/ui-copy-templates.json").takeIf {it.exists()}?:File("app/src/main/assets/ui-copy-templates.json")
        val rows:List<Map<String,String>> = Gson().fromJson(file.readText(Charsets.UTF_8),object:TypeToken<List<Map<String,String>>>(){}.type)
        val slots=Regex("\\{[0-9]+\\}")
        assertEquals(rows.size,rows.map {it.getValue("en")}.distinct().size)
        rows.forEach {row->
            assertEquals(setOf("en","id"),row.keys)
            assertEquals(row.getValue("en"),slots.findAll(row.getValue("en")).map {it.value}.toList(),slots.findAll(row.getValue("id")).map {it.value}.toList())
        }
    }
    private fun resources(locale:String):Map<String,String> {
        val dir=File("src/main/res/$locale").takeIf {it.isDirectory}?:File("app/src/main/res/$locale")
        val factory=DocumentBuilderFactory.newInstance().apply {setFeature("http://apache.org/xml/features/disallow-doctype-decl",true)}
        return listOf("ui_strings.xml","aiux_strings.xml").flatMap {file->
            val nodes=factory.newDocumentBuilder().parse(File(dir,file)).getElementsByTagName("string")
            (0 until nodes.length).map {i->val node=nodes.item(i);node.attributes.getNamedItem("name").nodeValue to node.textContent}
        }.also {pairs->assertEquals("Duplicate resource keys",pairs.size,pairs.map {it.first}.distinct().size)}.toMap()
    }
    @Test fun auditedEnglishAndIndonesianKeysAreCompleteAndLegacyAliasesResolve() {
        val en=resources("values");val id=resources("values-in")
        assertEquals(en.keys,id.keys);assertTrue(en.values.none {it.isBlank()});assertTrue(id.values.none {it.isBlank()})
        val indexFile=File("src/main/assets/ui-resource-index.json").takeIf {it.exists()}?:File("app/src/main/assets/ui-resource-index.json")
        val index:Map<String,String> = Gson().fromJson(indexFile.readText(),object:TypeToken<Map<String,String>>(){}.type)
        assertTrue(index.values.all {it in en})
    }
    @Test fun categoryKeyDoesNotDependOnDisplayLocaleAndUtf8NamesRemainDistinct() {
        assertEquals("category:466f6f64",CategoryKey.legacy("Food"))
        assertNotEquals(CategoryKey.legacy("Café"),CategoryKey.legacy("Cafe"))
        val before=Category("Food & Dining")
        assertEquals(before.key,before.copy(name="Makanan").key)
    }
}
