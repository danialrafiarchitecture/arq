package com.ledgerai.personal

/** Additive identity adapter: legacy name references remain valid and are never translated in storage. */
object CategoryKey {
    fun legacy(name:String)="category:"+name.toByteArray(Charsets.UTF_8).joinToString(""){"%02x".format(it.toInt() and 255)}
    fun resolve(name:String):String=CategoryIcons.records.firstOrNull {!it.archived&&it.name==Taxonomy.canonical(name)}?.key?.takeIf {it.isNotBlank()}?:legacy(Taxonomy.canonical(name))
}
