package com.ledgerai.personal

data class AiModelPack(val id:String,val tier:String,val name:String,val filename:String,val size:Long,val hash:String,val url:String,val context:Int,val multimodal:Boolean) {
    val label get()="$tier · $name"
}

object AiModels {
    val quality=AiModelPack("quality","Quality","Gemma 4 E2B","gemma-4-E2B-it.litertlm",LocalAi.SIZE,LocalAi.HASH,LocalAi.URL,16384,true)
    val medium=AiModelPack("medium","Medium","Qwen3 1.7B INT4","Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",977184032L,"2eeffef7b51bc3e1225ea69fe7aa5f417397934b56a5b6c20cc068d6fd2c918b","https://huggingface.co/litert-community/Qwen3-1.7B/resolve/73fbc3fe8271c162a603ee66f6e7ed25b6211195/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",4096,false)
    val light=AiModelPack("light","Light","Qwen3 0.6B INT4","Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",344671744L,"03e7da1eb1108b50dffaa9bb52cc7bcbad2eb0c66ca990267f480c1e545d2856","https://huggingface.co/litert-community/Qwen3-0.6B/resolve/a3c5d805ae362dff7f580bc25f2dfb9a5a7eaa76/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",4096,false)
    val all=listOf(quality,medium,light)
    fun get(id:String?)=all.firstOrNull {it.id==id}?:quality
}
