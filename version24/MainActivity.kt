package com.example.abonementmanager

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.job.JobParameters
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.ui.text.input.PasswordVisualTransformation
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore
import java.security.MessageDigest
import java.security.DigestOutputStream
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import org.json.*
import java.time.*
import java.util.Calendar
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlin.math.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape

// CoachFlow Web palette, shared across every native screen.
private val CoachGreen = Color(0xFF153D31)
private val CoachDrawer = Color(0xFF11352A)
private val CoachMint = Color(0xFFDDF0E5)
private val CoachLeaf = Color(0xFF267653)
private val CoachInk = Color(0xFF172821)
private val CoachMuted = Color(0xFF69786F)
private val CoachBorder = Color(0xFFDCE4DF)
private val CoachBackground = Color(0xFFF4F7F5)
private val CoachDanger = Color(0xFFA63735)
private val CoachColors = lightColorScheme(
    primary=CoachGreen, onPrimary=Color.White, primaryContainer=CoachMint, onPrimaryContainer=CoachGreen,
    secondary=CoachLeaf, onSecondary=Color.White, secondaryContainer=CoachMint, onSecondaryContainer=CoachGreen,
    tertiary=CoachLeaf, onTertiary=Color.White, tertiaryContainer=Color(0xFFE2F2E7), onTertiaryContainer=CoachGreen,
    background=CoachBackground, onBackground=CoachInk, surface=Color.White, onSurface=CoachInk,
    surfaceVariant=Color(0xFFEEF3F0), onSurfaceVariant=CoachMuted, outline=Color(0xFF84978C), outlineVariant=CoachBorder,
    error=CoachDanger, onError=Color.White, errorContainer=Color(0xFFFCECE9), onErrorContainer=CoachDanger,
    surfaceTint=CoachGreen
)
private val CoachShapes=Shapes(extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(10.dp),medium=RoundedCornerShape(14.dp),large=RoundedCornerShape(17.dp),extraLarge=RoundedCornerShape(20.dp))
@Composable private fun CoachTheme(content:@Composable ()->Unit){
    val base=Typography()
    MaterialTheme(colorScheme=CoachColors,shapes=CoachShapes,typography=base.copy(
        headlineLarge=base.headlineLarge.copy(fontWeight=FontWeight.Bold),
        headlineMedium=base.headlineMedium.copy(fontWeight=FontWeight.Bold),
        headlineSmall=base.headlineSmall.copy(fontWeight=FontWeight.Bold),
        titleLarge=base.titleLarge.copy(fontWeight=FontWeight.SemiBold),
        titleMedium=base.titleMedium.copy(fontWeight=FontWeight.SemiBold)
    ),content=content)
}
@Composable private fun CoachCard(modifier:Modifier=Modifier,colors:CardColors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),content:@Composable ColumnScope.()->Unit){
    Card(modifier=modifier,shape=MaterialTheme.shapes.large,colors=colors,
        border=BorderStroke(1.dp,CoachBorder),elevation=CardDefaults.cardElevation(defaultElevation=1.dp),content=content)
}
@Composable private fun DashboardMetric(label:String,value:String,detail:String,modifier:Modifier=Modifier,warning:Boolean=false,onClick:(()->Unit)?=null){
    CoachCard(modifier.then(if(onClick!=null)Modifier.clickable(onClick=onClick) else Modifier)){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(label,style=MaterialTheme.typography.labelLarge,color=CoachMuted)
            Text(value,style=MaterialTheme.typography.headlineSmall,color=if(warning)CoachDanger else CoachInk)
            Text(detail,style=MaterialTheme.typography.bodySmall,color=CoachMuted)
        }
    }
}
@Composable private fun MembershipProgress(remaining:Int,total:Int){
    val progress=(remaining.toFloat()/total.coerceAtLeast(1)).coerceIn(0f,1f)
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0xFFE7EDE9))){
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(CoachLeaf))
    }
}
private fun today() = LocalDate.now()
private fun date(s:String) = runCatching { LocalDate.parse(s) }.getOrDefault(today())
private fun money(s:String) = s.replace(',','.').toBigDecimalOrNull()?.takeIf { it.signum() >= 0 && it.scale() <= 2 }?.let { runCatching { it.movePointRight(2).longValueExact() }.getOrNull() }
private fun rub(n:Long) = java.math.BigDecimal.valueOf(n,2).toPlainString()+" ₽"
private fun arr(a:JSONArray):List<JSONObject> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
private fun copy(o:JSONObject) = JSONObject(o.toString())
private fun manualPayment(v:JSONObject)=v.optString("manualKind") in setOf("salary","other")
private fun membershipPayment(v:JSONObject)=!manualPayment(v)&&!v.optBoolean("trial")&&!v.optBoolean("individual")&&!v.optBoolean("singlePayment")
private fun hasMembership(x:JSONObject)=if(x.optBoolean("individualOnly"))x.optBoolean("individualMembership") else !x.optBoolean("noMembership")
private fun soloRate(x:JSONObject)=if(x.optBoolean("individualMembership"))x.optLong("soloRate") else x.optLong("price")
private fun rentCost(v:JSONObject)=if(v.optBoolean("individual"))v.optLong("rent").coerceAtLeast(0) else 0L
private fun netIncome(v:JSONObject)=v.optLong("amount")-rentCost(v)
private fun paymentKind(v:JSONObject)=when{v.optString("manualKind")=="salary"->"Зарплата";v.optString("manualKind")=="other"->"Другой доход";v.optBoolean("trial")->"Пробное занятие (архив)";v.optBoolean("singlePayment")->"Разовая оплата";v.optBoolean("coveredMembership")->"Индивидуально по абонементу";v.optBoolean("debtSession")->"Индивидуально в долг";v.optBoolean("individual")->if(v.optBoolean("unpaid"))"Индивидуально (без оплаты)" else "Индивидуально";else->"Абонемент"}
private fun paymentLabel(v:JSONObject)=if(manualPayment(v))v.optString("comment").ifBlank{paymentKind(v)} else v.optString("client")
private fun exactDate(value:String)=runCatching{LocalDate.parse(value)}.getOrNull()
private fun inputMoney(value:String)=if(value.isBlank())0L else money(value)
private fun moneyText(n:Long)=if(n==0L)"" else java.math.BigDecimal.valueOf(n,2).stripTrailingZeros().toPlainString()
private fun trialStatus(x:JSONObject)=when(x.optString("status","planned")){"yes"->"Пришёл";"no"->"Не пришёл";"canceled"->"Отменено";"converted"->"Зачислен";else->"Запланировано"}
private fun telegram(c:Context,t:String){runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(if(t.startsWith("http"))t else "https://t.me/"+t.removePrefix("@"))))}}
private fun dial(c:Context,t:String){runCatching{c.startActivity(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",t,null)))}}
private class DB(val c:Context) {
    companion object {
        private var active:DB?=null
        fun open(c:Context):DB=active ?: reload(c)
        fun reload(c:Context):DB=DB(c.applicationContext).also{active=it}
    }
    var revision by mutableStateOf(0)
        private set
    val p=c.getSharedPreferences("abonement_data",0)
    val clients=arr(JSONArray(p.getString("clients","[]") ?: "[]")).toMutableList()
    val groups=JSONObject(p.getString("groups11","{}") ?: "{}")
    val groupFreezes=arr(JSONArray(p.getString("groupFreezes24","[]")?:"[]")).toMutableList()
    val payments=arr(JSONArray(p.getString("payments11","[]") ?: "[]")).toMutableList()
    val changes=arr(JSONArray(p.getString("scheduleChanges161","[]") ?: "[]")).toMutableList()
    val trials=arr(JSONArray(p.getString("trials17","[]") ?: "[]")).toMutableList()
    val unpaidIndividual=arr(JSONArray(p.getString("unpaidIndividual17","[]") ?: "[]")).toMutableList()
    val competitions=arr(JSONArray(p.getString("competitions18","[]") ?: "[]")).toMutableList()
    val plans=arr(JSONArray(p.getString("plans19","[]") ?: "[]")).toMutableList()
    val templates=arr(JSONArray(p.getString("templates19",null) ?: defaultTemplates().toString())).toMutableList()
    var retentionDays=p.getInt("retentionDays19",14).coerceIn(7,60)
    var retentionMisses=p.getInt("retentionMisses19",2).coerceIn(1,10)
    fun state(x:JSONObject)=x.optString("state","active")
    fun active(x:JSONObject)=state(x)=="active"
    fun setState(x:JSONObject,state:String){
        if(state=="trash")x.put("beforeTrash",this.state(x))
        x.put("state",state).put("stateDate",today().toString())
        if(!active(x))x.put("cursor",maxOf(date(x.optString("cursor")),today()).toString())
        save()
    }
    fun restoreClient(x:JSONObject){
        val next=if(state(x)=="trash"&&x.optString("beforeTrash")=="archive")"archive" else "active"
        x.put("cursor",maxOf(date(x.optString("cursor")),today()).toString())
        setState(x,next)
    }
    fun findPayments(x:JSONObject)=payments.filter{it.optLong("clientId",-1)==x.optLong("id")}
    fun trialPayments(x:JSONObject)=payments.filter{it.optString("trialId")==x.optString("id")&&it.optBoolean("trial")}
    init {
        clients.forEach { x ->
            val g=x.optString("group")
            if(!x.optBoolean("individualOnly")&&g.isNotBlank()&&g!="Все"&&g!="Индивидуальные"&&!groups.has(g))groups.put(g,"1,3,5")
            if(!x.has("start")) {
                x.put("start",today().toString()).put("cursor",today().minusDays(1).toString())
                    .put("history",JSONObject()).put("price",0L).put("package",x.optLong("id"))
                if(x.optString("lastProcessed")==today().toString()) x.put("cursor",today().toString())
            }
            val h=history(x)
            h.keys().forEach{k->
                h.optJSONObject(k)?.let{r->
                    if(!r.has("group"))r.put("group",x.optString("group"))
                    if(!r.has("package") && date(k)>=date(x.optString("start")))r.put("package",x.optLong("package"))
                }
            }
        }
        payments.forEach{v->
            if(!v.has("paymentId"))v.put("paymentId",java.util.UUID.randomUUID().toString())
            if(!v.has("clientId")&&membershipPayment(v)){
                val pkg=v.optLong("package",-1)
                val byPackage=if(pkg>0)clients.filter{x->x.optLong("package")==pkg||x.optLong("id")==pkg||
                    history(x).keys().asSequence().any{k->history(x).optJSONObject(k)?.optLong("package",-2)==pkg}} else emptyList()
                val byName=clients.filter{x->pkg>0&&x.optLong("id") in 1..pkg&&x.optString("name")==v.optString("client")&&
                    (x.optString("group")==v.optString("group")||history(x).keys().asSequence().any{k->history(x).optJSONObject(k)?.optString("group")==v.optString("group")})}
                (byPackage.singleOrNull()?:byName.singleOrNull())?.let{v.put("clientId",it.optLong("id"))}
            }
        }
        reconcilePaymentDates()
    }
    fun save(){ p.edit().putString("clients",JSONArray(clients).toString()).putString("groups11",groups.toString()).putString("groupFreezes24",JSONArray(groupFreezes).toString()).putString("payments11",JSONArray(payments).toString()).putString("scheduleChanges161",JSONArray(changes).toString()).putString("trials17",JSONArray(trials).toString()).putString("unpaidIndividual17",JSONArray(unpaidIndividual).toString()).putString("competitions18",JSONArray(competitions).toString()).putString("plans19",JSONArray(plans).toString()).putString("templates19",JSONArray(templates).toString()).putInt("retentionDays19",retentionDays).putInt("retentionMisses19",retentionMisses).apply();revision++ }
    fun days(g:String)=groups.optString(g,"1,3,5").split(",").mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(1,3,5) }
    fun groupNames()=groups.keys().asSequence().filter{it.isNotBlank()&&it!="Все"&&it!="Индивидуальные"}.sorted().toList()
    fun groupFrozen(g:String)=groupFreezes.any{it.optString("group")==g&&!it.has("to")}
    fun frozenOn(g:String,d:LocalDate)=groupFreezes.any{it.optString("group")==g&&exactDate(it.optString("from"))?.let{a->d>=a}==true&&(!it.has("to")||exactDate(it.optString("to"))?.let{b->d<=b}==true)}
    fun frozen(x:JSONObject)=x.optBoolean("frozen")||(!x.optBoolean("individualOnly")&&groupFrozen(x.optString("group")))
    fun toggleGroupFreeze(g:String){
        sync() // Preserve today's already-accounted session and all individually frozen clients.
        val open=groupFreezes.lastOrNull{it.optString("group")==g&&!it.has("to")}
        if(open==null)groupFreezes.add(JSONObject().put("group",g).put("from",today().plusDays(1).toString()))
        else if(date(open.optString("from"))>today())groupFreezes.remove(open) else open.put("to",today().toString())
        save()
    }
    fun history(x:JSONObject)=x.optJSONObject("history") ?: JSONObject().also { x.put("history",it) }
    fun ruleGroups(r:JSONObject):Set<String>{
        val a=r.optJSONArray("groups") ?: JSONArray()
        return (0 until a.length()).map{a.optString(it)}.toSet()
    }
    fun containsSource(r:JSONObject,d:LocalDate)=d in date(r.optString("from"))..date(r.optString("to"))
    fun target(r:JSONObject):LocalDate?=if(r.optString("kind")=="move") date(r.optString("target")) else null
    fun canceled(g:String,d:LocalDate)=changes.firstOrNull{g in ruleGroups(it)&&containsSource(it,d)&&d.dayOfWeek.value in days(g)}
    fun isTraining(g:String,d:LocalDate):Boolean{
        if(frozenOn(g,d))return false
        if(changes.any{g in ruleGroups(it)&&target(it)==d})return true
        return d.dayOfWeek.value in days(g)&&canceled(g,d)==null
    }
    fun currentRecord(x:JSONObject,r:JSONObject,d:LocalDate)=r.has("package")&&r.optLong("package")==x.optLong("package")&&d>=date(x.optString("start"))
    fun isDebt(r:JSONObject)=r.optBoolean("overdue")&&r.optString("status")=="yes"&&!r.has("settledPackage")&&!r.has("singlePaidId")
    fun debtDates(x:JSONObject)=history(x).keys().asSequence().filter{k->history(x).optJSONObject(k)?.let{isDebt(it)}==true}.mapNotNull{exactDate(it)}.sorted().toList()
    fun overdueCount(x:JSONObject)=debtDates(x).size
    fun debtStart(x:JSONObject)=debtDates(x).firstOrNull()
    fun retroEntries(x:JSONObject,start:LocalDate):List<String>{
        val h=history(x)
        return h.keys().asSequence().filter{k->exactDate(k)?.let{it in start..today()}==true&&h.optJSONObject(k)?.let{r->r.optBoolean("overdue")&&!r.has("settledPackage")&&!r.has("singlePaidId")&&(r.optString("status")=="yes"||!x.optBoolean("individualOnly"))}==true}.sorted().toList()
    }
    fun applyRetroRenewal(x:JSONObject,start:LocalDate,pkg:Long,total:Int):Pair<Int,String>{
        val keys=retroEntries(x,start).take(total)
        val h=history(x)
        keys.forEach{k->
            val row=h.getJSONObject(k)
            if(isDebt(row))row.put("settledPackage",pkg) else row.put("overdue",false).put("status","no")
            row.put("package",pkg).put("charged",true)
            if(x.optBoolean("individualOnly"))unpaidIndividual.filter{it.optBoolean("debtSession")&&it.optLong("clientId")==x.optLong("id")&&it.optString("sessionDate",it.optString("date"))==k}.forEach{it.remove("debtSession");it.put("coveredMembership",true)}
        }
        return (total-keys.size) to keys.lastOrNull().orEmpty()
    }
    fun attendanceLocked(r:JSONObject)=r.has("singlePaidId")||r.optBoolean("manualIndividual")||r.optBoolean("overdue")&&r.has("settledPackage")
    fun present(r:JSONObject,yes:Boolean){if(!attendanceLocked(r))r.put("status",if(yes)"yes" else if(r.optBoolean("overdue"))"unmarked" else "no")}
    fun settleOverdue(x:JSONObject,pkg:Long):Int{
        var count=0
        val h=history(x)
        h.keys().forEach{k->h.optJSONObject(k)?.let{r->if(r.optBoolean("overdue")&&r.optString("status")=="yes"&&!r.has("settledPackage")){r.put("settledPackage",pkg);count++}}}
        return count
    }
    private fun overdueRecord(x:JSONObject,g:String)=JSONObject().put("status","unmarked").put("charged",false).put("overdue",true).put("group",g).put("package",x.optLong("package"))
    private fun record(x:JSONObject,g:String)=JSONObject().put("status","no").put("charged",true).put("group",g).put("package",x.optLong("package"))
    private fun snapshots(r:JSONObject):JSONArray=r.optJSONArray("records")?:JSONArray().also{r.put("records",it)}
    private fun capture(r:JSONObject,x:JSONObject,d:LocalDate,entry:JSONObject){
        val a=snapshots(r)
        if(arr(a).none{it.optLong("client")==x.optLong("id")&&it.optString("date")==d.toString()})
            a.put(JSONObject().put("client",x.optLong("id")).put("package",x.optLong("package")).put("date",d.toString()).put("entry",copy(entry)))
    }
    private fun recalcLast(x:JSONObject){
        val h=history(x)
        val last=h.keys().asSequence().filter{k->h.optJSONObject(k)?.let{currentRecord(x,it,date(k))&&it.optBoolean("charged")}==true}.maxOrNull().orEmpty()
        x.put("lastProcessed",last)
    }
    fun addChange(scope:Set<String>,from:LocalDate,to:LocalDate,destination:LocalDate?):String?{
        if(scope.isEmpty())return "Выберите хотя бы одну группу"
        if(from>to||java.time.temporal.ChronoUnit.DAYS.between(from,to)>366)return "Проверьте период (до 367 дней)"
        if(destination!=null && (from!=to||destination==from||destination<today()))return "Перенос возможен на другую дату: сегодня или позже"
        if(scope.none{g->generateSequence(from){if(it<to)it.plusDays(1)else null}.any{isTraining(g,it)}})return "В выбранный период нет тренировок"
        if(destination!=null && scope.any{!isTraining(it,from)||isTraining(it,destination)})return "Для переноса у каждой группы должно быть занятие в исходную дату и свободный день в новую"
        if(changes.any{r->
            scope.any{it in ruleGroups(r)} &&
            ((from<=date(r.optString("to"))&&to>=date(r.optString("from")))||
             (target(r)?.let{it in from..to||it==destination}==true)||
             (destination?.let{containsSource(r,it)}==true))
        })return "Уже есть изменение расписания на одну из этих дат. Сначала отмените его"
        if(destination!=null && clients.any{x->history(x).optJSONObject(destination.toString())?.let{it.optString("group",x.optString("group")) in scope}==true})
            return "На новую дату уже есть история посещений. Выберите другой день"
        val affected=mutableListOf<Triple<JSONObject,String,JSONObject>>()
        clients.forEach{x->
            val h=history(x)
            h.keys().forEach{k->
                val d=date(k);val e=h.getJSONObject(k)
                if(d in from..to && e.optString("group",x.optString("group")) in scope){
                    if(e.has("singlePaidId")||e.has("settledPackage"))return "На выбранную дату есть оплаченный долг или разовая оплата. Изменение небезопасно"
                    if(!currentRecord(x,e,d))return "На выбранную дату есть запись предыдущего абонемента. Изменение небезопасно"
                    affected.add(Triple(x,k,e))
                }
            }
        }
        val r=JSONObject().put("id",java.util.UUID.randomUUID().toString()).put("kind",if(destination==null)"cancel" else "move")
            .put("groups",JSONArray(scope.toList().sorted())).put("from",from.toString()).put("to",to.toString()).put("records",JSONArray())
        if(destination!=null)r.put("target",destination.toString())
        affected.forEach{(x,k,e)->
            capture(r,x,date(k),e)
            history(x).remove(k)
            if(e.optBoolean("charged"))x.put("remaining",x.optInt("remaining")+1)
        }
        changes.add(r)
        affected.map{it.first}.distinct().forEach{recalcLast(it)}
        if(destination!=null && destination==today()){
            clients.filter{x->active(x)&&x.optString("group") in scope && !frozen(x) && !x.optBoolean("individualOnly") &&
                date(x.optString("start"))<=destination && !history(x).has(destination.toString())}.forEach{x->
                if(x.optInt("remaining")>0){
                    history(x).put(destination.toString(),record(x,x.optString("group")))
                    x.put("remaining",x.optInt("remaining")-1).put("lastProcessed",destination.toString())
                }else history(x).put(destination.toString(),overdueRecord(x,x.optString("group")))
            }
        }
        save()
        return null
    }
    fun undoChange(r:JSONObject):String?{
        val dest=target(r)
        val saved=arr(snapshots(r))
        val moved=mutableMapOf<Long,JSONObject>()
        val deltas=mutableMapOf<Long,Int>()
        val clientsById=clients.associateBy{it.optLong("id")}
        if(dest!=null){
            clients.forEach{x->
                val e=history(x).optJSONObject(dest.toString())
                if(e!=null&&e.optString("group",x.optString("group")) in ruleGroups(r)){
                    if(!currentRecord(x,e,dest))return "После переноса абонемент продлён. Отмена небезопасна"
                    moved[x.optLong("id")]=e
                    if(e.optBoolean("charged"))deltas[x.optLong("id")]=1
                }
            }
        }
        saved.forEach{v->
            val id=v.optLong("client");val x=clientsById[id]?:return@forEach
            val d=date(v.optString("date"));val entry=v.getJSONObject("entry")
            if(v.optLong("package")!=x.optLong("package")||!currentRecord(x,entry,d)||history(x).has(d.toString()))
                return "Абонемент изменился или на эту дату уже есть запись. Отмена небезопасна"
            if(entry.optBoolean("charged"))deltas[id]=(deltas[id]?:0)-1
        }
        if(deltas.any{(id,n)->(clientsById[id]?.optInt("remaining")?:0)+n<0})
            return "Для восстановления списаний не хватает занятий в текущем абонементе"
        moved.forEach{(id,_)->clientsById[id]?.let{history(it).remove(dest.toString())}}
        saved.forEach{v->clientsById[v.optLong("client")]?.let{x->history(x).put(v.optString("date"),copy(v.getJSONObject("entry")))}}
        deltas.forEach{(id,n)->clientsById[id]?.let{x->x.put("remaining",x.optInt("remaining")+n)}}
        changes.remove(r)
        (saved.map{it.optLong("client")}+moved.keys).distinct().forEach{id->clientsById[id]?.let{recalcLast(it)}}
        save()
        return null
    }
    fun changeLabel(r:JSONObject):String{
        val from=r.optString("from");val to=r.optString("to")
        val dates=if(from==to)from else "$from — $to"
        return if(r.optString("kind")=="move")"Перенос: $dates → "+r.optString("target") else "Отмена: $dates"
    }
    fun end(x:JSONObject):LocalDate? {
        if(!active(x) || x.optBoolean("individualOnly") || frozen(x) || x.optInt("remaining")<=0) return null
        var d=maxOf(date(x.optString("start")),date(x.optString("cursor")).plusDays(1))
        var n=x.optInt("remaining")
        while(n>0){ if(isTraining(x.optString("group"),d)) n--; if(n>0)d=d.plusDays(1) }
        return d
    }
    private var firstSync=true
    fun sync(){
        val initial=firstSync
        var dirty=firstSync;firstSync=false
        val now=today()
        clients.forEach { x ->
            if(!active(x)){
                val cursor=maxOf(date(x.optString("cursor")),now).toString()
                if(x.optString("cursor")!=cursor){x.put("cursor",cursor);dirty=true}
                return@forEach
            }
            var d=maxOf(date(x.optString("start")),date(x.optString("cursor")).plusDays(1))
            while(!d.isAfter(now)){
                dirty=true
                if(!x.optBoolean("individualOnly") && !x.optBoolean("frozen") && !frozenOn(x.optString("group"),d)){
                    val g=x.optString("group")
                    val h=history(x)
                    val skipped=canceled(g,d)
                    if(skipped!=null && !h.has(d.toString())){
                        val movedEarlier=target(skipped)?.takeIf{it<d}?.let{m->
                            h.optJSONObject(m.toString())?.let{currentRecord(x,it,m)&&it.optBoolean("charged")&&it.optString("group")==g}
                        }==true
                        if(x.optInt("remaining")>0||movedEarlier)capture(skipped,x,d,record(x,g))
                    }else if(isTraining(g,d)&&!h.has(d.toString())){
                        if(x.optInt("remaining")>0){
                            h.put(d.toString(),record(x,g))
                            x.put("remaining",x.optInt("remaining")-1).put("lastProcessed",d.toString())
                        }else h.put(d.toString(),overdueRecord(x,g))
                    }
                }
                x.put("cursor",d.toString()); d=d.plusDays(1)
            }
        }
        if(initial&&!p.getBoolean("overdue21Migrated",false)){
            clients.filter{x->active(x)&&!x.optBoolean("individualOnly")&&!frozen(x)&&x.optInt("remaining")<=0&&date(x.optString("start"))<=now&&isTraining(x.optString("group"),now)&&!history(x).has(now.toString())}.forEach{x->history(x).put(now.toString(),overdueRecord(x,x.optString("group")))}
            p.edit().putBoolean("overdue21Migrated",true).apply();dirty=true
        }
        if(dirty)save()
    }
    fun financialEntries()=payments+unpaidIndividual.filter{rentCost(it)>0}
    fun reconcilePaymentDates():Int{
        var changed=0
        val current=clients.filter{hasMembership(it)&&it.optLong("package",-1)>0}.groupBy{it.optLong("package")}
        payments.filter{membershipPayment(it)}.forEach{v->
            val stored=exactDate(v.optString("subscriptionStart"))
            val candidates=current[v.optLong("package",-1)].orEmpty().filter{x->!v.has("clientId")||v.optLong("clientId")==x.optLong("id")}
            val start=stored?:candidates.singleOrNull()?.let{exactDate(it.optString("start"))}
            if(start!=null){
                val newDate=start.toString()
                if(v.optString("date")!=newDate){
                    if(!v.has("previousFinanceDate"))v.put("previousFinanceDate",v.optString("date"))
                    v.put("date",newDate);changed++
                }
                v.put("subscriptionStart",newDate);v.remove("dateUnverified")
            }else v.put("dateUnverified",true)
        }
        return changed
    }
    fun paid(x:JSONObject)=payments.filter { membershipPayment(it)&&it.optLong("package")==x.optLong("package") }.sumOf { it.optLong("amount") }
    fun debt(x:JSONObject)=(x.optLong("price")-paid(x)).coerceAtLeast(0)
    fun pay(x:JSONObject,n:Long,d:LocalDate){ val start=exactDate(x.optString("start"))?:d;payments.add(JSONObject().put("paymentId",java.util.UUID.randomUUID().toString()).put("package",x.optLong("package")).put("clientId",x.optLong("id")).put("client",x.optString("name")).put("group",x.optString("group")).put("date",start.toString()).put("subscriptionStart",start.toString()).put("paymentDate",d.toString()).put("amount",n).put("individualMembership",x.optBoolean("individualOnly"))); save() }
    fun sessionExists(x:JSONObject,d:LocalDate)=history(x).has(d.toString())||(payments+unpaidIndividual).any{it.optBoolean("individual")&&it.optLong("clientId",-1)==x.optLong("id")&&it.optString("sessionDate",it.optString("date"))==d.toString()}
    fun singleAllowed(x:JSONObject,d:LocalDate):Boolean{
        if(!active(x)||d>today())return false
        val h=history(x).optJSONObject(d.toString())
        if(h!=null)return h.optBoolean("overdue")&&!h.has("settledPackage")&&!h.has("singlePaidId")&&!h.optBoolean("charged")
        if(x.optBoolean("individualOnly"))return !sessionExists(x,d)
        return d>=date(x.optString("start"))&&isTraining(x.optString("group"),d)&&!x.optBoolean("frozen")&&(!hasMembership(x)||x.optInt("remaining")<=0)
    }
    fun singleSession(x:JSONObject,d:LocalDate,amount:Long,rent:Long):Boolean{
        if(amount<=0||!singleAllowed(x,d))return false
        val solo=x.optBoolean("individualOnly")
        val h=history(x);val rec=h.optJSONObject(d.toString())?:overdueRecord(x,x.optString("group"))
        val oldRent=if(solo)unpaidIndividual.filter{it.optBoolean("debtSession")&&it.optLong("clientId")==x.optLong("id")&&it.optString("sessionDate",it.optString("date"))==d.toString()} else emptyList()
        val id=java.util.UUID.randomUUID().toString()
        val actualRent=if(oldRent.isNotEmpty())oldRent.sumOf{rentCost(it)} else if(solo)rent else 0L
        unpaidIndividual.removeAll(oldRent.toSet())
        rec.put("status","yes").put("singlePaidId",id);if(solo)rec.put("manualIndividual",true)
        h.put(d.toString(),rec)
        payments.add(JSONObject().put("paymentId",id).put("package",-1L).put("singlePayment",true).put("individual",solo).put("client",x.optString("name")).put("clientId",x.optLong("id")).put("group",x.optString("group")).put("date",d.toString()).put("sessionDate",d.toString()).put("amount",amount).put("rent",actualRent))
        save();return true
    }
    fun individualSession(x:JSONObject,d:LocalDate,rent:Long,covered:Boolean):Boolean{
        if(!active(x)||!x.optBoolean("individualOnly")||d>today()||x.optBoolean("frozen")||sessionExists(x,d))return false
        val canCharge=hasMembership(x)&&x.optInt("remaining")>0&&d>=date(x.optString("start"))
        if(covered!=canCharge)return false
        val row=if(covered)record(x,x.optString("group")) else overdueRecord(x,x.optString("group"))
        row.put("status","yes").put("manualIndividual",true)
        history(x).put(d.toString(),row)
        if(covered)x.put("remaining",x.optInt("remaining")-1).put("lastProcessed",maxOf(exactDate(x.optString("lastProcessed"))?:d,d).toString())
        unpaidIndividual.add(JSONObject().put("paymentId",java.util.UUID.randomUUID().toString()).put("package",x.optLong("package")).put("client",x.optString("name")).put("clientId",x.optLong("id")).put("group",x.optString("group")).put("date",d.toString()).put("sessionDate",d.toString()).put("amount",0L).put("rent",rent).put("individual",true).put("unpaid",true).put(if(covered)"coveredMembership" else "debtSession",true))
        save();return true
    }
    fun removePayment(v:JSONObject,keepIndividual:Boolean){
        if(v.optBoolean("singlePayment")){
            val x=clients.firstOrNull{it.optLong("id")==v.optLong("clientId")}
            val k=v.optString("sessionDate",v.optString("date"));val row=x?.let{history(it).optJSONObject(k)}
            if(row?.optString("singlePaidId")==v.optString("paymentId")){row?.remove("singlePaidId");row?.put("overdue",true)}
            if(v.optBoolean("individual"))unpaidIndividual.add(copy(v).apply{remove("singlePayment");put("paymentId",java.util.UUID.randomUUID().toString());put("amount",0L);put("unpaid",true);put("debtSession",true)})
            payments.remove(v);save();return
        }
        if(v.optBoolean("individual")&&!v.optBoolean("unpaid")&&keepIndividual&&unpaidIndividual.none{it.optString("paymentId")==v.optString("paymentId")})
            unpaidIndividual.add(copy(v).put("amount",0L).put("unpaid",true))
        if(v.optBoolean("unpaid"))unpaidIndividual.removeAll{it.optString("paymentId")==v.optString("paymentId")}
        else payments.removeAll{it.optString("paymentId")==v.optString("paymentId")};save()
    }
    fun payTrial(x:JSONObject,d:LocalDate){
        if(trialPayments(x).isNotEmpty()||x.optLong("fee")<=0)return
        val v=JSONObject().put("paymentId",java.util.UUID.randomUUID().toString()).put("package",-1L).put("trial",true).put("trialId",x.optString("id")).put("client",x.optString("name")).put("group",x.optString("group")).put("date",d.toString()).put("amount",x.optLong("fee"))
        if(x.has("clientId"))v.put("clientId",x.optLong("clientId"))
        payments.add(v);save()
    }
}
class MainActivity:ComponentActivity(){
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)checkDailyNotices(this)}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("abonements","Абонементы",NotificationManager.IMPORTANCE_DEFAULT))
        scheduleDaily(this)
        CoachFlowBackups.ensureScheduled(this)
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { CoachTheme { Screen() } }
    }
    override fun onResume(){
        super.onResume()
        // Catch up if Android delayed the alarm or notification permission was just enabled.
        checkDailyNotices(this)
        scheduleDaily(this)
    }
}
@Composable private fun DateButton(label:String,d:LocalDate,change:(LocalDate)->Unit){
    val c=LocalContext.current
    OutlinedButton(onClick={ DatePickerDialog(c,{_,y,m,day->change(LocalDate.of(y,m+1,day))},d.year,d.monthValue-1,d.dayOfMonth).show() }){Text(label+": "+d.toString())}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Screen(){
    val c=LocalContext.current
    var db by remember { mutableStateOf(DB.open(c).also{it.sync()}) }
    fun refresh(){db.save()}
    var tab by remember { mutableStateOf(7) }
    val drawer=rememberDrawerState(DrawerValue.Closed)
    val scope=rememberCoroutineScope()
    val menu=listOf("Клиенты","Календарь","Статистика","Финансы","Абонементы","Индивидуальные","Настройки","Сегодня","Пробные занятия","Архив","Корзина","Спортсмены","Соревнования","Планировщик","Удержание","Шаблоны Telegram","Аналитика","Группы")
    var group by remember { mutableStateOf("Все") }
    var subscriptionTab by remember { mutableStateOf(0) }
    var clientStats by remember { mutableStateOf<Long?>(null) }
    var sessionClient by remember { mutableStateOf<JSONObject?>(null) }
    var freezeGroup by remember { mutableStateOf<String?>(null) }
    var day by remember { mutableStateOf(today()) }
    var from by remember { mutableStateOf(today().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(today()) }
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    var payment by remember { mutableStateOf<JSONObject?>(null) }
    var individual by remember { mutableStateOf(false) }
    var schedule by remember { mutableStateOf<String?>(null) }
    var deletingGroup by remember { mutableStateOf<String?>(null) }
    var renew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    var archiving by remember { mutableStateOf<JSONObject?>(null) }
    var permanentDelete by remember { mutableStateOf<JSONObject?>(null) }
    var restoring by remember { mutableStateOf<JSONObject?>(null) }
    var paymentDelete by remember { mutableStateOf<JSONObject?>(null) }
    var paymentEdit by remember { mutableStateOf<JSONObject?>(null) }
    var incomeOpen by remember { mutableStateOf(false) }
    var historyClient by remember { mutableStateOf<Long?>(null) }
    var fullPayment by remember { mutableStateOf<JSONObject?>(null) }
    var transfer by remember { mutableStateOf<JSONObject?>(null) }
    var trialEdit by remember { mutableStateOf<JSONObject?>(null) }
    var trialRemove by remember { mutableStateOf<JSONObject?>(null) }
    var trialPay by remember { mutableStateOf<JSONObject?>(null) }
    var converting by remember { mutableStateOf<String?>(null) }
    var financeMessage by remember { mutableStateOf("") }
    var trialFilter by remember { mutableStateOf("all") }
    var athleteId by remember { mutableStateOf<Long?>(null) }
    var plannerDate by remember { mutableStateOf(today()) }
    var messageOpen by remember { mutableStateOf(false) }
    var messageClientId by remember { mutableStateOf<Long?>(null) }
    var messageTemplateId by remember { mutableStateOf<String?>(null) }
    var injuryId by remember { mutableStateOf<Long?>(null) }
    var photoTarget by remember { mutableStateOf<Long?>(null) }
    var removePhotoId by remember { mutableStateOf<Long?>(null) }
    var photoMessage by remember { mutableStateOf("") }
    var backupBusy by remember { mutableStateOf(false) }
    val photoPicker=androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        val id=photoTarget;photoTarget=null
        if(uri!=null&&id!=null)scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{importPhoto(c,uri)}}
            result.onSuccess{k->
                val x=db.clients.firstOrNull{it.optLong("id")==id}
                if(x!=null){
                    val old=x.optString("photo")
                    x.put("photo",k);db.save()
                    val ok=db.p.edit().putString("clients",JSONArray(db.clients).toString()).commit()
                    if(ok)photoFile(c,old)?.delete()
                    photoMessage=if(ok)"Фото сохранено" else "Ошибка записи фото"
                }else photoFile(c,k)?.delete()
            }.onFailure{photoMessage="Не удалось загрузить фото"}
        }
    }
    var attendanceClient by remember { mutableStateOf<JSONObject?>(null) }
    var noticeHour by remember { mutableStateOf(db.p.getInt("noticeHour",9)) }
    var noticeMinute by remember { mutableStateOf(db.p.getInt("noticeMinute",0)) }
    var noticeStatusText by remember { mutableStateOf(notificationStatus(c)) }
    LaunchedEffect(tab){if(tab==6)while(true){noticeStatusText=notificationStatus(c);delay(2000)}}
    var message by remember { mutableStateOf("") }
    var backupMode by remember { mutableStateOf("") }
    var backupPassword by remember { mutableStateOf("") }
    var backupConfirm by remember { mutableStateOf("") }
    var exportPassword by remember { mutableStateOf<CharArray?>(null) }
    var restoreData by remember { mutableStateOf<JSONObject?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var folderUri by remember { mutableStateOf<Uri?>(null) }
    var autoEnabled by remember { mutableStateOf(CoachFlowBackups.enabled(c)) }
    var autoStatus by remember { mutableStateOf(CoachFlowBackups.status(c)) }
    LaunchedEffect(tab){if(tab==6)while(true){autoEnabled=CoachFlowBackups.enabled(c);autoStatus=CoachFlowBackups.status(c);delay(2000)}}
    val export=androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val pass=exportPassword;exportPassword=null
        if(uri!=null&&pass!=null&&!backupBusy){
            backupBusy=true;db.save()
            scope.launch{
                try {message=withContext(Dispatchers.IO){runCatching{CoachFlowBackups.write(c,uri,pass);"Защищённая копия сохранена"}.getOrElse{"Не удалось сохранить копию. Проверьте место и доступ к файлу (лимит 24 МБ)."}}}
                finally{pass.fill('\u0000');backupBusy=false}
            }
        }else pass?.fill('\u0000')
    }
    val folderPicker=androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null){folderUri=uri;backupPassword="";backupConfirm="";backupMode="setup"}
    }
    val restore=androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!backupBusy){backupBusy=true;scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{
                c.contentResolver.openInputStream(uri)!!.use{input->
                    val head=ByteArray(4);val n=java.io.DataInputStream(input).let{stream->try{stream.readFully(head);4}catch(e:java.io.EOFException){0}}
                    n==4&&CoachFlowBackupCipher.encrypted(head)
                }
            }}
            backupBusy=false
            result.onSuccess{encrypted->
                if(encrypted){restoreUri=uri;backupPassword="";backupConfirm="";backupMode="restore"}
                else{backupBusy=true;scope.launch{
                    val parsed=withContext(Dispatchers.IO){runCatching{CoachFlowBackups.read(c,uri,null)}}
                    parsed.onSuccess{restoreData=it}.onFailure{message="Неверный файл копии или превышен лимит 24 МБ"}
                    backupBusy=false
                }}
            }.onFailure{message="Не удалось открыть файл копии"}
        }}
    }
    var search by remember { mutableStateOf("") }
    var roll by remember { mutableStateOf(false) }
    var changeDialog by remember { mutableStateOf(false) }
    var undoRule by remember { mutableStateOf<JSONObject?>(null) }
    var scheduleMessage by remember { mutableStateOf("") }
    val shown=remember(db,db.revision,group){db.clients.filter { db.active(it)&&(group=="Все" || it.optString("group")==group) }}
    var syncDay by remember { mutableStateOf(today()) }
    LaunchedEffect(Unit){
        while(true){
            kotlinx.coroutines.delay(30_000)
            if(syncDay!=today()){db.sync();syncDay=today()}
        }
    }
    val gs=remember(db,db.revision){(db.clients.map{it.optString("group")}+db.groups.keys().asSequence().toList()+db.payments.map{it.optString("group")}+
        db.clients.flatMap{x->db.history(x).keys().asSequence().map{k->db.history(x).optJSONObject(k)?.optString("group").orEmpty()}.toList()}).filter{it.isNotBlank()}.distinct().sorted()}
    val trainingGroups=remember(db,db.revision){db.groupNames()}
    val navigationIcons=mapOf(7 to "⌂",0 to "♙",17 to "▦",1 to "▤",4 to "◷",3 to "₽",2 to "▥",5 to "◇",11 to "★",12 to "⚑",13 to "☷",9 to "▣",10 to "×",6 to "⚙")
    fun navigate(i:Int){scope.launch{drawer.close();db.sync();tab=i;group="Все";athleteId=null;if(i==13)plannerDate=today()}}
    ModalNavigationDrawer(drawerState=drawer,drawerContent={ModalDrawerSheet(drawerContainerColor=CoachDrawer,drawerContentColor=Color.White,drawerShape=RoundedCornerShape(topEnd=20.dp,bottomEnd=20.dp)){
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=12.dp)){
            Row(Modifier.padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(CoachGreen),contentAlignment=Alignment.Center){Text("✓",color=Color(0xFF5CE4A0),style=MaterialTheme.typography.headlineMedium)}
                Column{Text("CoachFlow",color=Color.White,style=MaterialTheme.typography.titleLarge);Text("Android · 2.4",color=Color(0xFFA6C5B5),style=MaterialTheme.typography.labelMedium)}
            }
            listOf(7,0,17,1,4,3,2,5,11,12,13,9,10,6).forEach{i->NavigationDrawerItem(icon={Text(navigationIcons[i].orEmpty(),style=MaterialTheme.typography.titleLarge)},label={Text(menu[i])},selected=tab==i,onClick={navigate(i)},shape=RoundedCornerShape(12.dp),colors=NavigationDrawerItemDefaults.colors(selectedContainerColor=Color(0xFF2B5747),unselectedContainerColor=Color.Transparent,selectedTextColor=Color.White,unselectedTextColor=Color(0xFFC7D9D0),selectedIconColor=Color.White,unselectedIconColor=Color(0xFFC7D9D0)),modifier=Modifier.padding(horizontal=12.dp,vertical=2.dp))}
            Text("Данные на этом устройстве",color=Color(0xFFA6C5B5),style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(20.dp))
        }
    }}){
    Scaffold(containerColor=CoachBackground,topBar={TopAppBar(title={Text(menu[tab],style=MaterialTheme.typography.titleLarge)},navigationIcon={IconButton(onClick={scope.launch{drawer.open()}}){Text("☰",style=MaterialTheme.typography.headlineSmall)}},colors=TopAppBarDefaults.topAppBarColors(containerColor=CoachBackground,titleContentColor=CoachInk,navigationIconContentColor=CoachGreen))}){pad->
        if(tab==0 || tab==5){
        LazyColumn(Modifier.fillMaxSize().padding(pad),contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item { Row(Modifier.horizontalScroll(rememberScrollState())){(listOf("Все")+(if(tab==5)listOf("Индивидуальные") else trainingGroups+listOf("Индивидуальные"))).forEach{g->FilterChip(selected=group==g,onClick={group=g},label={Text(g)})}} }
        item { OutlinedTextField(search,{search=it},label={Text("Поиск ученика")},modifier=Modifier.fillMaxWidth(),singleLine=true); if(tab==0) OutlinedButton(onClick={day=today();roll=true}){Text("Быстрая перекличка")} }
        if(photoMessage.isNotBlank())item{Text(photoMessage,color=MaterialTheme.colorScheme.primary)}
        item { Button(onClick={renew=false;converting=null;edit=JSONObject().put("individualOnly",tab==5).put("group",if(group in trainingGroups)group else "")}){Text("+ Клиент")};if(tab==0)OutlinedButton(onClick={tab=17;group="Все"}){Text("Группы")} }
        items(shown.filter{(tab!=5 || it.optBoolean("individualOnly")) && it.optString("name").contains(search,true)},key={it.optLong("id")}){x->
CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        StudentPhoto(c,x.optString("photo"))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)){
                            Text(x.optString("name"),style=MaterialTheme.typography.titleLarge)
                            if(x.optBoolean("competitor"))Text("Выступающий спортсмен",style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                        }
                        val attendance=db.history(x).optJSONObject(today().toString())
                        if(!x.optBoolean("individualOnly") && db.canceled(x.optString("group"),today())==null&&(attendance!=null||!db.frozen(x))){
                            val present=attendance?.optString("status")=="yes"
                            OutlinedButton(enabled=attendance==null||!db.attendanceLocked(attendance),onClick={if(attendance!=null){db.present(attendance,!present);refresh()}else attendanceClient=x},shape=CircleShape,modifier=Modifier.size(44.dp),contentPadding=PaddingValues(0.dp),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(present) androidx.compose.ui.graphics.Color(0xFF26895B) else androidx.compose.ui.graphics.Color.Transparent,contentColor=if(present) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant)){Text("✓",style=MaterialTheme.typography.titleLarge)}
                        }
                        }
                        if(x.optBoolean("individualOnly")) Text("Индивидуальные • "+rub(soloRate(x))+" / разовое занятие") else Text(x.optString("group")+" • "+db.days(x.optString("group")).sorted().joinToString(" / "){listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")[it-1]})
                        if(hasMembership(x)) {
                        Text("Начало: "+x.optString("start"))
                        Text("Окончание: "+(db.end(x)?.toString() ?: if(db.frozen(x)) "Заморожен" else if(x.optInt("remaining")>0&&x.optBoolean("individualOnly"))"По факту занятий" else x.optString("lastProcessed").ifBlank{"Завершён"}))
                        Text("Осталось: "+x.optInt("remaining")+" / "+x.optInt("total"),style=MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        MembershipProgress(x.optInt("remaining"),x.optInt("total"))
                        Spacer(Modifier.height(6.dp))
                        }else Text("Разовые занятия",color=CoachMuted)
                        if(db.frozen(x))Text(if(x.optBoolean("frozen"))"Заморожен" else "Группа заморожена",color=CoachMuted)
                        val owed=db.overdueCount(x)
                        if(owed>0)Text("Задолженность: $owed занят.",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.titleMedium)
                        if(x.optString("notes").isNotBlank()) Text("Заметки: "+x.optString("notes"))
                        if(x.optString("parentName").isNotBlank()||x.optString("parentPhone").isNotBlank()||x.optString("parentTelegram").isNotBlank()){
                            Text("Родитель: "+x.optString("parentName"))
                            if(x.optString("parentPhone").isNotBlank())TextButton(onClick={dial(c,x.optString("parentPhone"))}){Text(x.optString("parentPhone"))}
                            if(x.optString("parentTelegram").isNotBlank())TextButton(onClick={telegram(c,x.optString("parentTelegram"))}){Text("Telegram родителя")}
                        }
                        val restrictions=entries(x,"injuries").count{!it.optBoolean("closed")}
                        if(restrictions>0)Text("Открытые записи о травмах: "+restrictions,color=MaterialTheme.colorScheme.error)
                        if(hasMembership(x))Text("Стоимость абонемента: "+rub(x.optLong("price")))
                        if(hasMembership(x)&&x.optLong("price")>0&&db.paid(x)==0L)Text("Поступление по абонементу отсутствует",color=MaterialTheme.colorScheme.error)
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            TextButton(onClick={renew=false;edit=x}){Text("Изменить")}
                            if(x.optBoolean("individualOnly"))TextButton(onClick={sessionClient=x}){Text("Провести занятие")}
                            else TextButton(onClick={individual=true;payment=x}){Text("Индивидуально")}
                            TextButton(onClick={renew=true;edit=x}){Text(if(hasMembership(x))"Продлить" else "Абонемент")}
                            if(!x.optBoolean("individualOnly"))TextButton(onClick={sessionClient=x}){Text("Разовая оплата")}
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            TextButton(onClick={photoTarget=x.optLong("id");photoMessage="";photoPicker.launch("image/*")}){Text(if(x.optString("photo").isBlank())"+ Фото" else "Сменить фото")}
                            if(x.optString("photo").isNotBlank())TextButton(onClick={removePhotoId=x.optLong("id")}){Text("Убрать фото")}
                            TextButton(onClick={injuryId=x.optLong("id")}){Text("Травмы")}
                            if(x.optBoolean("competitor"))TextButton(onClick={athleteId=x.optLong("id");tab=11}){Text("Дневник")}
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            if(x.optString("telegram").isNotBlank())TextButton(onClick={telegram(c,x.optString("telegram"))}){Text("Написать")}
                            TextButton(onClick={historyClient=x.optLong("id")}){Text("История оплат")}
                            if(!x.optBoolean("individualOnly"))TextButton(onClick={transfer=x}){Text("Перевести")}
                            TextButton(onClick={archiving=x}){Text("В архив")}
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            if(hasMembership(x)) TextButton(onClick={db.sync();x.put("frozen",!x.optBoolean("frozen"));refresh();notifyScheduleChanges(c,db,setOf(x.optString("group")))}){Text(if(x.optBoolean("frozen"))"Разморозить" else "Заморозить")}

                        }
                    }}
        }
        }
        }else if(tab==4){
            SubscriptionScreen(db,shown,trainingGroups+listOf("Индивидуальные"),group,subscriptionTab,onGroup={group=it},onTab={subscriptionTab=it},onRenew={x->renew=true;edit=x},onEdit={x->renew=false;edit=x},onSingle={sessionClient=it},modifier=Modifier.fillMaxSize().padding(pad))
        }else Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(tab!=17)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                (listOf("Все")+gs).forEach { g->FilterChip(selected=group==g,onClick={group=g},label={Text(g)}) }
            }
            if(tab==7){
                Text(today().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM",java.util.Locale("ru"))),style=MaterialTheme.typography.bodyMedium,color=CoachMuted)
                val expired=shown.count{membershipExpired(it)}
                val soon=shown.count{membershipSoon(db,it)}
                val income=db.financialEntries().filter{date(it.optString("date")) in today().withDayOfMonth(1)..today()}.sumOf{netIncome(it)}
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    DashboardMetric("Ученики",shown.size.toString(),"Активные анкеты",Modifier.weight(1f).fillMaxHeight(),onClick={tab=0})
                    DashboardMetric("Скоро закончатся",soon.toString(),"Осталось 1 занятие",Modifier.weight(1f).fillMaxHeight(),onClick={if(group !in trainingGroups&&group!="Индивидуальные")group="Все";subscriptionTab=1;tab=4})
                }
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    DashboardMetric("Закончились",expired.toString(),"Нет занятий",Modifier.weight(1f).fillMaxHeight(),warning=expired>0,onClick={if(group !in trainingGroups&&group!="Индивидуальные")group="Все";subscriptionTab=0;tab=4})
                    DashboardMetric("Доход за месяц",rub(income),"За вычетом аренды",Modifier.weight(1f).fillMaxHeight(),onClick={tab=3})
                }
                CoachCard(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("Тренировки сегодня",style=MaterialTheme.typography.titleLarge)
                        val todayGroups=trainingGroups.filter{(group=="Все"||group==it)&&db.isTraining(it,today())}
                        if(todayGroups.isEmpty())Text("Сегодня нет групповых тренировок.",color=CoachMuted) else todayGroups.forEach{Text(it)}
                        Button(onClick={day=today();roll=true},modifier=Modifier.fillMaxWidth()){Text("Быстрая перекличка")}
                        OutlinedButton(onClick={day=today();tab=1},modifier=Modifier.fillMaxWidth()){Text("Календарь")}
                    }
                }
                val upcomingEvents=db.competitions.filter{it.optString("status","planned")=="planned"&&date(it.optString("date")) in today()..today().plusDays(30)}.sortedBy{it.optString("date")}
                Text("Соревнования в ближайшие 30 дней: "+upcomingEvents.size)
                upcomingEvents.take(3).forEach{Text(it.optString("date")+" • "+it.optString("title"))}
                OutlinedButton(onClick={tab=12}){Text("Соревнования")}
                val todaysPlans=db.plans.filter{planDate(db,it)==today()&&!planCanceled(db,it)&&(group=="Все"||it.optString("group")==group)}
                Text("Планы тренировок сегодня: "+todaysPlans.size)
                todaysPlans.take(4).forEach{Text(it.optString("title")+" • "+planAudience(it))}
                OutlinedButton(onClick={plannerDate=today();tab=13}){Text("Планировщик")}
                val debtors=shown.filter{db.overdueCount(it)>0}
                if(debtors.isNotEmpty()){
                    Text("Задолженности по занятиям: "+debtors.sumOf{db.overdueCount(it)},style=MaterialTheme.typography.titleMedium)
                    debtors.forEach{x->Text(x.optString("name")+" — "+db.overdueCount(x)+" занят.")}
                }
            }else if(tab==13){
                PlannerScreen(db,group,plannerDate,onSave={db.save()})
            }else if(tab==17){
                Button(onClick={schedule=""}){Text("+ Создать группу")}
                if(trainingGroups.isEmpty())Text("Создайте первую группу и задайте дни тренировок.")
                trainingGroups.forEach{g->
                    val count=db.clients.count{it.optString("group")==g&&!it.optBoolean("individualOnly")}
                    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                        Text(g,style=MaterialTheme.typography.titleLarge)
                        Text("Ученики: "+count+" (включая архив и корзину)")
                        Text(db.days(g).sorted().joinToString(" / "){listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")[it-1]})
                        if(db.groupFrozen(g))Text("Группа заморожена",color=CoachDanger)
                        Button(onClick={freezeGroup=g}){Text(if(db.groupFrozen(g))"Разморозить группу" else "Заморозить группу")}
                        Row{TextButton(onClick={schedule=g}){Text("Расписание")};TextButton(onClick={deletingGroup=g},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Удалить")}}
                    }}
                }
            }else if(tab==11){
                val selected=db.clients.firstOrNull{it.optLong("id")==athleteId&&it.optBoolean("competitor")&&db.state(it)!="trash"}
                if(selected!=null)AthleteDiary(db,selected,onBack={athleteId=null},onSave={db.save()},onInjury={injuryId=selected.optLong("id")})
                else{
                    val athletes=db.clients.filter{it.optBoolean("competitor")&&db.state(it)!="trash"&&(group=="Все"||it.optString("group")==group)}.sortedBy{it.optString("name")}
                    if(athletes.isEmpty())Text("Отметьте «Выступающий спортсмен» в анкете ученика, чтобы открыть его дневник.")
                    athletes.forEach{x->CoachCard(Modifier.fillMaxWidth()){
                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            StudentPhoto(c,x.optString("photo"));Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)){Text(x.optString("name"),style=MaterialTheme.typography.titleMedium);Text(x.optString("group"));if(!db.active(x))Text("Архив")}
                            TextButton(onClick={athleteId=x.optLong("id")}){Text("Дневник")}
                        }
                    }}
                }
            }else if(tab==12){
                CompetitionsScreen(db,group,onSave={db.save()})
            }else if(tab==9||tab==10){
                val state=if(tab==9)"archive" else "trash"
                Text(if(tab==9)"В архиве списания и уведомления остановлены. История сохранена." else "Удалённые анкеты можно восстановить или удалить окончательно.")
                val list=db.clients.filter{db.state(it)==state&&(group=="Все"||it.optString("group")==group)}.sortedBy{it.optString("name")}
                if(list.isEmpty())Text(if(tab==9)"Архив пуст" else "Корзина пуста")
                list.forEach{x->
                    CoachCard(Modifier.fillMaxWidth()){
                        Column(Modifier.padding(12.dp)){
                            Text(x.optString("name"),style=MaterialTheme.typography.titleLarge)
                            Text(x.optString("group")+" • "+x.optString("stateDate"))
                            if(hasMembership(x))Text("Осталось: "+x.optInt("remaining"))
                            Row(Modifier.horizontalScroll(rememberScrollState())){
                                TextButton(onClick={restoring=x}){Text("Восстановить")}
                                TextButton(onClick={historyClient=x.optLong("id")}){Text("История оплат")}
                                if(tab==9)TextButton(onClick={deleting=x}){Text("В корзину")}
                                else TextButton(onClick={permanentDelete=x},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Удалить навсегда")}
                            }
                        }
                    }
                }
            }else if(tab==6){
                Text("Уведомления",style=MaterialTheme.typography.headlineSmall)
                CoachCard(Modifier.fillMaxWidth()){
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text(noticeStatusText,style=MaterialTheme.typography.titleMedium,color=if(notificationsAllowed(c))CoachLeaf else CoachDanger)
                        val last=c.getSharedPreferences("coachflow_notices23",0).getLong("lastCheck",0L)
                        Text("Последняя проверка: "+if(last>0)java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.getDefault()).format(java.util.Date(last)) else "ещё не проводилась",style=MaterialTheme.typography.bodySmall,color=CoachMuted)
                        Text("Напоминание за день до последнего занятия. Android может задерживать доставку; при открытии приложения проверка повторяется.",style=MaterialTheme.typography.bodySmall,color=CoachMuted)
                        Button(onClick={message=if(sendNotice(c,999,"CoachFlow","Тестовое уведомление: всё работает"))"Тестовое уведомление отправлено" else "Разрешите уведомления в настройках Android";noticeStatusText=notificationStatus(c)},modifier=Modifier.fillMaxWidth()){Text("Тестовое уведомление")}
                        OutlinedButton(onClick={c.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.packageName))},modifier=Modifier.fillMaxWidth()){Text("Разрешения Android")}
                        OutlinedButton(onClick={TimePickerDialog(c,{_,h,m->noticeHour=h;noticeMinute=m;db.p.edit().putInt("noticeHour",h).putInt("noticeMinute",m).apply();scheduleDaily(c);checkDailyNotices(c)},noticeHour,noticeMinute,true).show()},modifier=Modifier.fillMaxWidth()){Text("Время: %02d:%02d".format(noticeHour,noticeMinute))}
                        TextButton(onClick={db.sync();val sent=notifyScheduleChanges(c,db,null);message=if(!notificationsAllowed(c))"Уведомления отключены" else "Проверка завершена. Новых напоминаний: $sent";noticeStatusText=notificationStatus(c);refresh()}){Text("Проверить абонементы сейчас")}
                    }
                }
                Text("Резервное копирование",style=MaterialTheme.typography.headlineSmall)
                Button(enabled=!backupBusy,onClick={backupPassword="";backupConfirm="";backupMode="export"}){Text("Сохранить защищённую копию")}
                OutlinedButton(enabled=!backupBusy,onClick={restore.launch(arrayOf("*/*"))}){Text("Восстановить копию")}
                Text("Автоматическое копирование",style=MaterialTheme.typography.titleMedium)
                Text(if(autoEnabled)"Включено • примерно раз в сутки" else "Выключено")
                if(autoStatus.isNotBlank())Text(autoStatus,style=MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled=!backupBusy,onClick={folderPicker.launch(null)}){Text(if(autoEnabled)"Сменить папку или пароль" else "Выбрать папку и включить")}
                if(autoEnabled){
                    Button(enabled=!backupBusy,onClick={backupBusy=true;db.save();scope.launch{
                        try{withContext(Dispatchers.IO){CoachFlowBackups.runAutomatic(c)};autoStatus=CoachFlowBackups.status(c)}
                        finally{backupBusy=false}
                    }}){Text("Создать автоматическую копию сейчас")}
                    TextButton(enabled=!backupBusy,onClick={CoachFlowBackups.disable(c);autoEnabled=false;autoStatus=CoachFlowBackups.status(c)}){Text("Выключить автоматические копии")}
                }
                Text("Пароль нужен для восстановления на любом телефоне. Сохраните его отдельно: восстановить забытый пароль нельзя. В выбранной папке остаются до 7 последних автоматических копий.",style=MaterialTheme.typography.bodySmall)
                Text("Старые JSON-копии можно импортировать, но сами старые файлы не зашифрованы.",style=MaterialTheme.typography.bodySmall)
                Text(message)
            }else if(tab==1){
                DateButton("Дата",day){day=it}
                val plansToday=db.plans.filter{planDate(db,it)==day&&(group=="Все"||it.optString("group")==group)}
                if(plansToday.isNotEmpty())plansToday.forEach{Text("План: "+it.optString("title")+" • "+planAudience(it)+" • "+planState(db,it))}
                OutlinedButton(onClick={plannerDate=day;tab=13}){Text("Планы тренировок")}
                Button(onClick={scheduleMessage="";changeDialog=true}){Text("Отменить / перенести тренировку")}
                val relevant=db.changes.filter{group=="Все"||group in db.ruleGroups(it)}
                val onDay=relevant.filter{db.containsSource(it,day)||db.target(it)==day}
                if(onDay.isNotEmpty()){
                    onDay.forEach{r->
                        CoachCard(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){
                            Column(Modifier.padding(12.dp)){
                                Text(db.changeLabel(r),style=MaterialTheme.typography.titleMedium)
                                Text(db.ruleGroups(r).sorted().joinToString(", "))
                            }
                        }
                    }
                }
                Text("Тренировки: "+trainingGroups.filter{(group=="Все"||group==it)&&db.isTraining(it,day)}.joinToString(", ").ifBlank{"нет"})
                if(scheduleMessage.isNotBlank())Text(scheduleMessage,color=MaterialTheme.colorScheme.primary)
                if(relevant.isNotEmpty()){
                    var expanded by remember { mutableStateOf(false) }
                    TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Скрыть изменения" else "Все изменения расписания ("+relevant.size+")")}
                    if(expanded)relevant.sortedByDescending{it.optString("from")}.forEach{r->
                        CoachCard(Modifier.fillMaxWidth()){
                            Column(Modifier.padding(10.dp)){
                                Text(db.changeLabel(r))
                                Text(db.ruleGroups(r).sorted().joinToString(", "))
                                TextButton(onClick={scheduleMessage="";undoRule=r}){Text("Отменить изменение")}
                            }
                        }
                    }
                }
                (db.payments+db.unpaidIndividual).filter{it.optBoolean("individual") && it.optString("date")==day.toString() && (group=="Все"||it.optString("group")==group)}.forEach{Text("Индивидуально: "+it.optString("client")+" • "+if(it.optBoolean("unpaid"))"оплата удалена" else rub(it.optLong("amount")))}
                val calendarClients=db.clients.filter{x->db.history(x).optJSONObject(day.toString())?.let{group=="Все"||it.optString("group",x.optString("group"))==group}==true}
                calendarClients.forEach { x->
                    val h=db.history(x).optJSONObject(day.toString())
                    if(h!=null){
                        CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                            Text(x.optString("name")+" • "+h.optString("group",x.optString("group")))
                            Row(Modifier.horizontalScroll(rememberScrollState())){
                                FilterChip(selected=h.optString("status")=="yes",enabled=day<=today()&&!db.attendanceLocked(h),onClick={db.present(h,h.optString("status")!="yes");refresh()},label={Text(if(h.optString("status")=="yes")"✓ Пришёл" else "Пришёл")})
                            }
                            if(h.has("singlePaidId"))Text("Разовая оплата",color=CoachLeaf) else if(h.optBoolean("overdue"))Text(if(h.has("settledPackage"))"Долг погашен новым абонементом" else if(h.optString("status")=="yes")"Занятие в долг" else "Без абонемента",color=MaterialTheme.colorScheme.error)
                             if(!h.optBoolean("overdue")&&!h.optBoolean("manualIndividual")&&!h.has("singlePaidId"))TextButton(enabled=db.currentRecord(x,h,day),onClick={val charged=h.optBoolean("charged");if(charged || x.optInt("remaining")>0){h.put("charged",!charged);x.put("remaining",x.optInt("remaining")+(if(charged)1 else -1));refresh()}}){Text(if(h.optBoolean("charged"))"Вернуть занятие" else "Списать занятие")}
                        }}
                    }
                }
                if(calendarClients.isEmpty())Text("Нет списанных занятий на эту дату")

            }else{
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    TextButton(onClick={from=today().minusDays(6);to=today()}){Text("Неделя")}
                    listOf(1,3,6,12).forEach{months->TextButton(onClick={from=today().withDayOfMonth(1).minusMonths((months-1).toLong());to=today()}){Text(when(months){1->"Месяц";12->"Год";else->"$months мес."})}}
                }
                DateButton("С",from){from=it};DateButton("По",to){to=it}
                val periodPayments=db.financialEntries().filter{(group=="Все"||it.optString("group")==group)&&date(it.optString("date")) in from..to}
                IncomeChart(periodPayments,from,to)
                if(tab==2){
                    var yes=0;var no=0;var unknown=0
                    db.clients.forEach{x->
                        val visits=visitTotals(db,x,from,to,group);val y=visits.yes;val n=visits.no;val u=visits.unknown
                        yes+=y;no+=n;unknown+=u
                        if(y+n+u>0||db.active(x)&&(group=="Все"||x.optString("group")==group)){
                            CoachCard(Modifier.fillMaxWidth().clickable{clientStats=x.optLong("id")}){
                                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f)){Text(x.optString("name"),style=MaterialTheme.typography.titleMedium);Text("$y пришёл / $n пропуск • $u не отмечено",style=MaterialTheme.typography.bodySmall,color=CoachMuted)}
                                    Text("График ›",color=CoachLeaf)
                                }
                            }
                        }
                    }
                    AttendanceChart(yes,no)

                    Text("Посещений: "+yes+" • Пропусков: "+no)
                    Text("Не отмечено: "+unknown)
                    Text("Индивидуальных тренировок: "+(db.payments+db.unpaidIndividual).count{it.optBoolean("individual") && (group=="Все"||it.optString("group")==group) && date(it.optString("date")) in from..to})
                    Text("Посещаемость: "+if(yes+no==0)"—" else (100*yes/(yes+no)).toString()+"%")
                }else{
                    val ps=periodPayments
                    Button(onClick={incomeOpen=true}){Text("+ Добавить доход")}
                    OutlinedButton(onClick={val n=db.reconcilePaymentDates();refresh();financeMessage="Исправлено дат: "+n}){Text("Пересчитать даты абонементов")}
                    val unknownDates=db.payments.count{it.optBoolean("dateUnverified")}
                    if(unknownDates>0)Text("У "+unknownDates+" прежних оплат дата начала не сохранилась. Откройте «Изменить», чтобы уточнить её.",style=MaterialTheme.typography.bodySmall)

                    if(financeMessage.isNotBlank())Text(financeMessage,color=MaterialTheme.colorScheme.primary)
                    if(ps.isEmpty())Text("Нет поступлений за период")
                    ps.sortedByDescending{it.optString("date")}.forEach{v->PaymentRow(v,onEdit={paymentEdit=v},onDelete={paymentDelete=v})}
                }
            }
        }
    }
    }
    if(changeDialog){
        var moving by remember { mutableStateOf(false) }
        var range by remember { mutableStateOf(false) }
        var first by remember { mutableStateOf(day) }
        var last by remember { mutableStateOf(day) }
        var destination by remember { mutableStateOf(maxOf(today(),day.plusDays(1))) }
        var selected by remember { mutableStateOf(if(group in trainingGroups)setOf(group) else trainingGroups.toSet()) }
        var error by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest={changeDialog=false},title={Text("Изменить расписание")},text={
            Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(selected=!moving,onClick={moving=false;error=""},label={Text("Отмена")})
                    FilterChip(selected=moving,onClick={moving=true;range=false;error=""},label={Text("Перенос")})
                }
                if(!moving)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=range,onCheckedChange={range=it;if(!it)last=first;error=""});Text("Отменить на период")}
                DateButton(if(moving)"Исходная дата" else if(range)"С" else "Дата",first){first=it;if(!range||last<it)last=it;error=""}
                if(!moving&&range)DateButton("По",last){last=it;error=""}
                if(moving)DateButton("Новая дата",destination){destination=it;error=""}
                Text("Группы",style=MaterialTheme.typography.titleMedium)
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=trainingGroups.isNotEmpty()&&selected==trainingGroups.toSet(),onCheckedChange={selected=if(it)trainingGroups.toSet() else emptySet();error=""});Text("Все текущие группы")}
                trainingGroups.forEach{g->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=g in selected,onCheckedChange={selected=if(it)selected+g else selected-g;error=""});Text(g)}}
                if(trainingGroups.isEmpty())Text("Сначала создайте группу")
                Text("Списанные занятия вернутся, отменённые пропуски исчезнут из статистики. При переносе списание произойдёт на новой дате.")
                if(error.isNotBlank())Text(error,color=MaterialTheme.colorScheme.error)
            }
        },confirmButton={TextButton(enabled=selected.isNotEmpty(),onClick={
            db.sync()
            val issue=db.addChange(selected,first,if(!moving&&range)last else first,if(moving)destination else null)
            if(issue==null){notifyScheduleChanges(c,db,selected);refresh();scheduleMessage=if(moving)"Тренировка перенесена" else "Тренировка отменена";changeDialog=false}else error=issue
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={changeDialog=false}){Text("Закрыть")}})
    }
    undoRule?.let{r->
        AlertDialog(onDismissRequest={undoRule=null},title={Text("Восстановить расписание?")},text={Text(db.changeLabel(r)+"\nБудут восстановлены исходные списания, если это безопасно для текущих абонементов.")},
            confirmButton={TextButton(onClick={
                db.sync()
                val affected=db.ruleGroups(r)
                val issue=db.undoChange(r)
                if(issue==null){notifyScheduleChanges(c,db,affected);refresh()}
                scheduleMessage=issue?:"Расписание восстановлено"
                undoRule=null
            }){Text("Восстановить")}},dismissButton={TextButton(onClick={undoRule=null}){Text("Закрыть")}})
    }
    if(roll){
        val records=db.clients.filter{x->!x.optBoolean("individualOnly")&&(day<today()||db.active(x))&&db.history(x).optJSONObject(day.toString())?.let{group=="Все"||it.optString("group",x.optString("group"))==group}==true}
        AlertDialog(onDismissRequest={roll=false},title={Text("Быстрая перекличка")},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){
            DateButton("Дата",day){if(it<=today())day=it}
            Row(Modifier.horizontalScroll(rememberScrollState())){(listOf("Все")+gs).forEach{g->FilterChip(selected=group==g,onClick={group=g},label={Text(g)})}}
            Text("Пришли: "+records.count{db.history(it).getJSONObject(day.toString()).optString("status")=="yes"}+" / "+records.size)
            Row{TextButton(onClick={records.forEach{db.present(db.history(it).getJSONObject(day.toString()),true)};refresh()}){Text("Все пришли")};TextButton(onClick={records.forEach{db.present(db.history(it).getJSONObject(day.toString()),false)};refresh()}){Text("Сбросить")}}
            records.forEach{x->val h=db.history(x).getJSONObject(day.toString());Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=h.optString("status")=="yes",enabled=!db.attendanceLocked(h),onCheckedChange={db.present(h,it);refresh()});Text(x.optString("name")+if(h.optBoolean("overdue")&&!h.has("settledPackage"))" (без абонемента)" else "")}}
            if(records.isEmpty())Text("Нет занятий на эту дату")
        }},confirmButton={TextButton(onClick={roll=false}){Text("Готово")}})
    }
    if(backupMode.isNotEmpty()){
        val making=backupMode!="restore"
        AlertDialog(onDismissRequest={backupMode="";backupPassword="";backupConfirm="";folderUri=null;restoreUri=null},title={Text(if(making)"Пароль резервной копии" else "Введите пароль копии")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(making)"Не менее 10 символов. Сохраните пароль в надёжном месте." else "Используйте пароль, заданный при создании файла.")
            OutlinedTextField(value=backupPassword,onValueChange={if(it.length<=200)backupPassword=it},label={Text("Пароль")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
            if(making)OutlinedTextField(value=backupConfirm,onValueChange={if(it.length<=200)backupConfirm=it},label={Text("Повторите пароль")},visualTransformation=PasswordVisualTransformation(),singleLine=true)
        }},confirmButton={TextButton(enabled=if(making)backupPassword.length>=10&&backupPassword==backupConfirm else backupPassword.isNotEmpty(),onClick={
            val mode=backupMode;val pass=backupPassword.toCharArray();backupMode="";backupPassword="";backupConfirm=""
            when(mode){
                "export"->{exportPassword=pass;export.launch("CoachFlow-"+today()+".cfbackup")}
                "setup"->{val uri=folderUri;folderUri=null;if(uri!=null){backupBusy=true;db.save();scope.launch{
                    try{val result=withContext(Dispatchers.IO){runCatching{CoachFlowBackups.configure(c,uri,pass);CoachFlowBackups.runAutomatic(c)}}
                        result.onFailure{message="Не удалось включить копирование. Проверьте доступ к папке."}
                        autoEnabled=CoachFlowBackups.enabled(c);autoStatus=CoachFlowBackups.status(c)
                    }finally{pass.fill('\u0000');backupBusy=false}
                }}else pass.fill('\u0000')}
                "restore"->{val uri=restoreUri;restoreUri=null;if(uri!=null){backupBusy=true;scope.launch{
                    try{val result=withContext(Dispatchers.IO){runCatching{CoachFlowBackups.read(c,uri,pass)}}
                        result.onSuccess{restoreData=it}.onFailure{message="Неверный пароль, повреждённая копия или превышен лимит 24 МБ"}
                    }finally{pass.fill('\u0000');backupBusy=false}
                }}else pass.fill('\u0000')}
            }
        }){Text("Продолжить")}},dismissButton={TextButton(onClick={backupMode="";backupPassword="";backupConfirm="";folderUri=null;restoreUri=null}){Text("Отмена")}})
    }
    restoreData?.let{obj->AlertDialog(onDismissRequest={restoreData=null},title={Text("Заменить текущие данные?")},text={Text("Все анкеты, фотографии, дневники, соревнования, расписание и оплаты будут заменены данными из копии.")},confirmButton={TextButton(enabled=!backupBusy,onClick={
        restoreData=null;backupBusy=true
        scope.launch{
            val result=withContext(Dispatchers.IO){runCatching{restorePhotos(c,obj)}}
            result.onSuccess{
                val ok=db.p.edit().putString("clients",obj.getJSONArray("clients").toString()).putString("groups11",obj.getJSONObject("groups").toString()).putString("groupFreezes24",(obj.optJSONArray("groupFreezes")?:JSONArray()).toString()).putString("payments11",obj.getJSONArray("payments").toString()).putString("scheduleChanges161",(obj.optJSONArray("scheduleChanges")?:JSONArray()).toString()).putString("trials17",(obj.optJSONArray("trials")?:JSONArray()).toString()).putString("unpaidIndividual17",(obj.optJSONArray("unpaidIndividual")?:JSONArray()).toString()).putString("competitions18",(obj.optJSONArray("competitions")?:JSONArray()).toString()).putString("plans19",(obj.optJSONArray("plans")?:JSONArray()).toString()).putString("templates19",(obj.optJSONArray("templates")?:defaultTemplates()).toString()).putInt("retentionDays19",obj.optInt("retentionDays",14).coerceIn(7,60)).putInt("retentionMisses19",obj.optInt("retentionMisses",2).coerceIn(1,10)).putInt("noticeHour",obj.optInt("noticeHour",noticeHour).coerceIn(0,23)).putInt("noticeMinute",obj.optInt("noticeMinute",noticeMinute).coerceIn(0,59)).remove("overdue21Migrated").commit()
                if(ok){db=DB.reload(c).also{it.sync()};cleanPhotos(c,db.clients);noticeHour=db.p.getInt("noticeHour",9);noticeMinute=db.p.getInt("noticeMinute",0);scheduleDaily(c);message="Данные восстановлены"}else message="Ошибка записи копии"
            }.onFailure{message="Ошибка восстановления фотографий. Данные не заменены"}
            backupBusy=false
        }
    }){Text("Восстановить")}},dismissButton={TextButton(onClick={restoreData=null}){Text("Отмена")}})}
    
    if(backupBusy)AlertDialog(onDismissRequest={},title={Text("Резервная копия")},text={Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(24.dp));Spacer(Modifier.width(12.dp));Text("Подождите, данные обрабатываются…")}},confirmButton={})
    removePhotoId?.let{id->AlertDialog(onDismissRequest={removePhotoId=null},title={Text("Удалить фото?")},text={Text("Фотография будет удалена из анкеты.")},confirmButton={TextButton(onClick={
        db.clients.firstOrNull{it.optLong("id")==id}?.let{x->val old=x.optString("photo");x.remove("photo");db.save();if(db.p.edit().putString("clients",JSONArray(db.clients).toString()).commit())photoFile(c,old)?.delete()}
        removePhotoId=null
    }){Text("Удалить")}},dismissButton={TextButton(onClick={removePhotoId=null}){Text("Отмена")}})}
    injuryId?.let{id->db.clients.firstOrNull{it.optLong("id")==id}?.let{x->InjuryJournal(db,x,onClose={injuryId=null},onSave={db.save()})}}
    edit?.let{x->
        val fresh=!x.has("id")
        var solo by remember(x){mutableStateOf(x.optBoolean("individualOnly"))}
        var competitor by remember(x){mutableStateOf(x.optBoolean("competitor"))}
        var name by remember(x){mutableStateOf(x.optString("name"))}
        var notes by remember(x){mutableStateOf(x.optString("notes"))}
        var phone by remember(x){mutableStateOf(x.optString("phone"))}
        var tg by remember(x){mutableStateOf(x.optString("telegram"))}
        var parentName by remember(x){mutableStateOf(x.optString("parentName"))}
        var parentPhone by remember(x){mutableStateOf(x.optString("parentPhone"))}
        var parentTg by remember(x){mutableStateOf(x.optString("parentTelegram"))}
        var g by remember(x){mutableStateOf(x.optString("group").takeIf{it in trainingGroups}?:if(trainingGroups.size==1)trainingGroups.first() else "")}
        var packageEnabled by remember(x,renew){mutableStateOf(renew||if(fresh)!solo else hasMembership(x))}
        var rate by remember(x){mutableStateOf(moneyText(soloRate(x)))}
        var n by remember(x){mutableStateOf(x.optInt("total",8).takeIf{it>0}?.toString()?:"8")}
        var price by remember(x){mutableStateOf(if(fresh||renew) "" else java.math.BigDecimal.valueOf(x.optLong("price"),2).stripTrailingZeros().toPlainString())}
        val debtStart=if(renew)db.debtStart(x) else null
        var start by remember(x){mutableStateOf(if(renew)debtStart?:today() else if(fresh&&!x.has("start"))today() else date(x.optString("start")))}
        val retroCount=if(debtStart!=null)db.retroEntries(x,debtStart).size else 0
        AlertDialog(onDismissRequest={edit=null;converting=null},title={Text(if(renew)"Новый абонемент" else "Клиент")},text={Column(Modifier.verticalScroll(rememberScrollState())){
            OutlinedTextField(name,{name=it},label={Text("Имя")})
            OutlinedTextField(phone,{phone=it},label={Text("Телефон")})
            OutlinedTextField(notes,{notes=it},label={Text("Заметки")})
            OutlinedTextField(tg,{tg=it},label={Text("Telegram")})
            if(!renew){
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=competitor,onCheckedChange={competitor=it});Text("Выступающий спортсмен")}
                Text("Контакты родителя",style=MaterialTheme.typography.titleMedium)
                OutlinedTextField(parentName,{parentName=it},label={Text("Имя родителя")})
                OutlinedTextField(parentPhone,{parentPhone=it},label={Text("Телефон родителя")})
                OutlinedTextField(parentTg,{parentTg=it},label={Text("Telegram родителя")})
            }
            if(!fresh&&!renew) TextButton(onClick={deleting=x;edit=null},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Переместить в корзину")}
            if(fresh) Row{FilterChip(selected=!solo,onClick={solo=false;packageEnabled=true},label={Text("Группа")});FilterChip(selected=solo,onClick={solo=true;packageEnabled=false},label={Text("Индивидуально")})}
            if(!solo&&fresh){
                 var expanded by remember { mutableStateOf(false) }
                 if(trainingGroups.isEmpty()){
                     Text("Сначала создайте группу",color=MaterialTheme.colorScheme.error)
                     TextButton(onClick={edit=null;tab=17;group="Все";schedule=""}){Text("Создать группу")}
                 }else Box{
                     OutlinedButton(onClick={expanded=true}){Text(g.ifBlank{"Выбрать группу"}+" ▾")}
                     DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){trainingGroups.forEach{name->DropdownMenuItem(text={Text(name)},onClick={g=name;expanded=false})}}
                 }
             }
            if(!solo&&!fresh)Text("Группа: "+g)
            if(fresh)Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=packageEnabled,onCheckedChange={packageEnabled=it});Text("Абонемент вместо разовой оплаты")}
            if(debtStart!=null){Text("Первый долг: $debtStart",color=CoachDanger);Text(if(solo)"С этой даты будет списано до $retroCount уже проведённых занятий." else "С этой даты будет списано до $retroCount занятий по расписанию, включая пропуски.",style=MaterialTheme.typography.bodySmall)}
            if((fresh||renew)&&packageEnabled){
                OutlinedTextField(n,{n=it},label={Text("Занятий")})
                if(debtStart==null)DateButton("Начало",start){start=it} else Text("Начало абонемента: $debtStart")
                OutlinedTextField(price,{price=it},label={Text("Стоимость абонемента, ₽")})
            }
            if(solo&&!renew)OutlinedTextField(rate,{rate=it},label={Text("Цена разового занятия, ₽")})
        }},confirmButton={TextButton(enabled=name.isNotBlank()&&(solo||g in trainingGroups)&&(!(fresh||renew)||!packageEnabled||((n.toIntOrNull()?:0) in 1..1000&&money(price)!=null))&&(!solo||renew||inputMoney(rate)!=null),onClick={
            val z=copy(x)
            z.put("name",name.trim()).put("phone",phone).put("telegram",tg).put("group",if(solo)"Индивидуальные" else g.trim()).put("individualOnly",solo).put("notes",notes).put("parentName",parentName.trim()).put("parentPhone",parentPhone.trim()).put("parentTelegram",parentTg.trim()).put("competitor",competitor)
            if(solo&&!renew){if(hasMembership(x)&&!fresh||fresh&&packageEnabled)z.put("soloRate",inputMoney(rate)?:0L) else z.put("price",inputMoney(rate)?:0L)}
            if(fresh||renew){
                val id=System.currentTimeMillis()
                if(fresh)z.put("history",JSONObject())
                val total=if(packageEnabled)n.toInt() else 0
                val beginning=debtStart?:start
                if(solo&&packageEnabled){if(!x.optBoolean("individualMembership"))z.put("soloRate",if(fresh)inputMoney(rate)?:0L else soloRate(x));z.put("individualMembership",true)}
                if(!solo)z.put("noMembership",!packageEnabled)
                if(solo&&!packageEnabled)z.put("individualMembership",false)
                val retro=if(packageEnabled&&debtStart!=null)db.applyRetroRenewal(z,beginning,id,total) else total to ""
                if(renew&&!solo&&debtStart==null){val h=db.history(z);h.keys().asSequence().filter{k->date(k)>=beginning&&h.optJSONObject(k)?.let{it.optBoolean("overdue")&&it.optString("status")!="yes"&&!it.has("singlePaidId")&&!it.has("settledPackage")}==true}.toList().forEach{h.remove(it)}}
                z.put("id",if(fresh)id else x.optLong("id")).put("package",id).put("total",total).put("remaining",retro.first).put("start",beginning.toString()).put("cursor",if(debtStart!=null)today().toString() else beginning.minusDays(1).toString()).put("frozen",if(fresh)false else x.optBoolean("frozen")).put("lastProcessed",retro.second)
                if(packageEnabled)z.put("price",money(price)!!)
                else if(!solo)z.put("price",0L)
            }
            if(fresh)db.clients.add(z) else db.clients[db.clients.indexOf(x)]=z
            if((fresh||renew)&&packageEnabled&&money(price)!!>0)db.pay(z,money(price)!!,today())
            if(fresh)converting?.let{id->db.trials.firstOrNull{it.optString("id")==id}?.let{t->
                t.put("status","converted").put("clientId",z.optLong("id"))
                db.trialPayments(t).forEach{it.put("clientId",z.optLong("id"))}
            }}
            db.sync();refresh();edit=null;converting=null
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={edit=null;converting=null}){Text("Отмена")}})
    }
    attendanceClient?.let{x->
        val h=db.history(x)
        val dates=h.keys().asSequence().toList().sortedDescending()
        AlertDialog(onDismissRequest={attendanceClient=null},title={Text("Посещение: "+x.optString("name"))},text={Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){
            if(dates.isEmpty()) Text("Пока нет занятий по расписанию. Ближайшее занятие появится в день тренировки.")
            else dates.forEach{k->val record=h.getJSONObject(k);val yes=record.optString("status")=="yes";TextButton(enabled=!db.attendanceLocked(record),onClick={db.present(record,!yes);refresh();attendanceClient=null}){Text(k+" — "+if(yes)"✓ Пришёл" else "Отметить посещение")}}
        }},confirmButton={TextButton(onClick={attendanceClient=null}){Text("Закрыть")}})
    }
    archiving?.let{x->AlertDialog(onDismissRequest={archiving=null},title={Text("Переместить в архив?")},text={Text(x.optString("name")+" — дальнейшие списания и уведомления остановятся, история сохранится.")},confirmButton={TextButton(onClick={db.sync();db.setState(x,"archive");notifyScheduleChanges(c,db,setOf(x.optString("group")));refresh();archiving=null}){Text("В архив")}},dismissButton={TextButton(onClick={archiving=null}){Text("Отмена")}})}
    deleting?.let{x->AlertDialog(onDismissRequest={deleting=null},title={Text("Переместить в корзину?")},text={Text(x.optString("name")+" — списания остановятся, анкету можно будет восстановить. Оплаты сохранятся.")},confirmButton={TextButton(onClick={db.sync();db.setState(x,"trash");notifyScheduleChanges(c,db,setOf(x.optString("group")));refresh();deleting=null}){Text("В корзину")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
    restoring?.let{x->
        val inArchive=db.state(x)=="trash"&&x.optString("beforeTrash")=="archive"
        AlertDialog(onDismissRequest={restoring=null},title={Text("Восстановить анкету?")},text={Text(if(inArchive)"Анкета вернётся в архив." else "Остаток занятий сохранится. Списания по расписанию возобновятся со следующего дня.")},confirmButton={TextButton(onClick={db.restoreClient(x);notifyScheduleChanges(c,db,setOf(x.optString("group")));refresh();restoring=null}){Text("Восстановить")}},dismissButton={TextButton(onClick={restoring=null}){Text("Отмена")}})
    }
    permanentDelete?.let{x->AlertDialog(onDismissRequest={permanentDelete=null},title={Text("Удалить навсегда?")},text={Text(x.optString("name")+" — анкета и история посещений будут удалены безвозвратно. Поступления останутся в финансах.")},confirmButton={TextButton(onClick={db.clients.remove(x);c.getSystemService(NotificationManager::class.java).cancel(x.optLong("id").toInt());db.competitions.forEach{event->event.put("athletes",JSONArray(participants(event).filter{it!=x.optLong("id")}))};db.plans.removeAll{it.optString("audience")=="individual"&&it.optLong("clientId")==x.optLong("id")};refresh();if(db.p.edit().putString("clients",JSONArray(db.clients).toString()).commit())photoFile(c,x.optString("photo"))?.delete();permanentDelete=null}){Text("Удалить")}},dismissButton={TextButton(onClick={permanentDelete=null}){Text("Отмена")}})}
    transfer?.let{x->
        var newGroup by remember(x){mutableStateOf("")}
        AlertDialog(onDismissRequest={transfer=null},title={Text("Перевод в другую группу")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){
            Text(x.optString("name")+" • "+x.optString("group"))
            Text("Остаток занятий и история оплат сохранятся. Новое расписание применяется со следующего дня.")
            trainingGroups.filter{it!=x.optString("group")}.forEach{g->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=newGroup==g,onClick={newGroup=g});Text(g)}}
            if(trainingGroups.none{it!=x.optString("group")})Text("Сначала создайте другую группу в разделе «Группы».")
        }},confirmButton={TextButton(enabled=newGroup in trainingGroups&&newGroup!=x.optString("group"),onClick={
            db.sync()
            val old=x.optString("group");val next=newGroup.trim()
            x.put("group",next).put("cursor",maxOf(date(x.optString("cursor")),today()).toString())
            
            notifyScheduleChanges(c,db,setOf(old,next));refresh();transfer=null
        }){Text("Перевести")}},dismissButton={TextButton(onClick={transfer=null}){Text("Отмена")}})
    }
    historyClient?.let{id->db.clients.firstOrNull{it.optLong("id")==id}?.let{x->
        val ps=db.findPayments(x).sortedByDescending{it.optString("date")}
        AlertDialog(onDismissRequest={historyClient=null},title={Text("Оплаты: "+x.optString("name"))},text={Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Всего: "+rub(ps.sumOf{it.optLong("amount")}),style=MaterialTheme.typography.titleMedium)
            if(hasMembership(x)&&x.optLong("price")>0&&db.paid(x)==0L){
                Text("Нет поступления за текущий абонемент")
                OutlinedButton(onClick={historyClient=null;fullPayment=x}){Text("Внести полную оплату")}
            }
            if(ps.isEmpty())Text("Нет оплат")
            ps.forEach{v->PaymentRow(v,onEdit={historyClient=null;paymentEdit=v},onDelete={historyClient=null;paymentDelete=v})}
        }},confirmButton={TextButton(onClick={historyClient=null}){Text("Закрыть")}})
    }}
    if(incomeOpen){
        var kind by remember { mutableStateOf("salary") }
        var amount by remember { mutableStateOf("") }
        var comment by remember { mutableStateOf("") }
        var incomeGroup by remember { mutableStateOf(group.takeIf{it in trainingGroups}?:"") }
        var d by remember { mutableStateOf(today()) }
        var expanded by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest={incomeOpen=false},title={Text("Добавить доход")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                FilterChip(selected=kind=="salary",onClick={kind="salary"},label={Text("Зарплата")})
                FilterChip(selected=kind=="other",onClick={kind="other"},label={Text("Другой доход")})
            }
            OutlinedTextField(amount,{amount=it},label={Text("Сумма, ₽")},singleLine=true)
            DateButton("Дата поступления",d){d=it}
            Box{
                OutlinedButton(onClick={expanded=true}){Text(incomeGroup.ifBlank{"Без привязки к группе"}+" ▾")}
                DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                    DropdownMenuItem(text={Text("Без привязки к группе")},onClick={incomeGroup="";expanded=false})
                    trainingGroups.forEach{g->DropdownMenuItem(text={Text(g)},onClick={incomeGroup=g;expanded=false})}
                }
            }
            OutlinedTextField(comment,{comment=it.take(200)},label={Text("Комментарий")})
        }},confirmButton={TextButton(enabled=(money(amount)?:0)>0&&d<=today(),onClick={
            db.payments.add(JSONObject().put("paymentId",java.util.UUID.randomUUID().toString()).put("package",-1L).put("manualKind",kind).put("group",incomeGroup).put("date",d.toString()).put("amount",money(amount)!!).put("comment",comment.trim()))
            refresh();incomeOpen=false;group="Все";if(d<from)from=d;if(d>to)to=d;financeMessage="Доход добавлен"
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={incomeOpen=false}){Text("Отмена")}})
    }
    paymentEdit?.let{v->
        val member=membershipPayment(v)
        val solo=v.optBoolean("individual")
        val editableAmount=manualPayment(v)||v.optBoolean("singlePayment")||(solo&&!v.optBoolean("unpaid"))
        var d by remember(v){mutableStateOf(exactDate(v.optString("date"))?:today())}
        var amount by remember(v){mutableStateOf(moneyText(v.optLong("amount")))}
        var rent by remember(v){mutableStateOf(moneyText(rentCost(v)))}
        var comment by remember(v){mutableStateOf(v.optString("comment"))}
        AlertDialog(onDismissRequest={paymentEdit=null},title={Text("Изменить запись")},text={Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text(paymentLabel(v)+" • "+paymentKind(v))
            if(v.optBoolean("singlePayment")||v.optBoolean("coveredMembership")||v.optBoolean("debtSession"))Text("Дата занятия: $d") else DateButton(if(member)"Дата начала абонемента" else "Дата поступления / занятия",d){d=it}
            if(editableAmount)OutlinedTextField(amount,{amount=it},label={Text("Сумма, ₽")},singleLine=true)
            else Text("Поступление: "+rub(v.optLong("amount")))
            if(solo){OutlinedTextField(rent,{rent=it},label={Text("Аренда, ₽")},singleLine=true);Text("После аренды: "+rub((if(editableAmount)money(amount)?:0 else v.optLong("amount"))-(inputMoney(rent)?:0)))}
            if(manualPayment(v))OutlinedTextField(comment,{comment=it.take(200)},label={Text("Комментарий")})
            if(member)Text("Изменяется дата в финансах, сам абонемент и посещения не меняются.",style=MaterialTheme.typography.bodySmall)
        }},confirmButton={TextButton(enabled=(member||d<=today())&&(!editableAmount||(money(amount)?:0)>0)&&(!solo||inputMoney(rent)!=null),onClick={
            if(v.optString("date")!=d.toString()&&!v.has("previousFinanceDate"))v.put("previousFinanceDate",v.optString("date"))
            v.put("date",d.toString())
            if(member){v.put("subscriptionStart",d.toString());v.remove("dateUnverified")}
            if(editableAmount)v.put("amount",money(amount)!!)
            if(solo)v.put("rent",inputMoney(rent)!!)
            if(manualPayment(v))v.put("comment",comment.trim())
            refresh();paymentEdit=null;financeMessage="Запись обновлена"
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={paymentEdit=null}){Text("Отмена")}})
    }
    paymentDelete?.let{v->
        var keepSession by remember(v){mutableStateOf(true)}
        AlertDialog(onDismissRequest={paymentDelete=null},title={Text("Удалить поступление?")},text={Column{
            Text(paymentLabel(v)+" • "+rub(v.optLong("amount"))+" • "+v.optString("date")+"\nАбонемент не изменится. "+if(v.optBoolean("singlePayment"))"Разовая оплата будет отменена, занятие снова станет долгом." else if(v.optBoolean("individual")&&!v.optBoolean("unpaid"))"При сохранении тренировки расход на аренду останется." else "Запись будет удалена.")
            if(v.optBoolean("individual")&&!v.optBoolean("unpaid")&&!v.optBoolean("singlePayment"))Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=keepSession,onCheckedChange={keepSession=it});Text("Сохранить запись индивидуальной тренировки")}
        }},confirmButton={TextButton(onClick={db.removePayment(v,keepSession);refresh();financeMessage="Поступление удалено";paymentDelete=null},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Удалить")}},dismissButton={TextButton(onClick={paymentDelete=null}){Text("Отмена")}})
    }
    fullPayment?.let{x->
        var d by remember(x){mutableStateOf(today())}
        AlertDialog(onDismissRequest={fullPayment=null},title={Text("Полная оплата абонемента")},text={Column{
            Text(x.optString("name")+" • "+rub(x.optLong("price")))
            DateButton("Фактическая дата оплаты",d){d=it}
            Text("В финансах: "+x.optString("start"))
        }},confirmButton={TextButton(enabled=d<=today()&&db.paid(x)==0L&&x.optLong("price")>0,onClick={db.pay(x,x.optLong("price"),d);refresh();fullPayment=null}){Text("Записать")}},dismissButton={TextButton(onClick={fullPayment=null}){Text("Отмена")}})
    }
    clientStats?.let{id->db.clients.firstOrNull{it.optLong("id")==id}?.let{x->ClientAttendanceDialog(db,x){clientStats=null}}}
    freezeGroup?.let{g->
        val frozen=db.groupFrozen(g)
        AlertDialog(onDismissRequest={freezeGroup=null},title={Text(if(frozen)"Разморозить группу?" else "Заморозить группу?")},text={Text("$g. "+if(frozen)"Списания возобновятся со следующего дня. Личные заморозки сохранятся." else "С сегодняшнего момента дальнейшие списания остановятся (уже учтённые занятия сегодня сохранятся). Личные заморозки не изменятся.")},confirmButton={TextButton(onClick={db.toggleGroupFreeze(g);notifyScheduleChanges(c,db,setOf(g));freezeGroup=null}){Text(if(frozen)"Разморозить" else "Заморозить")}},dismissButton={TextButton(onClick={freezeGroup=null}){Text("Отмена")}})
    }
    sessionClient?.let{x->SessionDialog(db,x,onClose={sessionClient=null},onSave={refresh();notifyScheduleChanges(c,db,setOf(x.optString("group")));sessionClient=null})}
    payment?.let{x->
        var amount by remember(x){mutableStateOf(if(x.optBoolean("individualOnly"))moneyText(x.optLong("price")) else "")}
        var rent by remember(x){mutableStateOf("")}
        var d by remember(x){mutableStateOf(today())}
        AlertDialog(onDismissRequest={payment=null},title={Text("Индивидуальная тренировка: "+x.optString("name"))},text={Column{
            Text("Разовая оплата проведённой тренировки")
            OutlinedTextField(amount,{amount=it},label={Text("Сумма, ₽")},singleLine=true)
            OutlinedTextField(rent,{rent=it},label={Text("Аренда, ₽ (необязательно)")},singleLine=true)
            Text("После аренды: "+rub((money(amount)?:0)-(inputMoney(rent)?:0)))
            DateButton("Дата оплаты",d){d=it}
        }},confirmButton={TextButton(enabled=(money(amount)?:0)>0&&inputMoney(rent)!=null&&d<=today(),onClick={db.payments.add(JSONObject().put("paymentId",java.util.UUID.randomUUID().toString()).put("package",-1L).put("client",x.optString("name")).put("clientId",x.optLong("id")).put("group",x.optString("group")).put("date",d.toString()).put("amount",money(amount)!!).put("rent",inputMoney(rent)!!).put("individual",true));refresh();payment=null}){Text("Записать")}},dismissButton={TextButton(onClick={payment=null}){Text("Отмена")}})
    }
    deletingGroup?.let{g->
        val assigned=db.clients.any{!it.optBoolean("individualOnly")&&it.optString("group")==g}
        val future=db.changes.any{g in db.ruleGroups(it)&&(date(it.optString("to"))>=today()||(db.target(it)?.let{d->d>=today()}==true))}||db.plans.any{it.optString("group")==g&&planDate(db,it)>=today()}
        AlertDialog(onDismissRequest={deletingGroup=null},title={Text("Удалить группу «$g»?")},text={Text(when{assigned->"В группе есть анкеты (включая архив и корзину). Сначала переведите учеников в другую группу.";future->"Сначала удалите запланированные тренировки и будущие изменения расписания для этой группы.";else->"Группа будет удалена. История оплат и посещений останется."})},confirmButton={TextButton(enabled=!assigned&&!future,onClick={db.groups.remove(g);db.groupFreezes.filter{it.optString("group")==g&&!it.has("to")}.forEach{it.put("to",today().toString())};if(group==g)group="Все";refresh();deletingGroup=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deletingGroup=null}){Text("Закрыть")}})
    }
    schedule?.let{initial->
        val fresh=initial.isBlank()
        var g by remember(initial){mutableStateOf(initial)}
        var ds by remember(initial){mutableStateOf(db.days(initial))}
        val name=g.trim()
        val conflict=fresh&&trainingGroups.any{it.equals(name,true)}
        val pending=db.changes.any{name in db.ruleGroups(it)&&(date(it.optString("to"))>=today()||(db.target(it)?.let{d->d>=today()}==true))}
        AlertDialog(onDismissRequest={schedule=null},title={Text(if(fresh)"Новая группа" else "Расписание группы")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState())){
            if(fresh)OutlinedTextField(g,{g=it},label={Text("Название группы")},singleLine=true) else Text(initial)
            if(conflict)Text("Группа с таким названием уже есть",color=MaterialTheme.colorScheme.error)
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEachIndexed{i,t->Row{Checkbox(checked=i+1 in ds,onCheckedChange={ds=if(it)ds+(i+1) else ds-(i+1)});Text(t)}}
            if(pending)Text("Сначала уберите будущие изменения расписания в календаре",color=MaterialTheme.colorScheme.error)
        }},confirmButton={TextButton(enabled=name.isNotBlank()&&name.length<=80&&!name.equals("Все",true)&&!name.equals("Индивидуальные",true)&&ds.isNotEmpty()&&!conflict&&!pending,onClick={db.sync();db.groups.put(name,ds.sorted().joinToString(","));refresh();schedule=null}){Text("Сохранить")}},dismissButton={TextButton(onClick={schedule=null}){Text("Отмена")}})
    }
}
private fun membershipExpired(x:JSONObject)=hasMembership(x)&&x.optInt("remaining")<=0
private fun membershipSoon(db:DB,x:JSONObject)=hasMembership(x)&&!db.frozen(x)&&x.optInt("remaining")==1
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun SubscriptionScreen(db:DB,clients:List<JSONObject>,groups:List<String>,group:String,selected:Int,onGroup:(String)->Unit,onTab:(Int)->Unit,onRenew:(JSONObject)->Unit,onEdit:(JSONObject)->Unit,onSingle:(JSONObject)->Unit,modifier:Modifier=Modifier){
    // Current active enrollments only; historical packages, archive and individual sessions are not subscriptions to renew.
    val expired=clients.filter{membershipExpired(it)}.sortedWith(compareBy<JSONObject>{it.optString("lastProcessed")}.thenBy{it.optString("name")})
    val soon=clients.filter{membershipSoon(db,it)}.sortedWith(compareBy<JSONObject>{db.end(it)?:LocalDate.MAX}.thenBy{it.optString("name")})
    val all=clients.filter{hasMembership(it)}.sortedWith(compareBy<JSONObject>{when{membershipExpired(it)->0;membershipSoon(db,it)->1;else->2}}.thenBy{it.optInt("remaining").coerceAtLeast(0).toDouble()/it.optInt("total").coerceAtLeast(1)}.thenBy{if(membershipExpired(it))exactDate(it.optString("lastProcessed"))?:LocalDate.MAX else db.end(it)?:LocalDate.MAX}.thenBy{it.optString("name")})
    val list=when(selected){0->expired;1->soon;else->all}
    Column(modifier){
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            (listOf("Все")+groups).forEach{g->FilterChip(selected=group==g,onClick={onGroup(g)},label={Text(g)})}
        }
        TabRow(selectedTabIndex=selected,containerColor=CoachBackground,contentColor=CoachGreen){
            Tab(selected=selected==0,onClick={onTab(0)},text={Text("Закончились (${expired.size})",style=MaterialTheme.typography.labelLarge)})
            Tab(selected=selected==1,onClick={onTab(1)},text={Text("Скоро закончатся (${soon.size})",style=MaterialTheme.typography.labelMedium)})
            Tab(selected=selected==2,onClick={onTab(2)},text={Text("Все (${all.size})",style=MaterialTheme.typography.labelLarge)})
        }
        key(selected,group){
            LazyColumn(Modifier.fillMaxWidth().weight(1f),contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(list.isEmpty())item{
                    CoachCard(Modifier.fillMaxWidth()){
                        Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text("✓",style=MaterialTheme.typography.headlineMedium,color=CoachLeaf)
                            Text(when(selected){0->"Нет закончившихся абонементов";1->"Нет абонементов на исходе";else->"Нет абонементов"},style=MaterialTheme.typography.titleMedium)
                            Text(when(selected){0->"Здесь появятся ученики, у которых не осталось занятий.";1->"Здесь будут ученики, у которых осталось одно занятие.";else->"Создайте абонемент в анкете ученика."},color=CoachMuted,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(list,key={it.optLong("id")}){x->
                    val debt=db.overdueCount(x)
                    CoachCard(Modifier.fillMaxWidth()){
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                StudentPhoto(LocalContext.current,x.optString("photo"))
                                Column(Modifier.weight(1f)){Text(x.optString("name"),style=MaterialTheme.typography.titleLarge);Text(x.optString("group"),style=MaterialTheme.typography.bodySmall,color=CoachMuted)}
                            }
                            val isExpired=membershipExpired(x);val isSoon=membershipSoon(db,x)
                            Surface(shape=CircleShape,color=if(isExpired)Color(0xFFFCECE9) else if(isSoon)Color(0xFFFFF1D9) else CoachMint){
                                Text(when{isExpired->"Абонемент закончился";db.frozen(x)->"Заморожен";isSoon->"Последнее занятие впереди";else->"Действует"},color=if(isExpired)CoachDanger else if(isSoon)Color(0xFF87551B) else CoachGreen,style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(horizontal=10.dp,vertical=5.dp))
                            }
                            Text("Осталось: ${x.optInt("remaining").coerceAtLeast(0)} / ${x.optInt("total")}",style=MaterialTheme.typography.titleMedium)
                            MembershipProgress(x.optInt("remaining"),x.optInt("total"))
                            val last=if(isExpired)exactDate(x.optString("lastProcessed")) else db.end(x)
                            Text("Начало: "+x.optString("start"),color=CoachMuted)
                            if(last!=null)Text("Последнее занятие: $last",color=CoachMuted)
                            if(debt>0)Text("Задолженность: $debt занят.",color=CoachDanger,style=MaterialTheme.typography.titleMedium)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                OutlinedButton(onClick={onEdit(x)},modifier=Modifier.weight(1f)){Text("Анкета")}
                                Button(onClick={onRenew(x)},modifier=Modifier.weight(1f)){Text("Продлить")}
                            }
                            if(isExpired||x.optBoolean("individualOnly"))TextButton(onClick={onSingle(x)}){Text(if(x.optBoolean("individualOnly"))"Провести занятие" else "Разовая оплата")}
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun SessionDialog(db:DB,x:JSONObject,onClose:()->Unit,onSave:()->Unit){
    val solo=x.optBoolean("individualOnly")
    var day by remember(x){mutableStateOf(db.debtStart(x)?:today())}
    var mode by remember(x){mutableStateOf(if(solo&&hasMembership(x)&&x.optInt("remaining")>0&&db.debtStart(x)==null)"package" else "single")}
    var amount by remember(x){mutableStateOf(if(solo)moneyText(soloRate(x)) else "")}
    var rent by remember(x){mutableStateOf("")}
    var error by remember(x){mutableStateOf("")}
    val existing=db.history(x).optJSONObject(day.toString())
    val canCharge=solo&&hasMembership(x)&&x.optInt("remaining")>0&&day>=date(x.optString("start"))
    val canManual=solo&&!x.optBoolean("frozen")&&!db.sessionExists(x,day)&&day<=today()
    val oldRent=db.unpaidIndividual.filter{it.optBoolean("debtSession")&&it.optLong("clientId")==x.optLong("id")&&it.optString("sessionDate",it.optString("date"))==day.toString()}
    val valid=when(mode){"package"->canManual&&canCharge;"debt"->canManual&&!canCharge;else->db.singleAllowed(x,day)&&(money(amount)?:0)>0}&&inputMoney(rent)!=null
    AlertDialog(onDismissRequest=onClose,title={Text(if(solo)"Провести занятие" else "Разовая оплата")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(x.optString("name"),style=MaterialTheme.typography.titleMedium)
        if(hasMembership(x))Text("Осталось: ${x.optInt("remaining")} / ${x.optInt("total")}")
        if(db.overdueCount(x)>0){Text("Долг: ${db.overdueCount(x)} занят.",color=CoachDanger);Text("Выберите дату занятия, которое оплачиваете.",style=MaterialTheme.typography.bodySmall)}
        DateButton("Дата занятия",day){day=it;error=""}
        if(solo){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                FilterChip(selected=mode=="package",onClick={mode="package"},label={Text("Абонемент")})
                FilterChip(selected=mode=="single",onClick={mode="single"},label={Text("Разово")})
                FilterChip(selected=mode=="debt",onClick={mode="debt"},label={Text("В долг")})
            }
        }
        if(mode=="single")OutlinedTextField(amount,{amount=it},label={Text("Сумма, ₽")},singleLine=true)
        if(solo){
            if(mode=="single"&&oldRent.isNotEmpty())Text("Аренда уже учтена: "+rub(oldRent.sumOf{rentCost(it)}))
            else OutlinedTextField(rent,{rent=it},label={Text("Аренда, ₽")},singleLine=true)
            if(mode=="package")Text("Списывается 1 занятие. Доход уже учтён при продаже абонемента.")
            if(mode=="debt")Text("Занятие будет отмечено как задолженность, доход не начисляется.")
        }
        if(mode=="single"&&!db.singleAllowed(x,day))Text(if(existing?.optBoolean("charged")==true)"Это занятие уже оплачено абонементом." else "На выбранную дату нельзя записать разовую оплату: проверьте расписание или существующую запись.",color=CoachDanger)
        if(solo&&mode!="single"&&(!canManual||(mode=="package")!=canCharge))Text("Проверьте дату, остаток занятий и заморозку. Повторная запись того же дня невозможна.",color=CoachDanger)
        if(error.isNotBlank())Text(error,color=CoachDanger)
    }},confirmButton={TextButton(enabled=valid,onClick={
        val ok=when(mode){"package"->db.individualSession(x,day,inputMoney(rent)!!,true);"debt"->db.individualSession(x,day,inputMoney(rent)!!,false);else->db.singleSession(x,day,money(amount)!!,inputMoney(rent)!!)}
        if(ok)onSave() else error="Не удалось записать занятие. Проверьте данные."
    }){Text("Записать")}},dismissButton={TextButton(onClick=onClose){Text("Отмена")}})
}
private data class VisitTotals(val yes:Int=0,val no:Int=0,val unknown:Int=0)
private fun visitTotals(db:DB,x:JSONObject,from:LocalDate,to:LocalDate,group:String="Все"):VisitTotals{
    var yes=0;var no=0;var unknown=0
    val h=db.history(x)
    h.keys().forEach{k->
        val d=exactDate(k);val row=h.optJSONObject(k)
        if(d!=null&&d in from..to&&row!=null&&(group=="Все"||row.optString("group",x.optString("group"))==group)){
            when(row.optString("status")){"yes"->yes++;"no"->no++;else->if(!row.optBoolean("overdue"))unknown++}
        }
    }
    // Legacy individual sessions exist in finances only. New sessions are also in attendance history, so never count them twice.
    (db.payments+db.unpaidIndividual).filter{v->v.optBoolean("individual")&&v.optLong("clientId",-1)==x.optLong("id")&&(group=="Все"||v.optString("group")==group)}.forEach{v->
        val d=exactDate(v.optString("sessionDate",v.optString("date")))
        if(d!=null&&d in from..to&&h.optJSONObject(d.toString())?.optBoolean("manualIndividual")!=true)yes++
    }
    return VisitTotals(yes,no,unknown)
}
@Composable private fun ClientAttendanceDialog(db:DB,x:JSONObject,onClose:()->Unit){
    var months by remember(x){mutableStateOf(3)}
    val first=today().withDayOfMonth(1).minusMonths((months-1).toLong())
    val data=(0 until months).map{i->val d=first.plusMonths(i.toLong());d to visitTotals(db,x,d,minOf(today(),d.plusMonths(1).minusDays(1)))}
    val total=VisitTotals(data.sumOf{it.second.yes},data.sumOf{it.second.no},data.sumOf{it.second.unknown})
    val maxSessions=(data.maxOfOrNull{it.second.yes+it.second.no+it.second.unknown}?:0).coerceAtLeast(1)
    AlertDialog(onDismissRequest=onClose,title={Text(x.optString("name"))},text={Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(1,3,6,12).forEach{n->FilterChip(selected=months==n,onClick={months=n},label={Text("$n мес.")})}}
        Text("$first — ${today()}",color=CoachMuted,style=MaterialTheme.typography.bodySmall)
        AttendanceChart(total.yes,total.no)
        Text("Не отмечено: ${total.unknown}",color=CoachMuted)
        Text("Занятия по месяцам",style=MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().height(135.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)){
            data.forEach{(d,v)->Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally){
                Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.BottomCenter){
                    Column(Modifier.fillMaxWidth(.7f),verticalArrangement=Arrangement.Bottom){
                        if(v.unknown>0)Box(Modifier.fillMaxWidth().height((102f*v.unknown/maxSessions).dp).background(Color(0xFFB7C7BE)))
                        if(v.no>0)Box(Modifier.fillMaxWidth().height((102f*v.no/maxSessions).dp).background(Color(0xFFE18A72)))
                        if(v.yes>0)Box(Modifier.fillMaxWidth().height((102f*v.yes/maxSessions).dp).background(CoachLeaf))
                    }
                }
                Text("%02d".format(d.monthValue),style=MaterialTheme.typography.labelSmall,maxLines=1)
            }}
        }
        Text("Зелёный — пришёл, красный — пропуск, серый — не отмечено.",style=MaterialTheme.typography.bodySmall,color=CoachMuted)
        data.reversed().forEach{(d,v)->
            Text(d.format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy",java.util.Locale("ru")))+": ${v.yes} / ${v.no} / ${v.unknown}",style=MaterialTheme.typography.bodySmall)
        }
    }},confirmButton={TextButton(onClick=onClose){Text("Закрыть")}})
}
private fun noticeTime(c:Context)=Calendar.getInstance().apply{
    val pref=c.getSharedPreferences("abonement_data",0)
    set(Calendar.HOUR_OF_DAY,pref.getInt("noticeHour",9).coerceIn(0,23))
    set(Calendar.MINUTE,pref.getInt("noticeMinute",0).coerceIn(0,59))
    set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
}
private fun notificationsAllowed(c:Context):Boolean{
    val nm=c.getSystemService(NotificationManager::class.java)
    return nm.areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&nm.getNotificationChannel("abonements")?.importance!=NotificationManager.IMPORTANCE_NONE
}
private fun notificationStatus(c:Context)=if(notificationsAllowed(c))"Уведомления разрешены" else "Уведомления отключены в Android"
fun scheduleDaily(c:Context){
    val a=c.getSystemService(AlarmManager::class.java)
    val pi=PendingIntent.getBroadcast(c,100,Intent(c,ScheduleReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val cal=noticeTime(c).apply{if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)}
    // One-shot idle-aware alarm, renewed by the receiver and on reboot/app resume.
    a.cancel(pi)
    a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,pi)
}
private fun checkDailyNotices(c:Context){
    if(System.currentTimeMillis()<noticeTime(c).timeInMillis)return
    val db=DB.open(c);db.sync();notifyScheduleChanges(c,db,null)
}
class BootReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent?){
    try{checkDailyNotices(context)}finally{scheduleDaily(context)}
}}
class ScheduleReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent?){
    try{val db=DB.open(context);db.sync();notifyScheduleChanges(context,db,null)}finally{scheduleDaily(context)}
}}
private fun notifyScheduleChanges(c:Context,db:DB,affected:Set<String>?):Int{
    val nm=c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("abonements","Абонементы",NotificationManager.IMPORTANCE_DEFAULT))
    val prefs=c.getSharedPreferences("coachflow_notices23",0)
    val now=today()
    var sent=0
    db.clients.filter{affected==null||it.optString("group") in affected}.forEach{x->
        val id=x.optLong("id").toInt()
        val key="notice_"+x.optLong("id")
        val end=db.end(x)
        val lastToday=db.active(x)&&!x.optBoolean("individualOnly")&&!db.frozen(x)&&x.optInt("remaining")<=0&&x.optString("lastProcessed")==now.toString()&&db.history(x).optJSONObject(now.toString())?.let{db.currentRecord(x,it,now)&&it.optBoolean("charged")}==true
        val target=if(end==now.plusDays(1))end else if(lastToday)now else null
        if(target!=null){
            // Same subscription and final date are only announced once, even after restart.
            val token=x.optLong("package").toString()+":"+target
            if(prefs.getString(key,"")!=token){
                val body=x.optString("name")+if(target==now)": сегодня последнее занятие" else ": завтра последнее занятие"
                if(sendNotice(c,id,"Заканчивается абонемент",body)){prefs.edit().putString(key,token).apply();sent++}
            }
        }else{
            nm.cancel(id)
            if(prefs.contains(key))prefs.edit().remove(key).apply()
        }
    }
    prefs.edit().putLong("lastCheck",System.currentTimeMillis()).apply()
    return sent
}

