package com.bistterminal.nativeapp

import android.app.Activity
import android.app.AlertDialog
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.*

class MainActivity:Activity() {
 private val bg=Color.rgb(11,18,31)
 private val surface=Color.rgb(23,35,54)
 private val ink=Color.rgb(235,242,250)
 private val muted=Color.rgb(158,174,195)
 private val blue=Color.rgb(83,165,245)
 private val green=Color.rgb(69,210,165)
 private val red=Color.rgb(248,112,122)
 private val handler=Handler(Looper.getMainLooper())
 private val worker=Executors.newSingleThreadExecutor()
 private val details=Executors.newFixedThreadPool(3)
 private val prefs by lazy{getSharedPreferences("terminal",MODE_PRIVATE)}
 private lateinit var screen:LinearLayout
 private lateinit var status:TextView
 private lateinit var menu:LinearLayout
 private lateinit var scroll:ScrollView
 private var scan=JSONObject()
 private var agent:JSONObject?=null
 private var simulation:JSONObject?=null
 private var ctx:JSONObject?=null
 private var reports:JSONObject?=null
 private var portfolio=JSONObject()
 private var page=0
 private var ticker=""
 private var stockTab=0
 private var radarFilter=0
 private var query=""
 private var sort=0
 private var paper=false
 private var chartDays=66
 private var history=emptyList<Bar>()
 private var stockContext:JSONObject?=null
 private var historicalLoading=false
 private var refreshRunning=false
 private var networkFailed=false
 private var backtestResult=""
 private var backtestRunning=false
 private var backtestMonths=6
 private var lastFetch=0L
 private val tick=object:Runnable{override fun run(){refresh();handler.postDelayed(this,300000)}}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  // Target SDK 34: avoids mandatory edge-to-edge for the initial native release.
  window.statusBarColor=bg;window.navigationBarColor=bg
  scan=Market.cached(this,"scan.json") ?: JSONObject()
  agent=Market.cached(this,"agent.json");simulation=Market.cached(this,"agent-sim.json")
  ctx=Market.cached(this,"ctx.json");reports=Market.cached(this,"reports.json")
  portfolio=try{JSONObject(prefs.getString("portfolio",null) ?: "{}")}catch(_:Exception){JSONObject()}
  if(portfolio.optJSONArray("real")==null)portfolio.put("real",JSONArray())
  if(portfolio.optJSONObject("paper")==null)portfolio.put("paper",JSONObject().put("cash",100000).put("pos",JSONArray()).put("log",JSONArray()))
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);setPadding(dp(14),dp(10),dp(14),dp(6))}
  setContentView(root)
  val head=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
  head.addView(txt("BIST TERMINAL",24,ink,true),LinearLayout.LayoutParams(0,-2,1f))
  head.addView(txt("NATIVE 13.1",11,blue,true))
  root.addView(head)
  status=txt("",11,muted);root.addView(status)
  val hs=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false}
  menu=LinearLayout(this);hs.addView(menu);root.addView(hs)
  scroll=ScrollView(this).apply{isFillViewport=true}
  screen=LinearLayout(this).apply{orientation=1;setPadding(0,dp(9),0,dp(12))}
  scroll.addView(screen);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(txt("Gecikmeli piyasa verisi • Yatırım tavsiyesi değildir",10,muted).apply{gravity=android.view.Gravity.CENTER})
  setStatus();render()
  try{
   val js=getSystemService(JOB_SCHEDULER_SERVICE) as JobScheduler
   if(js.getPendingJob(712)==null)js.schedule(JobInfo.Builder(712,ComponentName(this,MarketJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30*60*1000L).build())
  }catch(_:Exception){}
 }
 override fun onStart(){super.onStart();handler.removeCallbacks(tick);handler.post(tick)}
 override fun onStop(){handler.removeCallbacks(tick);super.onStop()}
 override fun onDestroy(){worker.shutdownNow();details.shutdownNow();super.onDestroy()}
 override fun onBackPressed(){if(page!=0)go(0) else super.onBackPressed()}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).roundToInt()
 private fun txt(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(4),0,dp(4))}
 private fun rounded(color:Int,r:Int=12)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
 private fun button(s:String,active:Boolean=false,action:()->Unit)=TextView(this).apply{
  text=s;textSize=14f;gravity=android.view.Gravity.CENTER;setTextColor(if(active)bg else ink);setTypeface(null,Typeface.BOLD);background=rounded(if(active)blue else surface,9);setPadding(dp(12),dp(11),dp(12),dp(11));isClickable=true;isFocusable=true;setOnClickListener{action()}
 }
 private fun card(title:String="",body:(LinearLayout)->Unit):LinearLayout {
  val v=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(10),dp(14),dp(10));background=rounded(surface)}
  val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(9);screen.addView(v,lp)
  if(title.isNotEmpty())v.addView(txt(title,16,blue,true))
  body(v);return v
 }
 private fun line(parent:LinearLayout,a:String,b:String,color:Int=ink){
  val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
  row.addView(txt(a,13,muted),LinearLayout.LayoutParams(0,-2,1f));row.addView(txt(b,14,color,true));parent.addView(row)
 }
 private fun title(s:String){screen.addView(txt(s,22,ink,true))}
 private fun note(s:String){screen.addView(txt(s,13,muted))}
 private fun controls(parent:LinearLayout,labels:List<String>,selected:Int,action:(Int)->Unit){
  val h=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false};val row=LinearLayout(this)
  labels.forEachIndexed{i,s->val lp=LinearLayout.LayoutParams(-2,-2);lp.rightMargin=dp(6);row.addView(button(s,i==selected){action(i)},lp)}
  h.addView(row);parent.addView(h)
 }
 private fun rows()=scan.optJSONArray("rows").objects().filter{allowed(it)}
 private fun find(t:String)=scan.optJSONArray("rows").objects().firstOrNull{it.optString("t")==t}
 private fun price(t:String)=find(t).number("p")
 private fun tone(v:Double)=if(v>0)green else if(v<0)red else muted
 private fun sigTone(s:String)=if(s.startsWith("AL"))green else if(s.startsWith("SAT"))red else muted
 private fun setStatus(){status.text=(if(refreshRunning)"Güncelleniyor • " else if(networkFailed)"Çevrimdışı • " else "")+"Son tarama: "+scan.optString("u","veri yok").replace("T"," ").take(16)+" UTC"}
 private fun refresh(){
  if(refreshRunning||isDestroyed)return
  refreshRunning=true;setStatus()
  worker.execute {
   val fresh=try{Market.fetch(this,"scan.json")}catch(_:Exception){null}
   val a=Market.available(this,"agent.json")
   val s=Market.available(this,"agent-sim.json")
   val c=Market.available(this,"ctx.json")
   val r=Market.available(this,"reports.json")
   runOnUiThread{if(isDestroyed)return@runOnUiThread;refreshRunning=false;networkFailed=fresh==null;lastFetch=System.currentTimeMillis();if(fresh!=null)scan=fresh
    if(a!=null)agent=a;if(s!=null)simulation=s;if(c!=null)ctx=c;if(r!=null)reports=r
    setStatus();render(keep=true)
   }
  }
 }
 private fun go(p:Int){page=p;scroll.scrollTo(0,0);if(p==2&&ticker.isEmpty()){val r=rows().firstOrNull();if(r!=null){openStock(r.optString("t"));return}};render()}
 private fun render(keep:Boolean=false){
  val y=if(keep)scroll.scrollY else 0
  menu.removeAllViews()
  listOf("Ana Sayfa","Radar","Hisse","Portföy","Ajan","Piyasa","Test").forEachIndexed{i,s->
   val lp=LinearLayout.LayoutParams(-2,-2);lp.rightMargin=dp(5);menu.addView(button(s,page==i){go(i)},lp)
  }
  screen.removeAllViews()
  when(page){0->home();1->radar();2->stock();3->portfolio();4->agentPage();5->market();6->testPage()}
  if(keep)scroll.post{scroll.scrollTo(0,y)}
 }
 private fun home(){
  title("Piyasa özeti")
  if(rows().isEmpty()){note("Tarama verisi henüz yok. Bağlantı sağlanınca otomatik yüklenir.");screen.addView(button("Tekrar dene"){refresh()});return}
  val r=rows();val br=scan.optJSONObject("br")
  card("BIST radar") {
   line(it,"İzlenen hisseler",r.size.toString())
   line(it,"AL / SAT",r.count{x->signal(x).startsWith("AL")}.toString()+" / "+r.count{x->signal(x).startsWith("SAT")})
   line(it,"50g ort. üzerinde",pct(br.number("a50")))
   line(it,"200g ort. üzerinde",pct(br.number("a200")))
   if(br.number("a50")<.2&&!scan.optBoolean("mkt",true))it.addView(txt("Piyasa çöküş rejimi • AL sinyalleri riskli",14,red,true))
  }
  card("Yüksek model yüzdeliği"){box->r.filter{it.optInt("lq")==1}.sortedByDescending{it.optDouble("pm",-1.0)}.take(6).forEach{stockRow(box,it)}}
  card("Ajan portföy"){box->val a=agent;if(a==null)box.addView(txt("Veri yok",13,muted))else{line(box,"Son seans",a.optString("last"));line(box,"Portföy değeri",fmt(a.optJSONArray("eq").objects().lastOrNull().number("e"))+" ₺");line(box,"Nakit",fmt(a.number("cash"))+" ₺")};box.addView(button("Ajanı aç"){go(4)})}
  card("Güncel haberler"){box->news(box,ctx?.optJSONArray("news"),5)}
 }
 private fun radar(){
  title("Radar")
  val search=EditText(this).apply{setSingleLine(true);hint="Hisse / şirket / sektör";setTextColor(ink);setHintTextColor(muted);setText(query);setPadding(dp(10),dp(8),dp(10),dp(8));background=rounded(surface)}
  screen.addView(search)
  controls(screen,listOf("Tümü","AL","SAT","Kırılım A/B","Sıçrama","Temettü","Temel"),radarFilter){radarFilter=it;render(true)}
  controls(screen,listOf("Model","Günlük değişim","Hacim","Hisse A–Z"),sort){sort=it;render(true)}
  val list=card("Hisseler"){}
  fun refill(){while(list.childCount>1)list.removeViewAt(1)
   val q=query.trim().uppercase(Locale.ROOT)
   val filtered=rows().filter{r->
    (q.isEmpty()||listOf("t","n","sec").any{r.optString(it).uppercase(Locale.ROOT).contains(q)})&&when(radarFilter){
     1->signal(r).startsWith("AL");2->signal(r).startsWith("SAT");3->r.optJSONObject("bk")?.optString("g") in listOf("A","B");4->r.optJSONObject("sp")!=null;5->r.optJSONObject("dv").number("y")>0;6->r.optJSONObject("fd").number("ts")>=65;else->true
    }
   }.let{when(sort){1->it.sortedByDescending{r->r.optDouble("d1",-999.0)};2->it.sortedByDescending{r->r.optDouble("tv",0.0)};3->it.sortedBy{r->r.optString("t")};else->it.sortedByDescending{r->r.optDouble("pm",-1.0)}}}
   list.addView(txt(filtered.size.toString()+" hisse",12,muted))
   filtered.forEach{stockRow(list,it)}
  }
  search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){query=s.toString();refill()};override fun afterTextChanged(s:Editable?){} })
  refill()
 }
 private fun stockRow(box:LinearLayout,r:JSONObject){
  val t=r.optString("t");val p=r.number("p");val change=r.number("d1");val sg=signal(r)
  val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(0,dp(9),0,dp(9));isClickable=true;setOnClickListener{openStock(t)}}
  val left=LinearLayout(this).apply{orientation=1;addView(txt(t,17,ink,true));addView(txt(r.optString("n").take(32),12,muted))}
  val right=LinearLayout(this).apply{orientation=1;gravity=android.view.Gravity.END;addView(txt(fmt(p)+" ₺",16,ink,true));addView(txt(pct(change),12,tone(change)))}
  row.addView(left,LinearLayout.LayoutParams(0,-2,1f));row.addView(right);row.addView(txt("  "+sg,13,sigTone(sg),true));box.addView(row)
  box.addView(View(this).apply{setBackgroundColor(bg)},LinearLayout.LayoutParams(-1,dp(1)))
 }
 private fun openStock(t:String){
  if(!symbolOk(t))return
  ticker=t;page=2;stockTab=0;history=bars(Market.cached(this,"d/"+t+".json"));stockContext=Market.cached(this,"c/"+t+".json");historicalLoading=true
  render();scroll.scrollTo(0,0)
  details.execute{
   val hist=Market.available(this,"d/"+t+".json");val c=Market.available(this,"c/"+t+".json")
   runOnUiThread{if(!isDestroyed&&ticker==t){history=bars(hist);stockContext=c;historicalLoading=false;if(page==2)render(true)}}
  }
 }
 private fun stock(){
  if(ticker.isEmpty()){note("Radar listesinden bir hisse seç.");screen.addView(button("Radar"){go(1)});return}
  val r=find(ticker);val x=r?.optJSONObject("x");val f=r?.optJSONObject("fd");val bs=r?.optJSONObject("bs");val p=r.number("p")
  val sg=signal(r)
  val search=EditText(this).apply{setSingleLine(true);hint="Hisse kodu";setText(ticker);setTextColor(ink);setHintTextColor(muted)}
  val top=LinearLayout(this);top.addView(search,LinearLayout.LayoutParams(0,-2,1f));top.addView(button("Ara"){val t=search.text.toString().trim().uppercase(Locale.ROOT);if(symbolOk(t))openStock(t)});screen.addView(top)
  title(ticker+" • "+(r?.optString("n") ?: ""))
  card{box->box.addView(txt(fmt(p)+" ₺",32,ink,true));box.addView(txt(pct(r.number("d1"))+"   "+sg,17,sigTone(sg),true));line(box,"Model yüzdeliği",pct(r.number("pm")));line(box,"Likidite sıra",r?.optString("lr","—") ?: "—");box.addView(button("Gerçek portföye ekle"){paper=false;addPosition(ticker)});box.addView(button("Sanal portföye ekle"){paper=true;addPosition(ticker)})}
  controls(screen,listOf("Genel","Grafik","Teknik","Araştırma","KAP / Haber","Rapor"),stockTab){stockTab=it;render()}
  when(stockTab){
   0->{card("Temel analiz"){box->
    fields(box,f,listOf("ts" to "Temel skor","fv" to "Adil değer","pt" to "Analist ort. hedef","pe" to "İleri F/K","pb" to "PD/DD","roe" to "Özkaynak kârlılığı","nm" to "Net marj","nd" to "Net borç/FAVÖK"))
    fields(box,bs,listOf("bv" to "Defter değeri/hisse","cr" to "Cari oran","ni" to "Net kâr (TTM)","rv" to "Ciro (TTM)"))
    if(bs.number("bv").isFinite()&&p<bs.number("bv"))box.addView(txt("Fiyat defter değerinin altında; tek başına alım gerekçesi değildir.",13,muted))
   };card("Performans"){box->line(box,"1 gün",pct(r.number("d1")));for(n in listOf(5,21,63,126,252)){line(box,n.toString()+" seans",pct(if(history.size>n)history.last().c/history[history.size-1-n].c-1 else Double.NaN))};line(box,"Temettü verimi",pct(r?.optJSONObject("dv").number("y")))}}
   1->{controls(screen,listOf("1A","3A","6A","1Y","2Y"),listOf(22,66,132,252,504).indexOf(chartDays)){chartDays=listOf(22,66,132,252,504)[it];render()};if(history.isNotEmpty())card("Günlük mum grafik"){box->box.addView(CandleChart(this,history,chartDays),LinearLayout.LayoutParams(-1,dp(300)));box.addView(txt("Turuncu MA20 • Mavi MA50 • Mor MA200",12,muted))}else note(if(historicalLoading)"Veri yükleniyor…" else "Geçmiş fiyat verisi yok.")}
   2->{card("Tarama göstergeleri"){box->fields(box,x,listOf("r" to "RSI 14","s50" to "SMA50","s200" to "SMA200","at" to "ATR","h20" to "20g direnç","l20" to "20g destek","h55" to "55g direnç","l55" to "55g destek"));line(box,"Kırılım derecesi",r?.optJSONObject("bk")?.optString("g","—") ?: "—")};card("Geçmiş veriden hesaplanan"){box->val v=technical(history);if(v.isEmpty())box.addView(txt(if(historicalLoading)"Yükleniyor…" else "Yetersiz geçmiş veri",13,muted));v.forEach{line(box,it.first,it.second)}}}
   3->{card("Araştırma özeti"){box->
    val s50=x.number("s50");val s200=x.number("s200")
    val trend=if(p>s50&&s50>s200)"Yukarı" else if(p<s50&&s50<s200)"Aşağı" else "Belirsiz"
    line(box,"Trend",trend);line(box,"Model",sg);line(box,"Temel skor",fmt(f.number("ts"),0));line(box,"Adil değere fark",pct(f.number("fu")));line(box,"RSI",fmt(x.number("r")));line(box,"20 günlük dip",fmt(x.number("l20")))
    val at=x.number("at");val stop=r?.optJSONObject("bk").number("st").takeIf{it>0} ?: (p-2.5*at)
    val ref=listOf(f.number("fv"),f.number("pt"),x.number("h55")).filter{it>p}.minOrNull() ?: (p+3*at)
    line(box,"Örnek stop seviyesi",fmt(stop));line(box,"Örnek hedef",fmt(ref));line(box,"Risk/getiri",fmt(if(p>stop)(ref-p)/(p-stop) else Double.NaN))
    if(x.number("r")>75)box.addView(txt("RSI yüksek; aşırı alım riski.",13,red))
    if(bs.number("ni")<0)box.addView(txt("Son 12 ay net zarar.",13,red))
    if(r?.optInt("lq")==0)box.addView(txt("Düşük likidite riski.",13,red))
    box.addView(button("Araştırma notunu paylaş"){share(ticker+" | "+sg+" | "+trend+"\nFiyat "+fmt(p)+" ₺\nRSI "+fmt(x.number("r"))+"\nAdil değer "+fmt(f.number("fv"))+"\nSon tarama "+scan.optString("u")+"\nYatırım tavsiyesi değildir.")})
   };card("Sektör karşılaştırması"){box->val sec=r?.optString("sec");if(!sec.isNullOrBlank())rows().filter{it.optString("sec")==sec}.sortedByDescending{it.optDouble("tv",0.0)}.take(6).forEach{stockRow(box,it)}}}
   4->{card("KAP bildirimleri"){box->kap(box,stockContext?.optJSONArray("kap"))};card("Haber akışı"){box->news(box,stockContext?.optJSONArray("news"),30)}}
   5->{card("Analist raporu"){box->val rep=reports?.optJSONObject(ticker) ?: reports?.optJSONObject("rec")?.optJSONObject(ticker);if(rep==null)box.addView(txt("Kayıtlı analist raporu yok",13,muted))else{line(box,"Kurum",rep.optString("kurum","—"));fields(box,rep,listOf("hedef" to "Hedef fiyat","stop" to "Stop","s1" to "Direnç","d1" to "Destek"))};fields(box,f,listOf("pt" to "Ortalama analist hedefi","pn" to "Analist sayısı","fv" to "Adil değer"))}}
  }
 }
 private fun fields(box:LinearLayout,o:JSONObject?,keys:List<Pair<String,String>>){keys.forEach{(k,n)->line(box,n,fmt(o.number(k)))}}
 private fun news(box:LinearLayout,a:JSONArray?,limit:Int){val v=a.objects().take(limit);if(v.isEmpty())box.addView(txt("Kayıt yok",13,muted));for(r in v){val text=txt(r.optString("t","Haber"),15,ink,true);box.addView(text);box.addView(txt(r.optString("s"),11,muted));text.setOnClickListener{openLink(r.optString("l"))}}}
 private fun kap(box:LinearLayout,a:JSONArray?){val v=a.objects().take(30);if(v.isEmpty())box.addView(txt("Bildirim yok",13,muted));for(r in v){val text=txt(r.optString("g")+" • "+r.optString("s"),15,ink,true);box.addView(text);box.addView(txt(r.optString("m"),12,muted));text.setOnClickListener{val id=r.optString("i");if(id.matches(Regex("[0-9]+")))openLink("https://www.kap.org.tr/tr/Bildirim/"+id)}}}
 private fun openLink(link:String){if(link.startsWith("https://"))try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(link)))}catch(_:Exception){}}
 private fun share(s:String){startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Paylaş"))}
 private fun positions(p:Boolean):JSONArray=if(p)portfolio.getJSONObject("paper").optJSONArray("pos") ?: JSONArray() else portfolio.getJSONArray("real")
 private fun savePortfolio(){prefs.edit().putString("portfolio",portfolio.toString()).apply()}
 private fun portfolio(){
  title("Portföy")
  controls(screen,listOf("Gerçek","Sanal"),if(paper)1 else 0){paper=it==1;render()}
  val cash=if(paper)portfolio.getJSONObject("paper").optDouble("cash",100000.0) else 0.0
  val pos=positions(paper).objects();val known=pos.filter{price(it.optString("t")).isFinite()}
  val value=known.sumOf{it.number("q")*price(it.optString("t"))};val cost=known.sumOf{it.number("q")*it.number("p")}
  card("Değer ve kâr / zarar"){box->line(box,if(known.size==pos.size)"Toplam değer" else "Fiyatı bilinen pozisyonlar",fmt(value+cash)+" ₺");line(box,"Maliyet",fmt(cost)+" ₺");line(box,"K/Z",fmt(value-cost)+" ₺",tone(value-cost));line(box,"K/Z %",pct(if(cost>0)value/cost-1 else Double.NaN));if(paper)line(box,"Sanal nakit",fmt(cash)+" ₺");if(known.size!=pos.size)box.addView(txt("Bazı pozisyonlarda güncel fiyat bulunamadı.",13,red))}
  card("Pozisyonlar"){box->if(pos.isEmpty())box.addView(txt("Henüz pozisyon yok. Eski uygulamanın yedeğini yükleyebilirsin.",13,muted))
   pos.forEachIndexed{i,q->val t=q.optString("t");val p=price(t);val qty=q.number("q");val buy=q.number("p");val sg=signal(find(t))
    val item=txt(t+" • "+fmt(qty,0)+" lot • "+sg,17,sigTone(sg),true);box.addView(item);item.setOnClickListener{openStock(t)}
    line(box,"Alış / son",fmt(buy)+" / "+fmt(p));line(box,"K/Z",fmt(qty*(p-buy))+" ₺  "+pct(p/buy-1),tone(p-buy))
    if(value>0&&p.isFinite()&&qty*p/value>.30)box.addView(txt("Yoğunlaşma riski: portföyün %30 üzerinde",12,red))
    box.addView(button(if(paper)"Sanal sat" else "Kaydı kaldır"){removePosition(i,paper)})
   }
   box.addView(button("Pozisyon ekle"){addPosition("")})
  }
  card("Yedek / aktarım"){box->box.addView(button("Eski BIST Terminal yedeğini yükle"){importDialog()});box.addView(button("Yedeği paylaş"){share(portfolio.toString())});box.addView(txt("Önceki uygulamadaki yedek metni (real / paper) desteklenir. Gerçek lot ve alış maliyeti aracı kurum verisi gerektirir; piyasa fiyatı otomatik.",12,muted))}
 }
 private fun entry(h:String,numeric:Boolean=false)=EditText(this).apply{hint=h;setSingleLine(true);if(numeric)inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL}
 private fun addPosition(initial:String){
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),0,dp(20),0)}
  val t=entry("Hisse kodu");t.setText(initial);val q=entry("Lot",true);val c=entry("Gerçek alış fiyatı",true)
  box.addView(t);box.addView(q);if(!paper)box.addView(c)
  val virtual=paper
  if(virtual && networkFailed){toast("Sanal işlem için bağlantı gerekli.");return}
  val dialog=AlertDialog.Builder(this).setTitle(if(virtual)"Sanal pozisyon" else "Gerçek işlem kaydı").setView(box).setNegativeButton("İptal",null).setPositiveButton("Kaydet",null).create()
  dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val sym=t.text.toString().trim().uppercase(Locale.ROOT);val qty=q.text.toString().replace(',','.').toDoubleOrNull();val purchase=if(virtual)price(sym) else c.text.toString().replace(',','.').toDoubleOrNull() ?: Double.NaN
   if(!symbolOk(sym)||qty==null||!qty.isFinite()||qty<=0||!purchase.isFinite()||purchase<=0){toast("Geçerli işlem bilgisi veya piyasa verisi gerekli.");return@setOnClickListener}
   val a=positions(virtual);val amount=qty*purchase*1.001
   if(!amount.isFinite()){toast("Geçersiz tutar");return@setOnClickListener}
   if(virtual){val p=portfolio.getJSONObject("paper");val cash=p.optDouble("cash",0.0);if(amount>cash){toast("Sanal nakit yetersiz");return@setOnClickListener};p.put("cash",cash-amount)}
   a.put(JSONObject().put("t",sym).put("q",qty).put("p",purchase).put("d",java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(java.util.Date())).put("id",System.currentTimeMillis()));savePortfolio();dialog.dismiss();go(3)
  }}
  dialog.show()
 }
 private fun removePosition(i:Int,virtual:Boolean){
  val a=positions(virtual);val q=a.optJSONObject(i) ?: return
  val p=price(q.optString("t"))
  if(virtual&&(networkFailed||!p.isFinite())){toast("Güncel fiyat yok");return}
  AlertDialog.Builder(this).setMessage(if(virtual)"Sanal pozisyon güncel fiyattan satılsın mı?" else "Bu kayıt silinsin mi? Gerçek satış emri gönderilmez.").setNegativeButton("İptal",null).setPositiveButton("Onayla"){_,_->
   if(virtual){val paper=portfolio.getJSONObject("paper");paper.put("cash",paper.optDouble("cash",0.0)+q.number("q")*p*.999);val log=paper.optJSONArray("log") ?: JSONArray().also{paper.put("log",it)};log.put(JSONObject().put("t",q.optString("t")).put("q",q.number("q")).put("p",q.number("p")).put("x",p))}
   a.remove(i);savePortfolio();render(true)
  }.show()
 }
 private fun importDialog(){
  val clipboard=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
  val input=EditText(this).apply{hint="Yedek JSON metni";minLines=4;setText(clipboard.primaryClip?.takeIf{it.itemCount>0}?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString() ?: "")}
  AlertDialog.Builder(this).setTitle("Portföy yedeğini içe aktar").setView(input).setMessage("Mevcut yerel portföy yerine aktarılır.").setNegativeButton("İptal",null).setPositiveButton("Yükle"){_,_->
   try{val j=JSONObject(input.text.toString());val real=j.getJSONArray("real");val p=j.getJSONObject("paper");val virtual=p.getJSONArray("pos");require(p.number("cash").isFinite()&&p.number("cash")>=0);for(a in listOf(real,virtual)){require(a.length()==a.objects().size);a.objects().forEach{require(symbolOk(it.optString("t"))&&it.number("q").isFinite()&&it.number("q")>0&&it.number("p").isFinite()&&it.number("p")>0)}};prefs.edit().putString("previousPortfolio",portfolio.toString()).apply();portfolio=j;savePortfolio();render();toast("Yedek yüklendi")}catch(_:Exception){toast("Geçersiz yedek. Veriler değiştirilmedi.")}
  }.show()
 }
 private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_SHORT).show()}
 private fun agentPage(){
  title("Ajan portföy")
  note("Sanal işlem modeli • Gerçek emir göndermez • Başlangıç 100.000 ₺")
  agentBlock(agent,false)
  agentBlock(simulation,true)
 }
 private fun agentBlock(a:JSONObject?,sim:Boolean){
  card(if(sim)"Geçmiş simülasyon" else "Güncel ajan"){box->
   if(a==null){box.addView(txt("Veri alınamadı",13,muted));return@card}
   val eq=a.optJSONArray("eq").objects();val last=eq.lastOrNull();val start=a.optJSONObject("cfg").number("cash0").takeIf{it>0} ?:100000.0
   val value=last.number("e");line(box,"Dönem",a.optString("start")+" – "+a.optString("last"));line(box,"Portföy değeri",fmt(value)+" ₺");line(box,"Toplam getiri",pct(value/start-1),tone(value-start));line(box,"Evren getirisi",pct(last.number("b")/start-1));line(box,"Nakit",fmt(a.number("cash"))+" ₺")
   if(eq.size>1)box.addView(EquityChart(this,eq.map{it.number("e")},eq.map{it.number("b")}),LinearLayout.LayoutParams(-1,dp(155)))
   val note=a.optString("note");if(note.isNotEmpty())box.addView(txt(note,12,muted))
   if(sim){box.addView(txt("Geçmişe dönük simülasyon; seçim yanlılığı olabilir. Gerçek getiri değildir.",12,muted));return@card}
   box.addView(txt("Açık pozisyonlar",15,blue,true));val pos=a.optJSONArray("pos").objects();if(pos.isEmpty())box.addView(txt("Açık pozisyon yok",13,muted))
   for(q in pos){val t=q.optString("t");val row=txt(t+" • "+q.optString("q")+" lot • "+pct(q.number("c")/q.number("p")-1),15,ink,true);box.addView(row);row.setOnClickListener{openStock(t)};line(box,"Stop",fmt(q.number("st")))}
   box.addView(txt("Sonraki seans için bekleyen sanal emirler",15,blue,true));for(q in a.optJSONArray("pend").objects()){val row=txt(q.optString("s")+" "+q.optString("t")+" • "+q.optString("why"),14,sigTone(q.optString("s")));box.addView(row);row.setOnClickListener{openStock(q.optString("t"))}}
   box.addView(txt("Son kapanan işlemler",15,blue,true));a.optJSONArray("log").objects().takeLast(12).reversed().forEach{line(box,it.optString("t")+" "+it.optString("xd"),pct(it.number("pl")),tone(it.number("pl")))}
  }
 }
 private fun market(){
  title("Piyasa / makro")
  card("Makro göstergeler"){box->val a=ctx?.optJSONArray("macro").objects();if(a.isEmpty())box.addView(txt("Makro veri yok",13,muted));for(r in a){line(box,r.optString("n"),fmt(r.number("p")));line(box,"1g / 5g / 20g",pct(r.number("d1"))+" / "+pct(r.number("d5"))+" / "+pct(r.number("d20")))}}
  card("Sektörler"){box->rows().filter{it.optString("sec").isNotEmpty()&&it.number("d1").isFinite()}.groupBy{it.optString("sec")}.map{(s,l)->s to l.map{it.number("d1")}.average()}.sortedByDescending{it.second}.forEach{line(box,it.first,pct(it.second),tone(it.second))}}
  card("Piyasa haberleri"){box->news(box,ctx?.optJSONArray("news"),30)}
 }
 private fun testPage(){
  title("Geriye dönük test")
  note("Önceki uygulamanın Ridge v1 modelinin 27 özellik ve katsayılarıyla tarihsel kontrol.")
  controls(screen,listOf("1 ay","3 ay","6 ay","12 ay"),listOf(1,3,6,12).indexOf(backtestMonths)){backtestMonths=listOf(1,3,6,12)[it];render()}
  card("Model testi"){box->box.addView(txt(if(backtestRunning)"Geçmiş günlük veriler yükleniyor…" else if(backtestResult.isNotEmpty())backtestResult else "En likit 60 hisse, 10 ve 20 seans ileri göreli getiri.",14,ink));if(!backtestRunning)box.addView(button("Testi başlat"){runTest()})}
  agentBlock(simulation,true)
 }
 private fun runTest(){
  if(backtestRunning)return
  val symbols=rows().filter{it.optInt("lq")==1}.sortedByDescending{it.optDouble("tv",0.0)}.take(60).map{it.optString("t")}.filter{symbolOk(it)}
  val months=backtestMonths;backtestRunning=true;render()
  // Dedicated executor so periodic scan refresh remains responsive.
  details.execute{
   val result=try{val pool=Executors.newFixedThreadPool(6);val records=try{pool.invokeAll(symbols.map{t->java.util.concurrent.Callable{bars(Market.cached(this,"d/"+t+".json") ?: Market.available(this,"d/"+t+".json"))}}).mapNotNull{try{it.get()}catch(_:Exception){null}}}finally{pool.shutdownNow()};Backtest.evaluate(records,months)}catch(e:Exception){"Test verisi alınamadı: "+(e.message ?: "")}
   runOnUiThread{if(!isDestroyed){backtestRunning=false;backtestResult=result;if(page==6)render(true)}}
  }
 }
}

