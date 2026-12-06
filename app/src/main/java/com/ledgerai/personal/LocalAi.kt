package com.ledgerai.personal



import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest
import kotlin.math.roundToInt



data class ActiveAiTask(
    val title: String,
    val detail: String = "",
    val modelName: String = "",
    val progress: Pair<Int, Int>? = null
)

/** Only the verified model pack is downloaded. Financial inference is entirely local. */

class LocalAi(private val context:Context) {

    companion object {

        const val SIZE=2588147712L

        const val HASH="181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"

        const val URL="https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/b3ca0d2f076785a8f4b2219ddbd2bdb99954eae1/gemma-4-E2B-it.litertlm"

        /** Reads total device RAM in whole gigabytes from ActivityManager. */
        fun deviceRamGb(context: Context): Int {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            val totalBytes = info.totalMem
            if (totalBytes <= 0L) return 0
            return (totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).roundToInt().coerceAtLeast(1)
        }

    }

    private val prefs=context.getSharedPreferences("ai_pack",0)

    private val folder=File(context.getExternalFilesDir(null)?:context.noBackupFilesDir,"models").apply {mkdirs()}

    val model:AiModelPack get()=AiModels.get(context.getSharedPreferences("settings",0).getString("aiModel",null))

    val file:File get()=modelFile(model)

    private fun modelFile(pack:AiModelPack)=File(folder,pack.filename)

    private val partial:File get()=File(folder,"${if(prefs.getLong("download",-1)>=0)prefs.getString("downloadModel",model.id)else model.id}.download")

    private val mutex=Mutex()

    private val packMutex=Mutex()

    @Volatile private var cancelledGeneration=0L

    private var engine:Engine?=null

    private var engineKey=""

    @Volatile private var conversation:Conversation?=null

    val status=MutableStateFlow(if(installed())"Siap · ${model.name}" else "Model not installed")

    val busy=MutableStateFlow(false)

    val activeTask=MutableStateFlow<ActiveAiTask?>(null)

    @Volatile private var externalSessionLabel:String?=null
    @Volatile private var externalSessionDetail:String=""
    @Volatile private var externalSessionProgress:Pair<Int,Int>?=null
    @Volatile private var externalOnStop:(()->Unit)?=null

    fun beginActivity(label:String,detail:String="",progress:Pair<Int,Int>?=null,onStop:(()->Unit)?=null) {
        externalSessionLabel=label
        externalSessionDetail=detail
        externalSessionProgress=progress
        externalOnStop=onStop
        activeTask.value=ActiveAiTask(title=label,detail=detail,modelName=model.name,progress=progress)
        AiActiveNotifier.show(context,label,detail,progress=progress){
            externalOnStop?.invoke()
            cancel()
        }
    }

    fun updateActivity(detail:String,progress:Pair<Int,Int>?=null) {
        externalSessionDetail=detail
        if(progress!=null)externalSessionProgress=progress
        val title=externalSessionLabel?:activeTask.value?.title?:v6Text("arq. AI sedang aktif","arq. AI is active")
        val resolvedProgress=progress?:externalSessionProgress
        activeTask.value=ActiveAiTask(
            title=title,
            detail=detail,
            modelName=activeTask.value?.modelName?.ifBlank {model.name}?:model.name,
            progress=resolvedProgress
        )
        AiActiveNotifier.show(context,title,detail,progress=resolvedProgress){
            externalOnStop?.invoke()
            cancel()
        }
    }

    fun endActivity() {
        externalSessionLabel=null
        externalSessionDetail=""
        externalSessionProgress=null
        externalOnStop=null
        if(!busy.value) {
            activeTask.value=null
            AiActiveNotifier.dismiss(context)
        }
    }

    val progress=MutableStateFlow(0f)

    var lastThinkingChars=0;private set

    var lastToolNames:List<String> = emptyList();private set
    var lastToolAttempts:List<AgentTools.Attempt> = emptyList();private set

    var lastAnswer="";private set

    /** Timings only: never store prompts, ledger contents or private thought text. */

