package com.ledgerai.personal

import android.content.Context
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import com.google.gson.Gson
import kotlinx.coroutines.*

data class AiBenchmarkSample(val model:String,val backend:String,val task:String,val elapsedMs:Long,val initializationMs:Long,val ramMiB:Long,val thermalBefore:Int,val thermalAfter:Int,val passed:Boolean,val error:String="")
data class AiBenchmarkReport(val samples:List<AiBenchmarkSample>,val recommendedModel:String,val recommendedBackend:String,val completed:Boolean,val note:String)

/** Synthetic data only. No ledger APIs, generated records or real financial context. */
object AiBenchmark {
    fun thermal(context:Context)=if(android.os.Build.VERSION.SDK_INT>=29)(context.getSystemService(Context.POWER_SERVICE) as PowerManager).currentThermalStatus else 0
    fun recommend(samples:List<AiBenchmarkSample>):AiBenchmarkSample? = samples.groupBy {it.model to it.backend}.values
        .filter {it.size>=2&&it.all {s->s.passed&&s.thermalAfter<PowerManager.THERMAL_STATUS_MODERATE}}
        .minByOrNull {it.sumOf {s->s.elapsedMs}}?.minByOrNull {it.elapsedMs}
    suspend fun run(context:Context,ai:LocalAi,packs:List<AiModelPack> = AiModels.all.asReversed(),backends:List<String> = listOf("GPU","CPU"),onProgress:(String)->Unit):AiBenchmarkReport {
        val prefs=context.getSharedPreferences("settings",0)
        val originalModel=ai.model;val originalBackend=prefs.getString("aiBackend","GPU")?:"GPU"
        val samples=mutableListOf<AiBenchmarkSample>();val started=SystemClock.elapsedRealtime();var completed=true
        val tasks=listOf("transfer" to "trf 73rb dr BCA ke GoPay, admin 2500", "income" to "gajian 6jt masuk bca")
        try {
            loop@ for(pack in packs.filter {ai.installed(it)})for(backend in backends) {
                if(thermal(context)>=PowerManager.THERMAL_STATUS_MODERATE||SystemClock.elapsedRealtime()-started>100000){completed=false;break@loop}
                ai.select(pack);prefs.edit().putString("aiBackend",backend).commit();ai.release()
                for((task,input) in tasks) {
                    currentCoroutineContext().ensureActive()
                    if(thermal(context)>=PowerManager.THERMAL_STATUS_MODERATE){completed=false;break@loop}
                    onProgress("${pack.tier} · $backend · $task")
                    ai.beginRequestTiming()
                    val begin=SystemClock.elapsedRealtime();val before=thermal(context)
                    var error="";var passed=false
                    try {
                        val raw=ai.infer("Extract a financial transaction. Return ONLY JSON with keys type, amount, source, destination, fee. type is Transfer or Income. amount and fee are integer rupiah. source is the paying account for Transfer, or the RECEIVING account for Income. destination is the recipient of Transfer, or an empty string for Income. Accounts: BCA, GoPay. Default fee is 0. Indonesian: trf=transfer, dr=dari, rb=ribu, jt=juta, gajian=income. Do not invent values. This is synthetic benchmark data, no saving.",input,thinking=false)
                        val result=AgentPlanCodec.objectFrom(raw)?:kotlin.error("Jawaban tidak terstruktur")
                        passed=if(task=="transfer")result.get("type")?.asString=="Transfer"&&result.get("amount")?.asLong==73000L&&result.get("source")?.asString.equals("BCA",true)&&result.get("destination")?.asString.equals("GoPay",true)&&result.get("fee")?.asLong==2500L else result.get("type")?.asString=="Income"&&result.get("amount")?.asLong==6000000L&&result.get("source")?.asString.equals("BCA",true)
                        if(!passed)error="Hasil tidak sesuai: "+result.toString().take(240)
                    }catch(e:CancellationException){throw e}catch(e:Exception){error=e.message.orEmpty().take(100)}
                    val timings=ai.requestTimings()
                    samples+=AiBenchmarkSample(pack.id,timings.lastOrNull()?.backend?:backend,task,SystemClock.elapsedRealtime()-begin,timings.sumOf {it.initializationMs},Debug.getPss().toLong()/1024,before,thermal(context),passed,error)
                    if(!passed){completed=false;break}
                    delay(1500)
                }
            }
        } catch(e:CancellationException) {
            val partial=AiBenchmarkReport(samples.toList(),"","",false,"Benchmark dihentikan. Hasil parsial disimpan; belum ada rekomendasi.")
            prefs.edit().putString("aiBenchmarkReport",Gson().toJson(partial)).apply()
            throw e
        } finally {withContext(NonCancellable){ai.release();prefs.edit().putString("aiBackend",originalBackend).commit();ai.select(originalModel)}}
        val best=recommend(samples)
        val report=AiBenchmarkReport(samples,best?.model.orEmpty(),best?.backend.orEmpty(),completed,if(best==null)"Belum ada pasangan model/pengaturan yang lulus kedua tugas. Periksa hasil gagal; ulangi setelah HP dingin jika tes berhenti karena panas."else"Rekomendasi untuk dua tugas teks singkat. Foto, suara dan analisis rumit belum dinilai. RAM adalah sampel proses aplikasi, bukan puncak penggunaan.")
        prefs.edit().putString("aiBenchmarkReport",Gson().toJson(report)).apply()
        return report
    }
    fun read(context:Context):AiBenchmarkReport?=runCatching {Gson().fromJson(context.getSharedPreferences("settings",0).getString("aiBenchmarkReport",null),AiBenchmarkReport::class.java)}.getOrNull()
}