private fun sendNotice(c:Context,id:Int,title:String,body:String):Boolean{
 val nm=c.getSystemService(NotificationManager::class.java)
 nm.createNotificationChannel(NotificationChannel("abonements","Абонементы",NotificationManager.IMPORTANCE_DEFAULT))
 if(!notificationsAllowed(c))return false
 val open=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 return runCatching{nm.notify(id,Notification.Builder(c,"abonements").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(body).setStyle(Notification.BigTextStyle().bigText(body)).setContentIntent(open).setAutoCancel(true).build());true}.getOrDefault(false)
}
@Composable private fun AttendanceChart(yes:Int,no:Int){
 val total=yes+no
 CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){
 Text("Посещаемость",style=MaterialTheme.typography.titleLarge)
 Row(verticalAlignment=Alignment.CenterVertically){
 Box(Modifier.size(120.dp),contentAlignment=Alignment.Center){
 Canvas(Modifier.fillMaxSize().padding(10.dp)){val w=12.dp.toPx();drawArc(Color(0xFFE18A72),-90f,360f,false,style=Stroke(w));if(total>0)drawArc(Color(0xFF24966B),-90f,360f*yes/total,false,style=Stroke(w))}
 Text(if(total==0)"—" else "${100*yes/total}%",style=MaterialTheme.typography.headlineSmall)}
 Column(Modifier.padding(12.dp)){Text("Пришли: $yes");Text("Пропуски: $no")}
 }
 }}
}
@Composable private fun PaymentRow(v:JSONObject,onEdit:()->Unit,onDelete:()->Unit){
    CoachCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(10.dp)){
            Text(rub(v.optLong("amount")),style=MaterialTheme.typography.titleMedium)
            Text(paymentLabel(v)+" • "+paymentKind(v))
            Text(v.optString("date")+(if(v.optString("group").isBlank())"" else " • "+v.optString("group")),style=MaterialTheme.typography.bodySmall)
            if(v.optBoolean("individual"))Text("Аренда: "+rub(rentCost(v))+" • Доход: "+rub(netIncome(v)),style=MaterialTheme.typography.bodyMedium)
            if(v.optBoolean("dateUnverified"))Text("Дата начала не подтверждена",color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
            if(v.has("previousFinanceDate")&&v.optString("previousFinanceDate")!=v.optString("date"))Text("Прежняя дата: "+v.optString("previousFinanceDate"),style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                TextButton(onClick=onEdit){Text("Изменить")}
                TextButton(onClick=onDelete,colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Удалить")}
            }
        }
    }
}
@Composable private fun IncomeChart(ps:List<JSONObject>,from:LocalDate,to:LocalDate){
    val gross=ps.sumOf{it.optLong("amount")}
    val rent=ps.sumOf{rentCost(it)}
    val total=gross-rent
    val groups=ps.filter{membershipPayment(it)&&!it.optBoolean("individualMembership")}.sumOf{it.optLong("amount")}
    val soloMembership=ps.filter{membershipPayment(it)&&it.optBoolean("individualMembership")}.sumOf{it.optLong("amount")}
    val solo=ps.filter{it.optBoolean("individual")}.sumOf{it.optLong("amount")}
    val salary=ps.filter{it.optString("manualKind")=="salary"}.sumOf{it.optLong("amount")}
    val oneOff=ps.filter{it.optBoolean("singlePayment")&&!it.optBoolean("individual")}.sumOf{it.optLong("amount")}
    val other=ps.filter{it.optString("manualKind")=="other"||it.optBoolean("trial")}.sumOf{it.optLong("amount")}
    val days=java.time.temporal.ChronoUnit.DAYS.between(from,to).coerceAtLeast(0)+1
    val monthCount=java.time.temporal.ChronoUnit.MONTHS.between(from.withDayOfMonth(1),to.withDayOfMonth(1)).toInt()+1
    val monthly=monthCount in 2..12&&days>31
    val buckets=if(monthly)monthCount else minOf(days,7L).toInt()
    val sums=(0 until buckets).map{i->ps.filter{v->val d=date(v.optString("date"));if(monthly)java.time.temporal.ChronoUnit.MONTHS.between(from.withDayOfMonth(1),d.withDayOfMonth(1)).toInt()==i else (java.time.temporal.ChronoUnit.DAYS.between(from,d)*buckets/days).toInt()==i}.sumOf{netIncome(it)}}
    val low=minOf(0L,sums.minOrNull()?:0L).toDouble()
    val high=maxOf(1L,sums.maxOrNull()?:1L).toDouble()
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Доход после аренды",style=MaterialTheme.typography.titleMedium)
        Text(rub(total),style=MaterialTheme.typography.headlineLarge,color=if(total<0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        Text("Всего поступлений: "+rub(gross))
        Divider()
        Text("Групповые абонементы: "+rub(groups))
        if(soloMembership!=0L)Text("Индивидуальные абонементы: "+rub(soloMembership))
        Text("Зарплата: "+rub(salary))
        Text("Индивидуальные разовые: "+rub(solo))
        if(oneOff!=0L)Text("Разовые групповые: "+rub(oneOff))
        if(other!=0L)Text("Другие поступления: "+rub(other))
        Text("Аренда: −"+rub(rent),color=MaterialTheme.colorScheme.error)
        Text("Индивидуальные после аренды: "+rub(solo+soloMembership-rent))
        Canvas(Modifier.fillMaxWidth().height(100.dp)){
            val step=size.width/buckets
            val zero=(size.height*high/(high-low)).toFloat()
            drawLine(Color.Gray,Offset(0f,zero),Offset(size.width,zero),strokeWidth=1.dp.toPx())
            sums.forEachIndexed{i,v->
                val pos=(size.height*(high-v.toDouble())/(high-low)).toFloat()
                val h=kotlin.math.abs(zero-pos)
                if(h>0f)drawRect(if(v>=0)Color(0xFF24966B) else Color(0xFFE18A72),Offset(i*step+step*.15f,minOf(zero,pos)),Size(step*.7f,h))
            }
        }
        if(monthly){
            Row(Modifier.fillMaxWidth()){(0 until buckets).forEach{i->Text("%02d".format(from.plusMonths(i.toLong()).monthValue),Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,textAlign=androidx.compose.ui.text.style.TextAlign.Center)}}
            sums.forEachIndexed{i,v->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(from.plusMonths(i.toLong()).format(java.time.format.DateTimeFormatter.ofPattern("LLL yyyy",java.util.Locale("ru"))),style=MaterialTheme.typography.bodySmall);Text(rub(v),style=MaterialTheme.typography.bodySmall)}}
        }
        Text("Доход за выбранный период с учётом аренды",style=MaterialTheme.typography.bodySmall)
    }}
}