    data class Timing(val initializationMs:Long,val generationMs:Long,val calls:Int,val thinkingChars:Int,val backend:String)

    private val timingSamples=mutableListOf<Timing>()

    private var actualBackend=""

    val backendName: String get() = actualBackend.ifBlank { context.getSharedPreferences("settings", 0).getString("aiBackend", "GPU") ?: "GPU" }

    fun beginRequestTiming(){synchronized(timingSamples){timingSamples.clear()};lastToolAttempts=emptyList()}

    fun requestTimings():List<Timing> = synchronized(timingSamples){timingSamples.toList()}

    internal fun recordToolExecution(names:List<String>,attempts:List<AgentTools.Attempt> = emptyList()){lastToolNames=names.toList();if(attempts.isNotEmpty())lastToolAttempts=attempts.toList()}

    fun installed(pack:AiModelPack=model):Boolean {val f=modelFile(pack);return f.isFile&&f.length()==pack.size&&(prefs.getString("verified-${pack.id}","")==pack.hash||(pack.id=="quality"&&prefs.getString("verified","")==pack.hash))}

    fun isDownloading(): Boolean = prefs.getLong("download", -1L) >= 0L

    fun downloadingModelId(): String? = if (isDownloading()) prefs.getString("downloadModel", model.id) else null

    suspend fun select(pack:AiModelPack){require(!busy.value&&prefs.getLong("download",-1)<0){"Tunggu proses model selesai dulu"};release();context.getSharedPreferences("settings",0).edit().putString("aiModel",pack.id).apply();progress.value=0f;status.value=if(installed())"Siap · ${pack.name}"else "Model belum dipasang"}

    fun startDownload(wifiOnly:Boolean=true) {

        require(!installed()){ "Model already installed" }

        val pack=model

        require(folder.usableSpace>pack.size+200_000_000){"Kosongkan ruang untuk ${pack.name}"}

        require(prefs.getLong("download",-1L)<0){"Download already in progress"}

        partial.delete()

        val request=DownloadManager.Request(Uri.parse(pack.url)).setTitle("arq. · ${pack.name}").setDescription(context.arqText(R.string.aiux_download_body,pack.size/1_000_000))

            .setDestinationUri(Uri.fromFile(partial)).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

            .setAllowedOverMetered(!wifiOnly).setAllowedOverRoaming(false)

        if(wifiOnly)request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)

        val id=(context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)

