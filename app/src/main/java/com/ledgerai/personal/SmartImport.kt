package com.ledgerai.personal

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.room.withTransaction
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import java.io.File
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.graphics.Bitmap

data class ImportDocument(val tables:List<List<List<String>>> = emptyList(),val text:String="")
object LocalDocuments {
    const val LIMIT=20_000_000
    fun name(context:Context,uri:Uri):String=context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {if(it.moveToFirst())it.getString(0)else ""}.orEmpty()
    fun read(context:Context,uri:Uri):ImportDocument {
        val bytes=context.contentResolver.openInputStream(uri)?.use {it.readLimited(LIMIT)}?:error("Cannot read this file")
        return when(name(context,uri).substringAfterLast('.').lowercase()) {
            "csv"->{val text=bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF");ImportDocument(listOf(delimited(text,if(text.lineSequence().firstOrNull().orEmpty().count {it==';'}>text.lineSequence().firstOrNull().orEmpty().count {it==','})';'else ',')))}
            "tsv"->ImportDocument(listOf(delimited(bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF"),'\t')))
            "xlsx"->ImportDocument(xlsx(bytes))
            "pdf"->PDDocument.load(bytes).use {doc->require(doc.numberOfPages<=40){"Import up to 40 pages at a time"};ImportDocument(text=PDFTextStripper().getText(doc).take(40000))}
            else->error("Choose CSV, TSV, XLSX, PDF or a receipt image")
        }
    }
    suspend fun scannedPdf(context:Context,uri:Uri):List<String> = withContext(Dispatchers.IO) {
        val file=File.createTempFile("statement-",".pdf",context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use {file.writeBytes(it.readLimited(LIMIT))}?:error("Cannot open PDF")
            PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use {pdf->require(pdf.pageCount<=12){"Use at most 12 scanned pages per import"};(0 until pdf.pageCount).map {index->pdf.openPage(index).use {page->val scale=1600f/maxOf(page.width,page.height);val bitmap=Bitmap.createBitmap((page.width*scale).toInt().coerceAtLeast(1),(page.height*scale).toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888);bitmap.eraseColor(android.graphics.Color.WHITE);try {page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);withContext(NonCancellable){ReceiptInput.ocr(bitmap)}}finally{bitmap.recycle()}}}}
        } finally {file.delete()}
    }
    fun delimited(text:String,separator:Char):List<List<String>> {
        // Reuse the quoted-field parser, protecting commas while replacing the delimiter.
        if(separator==',')return Csv.parse(text)
        val out=StringBuilder();var quoted=false;var i=0
        while(i<text.length){val c=text[i];if(c=='"')quoted=!quoted;out.append(if(c==separator&&!quoted)','else if(c==','&&!quoted)'；'else c);i++}
        return Csv.parse(out.toString()).map {it.map {s->s.replace('；',',')}}
    }
    fun xlsx(bytes:ByteArray):List<List<List<String>>> {
        val files=mutableMapOf<String,ByteArray>();var expanded=0
        ZipInputStream(ByteArrayInputStream(bytes)).use {zip->var entry=zip.nextEntry;var count=0;while(entry!=null){require(++count<=300){"Workbook is too complex"};if(!entry.isDirectory){val b=zip.readLimited(LIMIT-expanded);expanded+=b.size;require(expanded<=LIMIT){"Workbook is too large"};if(entry.name=="xl/workbook.xml"&&b.toString(Charsets.UTF_8).contains(Regex("date1904=[\"\'](?:1|true)[\"\']")))error("Convert workbook dates to ISO yyyy-MM-dd before importing");if(entry.name=="xl/sharedStrings.xml" || Regex("xl/worksheets/sheet\\d+\\.xml").matches(entry.name))files[entry.name]=b};entry=zip.nextEntry}}
        fun parser(b:ByteArray)=Xml.newPullParser().apply {setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,false);setInput(ByteArrayInputStream(b),"UTF-8")}
        val shared=mutableListOf<String>();files["xl/sharedStrings.xml"]?.let {b->val xml=parser(b);var cell=StringBuilder();while(xml.eventType!=XmlPullParser.END_DOCUMENT){when {xml.eventType==XmlPullParser.START_TAG&&xml.name=="si"->cell=StringBuilder();xml.eventType==XmlPullParser.START_TAG&&xml.name=="t"->cell.append(xml.nextText());xml.eventType==XmlPullParser.END_TAG&&xml.name=="si"->shared+=cell.toString()};xml.next()}}
        return files.filterKeys {it.startsWith("xl/worksheets/")}.toSortedMap().values.map {b->val xml=parser(b);val rows=mutableListOf<List<String>>();var row=mutableListOf<String>();var column=0;var kind="";var value=StringBuilder();var cells=0;var formula=false
            while(xml.eventType!=XmlPullParser.END_DOCUMENT){when {
                xml.eventType==XmlPullParser.START_TAG&&xml.name=="row"->row=mutableListOf()
                xml.eventType==XmlPullParser.START_TAG&&xml.name=="c"->{require(++cells<=50000){"Use a smaller workbook"};val ref=xml.getAttributeValue(null,"r").orEmpty().takeWhile {it.isLetter()};column=ref.fold(0){a,c->a*26+(c.uppercaseChar()-'A'+1)}-1;kind=xml.getAttributeValue(null,"t").orEmpty();value=StringBuilder();formula=false;require(column in 0..200){"Use a compact table"}}
                xml.eventType==XmlPullParser.START_TAG&&xml.name=="f"->{formula=true;xml.nextText()}
                xml.eventType==XmlPullParser.START_TAG&&xml.name in listOf("v","t")->value.append(xml.nextText())
                xml.eventType==XmlPullParser.END_TAG&&xml.name=="c"->{require(!formula||value.isNotEmpty()){"Formula has no saved value. Recalculate and save the workbook, or export CSV."};while(row.size<=column)row.add("");row[column]=if(kind=="s")shared.getOrElse(value.toString().toIntOrNull()?:-1){""}else value.toString()}
                xml.eventType==XmlPullParser.END_TAG&&xml.name=="row"->if(row.any {it.isNotBlank()})rows+=row.toList()
            };xml.next()};rows}
    }
    fun proposals(table:List<List<String>>,accounts:List<Account>,rules:List<Rule>):List<AiProposal> {
        require(table.size>1){"A header and at least one row are required"};require(table.size<=1001){"Import up to 1,000 rows at a time"}
        val headers=table.first().map {it.trim().lowercase()}
        return table.drop(1).filter {it.any(String::isNotBlank)}.mapIndexed {index,row->
            fun cell(vararg names:String)=names.firstNotNullOfOrNull {name->headers.indexOf(name).takeIf {it>=0}?.let {row.getOrElse(it){""}.trim()}}.orEmpty()
            require(cell("currency").let {it.isBlank()||it.equals("IDR",true)}){"Row ${index+2}: only IDR is supported"}
            require(cell("status").let {it.isBlank()||it in listOf("Unpaid","Pending","Active")}){"Row ${index+2}: paid history needs its matching payment transaction; import those records first"}
            val kind=if("plan_id" in headers || "payments" in headers)"plan"else if("frequency" in headers || "due_date" in headers)"bill"else "transaction"
            val merchant=cell("merchant","title","description","name");val amount=cell("amount","principal");val account=AiSkills.account(cell("account"),accounts)
            val category=Taxonomy.canonical(cell("category").ifBlank {Finance.category(merchant,rules)})
            val rawDate=cell("date","purchase_date","due_date");val date=if(rawDate.matches(Regex("\\d{5}(\\.\\d+)?")))java.time.LocalDate.of(1899,12,30).plusDays(rawDate.toBigDecimal().toLong()).toString()else rawDate;if(date.isNotBlank())java.time.LocalDate.parse(date)
            when(kind){
                "bill"->AiProposal("bill_new",type=cell("frequency").ifBlank {"Monthly"},amount=amount,merchant=merchant,account=account?.id.orEmpty(),category=category,date=date)
                "plan"->AiProposal("transaction",type="Expense",amount=amount,merchant=merchant,account=account?.id.orEmpty(),category=category,date=date,months=cell("payments").toIntOrNull()?:0,rate=cell("monthly_rate_percent").ifBlank {"0"},interestMethod=cell("interest_method").ifBlank {"Monthly flat"},cashbackPercent=cell("cashback_percent").ifBlank {"0"})
                else->AiProposal("transaction",type=cell("type").ifBlank {if(amount.startsWith('-'))"Expense"else "Income"},amount=amount.removePrefix("-").removePrefix("+"),merchant=merchant,account=account?.id.orEmpty(),destination=cell("destination","destination_account"),category=category,date=date,fee=cell("fee").ifBlank {"0"})
            }.copy(externalId=cell("external_id","plan_id","reference_id"))
        }
    }
}

@Composable fun SmartImportScreen(vm:LedgerViewModel) {
    val context=androidx.compose.ui.platform.LocalContext.current;val scope=rememberCoroutineScope()
    var proposals by remember {mutableStateOf<List<AiProposal>>(emptyList())};var reviewing by remember {mutableStateOf<AiProposal?>(null)};var status by remember {mutableStateOf("")};var busy by remember {mutableStateOf(false)};var camera by remember {mutableStateOf(false)};var tables by remember {mutableStateOf<List<List<List<String>>>>(emptyList())}
    var selected by remember(proposals){mutableStateOf<Set<Int>>(emptySet())}
    var mapping by remember {mutableStateOf<List<List<String>>?>(null)};var schedule by remember {mutableStateOf<Pair<String,List<CreditEngine.Part>>?>(null)}
    var guide by remember {mutableStateOf(false)}
    val agentWorking by vm.aiWorking.collectAsState()
    var ownsRequest by remember {mutableStateOf(false)}
    DisposableEffect(vm){onDispose {if(ownsRequest)vm.cancelAiRequest()}}
    fun textProposal(text:String,image:ByteArray?=null){
        if(vm.aiWorking.value)return
        ownsRequest=true
        // Shares the bounded screen-off service with Ask; never an unbounded import worker.
        vm.launchAiRequest {
            busy=true
            try {
                require(vm.prefs.getBoolean("aiImports",true)){"Enable imports in Local AI settings"}
                val batch=if(image!=null&&vm.ai.installed())listOf(AgentOrchestrator.respond(vm,"Import",text,image).copy(requestId=java.util.UUID.nameUUIDFromBytes(image).toString()))
                else if(vm.ai.installed())AiSkills.decodeBatch(vm.ai.infer(AiSkills.instruction+" For document import, return a JSON object with records (at most 8 objects using the schema) and reply. Extract separate transactions/bills/plans, never paid history without its linked payment. Ask if a record is ambiguous.","APP FACTS: ${AiSkills.importContext(vm)}\nDOCUMENT DATA: ${text.take(4000)}",activityLabel=v6Text("Membaca dokumen","Reading document")))
                else {val e=ReceiptParser.parse(text,"",vm.rules.value);listOf(AiProposal("transaction",amount=if(e.amount>0)Money.edit(e.amount)else "",merchant=e.merchant,date=e.date,category=e.category))}
                proposals=batch;status="Review the extracted record"
            }catch(e:CancellationException){throw e}
            catch(e:Exception){status=e.message.orEmpty()}
            finally {busy=false;ownsRequest=false}
        }
    }
    fun image(uri:Uri){scope.launch {busy=true;try {val bytes=if(vm.ai.installed()&&vm.ai.model.multimodal)ReceiptInput.imageBytes(context,uri)else null;val text=if(bytes!=null)"Analyze this receipt image directly; unknown fields remain empty."else ReceiptInput.ocr(context,uri);textProposal(text,bytes)}catch(e:CancellationException){throw e}catch(e:Exception){status=e.message.orEmpty()}finally{TemporaryMedia.deleteCapture(context,uri);busy=false}}}
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){it?.let(::image)}
    var pages by remember {mutableStateOf<List<String>>(emptyList())}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch {busy=true;try {val doc=withContext(Dispatchers.IO){LocalDocuments.read(context,uri)};if(doc.tables.isNotEmpty()){tables=doc.tables;status="Choose a sheet to review"}else if(doc.text.trim().length>30){pages=doc.text.chunked(4000);status="Choose a document section"}else{pages=LocalDocuments.scannedPdf(context,uri);status="Choose a scanned page"}}catch(e:Exception){status=e.message.orEmpty()}finally{busy=false}}}
    PageTitle(R.string.ui_import_603776ed,"Files to reviewed records")
    V6ImportChoices({camera=true},{photo.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},{picker.launch(arrayOf("text/*","application/pdf","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","application/octet-stream"))},{guide=true},enabled=!busy&&!agentWorking)
    if(guide)V6ImportGuide {guide=false}
    if(camera)ReceiptCamera({camera=false}){camera=false;image(it)}
    if(busy||agentWorking)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(agentWorking&&ownsRequest)TextButton({vm.cancelAiRequest()}){Text(UiCopy.key(R.string.ui_stop_4c65829a))}
    if(status.isNotBlank())Caption(status)
    pages.forEachIndexed {index,text->Panel {Text(UiCopy.text("Page / section ${index+1}"));Caption(text.take(180));TextButton({textProposal(text)}){Text(UiCopy.key(R.string.ui_prepare_review_c47a0f34))}}}
    tables.forEachIndexed {i,table->Panel {Text(UiCopy.text("Sheet ${i+1} · ${table.size-1} rows"));Caption(table.firstOrNull()?.joinToString(" · ").orEmpty());TextButton({runCatching {val headers=table.first().map {it.lowercase()};when {"payment_number" in headers->schedule=ScheduleRows.parse(table);"date" !in headers&&"purchase_date" !in headers&&"due_date" !in headers || "amount" !in headers&&"principal" !in headers->mapping=table;else->{proposals=LocalDocuments.proposals(table,vm.accounts.value,vm.rules.value);status="Review each record before saving";tables=emptyList()}}}.onFailure {status=it.message.orEmpty()}}){Text(UiCopy.key(R.string.ui_prepare_reviews_207782c0))};TextButton({mapping=table}){Text(UiCopy.key(R.string.ui_map_columns_d621d44a))}}}
    proposals.take(80).forEachIndexed {index,p->Panel {Text(p.merchant.ifBlank {p.reply.ifBlank {"Record"}});Caption("Row ${index+2} · ${p.date} · ${p.action.replace('_',' ')} · ${p.amount}");Row {if(p.action=="transaction"&&p.months==0&&p.type in listOf("Expense","Income"))Checkbox(index in selected,{yes->selected=if(yes)selected+index else selected-index});TextButton({reviewing=p}){Text(UiCopy.key(R.string.ui_review_11cd067b))};TextButton({proposals=proposals-p}){Text(UiCopy.key(R.string.ui_skip_1769bcb9))}}}}
    if(selected.isNotEmpty())Button(onClick={val chosen=selected.toSet();val drafts=chosen.sorted().map {AiSkills.entry(proposals[it],vm.accounts.value,vm.rules.value)};busy=true;vm.run {try {require(vm.prefs.getBoolean("aiImports",true));vm.db.withTransaction {val dao=vm.db.ledger();val old=dao.currentEntries();val accepted=mutableListOf<Entry>();drafts.forEach {entry->Finance.validate(entry,vm.accounts.value);require(vm.categories.value.any {it.name==entry.category}){"Choose an existing category"};require((old+accepted).none {it.id==entry.id||Finance.duplicate(entry,it)}){"Possible duplicate: ${entry.merchant}. Review or skip that row."};accepted+=entry};accepted.forEach {dao.put(it)}};status="${drafts.size} transactions added";proposals=proposals.filterIndexed {i,_->i !in chosen};selected=emptySet()}finally{busy=false}}},enabled=!busy,modifier=Modifier.fillMaxWidth(),shape=CircleShape){Text(UiCopy.text("Apply ${selected.size} selected transactions"))}
    if(proposals.size>80)Caption("${proposals.size-80} more records will appear as you review")
    reviewing?.let {p->AiActionReview(vm,p){reviewing=null}}
    mapping?.let {table->TableMappingReview(table,vm.accounts.value,{mapped->runCatching {proposals=LocalDocuments.proposals(mapped,vm.accounts.value,vm.rules.value);tables=emptyList()}.onFailure {status=it.message.orEmpty()}},{mapping=null})}
    schedule?.let {(external,parts)->ScheduleImportReview(vm,external,parts){schedule=null}}
}