private fun photoFile(c:Context,key:String):File?{
    if(!key.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")))return null
    return File(File(c.filesDir,"student_photos"),"$key.jpg")
}
private fun writePhoto(c:Context,bytes:ByteArray):String{
    require(bytes.size in 1..600000)
    val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts)
    require(opts.outWidth in 1..640 && opts.outHeight in 1..640 && opts.outMimeType=="image/jpeg")
    val key=java.util.UUID.randomUUID().toString()
    val f=photoFile(c,key)!!
    f.parentFile?.mkdirs()
    try{f.writeBytes(bytes)}catch(e:Exception){f.delete();throw e}
    return key
}
private fun importPhoto(c:Context,uri:Uri):String{
    val bitmap=if(Build.VERSION.SDK_INT>=28){
        android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.contentResolver,uri)){decoder,info,_->
            val w=info.size.width;val h=info.size.height
            require(w>0&&h>0)
            val scale=minOf(1f,640f/maxOf(w,h))
            decoder.setTargetSize((w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1))
            decoder.allocator=android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }else{
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        c.contentResolver.openInputStream(uri)!!.use{BitmapFactory.decodeStream(it,null,bounds)}
        require(bounds.outWidth>0&&bounds.outHeight>0)
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>1280)sample*=2
        val b=c.contentResolver.openInputStream(uri)!!.use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})}?:error("Invalid image")
        val scale=minOf(1f,640f/maxOf(b.width,b.height))
        if(scale<1f)Bitmap.createScaledBitmap(b,(b.width*scale).toInt().coerceAtLeast(1),(b.height*scale).toInt().coerceAtLeast(1),true).also{if(it!==b)b.recycle()} else b
    }
    try{
        val out=ByteArrayOutputStream()
        require(bitmap.compress(Bitmap.CompressFormat.JPEG,82,out))
        return writePhoto(c,out.toByteArray())
    }finally{bitmap.recycle()}
}
private fun restorePhotos(c:Context,obj:JSONObject){
    val photos=obj.optJSONObject("photos")?:JSONObject()
    val written=mutableListOf<String>()
    try{
        arr(obj.getJSONArray("clients")).forEach{x->
            val old=x.optString("photo")
            if(old.isNotBlank()){
                require(photoFile(c,old)!=null&&photos.has(old))
                val raw=photos.getString(old);require(raw.length<=810000)
                val key=writePhoto(c,Base64.decode(raw,Base64.NO_WRAP))
                written.add(key);x.put("photo",key)
            }
        }
    }catch(e:Exception){written.forEach{photoFile(c,it)?.delete()};throw e}
}
private fun cleanPhotos(c:Context,clients:List<JSONObject>){
    val keep=clients.map{it.optString("photo")+".jpg"}.toSet()
    File(c.filesDir,"student_photos").listFiles()?.filter{it.isFile&&it.name.endsWith(".jpg")&&it.name !in keep}?.forEach{it.delete()}
}
@Composable private fun StudentPhoto(c:Context,key:String){
    val b=produceState<Bitmap?>(null,key){value=null;value=withContext(Dispatchers.IO){if(key.isBlank())null else runCatching{photoFile(c,key)?.let{BitmapFactory.decodeFile(it.path,BitmapFactory.Options().apply{inSampleSize=4})}}.getOrNull()}}.value
    if(b!=null)Image(b.asImageBitmap(),"Фото ученика",Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),contentScale=ContentScale.Crop)
    else Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.secondaryContainer),contentAlignment=Alignment.Center){Text("Фото",style=MaterialTheme.typography.labelSmall)}
}
private fun entries(x:JSONObject,key:String)=arr(x.optJSONArray(key)?:JSONArray())
private fun putEntry(x:JSONObject,key:String,item:JSONObject){
    val id=item.optString("id").ifBlank{java.util.UUID.randomUUID().toString()}
    item.put("id",id)
    x.put(key,JSONArray(entries(x,key).filterNot{it.optString("id")==id}+item))
}
private fun removeEntry(x:JSONObject,key:String,id:String){x.put(key,JSONArray(entries(x,key).filterNot{it.optString("id")==id}))}
private fun grams(s:String):Long?=s.trim().replace(',','.').toBigDecimalOrNull()?.let{runCatching{it.movePointRight(3).longValueExact()}.getOrNull()}?.takeIf{it in 1..500000}
private fun kg(n:Long)=java.math.BigDecimal.valueOf(n,3).stripTrailingZeros().toPlainString().replace('.',',')+" кг"
private fun participants(event:JSONObject):Set<Long>{
    val a=event.optJSONArray("athletes")?:JSONArray()
    return (0 until a.length()).map{a.optLong(it)}.filter{it>0}.toSet()
}
private fun competitionStatus(v:JSONObject)=when(v.optString("status","planned")){"done"->"Завершено";"canceled"->"Отменено";else->"Запланировано"}
private val skillLabels=listOf("Стойка и перемещения","Удары руками","Удары ногами","Колени и локти","Клинч","Защита")
private val shortSkills=listOf("Стойка","Руки","Ноги","Колени/локти","Клинч","Защита")
private fun scores(v:JSONObject):List<Int>{
    val a=v.optJSONArray("scores")?:JSONArray()
    return (0..5).map{a.optInt(it,0).coerceIn(0,5)}
}
@Composable private fun WeightGraph(values:List<JSONObject>){
    val points=values.sortedBy{it.optString("date")}.takeLast(60)
    if(points.isEmpty()){Text("Нет измерений");return}
    val numbers=points.map{it.optLong("grams")}
    val low=numbers.minOrNull()?:0L;val high=numbers.maxOrNull()?:0L
    val pad=maxOf(100L,(high-low)/10)
    val lo=low-pad;val hi=high+pad
    val start=date(points.first().optString("date"))
    val span=java.time.temporal.ChronoUnit.DAYS.between(start,date(points.last().optString("date"))).coerceAtLeast(1)
    val ink=MaterialTheme.colorScheme.primary;val grid=MaterialTheme.colorScheme.outlineVariant
    CoachCard(Modifier.fillMaxWidth()){
        Column(Modifier.padding(12.dp)){
            Text("Последнее измерение",style=MaterialTheme.typography.labelMedium)
            Text(kg(numbers.last()),style=MaterialTheme.typography.headlineMedium)
            if(points.size>1)Text("Диапазон: "+kg(low)+" — "+kg(high),style=MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().height(160.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.fillMaxHeight().padding(vertical=10.dp),verticalArrangement=Arrangement.SpaceBetween){
                Text(kg(hi),style=MaterialTheme.typography.labelSmall)
                Text(kg((hi+lo)/2),style=MaterialTheme.typography.labelSmall)
                Text(kg(lo),style=MaterialTheme.typography.labelSmall)
            }
            Canvas(Modifier.weight(1f).fillMaxHeight().padding(horizontal=8.dp,vertical=10.dp)){
                for(i in 0..4){val y=size.height*i/4f;drawLine(grid,Offset(0f,y),Offset(size.width,y),strokeWidth=1.dp.toPx())}
                val coords=points.map{p->
                    val fraction=java.time.temporal.ChronoUnit.DAYS.between(start,date(p.optString("date"))).toFloat()/span.toFloat()
                    Offset(if(points.size==1)size.width/2 else size.width*fraction,(hi-p.optLong("grams")).toFloat()/(hi-lo).toFloat()*size.height)
                }
                coords.zipWithNext().forEach{(a,b)->drawLine(ink,a,b,strokeWidth=2.dp.toPx())}
                coords.forEach{drawCircle(ink,3.5.dp.toPx(),it)}
            }}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(points.first().optString("date"),style=MaterialTheme.typography.bodySmall);if(points.size>1)Text(points.last().optString("date"),style=MaterialTheme.typography.bodySmall)}
            if(values.size>60)Text("Последние 60 измерений",style=MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable private fun SkillRadar(values:List<Int>,previous:List<Int>?){
    val color=MaterialTheme.colorScheme.primary
    val grid=MaterialTheme.colorScheme.outlineVariant
    val textColor=MaterialTheme.colorScheme.onSurface.toArgb()
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
        Canvas(Modifier.fillMaxWidth().height(234.dp)){
            val center=Offset(size.width/2,size.height/2)
            val radius=minOf(size.width,size.height)*0.32f
            fun point(i:Int,f:Float):Offset{
                val ang=(i*60.0-90.0)*Math.PI/180
                return Offset(center.x+cos(ang).toFloat()*radius*f,center.y+sin(ang).toFloat()*radius*f)
            }
            fun polygon(v:List<Int>):Path=Path().apply{v.forEachIndexed{i,n->val p=point(i,n/5f);if(i==0)moveTo(p.x,p.y)else lineTo(p.x,p.y)};close()}
            for(n in 1..5)drawPath(polygon(List(6){n}),grid,style=Stroke(1.dp.toPx()))
            for(i in 0..5)drawLine(grid,center,point(i,1f),strokeWidth=1.dp.toPx())
            if(previous!=null&&previous.all{it in 1..5})drawPath(polygon(previous),Color(0xFF88939F),style=Stroke(1.5.dp.toPx()))
            if(values.all{it in 1..5}){
                drawPath(polygon(values),color.copy(alpha=.22f));drawPath(polygon(values),color,style=Stroke(2.dp.toPx()))
                values.forEachIndexed{i,n->drawCircle(color,3.dp.toPx(),point(i,n/5f))}
            }
            val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{this.color=textColor;textSize=11.sp.toPx();textAlign=android.graphics.Paint.Align.CENTER}
            shortSkills.forEachIndexed{i,label->
                val p=point(i,1.35f)
                drawContext.canvas.nativeCanvas.drawText(label,p.x,p.y-(paint.ascent()+paint.descent())/2,paint)
            }
        }
        Text("Текущая оценка: 1–5",color=color,style=MaterialTheme.typography.bodySmall)
        if(previous!=null)Text("Серый контур — предыдущая оценка",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
    }}
}
@Composable private fun AthleteDiary(db:DB,x:JSONObject,onBack:()->Unit,onSave:()->Unit,onInjury:()->Unit){
    val c=LocalContext.current
    var section by remember(x.optLong("id")){mutableStateOf(0)}
    var noteEdit by remember(x.optLong("id")){mutableStateOf<JSONObject?>(null)}
    var weightEdit by remember(x.optLong("id")){mutableStateOf<JSONObject?>(null)}
    var skillEdit by remember(x.optLong("id")){mutableStateOf<JSONObject?>(null)}
    var removing by remember(x.optLong("id")){mutableStateOf<Pair<String,JSONObject>?>(null)}
    var assessmentId by remember(x.optLong("id")){mutableStateOf("")}
    val readings=remember(db.revision,x){entries(x,"weights").sortedByDescending{it.optString("date")}}
    val notes=remember(db.revision,x){entries(x,"diary").sortedByDescending{it.optString("date")}}
    val assessments=remember(db.revision,x){entries(x,"skills").sortedBy{it.optString("date")}}
    TextButton(onClick=onBack){Text("← Все спортсмены")}
    Row(verticalAlignment=Alignment.CenterVertically){StudentPhoto(c,x.optString("photo"));Spacer(Modifier.width(10.dp));Column{Text(x.optString("name"),style=MaterialTheme.typography.headlineSmall);Text(x.optString("group"))}}
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("Дневник","Вес","Навыки","Соревнования").forEachIndexed{i,t->FilterChip(selected=section==i,onClick={section=i},label={Text(t)})}
    }
    when(section){
        0->{
            val active=entries(x,"injuries").count{!it.optBoolean("closed")}
            OutlinedButton(onClick=onInjury){Text("Журнал травм и ограничений"+if(active>0)" ($active)" else "")}
            Button(onClick={noteEdit=JSONObject()}){Text("+ Запись тренера")}
            if(notes.isEmpty())Text("Нет записей. Здесь удобно сохранять наблюдения о технике и подготовке.")
            notes.forEach{v->CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                Text(v.optString("date"),style=MaterialTheme.typography.labelMedium)
                Text(v.optString("text"))
                Row{TextButton(onClick={noteEdit=v}){Text("Изменить")};TextButton(onClick={removing="diary" to v}){Text("Удалить")}}
            }}}
        }
        1->{
            Button(onClick={weightEdit=JSONObject()}){Text("+ Измерение")}
            WeightGraph(readings)
            Text("История измерений",style=MaterialTheme.typography.titleMedium)
            readings.forEach{v->CoachCard(Modifier.fillMaxWidth()){Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text(kg(v.optLong("grams")),style=MaterialTheme.typography.titleMedium);Text(v.optString("date"));if(v.optString("notes").isNotBlank())Text(v.optString("notes"))}
                TextButton(onClick={weightEdit=v}){Text("Изм.")};TextButton(onClick={removing="weights" to v}){Text("Удалить")}
            }}}
        }
        2->{
            Button(onClick={skillEdit=JSONObject()}){Text("+ Оценка навыков")}
            val selected=assessments.firstOrNull{it.optString("id")==assessmentId}?:assessments.lastOrNull()
            if(selected==null)Text("Оценки выставляет тренер вручную. Нет автоматических оценок.")
            else{
                val idx=assessments.indexOf(selected)
                Text("Оценка: "+selected.optString("date"),style=MaterialTheme.typography.titleMedium)
                SkillRadar(scores(selected),assessments.getOrNull(idx-1)?.let{scores(it)})
                skillLabels.forEachIndexed{i,t->Text(t+": "+scores(selected)[i]+"/5")}
                if(selected.optString("notes").isNotBlank())Text(selected.optString("notes"))
                Text("История оценок",style=MaterialTheme.typography.titleMedium)
                assessments.asReversed().forEach{v->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    TextButton(onClick={assessmentId=v.optString("id")},modifier=Modifier.weight(1f)){Text(v.optString("date"))}
                    TextButton(onClick={skillEdit=v}){Text("Изм.")};TextButton(onClick={removing="skills" to v}){Text("Удалить")}
                }}
            }
        }
        3->{
            val events=db.competitions.filter{x.optLong("id") in participants(it)}.sortedByDescending{it.optString("date")}
            if(events.isEmpty())Text("Нет соревнований. Добавьте событие и выберите этого спортсмена в разделе «Соревнования».")
            events.forEach{v->CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                Text(v.optString("title"),style=MaterialTheme.typography.titleMedium)
                Text(v.optString("date")+" • "+competitionStatus(v))
                if(v.optString("place").isNotBlank())Text(v.optString("place"))
                if(v.optString("result").isNotBlank())Text("Результат: "+v.optString("result"))
                if(v.optString("notes").isNotBlank())Text(v.optString("notes"))
            }}}
        }
    }
    noteEdit?.let{v->var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())};var t by remember(v){mutableStateOf(v.optString("text"))}
        AlertDialog(onDismissRequest={noteEdit=null},title={Text("Запись тренера")},text={Column{DateButton("Дата",d){d=it};OutlinedTextField(t,{t=it},label={Text("Наблюдения")},minLines=3,maxLines=6)}},
            confirmButton={TextButton(enabled=d<=today()&&t.isNotBlank(),onClick={putEntry(x,"diary",copy(v).put("date",d.toString()).put("text",t.trim()));onSave();noteEdit=null}){Text("Сохранить")}},dismissButton={TextButton(onClick={noteEdit=null}){Text("Отмена")}})
    }
    weightEdit?.let{v->
        var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())}
        var amount by remember(v){mutableStateOf(if(v.has("grams"))kg(v.optLong("grams")).removeSuffix(" кг") else "")}
        var note by remember(v){mutableStateOf(v.optString("notes"))}
        val conflict=readings.any{it.optString("date")==d.toString()&&it.optString("id")!=v.optString("id")}
        AlertDialog(onDismissRequest={weightEdit=null},title={Text("Измерение веса")},text={Column{
            DateButton("Дата",d){d=it};OutlinedTextField(amount,{amount=it},label={Text("Вес, кг")},singleLine=true)
            OutlinedTextField(note,{note=it},label={Text("Заметка (необязательно)")})
            if(conflict)Text("Измерение на эту дату будет заменено.")
        }},confirmButton={TextButton(enabled=d<=today()&&grams(amount)!=null,onClick={
            x.put("weights",JSONArray(entries(x,"weights").filterNot{it.optString("date")==d.toString()||it.optString("id")==v.optString("id")}))
            putEntry(x,"weights",copy(v).put("date",d.toString()).put("grams",grams(amount)!!).put("notes",note));onSave();weightEdit=null
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={weightEdit=null}){Text("Отмена")}})
    }
    skillEdit?.let{v->SkillEditor(v,onClose={skillEdit=null},onSave={entry->putEntry(x,"skills",entry);assessmentId=entry.optString("id");onSave();skillEdit=null})}
    removing?.let{(key,v)->AlertDialog(onDismissRequest={removing=null},title={Text("Удалить запись?")},text={Text(v.optString("date")+" — запись будет удалена.")},
        confirmButton={TextButton(onClick={removeEntry(x,key,v.optString("id"));onSave();removing=null}){Text("Удалить")}},dismissButton={TextButton(onClick={removing=null}){Text("Отмена")}})}
}
@Composable private fun SkillEditor(v:JSONObject,onClose:()->Unit,onSave:(JSONObject)->Unit){
    var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())}
    var values by remember(v){mutableStateOf(scores(v))}
    var note by remember(v){mutableStateOf(v.optString("notes"))}
    AlertDialog(onDismissRequest=onClose,title={Text("Оценка технических навыков")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState())){
        DateButton("Дата",d){d=it}
        Text("1 — начальный уровень, 5 — уверенное владение. Это субъективная оценка тренера.")
        skillLabels.forEachIndexed{i,t->
            Text(t,style=MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                (1..5).forEach{n->FilterChip(selected=values[i]==n,onClick={values=values.mapIndexed{j,old->if(j==i)n else old}},label={Text(n.toString())})}
            }
        }
        OutlinedTextField(note,{note=it},label={Text("Комментарий")})
    }},confirmButton={TextButton(enabled=d<=today()&&values.all{it in 1..5},onClick={onSave(copy(v).put("date",d.toString()).put("scores",JSONArray(values)).put("notes",note))}){Text("Сохранить")}},dismissButton={TextButton(onClick=onClose){Text("Отмена")}})
}
@Composable private fun InjuryJournal(db:DB,x:JSONObject,onClose:()->Unit,onSave:()->Unit){
    var editing by remember(x.optLong("id")){mutableStateOf<JSONObject?>(null)}
    var deleting by remember(x.optLong("id")){mutableStateOf<JSONObject?>(null)}
    val items=remember(db.revision,x){entries(x,"injuries").sortedByDescending{it.optString("date")}}
    if(editing==null&&deleting==null)AlertDialog(onDismissRequest=onClose,title={Text("Травмы и ограничения: "+x.optString("name"))},text={
        Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Журнал наблюдений и известных ограничений. Закрытие записи не является медицинским допуском.",style=MaterialTheme.typography.bodySmall)
            Button(onClick={editing=JSONObject()}){Text("+ Запись")}
            if(items.isEmpty())Text("Нет записей")
            items.forEach{v->CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                Text(v.optString("title"),style=MaterialTheme.typography.titleMedium)
                Text(v.optString("date")+" • "+if(v.optBoolean("closed"))"Запись закрыта" else "Действующая запись")
                if(v.optString("restriction").isNotBlank())Text("Ограничения: "+v.optString("restriction"))
                if(v.optString("notes").isNotBlank())Text(v.optString("notes"))
                Row{TextButton(onClick={editing=v}){Text("Изменить")};TextButton(onClick={deleting=v}){Text("Удалить")}}
            }}}
        }
    },confirmButton={TextButton(onClick=onClose){Text("Закрыть")}})
    editing?.let{v->
        var title by remember(v){mutableStateOf(v.optString("title"))}
        var restriction by remember(v){mutableStateOf(v.optString("restriction"))}
        var note by remember(v){mutableStateOf(v.optString("notes"))}
        var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())}
        var closed by remember(v){mutableStateOf(v.optBoolean("closed"))}
        AlertDialog(onDismissRequest={editing=null},title={Text("Запись о травме или ограничении")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState())){
            DateButton("Дата",d){d=it}
            OutlinedTextField(title,{title=it},label={Text("Описание")})
            OutlinedTextField(restriction,{restriction=it},label={Text("Известные ограничения")})
            OutlinedTextField(note,{note=it},label={Text("Комментарий")})
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=closed,onCheckedChange={closed=it});Text("Закрыть запись")}
        }},confirmButton={TextButton(enabled=title.isNotBlank()&&d<=today(),onClick={putEntry(x,"injuries",copy(v).put("title",title.trim()).put("restriction",restriction).put("notes",note).put("date",d.toString()).put("closed",closed));onSave();editing=null}){Text("Сохранить")}},dismissButton={TextButton(onClick={editing=null}){Text("Отмена")}})
    }
    deleting?.let{v->AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить запись?")},text={Text(v.optString("title"))},confirmButton={TextButton(onClick={removeEntry(x,"injuries",v.optString("id"));onSave();deleting=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
}
@Composable private fun CompetitionsScreen(db:DB,group:String,onSave:()->Unit){
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    var filter by remember { mutableStateOf("all") }
    val events=remember(db.revision,db,group,filter){db.competitions.filter{v->
        (filter=="all"||v.optString("status","planned")==filter)&&(group=="Все"||db.clients.any{x->x.optString("group")==group&&x.optLong("id") in participants(v)})
    }.sortedWith(compareBy<JSONObject>{it.optString("status","planned")!="planned"}.thenBy{it.optString("date")})}
    Button(onClick={editing=JSONObject()}){Text("+ Соревнование")}
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        listOf("all" to "Все","planned" to "Запланировано","done" to "Завершено","canceled" to "Отменено").forEach{(id,t)->FilterChip(selected=filter==id,onClick={filter=id},label={Text(t)})}
    }
    if(events.isEmpty())Text("Нет соревнований")
    events.forEach{v->
        CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(v.optString("title"),style=MaterialTheme.typography.titleLarge)
            Text(v.optString("date")+" • "+competitionStatus(v))
            if(v.optString("status","planned")=="planned"&&date(v.optString("date"))>=today())Text("Дней до старта: "+java.time.temporal.ChronoUnit.DAYS.between(today(),date(v.optString("date"))),color=MaterialTheme.colorScheme.primary)
            if(v.optString("place").isNotBlank())Text(v.optString("place"))
            val names=db.clients.filter{it.optLong("id") in participants(v)}.map{it.optString("name")}
            Text("Участники: "+names.joinToString(", ").ifBlank{"не выбраны"})
            if(v.optString("notes").isNotBlank())Text(v.optString("notes"))
            if(v.optString("result").isNotBlank())Text("Результат: "+v.optString("result"))
            Row{TextButton(onClick={editing=v}){Text("Изменить")};TextButton(onClick={deleting=v}){Text("Удалить")}}
        }}
    }
    editing?.let{v->
        var title by remember(v){mutableStateOf(v.optString("title"))}
        var place by remember(v){mutableStateOf(v.optString("place"))}
        var note by remember(v){mutableStateOf(v.optString("notes"))}
        var result by remember(v){mutableStateOf(v.optString("result"))}
        var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())}
        var status by remember(v){mutableStateOf(v.optString("status","planned"))}
        var selected by remember(v){mutableStateOf(participants(v))}
        AlertDialog(onDismissRequest={editing=null},title={Text("Соревнование")},text={Column(Modifier.heightIn(max=460.dp).verticalScroll(rememberScrollState())){
            OutlinedTextField(title,{title=it},label={Text("Название")})
            DateButton("Дата",d){d=it}
            OutlinedTextField(place,{place=it},label={Text("Место")})
            Row(Modifier.horizontalScroll(rememberScrollState())){listOf("planned" to "План","done" to "Завершено","canceled" to "Отмена").forEach{(id,t)->FilterChip(selected=status==id,onClick={status=id},label={Text(t)})}}
            Text("Спортсмены",style=MaterialTheme.typography.titleMedium)
            val athletes=db.clients.filter{(db.active(it)&&it.optBoolean("competitor"))||it.optLong("id") in selected}.sortedBy{it.optString("name")}
            if(athletes.isEmpty())Text("Нет отмеченных выступающих спортсменов")
            athletes.forEach{x->val id=x.optLong("id");Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=id in selected,onCheckedChange={selected=if(it)selected+id else selected-id});Text(x.optString("name")+" • "+x.optString("group"))}}
            OutlinedTextField(note,{note=it},label={Text("Заметки")})
            OutlinedTextField(result,{result=it},label={Text("Результаты / итоги")})
        }},confirmButton={TextButton(enabled=title.isNotBlank()&&(status!="done"||d<=today()),onClick={
            val z=copy(v);if(!z.has("id"))z.put("id",java.util.UUID.randomUUID().toString())
            z.put("title",title.trim()).put("date",d.toString()).put("place",place).put("notes",note).put("result",result).put("status",status).put("athletes",JSONArray(selected.toList()))
            if(v.has("id"))db.competitions[db.competitions.indexOf(v)]=z else db.competitions.add(z)
            onSave();editing=null
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={editing=null}){Text("Отмена")}})
    }
    deleting?.let{v->AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить соревнование?")},text={Text(v.optString("title"))},confirmButton={TextButton(onClick={db.competitions.remove(v);onSave();deleting=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
}