        prefs.edit().putLong("download",id).putString("downloadModel",pack.id).apply();status.value="Downloading model…"

    }

    suspend fun refresh()=packMutex.withLock {withContext(Dispatchers.IO) {

        val id=prefs.getLong("download",-1L)

        if(id<0)return@withContext

        val pack=AiModels.get(prefs.getString("downloadModel",model.id))

        val manager=context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

        manager.query(DownloadManager.Query().setFilterById(id)).use {c->

            if(!c.moveToFirst()){prefs.edit().remove("download").remove("downloadModel").apply();progress.value=0f;status.value="Download missing · retry";return@use}

            val state=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))

            val bytes=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))

            progress.value=(bytes.toFloat()/pack.size).coerceIn(0f,1f)

            when(state) {

                DownloadManager.STATUS_SUCCESSFUL->{status.value="Verifying model…";runCatching {verify(partial,pack);check(partial.renameTo(modelFile(pack))){"Could not install model"};prefs.edit().putString("verified-${pack.id}",pack.hash).remove("download").remove("downloadModel").apply();progress.value=0f;status.value="Siap · ${model.name}"}.onFailure {partial.delete();prefs.edit().remove("download").remove("downloadModel").apply();progress.value=0f;status.value="Model verification failed · retry"}}

                DownloadManager.STATUS_FAILED->{prefs.edit().remove("download").remove("downloadModel").apply();partial.delete();progress.value=0f;status.value="Download failed · retry"}

                DownloadManager.STATUS_PAUSED->status.value="Download paused · waiting for Wi-Fi"

                else->status.value="Downloading · ${(progress.value*100).toInt()}%"

            }

        }

    }}

    private fun verify(candidate:File,pack:AiModelPack=model) {

        require(candidate.length()==pack.size){"Wrong model size"}

        val digest=MessageDigest.getInstance("SHA-256")

        candidate.inputStream().buffered().use {stream->val buffer=ByteArray(1024*1024);while(true){val count=stream.read(buffer);if(count<0)break;digest.update(buffer,0,count)}}

        require(digest.digest().joinToString(""){"%02x".format(it)}==pack.hash){"Wrong model checksum"}

    }

    suspend fun import(uri:Uri)=packMutex.withLock {withContext(Dispatchers.IO) {

        require(!busy.value){"Wait for the current AI task"};require(prefs.getLong("download",-1)<0){"Cancel download first"}

        status.value="Checking model file…"

        try {

            context.contentResolver.openInputStream(uri)?.use {stream->partial.outputStream().use {out->val buffer=ByteArray(1024*1024);var size=0L;while(true){val n=stream.read(buffer);if(n<0)break;size+=n;require(size<=model.size){"Wrong model file"};out.write(buffer,0,n)}}}?:error("Cannot open model")

            verify(partial);release();file.delete();check(partial.renameTo(file));prefs.edit().putString("verified-${model.id}",model.hash).apply();status.value="Siap · ${model.name}"

        } finally {partial.delete()}

    }}

    suspend fun remove(pack:AiModelPack=model)=packMutex.withLock {cancel();mutex.withLock {engine?.close();engine=null;engineKey="";modelFile(pack).delete();File(folder,"${pack.id}.download").delete();val id=prefs.getLong("download",-1);val downloadingId=prefs.getString("downloadModel",model.id);if(id>=0&&(downloadingId==pack.id||pack.id==model.id)){(context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id);prefs.edit().remove("download").remove("downloadModel").apply();progress.value=0f};prefs.edit().remove("verified-${pack.id}").apply();if(pack.id=="quality")prefs.edit().remove("verified").apply();status.value=if(installed())"Siap · ${model.name}"else"Model not installed"}}

    fun cancel(){
        cancelledGeneration++
        runCatching {conversation?.cancelProcess()}
        if(!busy.value&&externalSessionLabel==null) {
            activeTask.value=null
            AiActiveNotifier.dismiss(context)
        }
    }

    suspend fun transcribe(audio:ByteArray,preferredPack:AiModelPack?=null,activityLabel:String=""):String {

        val hint=when(context.getSharedPreferences("settings",0).getString("voiceLanguage","auto")){
            "en-US"->"Primary language is English; preserve Indonesian merchant or bank names if spoken."
            "id-ID"->"Primary language is Indonesian (including casual speech and English code-switching)."
            else->"The speaker may use Indonesian, English, or natural Indonesian-English code-switching."
        }
        val resolvedLabel=activityLabel.ifBlank {v6Text("Mentranskripsi suara","Transcribing voice")}
        val text=infer("Transcribe the supplied audio verbatim in its original language(s). $hint Common Indonesian financial terms include BCA, myBCA, GoPay, Jago, QRIS, ShopeePay, OVO, DANA, PLN, Indomaret, Alfamart. Preserve names, payment account names, and amounts exactly as spoken; do not substitute familiar names or infer a transaction. Output only the spoken words. Do not answer, format JSON, translate, add facts, or complete unfinished speech.","Transcribe this recording.",audio=audio,thinking=false,outputTokens=512,localizeProse=false,structured=true,preferredPack=preferredPack,activityLabel=resolvedLabel).trim()

        require(text.isNotBlank()&&text.length<=3000){"Couldn't transcribe clearly. Try a shorter recording."}

        return text

    }

    suspend fun release(){
        cancel()
        mutex.withLock {
            engine?.close()
            engine=null
            lastAnswer=""
            if(!busy.value&&externalSessionLabel==null) {
                activeTask.value=null
                AiActiveNotifier.dismiss(context)
            }
        }
    }

    suspend fun infer(system:String,input:String,image:ByteArray?=null,audio:ByteArray?=null,onChunk:(String)->Unit={},tools:List<ToolProvider> = emptyList(),dispatch:((ToolCall)->Any)?=null,complete:()->Boolean={false},initialMessages:List<Message> = emptyList(),record:((List<Message>)->Unit)?=null,thinking:Boolean?=null,chatOptions:Boolean=false,reasoningBudget:Int?=null,outputTokens:Int?=null,localizeProse:Boolean=true,replyLocale:String?=null,structured:Boolean=false,responseSchema:Map<String,Any>?=null,responsePattern:String?=null,preferredPack:AiModelPack?=null,activityLabel:String=""):String=mutex.withLock {

        withContext(Dispatchers.IO) {

            val generation=cancelledGeneration
            // Sampling and decoding constraints are separate: ASR/plain prose also use the
            // low-variation sampler and must never be silently forced into JSON.
            require(responseSchema==null||responsePattern==null){"Choose one response constraint"}
            val responseFormat=responseSchema?.let {ResponseFormat.json(it)}?:responsePattern?.let {ResponseFormat.regex(it)}
            require(responseFormat==null||tools.isEmpty()){ "Use explicit response constraints with manual structured planning only" }

            val basePack=preferredPack?:model
            val pack=if((image!=null||audio!=null)&&!basePack.multimodal)AiModels.quality else basePack

            require(installed(pack)){ "Pasang ${pack.name} untuk fungsi ini di pengaturan AI" }

            val caller=currentCoroutineContext()[Job]

            var aborted=""

            require(AiThermalPolicy.allowsUserTask(AiBenchmark.thermal(context))){"HP sedang panas. Tunggu sebentar sebelum memakai AI."}

            val watchdog=CoroutineScope(SupervisorJob()+Dispatchers.Default).launch {

                val started=android.os.SystemClock.elapsedRealtime()

                while(isActive){delay(1000);val reason=when {

                    !AiThermalPolicy.allowsUserTask(AiBenchmark.thermal(context))->"HP mulai panas; proses AI dihentikan agar bisa dingin."

                    android.os.SystemClock.elapsedRealtime()-started>=60_000->"Proses AI terlalu lama dan dihentikan."

                    else->""

                };if(reason.isNotBlank()){aborted=reason;this@LocalAi.cancel();caller?.cancel(CancellationException(reason));break}}

            }

            busy.value=true;lastThinkingChars=0;lastToolNames=emptyList();lastAnswer=""

            val effectiveLabel=externalSessionLabel?:activityLabel.ifBlank {v6Text("arq. AI sedang aktif","arq. AI is active")}
            val startDetail=if(externalSessionLabel!=null&&externalSessionDetail.isNotBlank())externalSessionDetail else v6Text("Memuat ${pack.name}…","Loading ${pack.name}…")
            activeTask.value=ActiveAiTask(title=effectiveLabel,detail=startDetail,modelName=pack.name,progress=externalSessionProgress)
            AiActiveNotifier.show(context,effectiveLabel,startDetail,progress=externalSessionProgress){
                externalOnStop?.invoke()
                cancel()
            }

            var initializationMs=0L;var generationStarted=0L;var generationCalls=0

            try {

                val settings=context.getSharedPreferences("settings",0)

                val options=AiModelOptions.read(settings)

                // Text chat doesn't initialize unused vision/audio executors. Keep one engine to

                // bound RAM; switching input modality can require a new engine initialization.

                val contextTokens=minOf(options.tokens,pack.context)

                val nextKey="${pack.id}|${contextTokens}|${settings.getString("aiBackend","GPU")}|${image!=null}|${audio!=null}"

                if(engine!=null&&engineKey!=nextKey){engine?.close();engine=null}

                if(engine==null) {

                    val loadStarted=android.os.SystemClock.elapsedRealtime()

                    status.value="Memuat ${pack.name}…"

                    val gpu=context.getSharedPreferences("settings",0).getString("aiBackend","GPU")!="CPU"

                    fun load(backend:Backend):Engine {val next=Engine(EngineConfig(modelFile(pack).path,backend,visionBackend=if(image!=null)Backend.CPU()else null,audioBackend=if(audio!=null)Backend.CPU()else null,maxNumTokens=contextTokens,maxNumImages=1,cacheDir=File(context.cacheDir,"ai-runtime").apply {mkdirs()}.path));try {next.initialize();actualBackend=if(backend is Backend.GPU)"GPU"else"CPU";return next}catch(t:Throwable){runCatching {next.close()};throw t}}

                    engine=if(gpu)runCatching {load(Backend.GPU())}.getOrElse {status.value="Using CPU fallback…";load(Backend.CPU())}else load(Backend.CPU())

                    engineKey=nextKey

                    initializationMs=android.os.SystemClock.elapsedRealtime()-loadStarted

                }

                val useThinking=(thinking?:if(chatOptions)options.thinking else false)&&(pack.multimodal||options.reasoningProfile==AiReasoningProfile.DEEP)

                val thermalBudget=if(AiBenchmark.thermal(context)>0)128 else 1024

                val budget=if(useThinking)minOf((reasoningBudget?:options.reasoningProfile.budget).coerceIn(1,1024),thermalBudget)else 0

                val thoughtConfig=ThinkingConfig(enableThinking=useThinking,thinkingTokenBudget=budget)

                val outputBudget=outputTokens?.coerceIn(64,2048) ?: (budget+if(image!=null||audio!=null)2048 else 768)

                status.value=if(useThinking)"Menimbang permintaanmu…"else"Memahami permintaanmu…"

                val genDetail=if(externalSessionLabel!=null&&externalSessionDetail.isNotBlank())externalSessionDetail else "${pack.name} · "+if(useThinking)v6Text("Menimbang…","Thinking…")else v6Text("Menyusun jawaban…","Generating…")
                activeTask.value=ActiveAiTask(title=effectiveLabel,detail=genDetail,modelName=pack.name,progress=externalSessionProgress)
                AiActiveNotifier.show(context,effectiveLabel,genDetail,progress=externalSessionProgress){
                    externalOnStop?.invoke()
                    cancel()
                }

                ensureActive();if(generation!=cancelledGeneration)throw CancellationException("AI task cancelled")

                generationStarted=android.os.SystemClock.elapsedRealtime()
                var decodingFormat=responseFormat
                for(formatAttempt in 0..1) {
                val config=ConversationConfig(systemInstruction=Contents.of(system+(if(localizeProse)UiCopy.instructionFor(replyLocale?:UiCopy.language) else "")),initialMessages=initialMessages,tools=tools,samplerConfig=if(structured)SamplerConfig(16,.9,.1)else if(chatOptions)options.sampler()else SamplerConfig(64,.95,.3),automaticToolCalling=false,thinkingConfig=thoughtConfig,maxOutputToken=outputBudget,enableResponseFormat=decodingFormat!=null)
                try {
                val generated=engine!!.createConversation(config).use {chat->

                    conversation=chat

                    val contents=mutableListOf<Content>();image?.let {contents.add(Content.ImageBytes(it))};audio?.let {contents.add(Content.AudioBytes(it))};contents.add(Content.Text(input))

                    if(tools.isNotEmpty()) {

                        val turn=mutableListOf(Message.user(Contents.of(contents)))

                        generationCalls++

                        var response=chat.sendMessage(Contents.of(contents))

                        lastThinkingChars+=response.channels.values.sumOf {it.length}

                        var calls=0

                        while(response.toolCalls.isNotEmpty()) {

                            ensureActive();if(generation!=cancelledGeneration)throw CancellationException("Cancelled")

                            require(calls++<4){"Coba satu pertanyaan dulu, ya."}

                            lastToolNames=lastToolNames+response.toolCalls.map {it.name}

                            turn+=Message.model(response.contents,response.toolCalls)

                            val responses=response.toolCalls.map {call->Content.ToolResponse(call.name,requireNotNull(dispatch).invoke(call))}

                            val feedback=Message.tool(Contents.of(responses));turn+=feedback

                            if(complete()){turn+=Message.model("Hasil skill sudah diterima oleh aplikasi. Status dan detail yang benar ada pada hasil skill di atas.");record?.invoke(turn);return@withContext ""}

                            val followupBudget=if(useThinking)minOf(budget,options.reasoningProfile.followupBudget)else 0

                            generationCalls++

                            response=chat.sendMessage(feedback,thinkingConfig=ThinkingConfig(enableThinking=useThinking,thinkingTokenBudget=followupBudget),maxOutputToken=followupBudget+768)

                            lastThinkingChars+=response.channels.values.sumOf {it.length}

                        }

                        ensureActive();if(generation!=cancelledGeneration)throw CancellationException("Cancelled")

                        lastAnswer=response.toString()

                        turn+=Message.model(response.contents)

                        record?.invoke(turn)

                        return@withContext response.toString().take(12000)

                    }

                    val answer=StringBuilder()

                    generationCalls++

                    // The published 0.16.x Flow overload references an unavailable coroutine

                    // synthetic (upstream #3334). Use its public callback API and our own Flow.

                    callbackFlow<Message> {

                        chat.sendMessageAsync(Contents.of(contents),object:MessageCallback {

                            override fun onMessage(message:Message){trySend(message)}

                            override fun onDone(){close(null)}

                            override fun onError(error:Throwable){close(error)}

                        },responseFormat=decodingFormat)

                        awaitClose {runCatching {chat.cancelProcess()}}

                    }.collect {part->ensureActive();if(generation!=cancelledGeneration)throw CancellationException("AI task cancelled");lastThinkingChars+=part.channels.values.sumOf {it.length};answer.append(part.toString());if(answer.length>16000){chat.cancelProcess();error("Answer too long. Ask a shorter question.")};withContext(Dispatchers.Main){onChunk(answer.toString())}}

                    record?.invoke(listOf(Message.user(Contents.of(contents)),Message.model(answer.toString())))

                    answer.toString().also {lastAnswer=it}

                }
                return@withContext generated
                } catch(t:Throwable) {
                    ensureActive()
                    if(generation!=cancelledGeneration)throw CancellationException("AI task cancelled")
                    // A runtime grammar failure is not a failed financial action. Retry once
                    // with basic JSON syntax; the SAME tool/field validation still follows.
                    if(formatAttempt!=0||responseSchema==null||!ConstraintFailure.recoverable(t))throw t
                    decodingFormat=ResponseFormat.json(mapOf("type" to "object"))
                    conversation=null
                }
                }
                error("Structured generation did not complete")

            } finally {

                watchdog.cancel()

                if(!currentCoroutineContext().isActive||aborted.isNotBlank())runCatching {conversation?.cancelProcess()}

                if(generationStarted>0)synchronized(timingSamples){timingSamples+=Timing(initializationMs,android.os.SystemClock.elapsedRealtime()-generationStarted,generationCalls,lastThinkingChars,actualBackend);while(timingSamples.size>20)timingSamples.removeAt(0)}

                conversation=null;busy.value=false;status.value=if(installed())"Siap · ${model.name}"else"Model belum dipasang"
                if(externalSessionLabel==null) {
                    activeTask.value=null
                    AiActiveNotifier.dismiss(context)
                }

            }

        }

    }

}



object TemporaryMedia {

    fun clean(context:Context){File(context.cacheDir,"receipts").listFiles()?.filter {it.isFile}?.forEach {it.delete()};File(context.cacheDir,"voice").listFiles()?.filter {it.isFile}?.forEach {it.delete()};context.cacheDir.listFiles()?.filter {it.isFile&&it.name.startsWith("statement-")&&it.name.endsWith(".pdf")}?.forEach {it.delete()}}

    fun deleteCapture(context:Context,uri:Uri){if(uri.authority=="${context.packageName}.files"){val name=uri.lastPathSegment?:return;File(context.cacheDir,"receipts").listFiles()?.firstOrNull {it.name==name}?.delete()}}

}

