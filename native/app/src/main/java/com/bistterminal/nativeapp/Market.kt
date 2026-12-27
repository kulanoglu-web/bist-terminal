package com.bistterminal.nativeapp

import android.app.job.JobService
import android.app.job.JobParameters
import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import kotlin.math.*

internal fun JSONArray?.objects(): List<JSONObject> = if(this==null) emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}
internal fun JSONObject?.number(key:String):Double = this?.optDouble(key,Double.NaN) ?: Double.NaN
internal fun fmt(v:Double, digits:Int=2):String = if(v.isFinite()) String.format(java.util.Locale("tr","TR"),"%."+digits+"f",v) else "—"
internal fun pct(v:Double):String = if(v.isFinite()) (if(v>0) "+" else "")+fmt(v*100,1)+"%" else "—"
internal fun symbolOk(t:String)=t.matches(Regex("[A-Z0-9]{2,12}"))
internal fun allowed(r:JSONObject):Boolean {
 val t=r.optString("t"); val industry=r.optString("ind").lowercase(java.util.Locale.ROOT)
 return t !in setOf("TUPRS","ASELS","OTKAR","SDTTR","ALTNY","FORTE","PAPIL","ONRYT") && !industry.contains("aerospace & defense") && !industry.contains("defense")
}
internal fun signal(r:JSONObject?)=r?.optJSONArray("sg")?.optString(0,"—") ?: "—"

internal object Market {
 private const val base="https://raw.githubusercontent.com/kulanoglu-web/bist-terminal/data/"
 private val valid=Regex("([a-z-]+\\.json|[dci]/[A-Z0-9]{2,12}\\.json)")
 private fun file(c:Context,path:String):AtomicFile {
  require(valid.matches(path))
  return AtomicFile(File(c.filesDir,"market/"+path).apply{parentFile?.mkdirs()})
 }
 @Synchronized fun cached(c:Context,path:String):JSONObject?=try{JSONObject(file(c,path).readFully().toString(Charsets.UTF_8))}catch(_:Exception){null}
 private fun request(url:String):String {
  val conn=(URL(url).openConnection() as HttpURLConnection).apply{
    connectTimeout=8000;readTimeout=12000;useCaches=false;setRequestProperty("Accept","application/json");setRequestProperty("User-Agent","Mozilla/5.0")
  }
  return try{require(conn.responseCode==200){"HTTP "+conn.responseCode};conn.inputStream.bufferedReader().use{it.readText()}}finally{conn.disconnect()}
 }
 private fun save(c:Context,path:String,result:JSONObject){
  synchronized(this){val af=file(c,path);val out=af.startWrite()
   try{out.write(result.toString().toByteArray(Charsets.UTF_8));af.finishWrite(out)}catch(e:Exception){af.failWrite(out);throw e}}
 }
 fun fetch(c:Context,path:String):JSONObject {
  require(valid.matches(path))
  val result=JSONObject(request(base+path+"?v="+System.currentTimeMillis()/60000))
  if(path=="scan.json")require((result.optJSONArray("rows")?.length() ?: 0)>0)
  save(c,path,result);return result
 }
 private fun yahoo(t:String,range:String,interval:String):JSONObject {
  require(symbolOk(t))
  for(host in listOf("query1","query2"))try{
   val r=JSONObject(request("https://"+host+".finance.yahoo.com/v8/finance/chart/"+t+".IS?range="+range+"&interval="+interval+"&events=div"))
   val q=r.getJSONObject("chart").getJSONArray("result").getJSONObject(0)
   val timestamps=q.getJSONArray("timestamp");val z=q.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0);val b=JSONArray()
   for(i in 0 until timestamps.length()){
    val a=listOf("open","high","low","close").map{z.optJSONArray(it)?.optDouble(i,Double.NaN) ?:Double.NaN}
    if(a.all{it.isFinite()&&it>0})b.put(JSONArray().put(timestamps.getLong(i)).put(a[0]).put(a[1]).put(a[2]).put(a[3]).put(z.optJSONArray("volume")?.optDouble(i,0.0)?.takeIf{it.isFinite()} ?:0.0))
   }
   val dv=JSONArray();val events=q.optJSONObject("events")?.optJSONObject("dividends");events?.keys()?.forEach{k->val e=events?.optJSONObject(k);if(e!=null&&e.number("amount").isFinite())dv.put(JSONArray().put(e.optLong("date")).put(e.number("amount")))}
   val result=JSONObject().put("b",b).put("dv",dv).put("source","Yahoo").put("fetched",System.currentTimeMillis())
   require(b.length()>=(if(interval=="15m")60 else 260));return result
  }catch(_:Exception){}
  throw IllegalStateException("Yahoo veri yok")
 }
 fun daily(c:Context,t:String):JSONObject?{
  require(symbolOk(t));val path="d/"+t+".json";val cached=cached(c,path)
  // Reuse a recently fetched quotation; never allow an older archive to overwrite a newer close.
  if(cached!=null&&System.currentTimeMillis()-cached.optLong("fetched",0)<60000)return cached
  val raw=try{yahoo(t,"3y","1d")}catch(_:Exception){null}
  if(raw!=null){save(c,path,raw);return raw}
  val archive=try{JSONObject(request(base+path+"?v="+System.currentTimeMillis()/300000)).put("source","GitHub").put("fetched",System.currentTimeMillis())}catch(_:Exception){null}
  if(archive!=null&&bars(archive).size>=260&& (bars(cached).lastOrNull()?.time ?:0)<= (bars(archive).lastOrNull()?.time ?:0)){save(c,path,archive);return archive}
  return cached
 }
 fun intra(c:Context,t:String):JSONObject?{
  require(symbolOk(t));val path="i/"+t+".json"
  val raw=try{yahoo(t,"10d","15m")}catch(_:Exception){null}
  if(raw!=null){save(c,path,raw);return raw}
  try {
   val a=JSONArray(request("https://raw.githubusercontent.com/kulanoglu-web/bist-terminal/main/www/data/i_"+t+".json?v="+System.currentTimeMillis()/300000));val b=JSONArray()
   a.objects().forEach{r->val v=listOf(r.number("o"),r.number("h"),r.number("l"),r.number("c"));if(v.all{it.isFinite()&&it>0})b.put(JSONArray().put(r.optLong("t")).put(v[0]).put(v[1]).put(v[2]).put(v[3]).put(r.optDouble("v",0.0)))}
   val out=JSONObject().put("b",b).put("source","GitHub arşiv")
   if(bars(out).size>=60&&(bars(cached(c,path)).lastOrNull()?.time ?:0)<= (bars(out).lastOrNull()?.time ?:0)){save(c,path,out);return out}
  }catch(_:Exception){}
  return cached(c,path)
 }

 fun available(c:Context,path:String)=try{fetch(c,path)}catch(_:Exception){cached(c,path)}
}