private fun planAudience(v:JSONObject)=if(v.optString("audience")=="individual")v.optString("clientName","Индивидуально") else v.optString("group")
private fun planRule(db:DB,v:JSONObject)=if(v.optString("audience")=="individual")null else db.canceled(v.optString("group"),date(v.optString("date")))
private fun planDate(db:DB,v:JSONObject)=planRule(db,v)?.let{db.target(it)}?:date(v.optString("date"))
private fun planCanceled(db:DB,v:JSONObject)=v.optString("status")=="canceled"||(planRule(db,v)?.let{db.target(it)==null}==true)
private fun planState(db:DB,v:JSONObject)=when{planCanceled(db,v)->"Отменена";v.optString("status")=="done"->"Проведена";else->"Запланирована"}
private fun planDuration(v:JSONObject)=v.optInt("warmMinutes")+v.optInt("mainMinutes")+v.optInt("coolMinutes")
@Composable private fun PlannerScreen(db:DB,group:String,seedDay:LocalDate,onSave:()->Unit){
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    var filter by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    var limit by remember(filter,group,query){mutableStateOf(30)}
    val plans=remember(db.revision,db,group,filter,query){db.plans.filter{v->
        (group=="Все"||v.optString("group")==group)&&
        (query.isBlank()||v.optString("title").contains(query,true)||v.optString("goal").contains(query,true)||planAudience(v).contains(query,true))&&
        when(filter){"upcoming"->!planCanceled(db,v)&&v.optString("status")!="done"&&planDate(db,v)>=today();"done"->!planCanceled(db,v)&&v.optString("status")=="done";"canceled"->planCanceled(db,v);else->true}
    }.sortedWith(compareBy<JSONObject>{planDate(db,it)<today()}.thenBy{if(planDate(db,it)>=today())planDate(db,it).toEpochDay() else -planDate(db,it).toEpochDay()})}
    Button(onClick={editing=JSONObject().put("date",seedDay.toString()).put("group",if(group=="Все")"" else group)}){Text("+ План тренировки")}
    OutlinedTextField(query,{query=it},label={Text("Поиск по планам")},singleLine=true,modifier=Modifier.fillMaxWidth())
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        listOf("all" to "Все","upcoming" to "Предстоящие","done" to "Проведённые","canceled" to "Отменённые").forEach{(id,t)->FilterChip(selected=filter==id,onClick={filter=id},label={Text(t)})}
    }
    if(plans.isEmpty())Text("Нет планов тренировок")
    plans.take(limit).forEach{v->
        CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(v.optString("title"),style=MaterialTheme.typography.titleLarge)
            Text(planDate(db,v).toString()+" • "+planAudience(v)+" • "+planState(db,v))
            if(planDate(db,v)!=date(v.optString("date")))Text("Перенос с "+v.optString("date"),color=MaterialTheme.colorScheme.primary)
            if(v.optString("audience")!="individual"&&!db.isTraining(v.optString("group"),planDate(db,v))&&!planCanceled(db,v))Text("Вне обычного расписания",style=MaterialTheme.typography.bodySmall)
            if(planDuration(v)>0)Text("Продолжительность: "+planDuration(v)+" мин")
            if(v.optString("goal").isNotBlank())Text("Цель: "+v.optString("goal"))
            listOf(Triple("Разминка","warm","warmMinutes"),Triple("Основная часть","main","mainMinutes"),Triple("Заминка","cool","coolMinutes")).forEach{(label,key,minKey)->
                if(v.optString(key).isNotBlank()||v.optInt(minKey)>0){
                    Text(label+(if(v.optInt(minKey)>0)" • "+v.optInt(minKey)+" мин" else ""),style=MaterialTheme.typography.titleSmall)
                    if(v.optString(key).isNotBlank())Text(v.optString(key))
                }
            }
            if(v.optString("notes").isNotBlank())Text("Заметки: "+v.optString("notes"))
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TextButton(onClick={editing=v}){Text("Изменить")}
                TextButton(onClick={
                    val z=copy(v);z.remove("id");z.put("status","planned").put("notes","").put("date",maxOf(today(),planDate(db,v).plusDays(1)).toString());editing=z
                }){Text("Копировать")}
                TextButton(onClick={deleting=v}){Text("Удалить")}
            }
            if(!planCanceled(db,v)&&planDate(db,v)<=today())TextButton(onClick={v.put("status",if(v.optString("status")=="done")"planned" else "done");onSave()}){Text(if(v.optString("status")=="done")"Вернуть в план" else "Отметить проведённой")}
        }}
    }
    if(plans.size>limit)TextButton(onClick={limit+=30}){Text("Показать ещё ("+(plans.size-limit)+")")}
    editing?.let{v->PlanEditor(db,v,onClose={editing=null},onSave={z->
        if(v.has("id"))db.plans[db.plans.indexOf(v)]=z else db.plans.add(z)
        onSave();editing=null
    })}
    deleting?.let{v->AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить план?")},text={Text(v.optString("title")+" — посещения и абонементы не изменятся.")},confirmButton={TextButton(onClick={db.plans.remove(v);onSave();deleting=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
}
private fun minutes(s:String):Int?=if(s.isBlank())0 else s.trim().toIntOrNull()?.takeIf{it in 0..600}
@Composable private fun PlanEditor(db:DB,v:JSONObject,onClose:()->Unit,onSave:(JSONObject)->Unit){
    var title by remember(v){mutableStateOf(v.optString("title"))}
    var goal by remember(v){mutableStateOf(v.optString("goal"))}
    var audience by remember(v){mutableStateOf(v.optString("audience","group"))}
    var g by remember(v){mutableStateOf(v.optString("group"))}
    var person by remember(v){mutableStateOf(v.optLong("clientId",-1))}
    var personSearch by remember(v){mutableStateOf("")}
    var d by remember(v){mutableStateOf(if(v.has("date"))date(v.optString("date"))else today())}
    var warm by remember(v){mutableStateOf(v.optString("warm"))}
    var main by remember(v){mutableStateOf(v.optString("main"))}
    var cool by remember(v){mutableStateOf(v.optString("cool"))}
    var warmMin by remember(v){mutableStateOf(v.optInt("warmMinutes").takeIf{it>0}?.toString().orEmpty())}
    var mainMin by remember(v){mutableStateOf(v.optInt("mainMinutes").takeIf{it>0}?.toString().orEmpty())}
    var coolMin by remember(v){mutableStateOf(v.optInt("coolMinutes").takeIf{it>0}?.toString().orEmpty())}
    var note by remember(v){mutableStateOf(v.optString("notes"))}
    var status by remember(v){mutableStateOf(v.optString("status","planned"))}
    val client=db.clients.firstOrNull{it.optLong("id")==person}
    val groups=(db.groups.keys().asSequence().toList()+db.clients.filter{db.active(it)&&!it.optBoolean("individualOnly")}.map{it.optString("group")}).filter{it.isNotBlank()&&it!="Индивидуальные"}.distinct().sorted()
    AlertDialog(onDismissRequest=onClose,title={Text("План тренировки")},text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(5.dp)){
        OutlinedTextField(title,{title=it},label={Text("Название / тема")},singleLine=true)
        DateButton("Дата",d){d=it}
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){FilterChip(selected=audience=="group",onClick={audience="group"},label={Text("Группа")});FilterChip(selected=audience=="individual",onClick={audience="individual"},label={Text("Индивидуально")})}
        if(audience=="group"){
            OutlinedTextField(g,{g=it},label={Text("Группа")},singleLine=true)
            Row(Modifier.horizontalScroll(rememberScrollState())){groups.forEach{n->FilterChip(selected=g==n,onClick={g=n},label={Text(n)})}}
        }else{
            if(client!=null)Text("Ученик: "+client.optString("name"))
            OutlinedTextField(personSearch,{personSearch=it},label={Text("Поиск ученика")},singleLine=true)
            db.clients.filter{db.active(it)&&it.optString("name").contains(personSearch,true)}.sortedBy{it.optString("name")}.take(15).forEach{x->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=person==x.optLong("id"),onClick={person=x.optLong("id")});Text(x.optString("name"))}}
        }
        OutlinedTextField(goal,{goal=it},label={Text("Цель")})
        Text("Разминка",style=MaterialTheme.typography.titleMedium)
        OutlinedTextField(warm,{warm=it},label={Text("Упражнения, подходы, интервалы")},minLines=2,maxLines=5)
        OutlinedTextField(warmMin,{warmMin=it},label={Text("Минуты (необязательно)")},singleLine=true)
        Text("Основная часть",style=MaterialTheme.typography.titleMedium)
        OutlinedTextField(main,{main=it},label={Text("Упражнения, раунды, задания")},minLines=2,maxLines=6)
        OutlinedTextField(mainMin,{mainMin=it},label={Text("Минуты (необязательно)")},singleLine=true)
        Text("Заминка",style=MaterialTheme.typography.titleMedium)
        OutlinedTextField(cool,{cool=it},label={Text("Упражнения")},minLines=2,maxLines=5)
        OutlinedTextField(coolMin,{coolMin=it},label={Text("Минуты (необязательно)")},singleLine=true)
        Text("Всего: "+((minutes(warmMin)?:0)+(minutes(mainMin)?:0)+(minutes(coolMin)?:0))+" мин")
        Row(Modifier.horizontalScroll(rememberScrollState())){listOf("planned" to "План","done" to "Проведена","canceled" to "Отмена").forEach{(k,t)->FilterChip(selected=status==k,onClick={status=k},label={Text(t)})}}
        OutlinedTextField(note,{note=it},label={Text("Заметки тренера")},maxLines=5)
        Text("План не меняет списания и посещения.",style=MaterialTheme.typography.bodySmall)
    }},confirmButton={TextButton(enabled=title.isNotBlank()&&(if(audience=="group")g.trim().isNotBlank()&&g.trim()!="Все" else client!=null)&&listOf(warmMin,mainMin,coolMin).all{minutes(it)!=null}&&(status!="done"||d<=today()),onClick={
        val z=copy(v);if(!z.has("id"))z.put("id",java.util.UUID.randomUUID().toString())
        z.put("title",title.trim()).put("goal",goal).put("audience",audience).put("group",if(audience=="group")g.trim() else client!!.optString("group")).put("date",d.toString()).put("warm",warm).put("main",main).put("cool",cool).put("warmMinutes",minutes(warmMin)!!).put("mainMinutes",minutes(mainMin)!!).put("coolMinutes",minutes(coolMin)!!).put("notes",note).put("status",status)
        if(audience=="individual")z.put("clientId",person).put("clientName",client!!.optString("name")) else {z.remove("clientId");z.remove("clientName")}
        onSave(z)
    }){Text("Сохранить")}},dismissButton={TextButton(onClick=onClose){Text("Отмена")}})
}
private fun joinedOn(x:JSONObject):LocalDate=runCatching{
    val id=x.optLong("id");require(id>1_000_000_000_000L)
    Instant.ofEpochMilli(id).atZone(ZoneId.systemDefault()).toLocalDate()
}.getOrElse{date(x.optString("start"))}
private fun lastVisit(db:DB,x:JSONObject,individual:LocalDate?):LocalDate?{
    val h=db.history(x)
    val groupVisits=h.keys().asSequence().filter{k->h.optJSONObject(k)?.optString("status")=="yes"}.map{date(it)}.filter{it<=today()}.toList()
    return (groupVisits+listOfNotNull(individual)).maxOrNull()
}
private fun lastContact(x:JSONObject)=entries(x,"contacts19").maxByOrNull{it.optString("date")}
private fun recordContact(x:JSONObject,note:String){putEntry(x,"contacts19",JSONObject().put("date",today().toString()).put("notes",note))}
private data class Attention(val pupil:JSONObject,val last:LocalDate?,val reasons:List<String>,val missed:Int)
private fun retentionList(db:DB,group:String):List<Attention>{
    val individualByClient=(db.payments+db.unpaidIndividual).filter{it.optBoolean("individual")&&it.optLong("clientId",-1)>0&&date(it.optString("date"))<=today()}.groupBy{it.optLong("clientId")}.mapValues{(_,rows)->rows.maxOf{date(it.optString("date"))}}
    return db.clients.filter{x->db.active(x)&&!x.optBoolean("frozen")&&(group=="Все"||x.optString("group")==group)}.mapNotNull{x->
        val h=db.history(x);val last=lastVisit(db,x,individualByClient[x.optLong("id")])
        val missed=h.keys().asSequence().filter{k->date(k)<today()}.sortedDescending().takeWhile{k->h.optJSONObject(k)?.optString("status")=="no"}.count()
        val since=last?:maxOf(joinedOn(x),date(x.optString("start")))
        val gap=java.time.temporal.ChronoUnit.DAYS.between(since,today())
        val reasons=mutableListOf<String>()
        if(!x.optBoolean("individualOnly")&&x.optInt("remaining")<=0&&date(x.optString("start"))<=today())reasons.add(if(x.optString("lastProcessed")==today().toString())"Последнее занятие сегодня" else "Абонемент закончился")
        if(gap>=db.retentionDays)reasons.add(if(last==null)"Нет отмеченных посещений за $gap дн." else "Не посещал $gap дн.")
        if(!x.optBoolean("individualOnly")&&missed>=db.retentionMisses)reasons.add("Пропусков подряд: "+missed)
        if(reasons.isEmpty())null else Attention(x,last,reasons,missed)
    }.sortedWith(compareByDescending<Attention>{it.reasons.size}.thenBy{it.last?:LocalDate.MIN}.thenBy{it.pupil.optString("name")})
}
@Composable private fun RetentionScreen(db:DB,group:String,onSave:()->Unit,onMessage:(Long,String?)->Unit){
    var query by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf<JSONObject?>(null) }
    var limit by remember(query,group){mutableStateOf(30)}
    val attention=remember(db.revision,db,group){retentionList(db,group)}
    val shown=attention.filter{it.pupil.optString("name").contains(query,true)}
    val current=db.clients.filter{db.active(it)&&(group=="Все"||it.optString("group")==group)}
    Text("Контроль удержания",style=MaterialTheme.typography.headlineSmall)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        CoachCard(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text("Активных анкет");Text(current.size.toString(),style=MaterialTheme.typography.headlineMedium)}}
        CoachCard(Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){Column(Modifier.padding(12.dp)){Text("Требуют внимания");Text(attention.size.toString(),style=MaterialTheme.typography.headlineMedium)}}
    }
    Text("Без посещений, дней")
    Row(Modifier.horizontalScroll(rememberScrollState())){listOf(7,14,21,30,60).forEach{n->FilterChip(selected=db.retentionDays==n,onClick={db.retentionDays=n;onSave()},label={Text(n.toString())})}}
    Text("Пропусков подряд")
    Row(Modifier.horizontalScroll(rememberScrollState())){listOf(1,2,3,4,5).forEach{n->FilterChip(selected=db.retentionMisses==n,onClick={db.retentionMisses=n;onSave()},label={Text(n.toString())})}}
    Text("Замороженные, архивные и удалённые анкеты исключены. Сегодняшний пропуск не учитывается до следующего дня.",style=MaterialTheme.typography.bodySmall)
    OutlinedTextField(query,{query=it},label={Text("Поиск ученика")},singleLine=true,modifier=Modifier.fillMaxWidth())
    if(shown.isEmpty())Text("Нет учеников по выбранным условиям")
    shown.take(limit).forEach{item->
        val x=item.pupil
        CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
            Text(x.optString("name"),style=MaterialTheme.typography.titleLarge)
            Text(x.optString("group"))
            item.reasons.forEach{Text(it,color=MaterialTheme.colorScheme.error)}
            Text("Последнее посещение: "+(item.last?.toString()?:"нет отметок"))
            val recent=lastContact(x)
            Text("Последний контакт: "+(recent?.optString("date")?:"нет записи"))
            if(recent!=null&&recent.optString("notes").isNotBlank())Text(recent.optString("notes"))
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TextButton(onClick={onMessage(x.optLong("id"),if(item.reasons.any{it.contains("Абонемент")||it.contains("Последнее занятие")})"renew" else "absence")}){Text("Сообщение")}
                TextButton(onClick={contact=x}){Text("Отметить контакт")}
            }
        }}
    }
    if(shown.size>limit)TextButton(onClick={limit+=30}){Text("Показать ещё ("+(shown.size-limit)+")")}
    contact?.let{x->
        var note by remember(x){mutableStateOf("")}
        AlertDialog(onDismissRequest={contact=null},title={Text("Контакт: "+x.optString("name"))},text={Column{
            Text("Сегодня: "+today());OutlinedTextField(note,{note=it},label={Text("О чём договорились (необязательно)")},minLines=2,maxLines=5)
            val history=entries(x,"contacts19").sortedByDescending{it.optString("date")}.take(5)
            if(history.isNotEmpty()){Text("Недавние контакты",style=MaterialTheme.typography.titleMedium);history.forEach{Text(it.optString("date")+" • "+it.optString("notes"))}}
        }},confirmButton={TextButton(onClick={recordContact(x,note);onSave();contact=null}){Text("Сохранить")}},dismissButton={TextButton(onClick={contact=null}){Text("Отмена")}})
    }
}

