package com.ledgerai.personal

import java.security.MessageDigest

/** Short stable model handles; persisted financial IDs never change. Ambiguous handles fail. */
object AgentReferences {
    private val cache=object:LinkedHashMap<String,String>(512,.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,String>?)=size>4096
    }
    @Synchronized fun token(kind:String,id:String):String {
        if(id.isBlank())return ""
        val key="$kind|$id"
        return cache.getOrPut(key){kind+"_"+MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8)).take(6).joinToString(""){"%02x".format(it)}}
    }
    fun resolve(kind:String,reference:String,ids:List<String>):String? {
        if(!reference.startsWith("${kind}_"))return null
        return ids.filter {token(kind,it)==reference}.singleOrNull()
    }
    fun isHandle(value:String)=Regex("^[abtgnl]_[0-9a-f]{12}$").matches(value)
}