private class EquityChart(c:android.content.Context,private val a:List<Double>,private val b:List<Double>):View(c){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);val all=(a+b).filter{it.isFinite()};if(all.size<2)return;val low=all.minOrNull()!!;val range=(all.maxOrNull()!!-low).coerceAtLeast(1.0)
  fun draw(v:List<Double>,color:Int){p.color=color;p.strokeWidth=3f;p.style=Paint.Style.STROKE;val path=Path();var started=false;v.forEachIndexed{i,x->if(x.isFinite()){val px=10+(width-20)*i.toFloat()/max(1,v.size-1);val py=(height-10)-(height-20)*((x-low)/range).toFloat();if(!started){path.moveTo(px,py);started=true}else path.lineTo(px,py)}};canvas.drawPath(path,p)}
  draw(b,Color.GRAY);draw(a,Color.rgb(69,210,165))
 }
}
private class CandleChart(c:android.content.Context,private val all:List<Bar>,private val days:Int):View(c){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);val b=all.takeLast(days);if(b.size<2)return;val close=all.map{it.c};val offset=all.size-b.size;val moving=listOf(20,50,200).map{n->b.indices.map{i->val j=offset+i;if(j+1<n)Double.NaN else close.subList(j-n+1,j+1).average()}}
  val levels=(b.flatMap{listOf(it.h,it.l)}+moving.flatten()).filter{it.isFinite()};val low=levels.minOrNull()!!;val hi=levels.maxOrNull()!!;val range=(hi-low).coerceAtLeast(.0001);val left=8f;val right=width-90f;val bottom=height-25f;val top=16f
  fun y(x:Double)=bottom-(bottom-top)*((x-low)/range).toFloat()
  fun x(i:Int)=left+(right-left)*(i+.5f)/b.size
  p.textSize=22f
  for(i in 0..4){val level=low+(hi-low)*i/4;p.color=0xff405067.toInt();p.strokeWidth=1f;canvas.drawLine(left,y(level),right,y(level),p);p.color=Color.LTGRAY;canvas.drawText(fmt(level),right+5,y(level)+6,p)}
  val w=((right-left)/b.size*.7f).coerceAtLeast(1f)
  b.forEachIndexed{i,v->p.color=if(v.c>=v.o)Color.rgb(69,210,165) else Color.rgb(248,112,122);p.strokeWidth=1.5f;canvas.drawLine(x(i),y(v.h),x(i),y(v.l),p);canvas.drawRect(x(i)-w/2,min(y(v.o),y(v.c)),x(i)+w/2,max(y(v.o),y(v.c)).coerceAtLeast(min(y(v.o),y(v.c))+1),p)}
  moving.forEachIndexed{k,v->p.color=listOf(0xfff59e0b.toInt(),0xff38bdf8.toInt(),0xffa78bfa.toInt())[k];p.strokeWidth=2f;for(i in 1 until v.size)if(v[i].isFinite()&&v[i-1].isFinite())canvas.drawLine(x(i-1),y(v[i-1]),x(i),y(v[i]),p)}
 }
}
