package com.example.abonementmanager

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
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

private fun today() = LocalDate.now()
private fun date(s:String) = runCatching { LocalDate.parse(s) }.getOrDefault(today())
private fun money(s:String) = s.replace(',','.').toBigDecimalOrNull()?.takeIf { it.signum() >= 0 && it.scale() <= 2 }?.let { runCatching { it.movePointRight(2).longValueExact() }.getOrNull() }
private fun rub(n:Long) = java.math.BigDecimal.valueOf(n,2).toPlainString()+" ₽"
private fun arr(a:JSONArray):List<JSONObject> = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
private fun copy(o:JSONObject) = JSONObject(o.toString())
private class DB(val c:Context) {
    val p=c.getSharedPreferences("abonement_data",0)
    val clients=arr(JSONArray(p.getString("clients","[]") ?: "[]")).toMutableList()
    val groups=JSONObject(p.getString("groups11","{}") ?: "{}")
    val payments=arr(JSONArray(p.getString("payments11","[]") ?: "[]")).toMutableList()
    init {
        clients.forEach { x ->
            if(!x.has("start")) {
                x.put("start",today().toString()).put("cursor",today().minusDays(1).toString())
                    .put("history",JSONObject()).put("price",0L).put("package",x.optLong("id"))
                if(x.optString("lastProcessed")==today().toString()) x.put("cursor",today().toString())
            }
        }
    }
    fun save(){ p.edit().putString("clients",JSONArray(clients).toString()).putString("groups11",groups.toString()).putString("payments11",JSONArray(payments).toString()).commit() }
    fun days(g:String)=groups.optString(g,"1,3,5").split(",").mapNotNull { it.toIntOrNull() }.toSet().ifEmpty { setOf(1,3,5) }
    fun history(x:JSONObject)=x.optJSONObject("history") ?: JSONObject().also { x.put("history",it) }
    fun end(x:JSONObject):LocalDate? {
        if(x.optBoolean("individualOnly") || x.optBoolean("frozen") || x.optInt("remaining")<=0) return null
        var d=maxOf(date(x.optString("start")),date(x.optString("cursor")).plusDays(1))
        var n=x.optInt("remaining")
        while(n>0){ if(d.dayOfWeek.value in days(x.optString("group"))) n--; if(n>0)d=d.plusDays(1) }
        return d
    }
    fun sync(){
        clients.forEach { x ->
            var d=maxOf(date(x.optString("start")),date(x.optString("cursor")).plusDays(1))
            while(!d.isAfter(today())){
                if(!x.optBoolean("individualOnly") && !x.optBoolean("frozen") && x.optInt("remaining")>0 && d.dayOfWeek.value in days(x.optString("group"))){
                    val h=history(x)
                    if(!h.has(d.toString())){
                        h.put(d.toString(),JSONObject().put("status","no").put("charged",true))
                        x.put("remaining",x.optInt("remaining")-1).put("lastProcessed",d.toString())
                    }
                }
                x.put("cursor",d.toString()); d=d.plusDays(1)
            }
        }
        save()
    }
    fun paid(x:JSONObject)=payments.filter { it.optLong("package")==x.optLong("package") }.sumOf { it.optLong("amount") }
    fun debt(x:JSONObject)=(x.optLong("price")-paid(x)).coerceAtLeast(0)
    fun pay(x:JSONObject,n:Long,d:LocalDate){ payments.add(JSONObject().put("package",x.optLong("package")).put("client",x.optString("name")).put("group",x.optString("group")).put("date",d.toString()).put("amount",n)); save() }
}
class MainActivity:ComponentActivity(){
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("abonements","Абонементы",NotificationManager.IMPORTANCE_DEFAULT))
        scheduleDaily(this)
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { MaterialTheme { Screen() } }
    }
}
@Composable private fun DateButton(label:String,d:LocalDate,change:(LocalDate)->Unit){
    val c=LocalContext.current
    OutlinedButton(onClick={ DatePickerDialog(c,{_,y,m,day->change(LocalDate.of(y,m+1,day))},d.year,d.monthValue-1,d.dayOfMonth).show() }){Text(label+": "+d.toString())}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun Screen(){
    val c=LocalContext.current
    var db by remember { mutableStateOf(DB(c).also{it.sync()}) }
    fun refresh(){db.save();db=DB(c)}
    var tab by remember { mutableStateOf(0) }
    val drawer=rememberDrawerState(DrawerValue.Closed)
    val scope=rememberCoroutineScope()
    val menu=listOf("Клиенты","Календарь","Статистика","Финансы","Скоро закончатся","Индивидуальные")
    var group by remember { mutableStateOf("Все") }
    var day by remember { mutableStateOf(today()) }
    var from by remember { mutableStateOf(today().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(today()) }
    var edit by remember { mutableStateOf<JSONObject?>(null) }
    var payment by remember { mutableStateOf<JSONObject?>(null) }
    var individual by remember { mutableStateOf(false) }
    var schedule by remember { mutableStateOf<String?>(null) }
    var renew by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JSONObject?>(null) }
    var attendanceClient by remember { mutableStateOf<JSONObject?>(null) }
    val shown=db.clients.filter { group=="Все" || it.optString("group")==group }
    val gs=(db.clients.map{it.optString("group")}+db.groups.keys().asSequence().toList()).distinct().sorted()
    ModalNavigationDrawer(drawerState=drawer,drawerContent={ModalDrawerSheet{
        Text("Мои абонементы 1.4.1",Modifier.padding(20.dp),style=MaterialTheme.typography.titleLarge)
        menu.forEachIndexed{i,t->NavigationDrawerItem(label={Text(t)},selected=tab==i,onClick={tab=i;group="Все";db.sync();refresh();scope.launch{drawer.close()}},modifier=Modifier.padding(horizontal=12.dp))}
    }}){
    Scaffold(topBar={TopAppBar(title={Text(menu[tab])},navigationIcon={IconButton(onClick={scope.launch{drawer.open()}}){Text("☰",style=MaterialTheme.typography.headlineSmall)}})}){pad->
        Column(Modifier.padding(pad).padding(12.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                (listOf("Все")+gs).forEach { g->FilterChip(selected=group==g,onClick={group=g},label={Text(g)}) }
            }
            if(tab==4){
                Text("Скоро закончатся",style=MaterialTheme.typography.headlineSmall)
                shown.filter{!it.optBoolean("frozen") && it.optInt("remaining")==1}.forEach{x->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(x.optString("name"));Text(x.optString("group"));Text("Последнее занятие: "+db.end(x));TextButton(onClick={renew=true;edit=x}){Text("Продлить")}}}}
            }else if(tab==0 || tab==5){
                Button(onClick={renew=false;edit=JSONObject().put("individualOnly",tab==5)}){Text("+ Клиент")}
                OutlinedButton(onClick={schedule=if(group=="Все") "" else group}){Text("Расписание группы")}
                shown.filter{tab!=5 || it.optBoolean("individualOnly")}.forEach { x->
                    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text(x.optString("name"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                        val attendance=db.history(x).optJSONObject(today().toString())
                        if(!x.optBoolean("individualOnly")){
                            val present=attendance?.optString("status")=="yes"
                            OutlinedButton(onClick={if(attendance!=null){attendance.put("status",if(present)"no" else "yes");refresh()}else attendanceClient=x},shape=CircleShape,modifier=Modifier.size(44.dp),contentPadding=PaddingValues(0.dp),colors=ButtonDefaults.outlinedButtonColors(containerColor=if(present) androidx.compose.ui.graphics.Color(0xFF20965C) else androidx.compose.ui.graphics.Color.Transparent,contentColor=if(present) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant)){Text("✓",style=MaterialTheme.typography.titleLarge)}
                        }
                        }
                        if(x.optBoolean("individualOnly")) Text("Индивидуальные • "+rub(x.optLong("price"))+" / занятие") else {
                        Text(x.optString("group")+" • "+db.days(x.optString("group")).sorted().joinToString(" / "){listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс")[it-1]})
                        Text("Начало: "+x.optString("start"))
                        Text("Окончание: "+(db.end(x)?.toString() ?: if(x.optBoolean("frozen")) "Заморожен" else x.optString("lastProcessed","Завершён")))
                        Text("Осталось: "+x.optInt("remaining")+" / "+x.optInt("total"))
                        }
                        if(x.optString("notes").isNotBlank()) Text("Заметки: "+x.optString("notes"))
                        Text("Стоимость: "+rub(x.optLong("price")))
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            TextButton(onClick={renew=false;edit=x}){Text("Изменить")}
                            TextButton(onClick={individual=true;payment=x}){Text("Индивидуально")}
                            if(!x.optBoolean("individualOnly")) TextButton(onClick={renew=true;edit=x}){Text("Продлить")}
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            if(!x.optBoolean("individualOnly")) TextButton(onClick={db.sync();x.put("frozen",!x.optBoolean("frozen"));refresh()}){Text(if(x.optBoolean("frozen"))"Разморозить" else "Заморозить")}
                            if(x.optString("telegram").isNotBlank()) TextButton(onClick={val t=x.optString("telegram");runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(if(t.startsWith("http"))t else "https://t.me/"+t.removePrefix("@"))))}}){Text("Telegram")}
                        }
                    }}
                }
            }else if(tab==1){
                DateButton("Дата",day){day=it}
                db.payments.filter{it.optBoolean("individual") && it.optString("date")==day.toString() && (group=="Все"||it.optString("group")==group)}.forEach{Text("Индивидуально: "+it.optString("client")+" • "+rub(it.optLong("amount")))}
                shown.forEach { x->
                    val h=db.history(x).optJSONObject(day.toString())
                    if(h!=null){
                        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(10.dp)){
                            Text(x.optString("name"))
                            Row(Modifier.horizontalScroll(rememberScrollState())){
                                FilterChip(selected=h.optString("status")=="yes",onClick={h.put("status",if(h.optString("status")=="yes")"no" else "yes");refresh()},label={Text(if(h.optString("status")=="yes")"✓ Пришёл" else "Пришёл")})
                            }
                            TextButton(onClick={val charged=h.optBoolean("charged");if(charged || x.optInt("remaining")>0){h.put("charged",!charged);x.put("remaining",x.optInt("remaining")+(if(charged)1 else -1));refresh()}}){Text(if(h.optBoolean("charged"))"Вернуть занятие" else "Списать занятие")}
                        }}
                    }
                }
                if(shown.none{db.history(it).has(day.toString())})Text("Нет списанных занятий на эту дату")
            }else{
                DateButton("С",from){from=it};DateButton("По",to){to=it}
                if(tab==2){
                    var yes=0;var no=0;var unknown=0
                    shown.forEach{x->
                        var y=0;var n=0;var u=0
                        val h=db.history(x)
                        h.keys().forEach{k->if(date(k) in from..to){when(h.getJSONObject(k).optString("status")){"yes"->y++;"no"->n++;else->n++}}}
                        yes+=y;no+=n;unknown+=u
                        Text(x.optString("name")+": "+y+" пришёл / "+n+" пропуск / "+u+" не отмечено")
                    }
                    Text("Посещений: "+yes+" • Пропусков: "+no)
                    Text("Не отмечено: "+unknown)
                    Text("Индивидуальных тренировок: "+db.payments.count{it.optBoolean("individual") && (group=="Все"||it.optString("group")==group) && date(it.optString("date")) in from..to})
                    Text("Посещаемость: "+if(yes+no==0)"—" else (100*yes/(yes+no)).toString()+"%")
                }else{
                    val ps=db.payments.filter{(group=="Все"||it.optString("group")==group)&&date(it.optString("date")) in from..to}
                    Text("Получено: "+rub(ps.sumOf{it.optLong("amount")}),style=MaterialTheme.typography.headlineSmall)
                    Text("Индивидуальные: "+rub(ps.filter{it.optBoolean("individual")}.sumOf{it.optLong("amount")}))
                    ps.sortedByDescending{it.optString("date")}.forEach{Text(it.optString("date")+" • "+it.optString("client")+" • "+rub(it.optLong("amount")))}
                }
            }
        }
    }
    }
    edit?.let{x->
        val fresh=!x.has("id")
        var solo by remember(x){mutableStateOf(x.optBoolean("individualOnly"))}
        var name by remember(x){mutableStateOf(x.optString("name"))}
        var notes by remember(x){mutableStateOf(x.optString("notes"))}
        var phone by remember(x){mutableStateOf(x.optString("phone"))}
        var tg by remember(x){mutableStateOf(x.optString("telegram"))}
        var g by remember(x){mutableStateOf(x.optString("group","Группа 1"))}
        var n by remember(x){mutableStateOf(x.optInt("total",8).toString())}
        var price by remember(x){mutableStateOf(if(fresh||renew) "" else java.math.BigDecimal.valueOf(x.optLong("price"),2).stripTrailingZeros().toPlainString())}
        var start by remember(x){mutableStateOf(if(renew||fresh)today() else date(x.optString("start")))}
        AlertDialog(onDismissRequest={edit=null},title={Text(if(renew)"Новый абонемент" else "Клиент")},text={Column(Modifier.verticalScroll(rememberScrollState())){
            OutlinedTextField(name,{name=it},label={Text("Имя")})
            OutlinedTextField(phone,{phone=it},label={Text("Телефон")})
            OutlinedTextField(notes,{notes=it},label={Text("Заметки")})
            OutlinedTextField(tg,{tg=it},label={Text("Telegram")})
            if(!fresh&&!renew) TextButton(onClick={deleting=x;edit=null},colors=ButtonDefaults.textButtonColors(contentColor=MaterialTheme.colorScheme.error)){Text("Удалить клиента")}
            if(fresh) Row{FilterChip(selected=!solo,onClick={solo=false},label={Text("Группа")});FilterChip(selected=solo,onClick={solo=true},label={Text("Индивидуально")})}
            if(!solo) OutlinedTextField(g,{g=it},label={Text("Группа")})
            if(!solo && (fresh||renew)){OutlinedTextField(n,{n=it},label={Text("Занятий")});DateButton("Начало",start){start=it}}
            if(fresh||renew||solo) OutlinedTextField(price,{price=it},label={Text(if(solo)"Цена занятия, ₽" else "Стоимость, ₽")})
        }},confirmButton={TextButton(enabled=name.isNotBlank()&&(solo||(g.isNotBlank()&&(n.toIntOrNull()?:0) in 1..1000))&&money(price)!=null,onClick={
            val z=copy(x);z.put("name",name.trim()).put("phone",phone).put("telegram",tg).put("group",if(solo)"Индивидуальные" else g.trim()).put("individualOnly",solo).put("price",money(price)!!).put("notes",notes)
            if(fresh||renew){
                val id=System.currentTimeMillis()
                z.put("id",if(fresh)id else x.optLong("id")).put("package",id).put("total",if(solo)0 else n.toInt()).put("remaining",if(solo)0 else n.toInt()).put("start",start.toString()).put("cursor",start.minusDays(1).toString()).put("frozen",false).put("lastProcessed","")
                if(fresh)z.put("history",JSONObject())
            }
            if(fresh)db.clients.add(z) else db.clients[db.clients.indexOf(x)]=z
            if(!solo && (fresh||renew)) db.pay(z,money(price)!!,today())
            db.sync();refresh();edit=null
        }){Text("Сохранить")}},dismissButton={TextButton(onClick={edit=null}){Text("Отмена")}})
    }
    attendanceClient?.let{x->
        val h=db.history(x)
        val dates=h.keys().asSequence().toList().sortedDescending()
        AlertDialog(onDismissRequest={attendanceClient=null},title={Text("Посещение: "+x.optString("name"))},text={Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){
            if(dates.isEmpty()) Text("Пока нет занятий по расписанию. Ближайшее занятие появится в день тренировки.")
            else dates.forEach{k->val record=h.getJSONObject(k);val yes=record.optString("status")=="yes";TextButton(onClick={record.put("status",if(yes)"no" else "yes");refresh();attendanceClient=null}){Text(k+" — "+if(yes)"✓ Пришёл" else "Отметить посещение")}}
        }},confirmButton={TextButton(onClick={attendanceClient=null}){Text("Закрыть")}})
    }
    deleting?.let{x->AlertDialog(onDismissRequest={deleting=null},title={Text("Удалить клиента?")},text={Text(x.optString("name")+" — анкета и история посещений будут удалены. Оплаты сохранятся.")},confirmButton={TextButton(onClick={db.clients.remove(x);refresh();deleting=null}){Text("Удалить")}},dismissButton={TextButton(onClick={deleting=null}){Text("Отмена")}})}
    payment?.let{x->
        var amount by remember(x){mutableStateOf(if(x.optBoolean("individualOnly"))java.math.BigDecimal.valueOf(x.optLong("price"),2).toPlainString() else "")}
        var d by remember(x){mutableStateOf(today())}
        AlertDialog(onDismissRequest={payment=null},title={Text("Индивидуальная тренировка: "+x.optString("name"))},text={Column{
            Text("Разовая оплата проведённой тренировки")
            OutlinedTextField(amount,{amount=it},label={Text("Сумма, ₽")})
            DateButton("Дата оплаты",d){d=it}
        }},confirmButton={TextButton(enabled=(money(amount)?:0)>0&&d<=today(),onClick={db.payments.add(JSONObject().put("package",-1L).put("client",x.optString("name")).put("clientId",x.optLong("id")).put("group",x.optString("group")).put("date",d.toString()).put("amount",money(amount)!!).put("individual",true));refresh();payment=null}){Text("Записать")}},dismissButton={TextButton(onClick={payment=null}){Text("Отмена")}})
    }
    schedule?.let{initial->
        var g by remember(initial){mutableStateOf(initial)}
        var ds by remember(initial){mutableStateOf(db.days(initial))}
        AlertDialog(onDismissRequest={schedule=null},title={Text("Расписание группы")},text={Column{
            OutlinedTextField(g,{g=it;ds=db.days(it)},label={Text("Название группы")})
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEachIndexed{i,t->Row{Checkbox(checked=i+1 in ds,onCheckedChange={ds=if(it)ds+(i+1) else ds-(i+1)});Text(t)}}
        }},confirmButton={TextButton(enabled=g.isNotBlank()&&ds.isNotEmpty(),onClick={db.sync();db.groups.put(g.trim(),ds.sorted().joinToString(","));refresh();schedule=null}){Text("Сохранить")}},dismissButton={TextButton(onClick={schedule=null}){Text("Отмена")}})
    }
}
fun scheduleDaily(c:Context){
    val a=c.getSystemService(AlarmManager::class.java)
    val pi=PendingIntent.getBroadcast(c,100,Intent(c,ScheduleReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val cal=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,9);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)}
    a.setInexactRepeating(AlarmManager.RTC_WAKEUP,cal.timeInMillis,AlarmManager.INTERVAL_DAY,pi)
}
class BootReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent?){scheduleDaily(context)}}
class ScheduleReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent?){
    val db=DB(context);db.sync()
    if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
    db.clients.filter{db.end(it)==today().plusDays(1)}.forEach{x->
        context.getSystemService(NotificationManager::class.java).notify(x.optLong("id").toInt(),Notification.Builder(context,"abonements").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Заканчивается абонемент").setContentText(x.optString("name")+": завтра последнее занятие").setAutoCancel(true).build())
    }
}}