private fun defaultTemplates():JSONArray=JSONArray(listOf(
    JSONObject().put("id","renew").put("title","Продление абонемента").put("body","Здравствуйте! У {имя} заканчивается абонемент. Осталось занятий: {остаток}. Последнее занятие: {окончание}. Хотели бы продлить?"),
    JSONObject().put("id","absence").put("title","Пропуск тренировок").put("body","Здравствуйте! Давно не видели {имя} на тренировках. Всё ли в порядке? Подскажите, когда планируете вернуться?"),
    JSONObject().put("id","cancel").put("title","Изменение расписания").put("body","Здравствуйте! Тренировка группы «{группа}» на {дата} отменена или перенесена. Новую дату сообщу отдельно."),
    JSONObject().put("id","trial").put("title","Приглашение на пробное").put("body","Здравствуйте! Приглашаю {имя} на пробное занятие в группе «{группа}». Давайте согласуем удобную дату."),
    JSONObject().put("id","reminder").put("title","Напоминание о тренировке").put("body","Здравствуйте! Напоминаю о тренировке группы «{группа}». Будем рады видеть {имя}!")
))
private val messageTokens=listOf("{имя}","{группа}","{родитель}","{остаток}","{окончание}","{стоимость}","{дата}")
private fun fillTemplate(db:DB,t:String,x:JSONObject):String{
    val values=mapOf(
        "{имя}" to x.optString("name"),
        "{группа}" to x.optString("group"),
        "{родитель}" to x.optString("parentName").ifBlank{"родитель"},
        "{остаток}" to (if(x.optBoolean("individualOnly"))"—" else x.optInt("remaining").toString()),
        "{окончание}" to (db.end(x)?.toString()?:x.optString("lastProcessed").takeIf{it.isNotBlank()&&x.optInt("remaining")==0&&!x.optBoolean("individualOnly")}?: "уточняется"),
        "{стоимость}" to rub(x.optLong("price")),
        "{дата}" to today().toString()
    )
    return values.entries.fold(t){out,(k,v)->out.replace(k,v)}
}
private fun telegramUsername(value:String):String?{
    val s=value.trim()
    val name=runCatching{
        when{
            s.startsWith("@")->s.removePrefix("@")
            s.startsWith("http://")||s.startsWith("https://")->Uri.parse(s).let{u->if(u.host?.lowercase() in listOf("t.me","telegram.me","www.t.me"))u.pathSegments.singleOrNull() else null}
            s.startsWith("tg://")->Uri.parse(s).let{u->if(u.host=="resolve")u.getQueryParameter("domain") else null}
            else->s
        }
    }.getOrNull()?.trim()?:return null
    if(!name.matches(Regex("[A-Za-z0-9_]{1,64}"))||name.lowercase() in listOf("joinchat","share","addstickers","proxy","login","s","addemoji"))return null
    return name
}
private fun copyMessage(c:Context,body:String){
    val clip=ClipData.newPlainText("CoachFlow",body)
    if(Build.VERSION.SDK_INT>=33)clip.description.extras=android.os.PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true)}
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
private fun openTelegramDraft(c:Context,name:String,body:String):String{
    val uri=Uri.Builder().scheme("tg").authority("resolve").appendQueryParameter("domain",name).appendQueryParameter("text",body).build()
    return runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,uri));"Черновик открыт. Отправьте его вручную."}.getOrElse{
        copyMessage(c,body)
        runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/$name")))}
        "Текст скопирован. Откройте чат и вставьте сообщение."
    }
}
@Composable private fun MessageTemplates(db:DB,onSave:()->Unit,onUse:(String)->Unit){
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    val templates=remember(db.revision,db){db.templates.toList()}
    Text("Подготовьте шаблон, выберите ученика и отредактируйте сообщение перед отправкой.")
    Button(onClick={editing=JSONObject()}){Text("+ Шаблон")}
    TextButton(onClick={
        arr(defaultTemplates()).filter{v->db.templates.none{it.optString("id")==v.optString("id")}}.forEach{db.templates.add(it)};onSave()
    }){Text("Добавить недостающие стандартные")}
    if(templates.isEmpty())Text("Нет шаблонов")
    templates.forEach{v->CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
        Text(v.optString("title"),style=MaterialTheme.typography.titleLarge)
        Text(v.optString("body"))
        Row(Modifier.horizontalScroll(rememberScrollState())){
            TextButton(onClick={onUse(v.optString("id"))}){Text("Подготовить")}
            TextButton(onClick={editing=v}){Text("Изменить")}
            TextButton(onClick={deleting=v}){Text("Удалить")}
        }
    }}}
    editing?.let{v->
        var title by remember(v){mutableStateOf(v.optString("title"))}
        var body by remember(v){mutableStateOf(v.optString("body"))}
        AlertDialog(onDismissRequest={editing=null},title={Text("Шаблон сообщения")},text={Column(Modifier.heightIn(max=450.dp).verticalScroll(rememberScrollState())){
            OutlinedTextField(title,{title=it},label={Text("Название")},singleLine=true)
            OutlinedTextField(body,{body=it},label={Text("Текст сообщения")},minLines=4,maxLines=8)
            Text("Нажмите, чтобы добавить поле в текст:")
            messageTokens.chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){row.forEach{token->TextButton(onClick={body=body+" "+token}){Text(token)}}}}
        }},confirmButton={TextButton(enabled=title.isNotBlank()&&body.isNotBlank()&&body.length<=3000,onClick={
            val z=copy(v);if(!z.has("id"))z.put("id",java.util.UUID.randomUUID().toString())
            z.put("title",title.trim()).put("body",body.trim())
            if(v.has("id"))db.templates[db.templates.indexOf(v)]=z else db.templates.add(z)
            onSave();editing=null
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={editing=null}){Text("Отмена")}})
    }
    deleting?.let{v->AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить шаблон?")},text={Text(v.optString("title"))},confirmButton={TextButton(onClick={db.templates.remove(v);onSave();deleting=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
}
@Composable private fun MessageComposer(db:DB,initialClient:Long?,initialTemplate:String?,onClose:()->Unit,onSave:()->Unit){
    val c=LocalContext.current
    var chosen by remember(initialClient){mutableStateOf(initialClient)}
    var templateId by remember(initialTemplate){mutableStateOf(initialTemplate?.takeIf{id->db.templates.any{it.optString("id")==id}}?:db.templates.firstOrNull()?.optString("id"))}
    var search by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var contactMarked by remember(chosen){mutableStateOf(false)}
    val x=db.clients.firstOrNull{it.optLong("id")==chosen}
    val v=db.templates.firstOrNull{it.optString("id")==templateId}
    var parent by remember(chosen){mutableStateOf(x?.optString("parentTelegram")?.isNotBlank()==true)}
    var body by remember(chosen,templateId,parent){mutableStateOf(if(x!=null&&v!=null)fillTemplate(db,v.optString("body"),x)else "")}
    val contact=x?.optString(if(parent)"parentTelegram" else "telegram").orEmpty()
    val username=telegramUsername(contact)
    AlertDialog(onDismissRequest=onClose,title={Text("Сообщение Telegram")},text={Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
        if(x==null||initialClient==null){
            OutlinedTextField(search,{search=it},label={Text("Поиск получателя")},singleLine=true)
            db.clients.filter{db.state(it)!="trash"&&it.optString("name").contains(search,true)}.sortedBy{it.optString("name")}.take(15).forEach{p->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=chosen==p.optLong("id"),onClick={chosen=p.optLong("id");message=""});Text(p.optString("name")+" • "+p.optString("group"))}}
        }
        if(x!=null){
            Text("Ученик: "+x.optString("name"),style=MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                FilterChip(selected=!parent,onClick={parent=false;message=""},label={Text("Ученик")})
                FilterChip(selected=parent,onClick={parent=true;message=""},label={Text("Родитель")})
            }
            Text("Получатель: "+(if(parent)x.optString("parentName").ifBlank{"родитель"} else x.optString("name"))+" • "+(username?.let{"@$it"}?:"Telegram не указан"))
        }
        if(db.templates.isNotEmpty()){
            Text("Шаблон",style=MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState())){db.templates.forEach{t->FilterChip(selected=templateId==t.optString("id"),onClick={templateId=t.optString("id");message=""},label={Text(t.optString("title"))})}}
        }else Text("Шаблонов нет. Можно написать сообщение вручную.")
        OutlinedTextField(body,{body=it},label={Text("Черновик сообщения")},minLines=4,maxLines=8,modifier=Modifier.fillMaxWidth())
        if(username==null)Text("Если Telegram не указан, скопируйте текст и выберите чат вручную.",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState())){
            TextButton(enabled=body.isNotBlank(),onClick={copyMessage(c,body);message="Текст скопирован"}){Text("Копировать")}
            TextButton(enabled=body.isNotBlank()&&username!=null,onClick={message=openTelegramDraft(c,username!!,body)}){Text("Открыть Telegram")}
        }
        if(x!=null)TextButton(enabled=!contactMarked,onClick={recordContact(x,"Контакт отмечен тренером");onSave();contactMarked=true;message="Контакт отмечен"}){Text(if(contactMarked)"Контакт записан" else "Отметить состоявшийся контакт")}
        if(message.isNotBlank())Text(message,color=MaterialTheme.colorScheme.primary)
        Text("Приложение не отправляет сообщения самостоятельно.",style=MaterialTheme.typography.bodySmall)
    }},confirmButton={TextButton(onClick=onClose){Text("Закрыть")}})
}
private data class PeriodMetrics(val income:Long,val yes:Int,val no:Int,val unique:Int,val individual:Int,val newClients:Int,val trialCount:Int,val trialVisited:Int,val trialConverted:Int,val trialClosed:Int,val plansDone:Int){
    val rate:Int? get()=if(yes+no>0)(100.0*yes/(yes+no)).roundToInt()else null
    val conversion:Int? get()=if(trialClosed>0)(100.0*trialConverted/trialClosed).roundToInt()else null
}
private fun periodMetrics(db:DB,group:String,from:LocalDate,to:LocalDate):PeriodMetrics{
    fun inGroup(g:String)=group=="Все"||group==g
    var yes=0;var no=0
    val unique=mutableSetOf<Long>()
    db.clients.forEach{x->
        val h=db.history(x)
        h.keys().forEach{k->
            val r=h.optJSONObject(k)
            if(r!=null&&date(k) in from..to&&inGroup(r.optString("group",x.optString("group")))){
                when(r.optString("status")){"yes"->{yes++;unique.add(x.optLong("id"))};"no"->no++}
            }
        }
    }
    val ps=db.payments.filter{inGroup(it.optString("group"))&&date(it.optString("date")) in from..to}
    val individual=(db.payments+db.unpaidIndividual).filter{it.optBoolean("individual")&&inGroup(it.optString("group"))&&date(it.optString("date")) in from..to}
    individual.filter{it.optLong("clientId",-1)>0}.forEach{unique.add(it.optLong("clientId"))}
    val trials=db.trials.filter{inGroup(it.optString("group"))&&date(it.optString("date")) in from..to}
    val visited=trials.count{it.optString("status") in listOf("yes","converted")}
    val converted=trials.count{it.optString("status")=="converted"}
    val closed=trials.count{it.optString("status") in listOf("yes","no","converted")}
    val done=db.plans.count{inGroup(it.optString("group"))&&!planCanceled(db,it)&&it.optString("status")=="done"&&planDate(db,it) in from..to}
    return PeriodMetrics(ps.sumOf{it.optLong("amount")},yes,no,unique.size,individual.size,db.clients.count{inGroup(it.optString("group"))&&joinedOn(it) in from..to},trials.size,visited,converted,closed,done)
}
private fun deltaNum(n:Long)=if(n>0)"+$n" else n.toString()
private fun deltaRub(n:Long)=if(n>0)"+"+rub(n) else rub(n)
@Composable private fun AnalyticsScreen(db:DB,group:String){
    var from by remember { mutableStateOf(today().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(today()) }
    var limit by remember(group,from,to){mutableStateOf(15)}
    Row(Modifier.horizontalScroll(rememberScrollState())){TextButton(onClick={from=today().minusDays(6);to=today()}){Text("7 дней")};TextButton(onClick={from=today().withDayOfMonth(1);to=today()}){Text("Месяц")};TextButton(onClick={from=today().minusDays(29);to=today()}){Text("30 дней")}}
    DateButton("С",from){from=it};DateButton("По",to){to=it}
    if(from>to){Text("Проверьте даты периода",color=MaterialTheme.colorScheme.error);return}
    val days=java.time.temporal.ChronoUnit.DAYS.between(from,to)+1
    val beforeTo=from.minusDays(1);val beforeFrom=from.minusDays(days)
    val current=remember(db.revision,db,group,from,to){periodMetrics(db,group,from,to)}
    val previous=remember(db.revision,db,group,from,to){periodMetrics(db,group,beforeFrom,beforeTo)}
    Text("Сравнение с предыдущим периодом",style=MaterialTheme.typography.titleMedium)
    Text(beforeFrom.toString()+" — "+beforeTo.toString(),style=MaterialTheme.typography.bodySmall)
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Доход",style=MaterialTheme.typography.titleMedium)
        Text(rub(current.income),style=MaterialTheme.typography.headlineMedium)
        Text("Предыдущий: "+rub(previous.income)+" • Изменение: "+deltaRub(current.income-previous.income))
        val max=maxOf(current.income,previous.income,1L).toFloat()
        MetricBar("Текущий",current.income.toFloat()/max,MaterialTheme.colorScheme.primary)
        MetricBar("Предыдущий",previous.income.toFloat()/max,MaterialTheme.colorScheme.outline)
    }}
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Групповая посещаемость",style=MaterialTheme.typography.titleMedium)
        Text(current.rate?.let{"$it%"}?:"—",style=MaterialTheme.typography.headlineMedium)
        Text("Пришли: "+current.yes+" • Пропуски: "+current.no)
        Text("Предыдущий период: "+(previous.rate?.let{"$it%"}?:"—"))
        if(current.rate!=null&&previous.rate!=null)Text("Изменение: "+deltaNum((current.rate!!-previous.rate!!).toLong())+" п.п.")
        if(current.rate!=null)MetricBar("Текущий",current.rate!!/100f,MaterialTheme.colorScheme.primary)
        if(previous.rate!=null)MetricBar("Предыдущий",previous.rate!!/100f,MaterialTheme.colorScheme.outline)
    }}
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Ученики и тренировки",style=MaterialTheme.typography.titleMedium)
        Text("Уникальных посетителей: "+current.unique+" (ранее "+previous.unique+")")
        Text("Новых анкет: "+current.newClients+" (ранее "+previous.newClients+")")
        Text("Индивидуальных тренировок: "+current.individual+" (ранее "+previous.individual+")")
        Text("Проведённых тренировок по планировщику: "+current.plansDone)
        Text("Новые анкеты — по дате создания и текущей группе, а не историческому составу.",style=MaterialTheme.typography.bodySmall)
    }}
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
        Text("Пробные занятия",style=MaterialTheme.typography.titleMedium)
        Text("Записей: "+current.trialCount+" • Пришли: "+current.trialVisited)
        Text("Зачислены: "+current.trialConverted)
        Text("Конверсия: "+(current.conversion?.let{"$it%"}?:"—"),style=MaterialTheme.typography.headlineSmall)
        Text("Предыдущий период: "+(previous.conversion?.let{"$it%"}?:"—"))
        Text("Зачисленные / пробные с отметкой результата. Запланированные и отменённые исключены.",style=MaterialTheme.typography.bodySmall)
    }}
    val pupils=db.clients.filter{group=="Все"||it.optString("group")==group}
    CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
        Text("Текущее состояние учеников",style=MaterialTheme.typography.titleMedium)
        Text("Активных: "+pupils.count{db.active(it)&&!it.optBoolean("frozen")})
        Text("Заморожено: "+pupils.count{db.active(it)&&it.optBoolean("frozen")})
        Text("Архив: "+pupils.count{db.state(it)=="archive"})
        val attention=remember(db.revision,db,group){retentionList(db,group)}
        Text("Требуют внимания: "+attention.size)
    }}
    if(group=="Все"){
        val breakdown=remember(db.revision,db,from,to){
            val groups=(db.clients.map{it.optString("group")}+db.payments.map{it.optString("group")}+
                db.clients.flatMap{x->db.history(x).keys().asSequence().map{k->db.history(x).optJSONObject(k)?.optString("group").orEmpty()}.toList()}).filter{it.isNotBlank()}.distinct()
            groups.map{it to periodMetrics(db,it,from,to)}.sortedByDescending{it.second.income}
        }
        val biggest=breakdown.maxOfOrNull{it.second.income}?.coerceAtLeast(1L)?:1L
        Text("По группам",style=MaterialTheme.typography.titleMedium)
        breakdown.take(limit).forEach{(g,m)->CoachCard(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
            Text(g,style=MaterialTheme.typography.titleMedium)
            Text("Доход: "+rub(m.income));MetricBar("Доход",m.income.toFloat()/biggest,MaterialTheme.colorScheme.primary)
            Text("Посещения: "+m.yes+" / пропуски: "+m.no+" • "+(m.rate?.let{"$it%"}?:"—"))
        }}}
        if(breakdown.size>limit)TextButton(onClick={limit+=15}){Text("Показать ещё")}
    }
}
@Composable private fun MetricBar(label:String,fraction:Float,color:Color){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.width(90.dp),style=MaterialTheme.typography.labelSmall)
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)){
            if(fraction>0f)Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f)).background(color))
        }
    }
}