class MarketJob:JobService() {
 @Volatile private var running:Thread?=null
 override fun onStartJob(params:JobParameters):Boolean {
  val worker=Thread {
   var retry=false
   try {Market.fetch(this,"scan.json")}catch(_:Exception){retry=true}
   if(!Thread.currentThread().isInterrupted){for(path in listOf("agent.json","ctx.json")){if(Thread.currentThread().isInterrupted)break;Market.available(this,path)}}
   if(!Thread.currentThread().isInterrupted) jobFinished(params,retry)
  }
  running=worker;worker.start();return true
 }
 override fun onStopJob(params:JobParameters):Boolean{running?.interrupt();running=null;return true}
}

internal data class Bar(val time:Long,val o:Double,val h:Double,val l:Double,val c:Double,val v:Double)
internal fun bars(data:JSONObject?):List<Bar> {
 val b=data?.optJSONArray("b") ?: return emptyList()
 return (0 until b.length()).mapNotNull {i ->
  val a=b.optJSONArray(i) ?: return@mapNotNull null
  val x=Bar(a.optLong(0),a.optDouble(1),a.optDouble(2),a.optDouble(3),a.optDouble(4),a.optDouble(5,0.0))
  x.takeIf{it.time>0 && listOf(it.o,it.h,it.l,it.c).all{n->n.isFinite()&&n>0}}
 }.sortedBy{it.time}.distinctBy{it.time}
}
internal fun ema(a:List<Double>,n:Int):List<Double> {
 var last=0.0; val k=2.0/(n+1)
 return a.mapIndexed{i,v-> last=if(i==0)v else v*k+last*(1-k);last}
}
internal fun sd(a:List<Double>):Double {val m=a.average();return sqrt(a.map{(it-m).pow(2)}.average())}
internal fun technical(b:List<Bar>):List<Pair<String,String>> {
 if(b.size<20)return emptyList()
 val c=b.map{it.c};val p=c.last();val a=c.takeLast(20);val mean=a.average();val sigma=sd(a)
 val changes=c.zipWithNext{u,v->v-u};val last=changes.takeLast(14)
 val up=last.sumOf{max(0.0,it)};val down=last.sumOf{max(0.0,-it)}
 val rsi=Legacy.rsi(c).last()
 val macd=ema(c,12).zip(ema(c,26)){x,y->x-y};val hist=macd.last()-ema(macd,9).last()
 val dates=b.takeLast(14);val hi=dates.maxOf{it.h};val lo=dates.minOf{it.l}
 val tp=b.takeLast(20).map{(it.h+it.l+it.c)/3};val tm=tp.average();val md=tp.map{abs(it-tm)}.average()
 val atr=b.zipWithNext{u,v->max(v.h-v.l,max(abs(v.h-u.c),abs(v.l-u.c)))}.takeLast(14).average()
 val yr=b.takeLast(252);val ylo=yr.minOf{it.l};val yhi=yr.maxOf{it.h}
 val out=mutableListOf("RSI 14" to fmt(rsi),"MACD histogram" to fmt(hist,3),"Stokastik %K 14" to fmt(if(hi>lo)100*(p-lo)/(hi-lo) else 50.0),"CCI 20" to fmt(if(md>0)(tp.last()-tm)/(0.015*md) else 0.0),"ATR 14 (basit)" to fmt(atr),"Bollinger üst / alt" to (fmt(mean+2*sigma)+" / "+fmt(mean-2*sigma)))
 for(n in listOf(5,20,50,100,200)) if(c.size>=n)out.add("SMA "+n to fmt(c.takeLast(n).average()))
 out.add("52 hafta aralık" to (fmt(ylo)+" – "+fmt(yhi)))
 for(r in listOf(.236,.382,.5,.618,.786))out.add("Fibonacci "+fmt(r*100,1)+"%" to fmt(yhi-(yhi-ylo)*r))
 return out
}
