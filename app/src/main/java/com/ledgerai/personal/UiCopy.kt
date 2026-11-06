package com.ledgerai.personal

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.Locale

object UiCopy {
    var language by mutableStateOf("id")
        private set
    private var catalog:Map<String,Map<String,String>> = emptyMap()
    private var english:android.content.res.Resources?=null
    private var initializedPackage:String?=null
    private var indonesian:android.content.res.Resources?=null
    fun original(id:Int):String=requireNotNull(english){"Locale resources not initialized"}.getString(id)
    fun key(id:Int):String=if(language=="en")original(id)else requireNotNull(indonesian){"Locale resources not initialized"}.getString(id)
    private data class Template(val regex:Regex,val target:String)
    private var templates:Map<String,List<Template>> = emptyMap()
    val locale:Locale get()=if(language=="en")Locale.ENGLISH else Locale("id","ID")
    val assistantInstruction:String get()=instructionFor(language)
    fun categoryLabel(name:String,locale:String)=if(name in Taxonomy.defaults)catalog[name]?.get(locale)?:name else name
    fun instructionFor(locale:String):String=if(locale=="en")
        "\nReply entirely in English. Preserve custom merchant/account/category names. JSON field names, enum values, category values, tool parameters and IDs remain canonical. In human-readable prose use English names for built-in categories."
        else "\nJawab seluruhnya dalam Bahasa Indonesia. Pertahankan nama akun/merchant/kategori buatan pengguna. Field JSON, nilai enum, nilai kategori dalam JSON, parameter dan ID tools tetap persis kanonis. Dalam prosa, gunakan terjemahan Bahasa Indonesia untuk nama kategori bawaan."
    fun initialize(context:Context) {
        if(initializedPackage==context.packageName&&english!=null) {
            language=context.getSharedPreferences("settings",0).getString("language","id")?.takeIf {it in setOf("id","en")}?:"id"
            return
        }
        catalog=context.assets.open("ui-copy.json").bufferedReader(Charsets.UTF_8).use {Gson().fromJson(it,object:TypeToken<Map<String,Map<String,String>>>(){}.type)}
        fun resources(locale:Locale)=context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply {setLocale(locale)}).resources
        english=resources(Locale.ENGLISH);indonesian=resources(Locale("id","ID"))
        val index=context.assets.open("ui-resource-index.json").bufferedReader(Charsets.UTF_8).use {Gson().fromJson<Map<String,String>>(it,object:TypeToken<Map<String,String>>(){}.type)}
        catalog=catalog.mapValues {(raw,_)->
            val id=context.resources.getIdentifier(index.getValue(raw),"string",context.packageName)
            require(id!=0){"Missing locale resource: "+index.getValue(raw)}
            mapOf("en" to english!!.getString(id),"id" to indonesian!!.getString(id))
        }
        val rows=context.assets.open("ui-copy-templates.json").bufferedReader(Charsets.UTF_8).use {Gson().fromJson<List<Map<String,String>>>(it,object:TypeToken<List<Map<String,String>>>(){}.type)}
        templates=listOf("en","id").associateWith {lang->rows.flatMap {row->listOf("en","id").map {source->
            val sourceText=row.getValue(source)
            val pattern=sourceText.split(Regex("\\{[0-9]+\\}")).joinToString("(.*?)"){Regex.escape(it)}
            Template(Regex("^"+pattern+"$"),row.getValue(lang))
        }}}
        language=context.getSharedPreferences("settings",0).getString("language","id")?.takeIf {it in setOf("id","en")}?:"id"
        initializedPackage=context.packageName
    }
    fun set(context:Context,value:String) {
        require(value in setOf("id","en"))
        context.getSharedPreferences("settings",0).edit().putString("language",value).apply()
        language=value
    }
    fun text(raw:String):String {
        val lang=language
        if(lang=="id"&&raw.startsWith("Light · "))return "Ringan · "+raw.removePrefix("Light · ")
        catalog[raw]?.get(lang)?.let {return it}
        for(template in templates[lang].orEmpty()) {
            val match=template.regex.matchEntire(raw)?:continue
            return Regex("\\{([0-9]+)\\}").replace(template.target) {token->
                val value=match.groupValues[token.groupValues[1].toInt()+1]
                catalog[value]?.get(lang)?:value
            }
        }
        if(raw.contains(" · "))return raw.split(" · ").joinToString(" · "){text(it)}

        if(lang=="id") {
            for((en,id) in listOf("Good morning" to "Selamat pagi","Good afternoon" to "Selamat siang","Good evening" to "Selamat malam"))
                if(raw.startsWith(en))return id+raw.removePrefix(en)
        } else if(raw.startsWith("dari "))return "of "+raw.removePrefix("dari ")
        val patterns=if(lang=="id") listOf(
            "^(Good morning|Good afternoon|Good evening)([.,].*)$" to "$1$2",
            "^(.+) vs last month$" to "$1 dibanding bulan lalu",
            "^(.+) assigned · (.+) carried$" to "$1 dialokasikan · $2 terbawa",
            "^(.+) payments$" to "$1 cicilan",
            "^(.+) MB · offline after installation$" to "$1 MB · lokal setelah dipasang",
            "^(.+) interest · (.+) payments$" to "Bunga $1 · $2 cicilan",
            "^([0-9]+) results$" to "$1 hasil",
            "^([0-9]+)% complete$" to "$1% selesai",
            "^Due (.+)$" to "Jatuh tempo $1",
            "^Next (.+)$" to "Berikutnya $1",
            "^Income: (.+)$" to "Pemasukan: $1",
            "^Spending: (.+)$" to "Pengeluaran: $1",
            "^Difference: (.+)$" to "Selisih: $1",
            "^Paid (.+)$" to "Dibayar $1",
            "^Remaining (.+)$" to "Sisa $1",
            "^Interest (.+)$" to "Bunga $1",
            "^(.+) left$" to "Sisa $1",
            "^(.+) available$" to "$1 tersedia",
            "^(.+) of (.+) used$" to "$1 dari $2 terpakai",
            "^Show more · (.+) remaining$" to "Tampilkan lagi · sisa $1",
            "^Delete (.+)$" to "Hapus $1",
            "^Payment ([0-9]+) · (.+)$" to "Cicilan $1 · $2"
        ) else listOf(
            "^([0-9]+) hasil$" to "$1 results",
            "^Memuat (.+)$" to "Loading $1",
            "^Tersimpan · (.+)$" to "Saved · $1",
            "^Membuka (.+)$" to "Opening $1"
        )
        for((pattern,replacement) in patterns) {
            val regex=Regex(pattern)
            if(regex.matches(raw))return regex.replace(raw,replacement)
        }
        return raw
    }
}