private object CoachFlowBackups {
    private const val JOB=202020
    private const val ALIAS="coachflow-backup-password-v2"
    private val lock=Any()
    private fun prefs(c:Context)=c.getSharedPreferences("coachflow_backup_settings",0)
    fun enabled(c:Context)=prefs(c).getBoolean("enabled",false)
    fun status(c:Context)=prefs(c).getString("status","") ?: ""
    private fun scheduler(c:Context)=c.getSystemService(JobScheduler::class.java)
    fun ensureScheduled(c:Context){
        if(!enabled(c))return
        runCatching{
            if(scheduler(c).getPendingJob(JOB)==null){
                val job=JobInfo.Builder(JOB,ComponentName(c,CoachFlowBackupJob::class.java))
                    .setPeriodic(24L*60*60*1000).setPersisted(true).build()
                check(scheduler(c).schedule(job)==JobScheduler.RESULT_SUCCESS)
            }
        }.onFailure{prefs(c).edit().putString("status","Android не запланировал копирование. Проверьте настройки.").apply()}
    }
    private fun key():SecretKey{
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(ALIAS,null) as? SecretKey)?.let{return it}
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    fun configure(c:Context,uri:Uri,password:CharArray)=synchronized(lock){
        val flags=Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        c.contentResolver.takePersistableUriPermission(uri,flags)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        val raw=String(password).toByteArray(Charsets.UTF_8)
        val wrapped=try{cipher.doFinal(raw)}finally{raw.fill(0)}
        val p=prefs(c)
        val old=p.getString("folder",null)
        val owner=p.getString("owner",null)?:java.util.UUID.randomUUID().toString()
        check(p.edit().putString("folder",uri.toString()).putString("owner",owner)
            .putString("iv",Base64.encodeToString(cipher.iv,Base64.NO_WRAP))
            .putString("wrapped",Base64.encodeToString(wrapped,Base64.NO_WRAP))
            .putBoolean("enabled",true).putString("status","Ожидание первой копии").commit())
        if(old!=null&&old!=uri.toString())runCatching{c.contentResolver.releasePersistableUriPermission(Uri.parse(old),flags)}
        ensureScheduled(c)
    }
    fun disable(c:Context){
        // No file IO on the UI thread; a copy already in progress may finish.
        val p=prefs(c)
        val old=p.getString("folder",null)
        p.edit().putBoolean("enabled",false).putString("status","Автоматическое копирование выключено").remove("wrapped").remove("iv").remove("folder").apply()
        scheduler(c).cancel(JOB)
        if(old!=null)runCatching{c.contentResolver.releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)}
    }
    private fun password(c:Context):CharArray{
        val p=prefs(c)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,Base64.decode(p.getString("iv",null)?:error("Missing IV"),Base64.NO_WRAP)))
        val bytes=cipher.doFinal(Base64.decode(p.getString("wrapped",null)?:error("Missing password"),Base64.NO_WRAP))
        return try{String(bytes,Charsets.UTF_8).toCharArray()}finally{bytes.fill(0)}
    }
    private fun snapshot(c:Context):ByteArray{
        val all=c.getSharedPreferences("abonement_data",0).all
        val obj=JSONObject()
        val arrays=mapOf("clients" to "clients","payments" to "payments11","scheduleChanges" to "scheduleChanges161","trials" to "trials17","unpaidIndividual" to "unpaidIndividual17","competitions" to "competitions18","plans" to "plans19","templates" to "templates19")
        arrays.forEach{(field,pref)->obj.put(field,JSONArray(all[pref] as? String ?: if(field=="templates")defaultTemplates().toString() else "[]"))}
        obj.put("groups",JSONObject(all["groups11"] as? String ?: "{}"))
        obj.put("groupFreezes",JSONArray(all["groupFreezes24"] as? String ?: "[]"))
        obj.put("retentionDays",all["retentionDays19"] as? Int ?: 14)
        obj.put("retentionMisses",all["retentionMisses19"] as? Int ?: 2)
        obj.put("noticeHour",all["noticeHour"] as? Int ?: 9).put("noticeMinute",all["noticeMinute"] as? Int ?: 0)
        val photos=JSONObject()
        var estimated=obj.toString().toByteArray(Charsets.UTF_8).size.toLong()
        require(estimated<=CoachFlowBackupCipher.LIMIT)
        arr(obj.getJSONArray("clients")).forEach{x->
            val k=x.optString("photo")
            if(k.isNotBlank()&&!photos.has(k)){
                val f=photoFile(c,k)?:error("Invalid photo")
                require(f.isFile&&f.length() in 1..600000)
                estimated+=f.length()*4/3+100
                require(estimated<=CoachFlowBackupCipher.LIMIT)
                photos.put(k,Base64.encodeToString(f.readBytes(),Base64.NO_WRAP))
            }
        }
        obj.put("photos",photos)
        return obj.toString().toByteArray(Charsets.UTF_8).also{require(it.size<=CoachFlowBackupCipher.LIMIT)}
    }
    fun write(c:Context,uri:Uri,pass:CharArray)=synchronized(lock){
        val bytes=snapshot(c)
        try{
            val digest=MessageDigest.getInstance("SHA-256")
            c.contentResolver.openOutputStream(uri,"wt")!!.use{raw->
                DigestOutputStream(raw,digest).use{out->CoachFlowBackupCipher.encrypt(bytes,out,pass)}
            }
            val expected=digest.digest()
            val actual=MessageDigest.getInstance("SHA-256")
            c.contentResolver.openInputStream(uri)!!.use{input->
                val buf=ByteArray(16384);var total=0
                while(true){val n=input.read(buf);if(n<0)break;total+=n;require(total<=CoachFlowBackupCipher.LIMIT+48);actual.update(buf,0,n)}
            }
            require(MessageDigest.isEqual(expected,actual.digest()))
        }finally{bytes.fill(0)}
    }
    fun read(c:Context,uri:Uri,pass:CharArray?):JSONObject{
        val bytes=c.contentResolver.openInputStream(uri)!!.use{CoachFlowBackupCipher.readLimit(it,CoachFlowBackupCipher.LIMIT+48)}
        val plain=if(CoachFlowBackupCipher.encrypted(bytes)){require(pass!=null);CoachFlowBackupCipher.decrypt(bytes,pass)}else{require(pass==null);bytes}
        try{
            val obj=JSONObject(String(plain,Charsets.UTF_8))
            obj.getJSONObject("groups")
            val clients=obj.getJSONArray("clients")
            val payments=obj.getJSONArray("payments")
            for(i in 0 until clients.length()){val x=clients.getJSONObject(i);require(x.has("id"))}
            for(i in 0 until payments.length())payments.getJSONObject(i)
            listOf("scheduleChanges","trials","unpaidIndividual","competitions","plans","templates","groupFreezes").forEach{k->if(obj.has(k)){val a=obj.getJSONArray(k);for(i in 0 until a.length())a.getJSONObject(i)}}
            if(obj.has("photos"))obj.getJSONObject("photos")
            return obj
        }finally{plain.fill(0);bytes.fill(0)}
    }
    fun runAutomatic(c:Context):Boolean=synchronized(lock){
        if(!enabled(c))return@synchronized true
        val p=prefs(c)
        var created:Uri?=null
        var pass:CharArray?=null
        try{
            val tree=Uri.parse(p.getString("folder",null)?:error("No folder"))
            val owner=p.getString("owner",null)?:error("No owner")
            val prefix="CoachFlow-auto-$owner-"
            val parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            pass=password(c)
            created=DocumentsContract.createDocument(c.contentResolver,parent,"application/octet-stream",prefix+System.currentTimeMillis()+".cfbackup")?:error("Cannot create document")
            write(c,created,pass)
            if(!enabled(c))return@synchronized true
            val date=java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",java.util.Locale.getDefault()).format(java.util.Date())
            p.edit().putString("status","Последняя успешная копия: $date").apply()
            // Remove only this installation's own old automatic files, after the new copy is verified.
            runCatching{
                val children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
                val docs=mutableListOf<Pair<Long,Uri>>()
                c.contentResolver.query(children,arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME),null,null,null)?.use{cursor->
                    while(cursor.moveToNext()){
                        val name=cursor.getString(1)?:continue
                        if(name.startsWith(prefix)&&name.endsWith(".cfbackup")){
                            val timestamp=name.removePrefix(prefix).removeSuffix(".cfbackup").toLongOrNull()?:continue
                            docs.add(timestamp to DocumentsContract.buildDocumentUriUsingTree(tree,cursor.getString(0)))
                        }
                    }
                }
                docs.sortedByDescending{it.first}.drop(7).forEach{if(it.second!=created)DocumentsContract.deleteDocument(c.contentResolver,it.second)}
            }
            true
        }catch(e:Exception){
            created?.let{runCatching{DocumentsContract.deleteDocument(c.contentResolver,it)}}
            if(enabled(c))p.edit().putString("status","Копия не создана. Проверьте папку, свободное место и лимит 24 МБ; при необходимости задайте пароль заново.").apply()
            false
        }finally{pass?.fill('\u0000')}
    }
}
class CoachFlowBackupJob:JobService(){
    private var worker:Thread?=null
    private var generation=0
    override fun onStartJob(params:JobParameters):Boolean{
        val token=++generation
        worker=Thread{
            val success=CoachFlowBackups.runAutomatic(applicationContext)
            android.os.Handler(mainLooper).post{
                if(generation==token){worker=null;jobFinished(params,!success)}
            }
        }.apply{start()}
        return true
    }
    override fun onStopJob(params:JobParameters):Boolean{
        generation++;worker?.interrupt();worker=null
        return CoachFlowBackups.enabled(this)
    }
}
