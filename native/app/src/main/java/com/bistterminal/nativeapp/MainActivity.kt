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
 private var darkMode=false
 private val bg get()=if(darkMode)Color.rgb(12,21,32) else Color.rgb(244,247,249)
 private val surface get()=if(darkMode)Color.rgb(22,34,47) else Color.WHITE
 private val field get()=if(darkMode)Color.rgb(33,48,62) else Color.rgb(239,244,246)
 private val border get()=if(darkMode)Color.rgb(47,64,78) else Color.rgb(215,225,230)
 private val ink get()=if(darkMode)Color.rgb(235,242,248) else Color.rgb(18,42,55)
 private val muted get()=if(darkMode)Color.rgb(165,183,195) else Color.rgb(85,106,119)
 private val blue get()=if(darkMode)Color.rgb(100,219,207) else Color.rgb(0,108,104)
 private val actionColor=Color.rgb(0,112,104)
 private val accentBg get()=if(darkMode)Color.rgb(27,65,66) else Color.rgb(221,242,239)
 private val green get()=if(darkMode)Color.rgb(104,222,174) else Color.rgb(0,116,76)
 private val red get()=if(darkMode)Color.rgb(255,141,151) else Color.rgb(181,48,62)
 private val positiveBg get()=if(darkMode)Color.rgb(26,65,53) else Color.rgb(222,243,233)
 private val negativeBg get()=if(darkMode)Color.rgb(74,38,47) else Color.rgb(253,231,236)
 private val handler=Handler(Looper.getMainLooper())
 private val worker=Executors.newSingleThreadExecutor()
 private val details=Executors.newFixedThreadPool(3)
 private val prefs by lazy{getSharedPreferences("terminal",MODE_PRIVATE)}
 private lateinit var screen:LinearLayout
 private lateinit var status:TextView
 private lateinit var refreshButton:TextView
 private lateinit var progress:ProgressBar
 private var manualRefresh=false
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
 private var intradayMode=false
 private var intraBusy=false
 private var intraLast=0L
 private var intraRows=emptyList<Triple<String,Legacy.Intraday,Double>>()
 private val intraSources=mutableMapOf<String,String>()
 private val dailyData=mutableMapOf<String,JSONObject>()
 private var portfolioLoading=false
 private var riskMap=emptyMap<String,Legacy.Risk>()
 private var selectedBreak=0
 private var weakOnly=true
 private var visibleLimit=100
 private var oldReport=JSONObject()
 private val intradayTick=object:Runnable{override fun run(){if(page==1&&intradayMode)loadIntraday();handler.postDelayed(this,60000)}}
 private val tick=object:Runnable{override fun run(){refresh();handler.postDelayed(this,300000)}}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  darkMode=prefs.getBoolean("darkMode",false)
  try{oldReport=JSONObject(assets.open("legacy-report.json").bufferedReader().use{it.readText()})}catch(_:Exception){}
  // Target SDK 34: avoids mandatory edge-to-edge for the initial native release.
  window.statusBarColor=surface;window.navigationBarColor=surface
  window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
  if(!darkMode){window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if(android.os.Build.VERSION.SDK_INT>=26)View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)}
  scan=Market.cached(this,"scan.json") ?: JSONObject()
  networkFailed=true
  agent=Market.cached(this,"agent.json");simulation=Market.cached(this,"agent-sim.json")
  ctx=Market.cached(this,"ctx.json");reports=Market.cached(this,"reports.json")
  portfolio=try{JSONObject(prefs.getString("portfolio",null) ?: "{}")}catch(_:Exception){JSONObject()}
  if(portfolio.optJSONArray("real")==null)portfolio.put("real",JSONArray())
  if(portfolio.optJSONObject("paper")==null)portfolio.put("paper",JSONObject().put("cash",100000).put("pos",JSONArray()).put("log",JSONArray()))
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg);isFocusableInTouchMode=true}
  setContentView(root)
  val header=LinearLayout(this).apply{orientation=1;setBackgroundColor(surface);setPadding(dp(16),dp(10),dp(16),dp(8))}
  val head=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
  val brand=LinearLayout(this).apply{orientation=1}
  brand.addView(txt("BIST TERMINAL",21,ink,true).apply{setPadding(0,0,0,0);letterSpacing=.04f})
  brand.addView(txt("Borsa İstanbul • 13.4",11,muted).apply{setPadding(0,dp(2),0,0)})
  head.addView(brand,LinearLayout.LayoutParams(0,-2,1f))
  refreshButton=button("↻ Yenile",true){refresh(true)}.apply{contentDescription="Yenile"}
  head.addView(refreshButton,LinearLayout.LayoutParams(-2,dp(43)))
  header.addView(head)
  status=txt("",11,muted).apply{setPadding(0,dp(7),0,0);maxLines=2};header.addView(status)
  progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{isIndeterminate=true;indeterminateTintList=android.content.res.ColorStateList.valueOf(actionColor);visibility=View.GONE}
  header.addView(progress,LinearLayout.LayoutParams(-1,dp(3)))
  root.addView(header)
  root.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(-1,dp(1)))
  scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false;isVerticalScrollBarEnabled=false}
  screen=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(10),dp(14),dp(12))}
  scroll.addView(screen);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(-1,dp(1)))
  menu=LinearLayout(this).apply{setBackgroundColor(surface);gravity=android.view.Gravity.CENTER}
  root.addView(menu,LinearLayout.LayoutParams(-1,dp(66)))
  root.requestFocus()
  setStatus();render()
  try{
   val js=getSystemService(JOB_SCHEDULER_SERVICE) as JobScheduler
   if(js.allPendingJobs.none{it.id==712})js.schedule(JobInfo.Builder(712,ComponentName(this,MarketJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30*60*1000L).build())
  }catch(_:Exception){}
 }
 override fun onStart(){super.onStart();handler.removeCallbacks(tick);handler.post(tick);handler.removeCallbacks(intradayTick);handler.post(intradayTick)}
 override fun onStop(){handler.removeCallbacks(tick);handler.removeCallbacks(intradayTick);super.onStop()}
 override fun onDestroy(){worker.shutdownNow();details.shutdownNow();super.onDestroy()}
 override fun onBackPressed(){if(page!=0)go(0) else super.onBackPressed()}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).roundToInt()
 private fun txt(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(0,dp(4),0,dp(4))}
 private fun rounded(color:Int,r:Int=12,stroke:Int=0)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
 private fun button(s:String,active:Boolean=false,action:()->Unit)=TextView(this).apply{
  text=s;textSize=13f;gravity=android.view.Gravity.CENTER;setTextColor(if(active)Color.WHITE else ink);setTypeface(null,Typeface.BOLD);background=rounded(if(active)actionColor else field,11,if(active)0 else border);setPadding(dp(12),dp(10),dp(12),dp(10));minHeight=dp(42);isClickable=true;isFocusable=true;setOnClickListener{action()}
 }
 private fun card(title:String="",body:(LinearLayout)->Unit):LinearLayout {
  val v=LinearLayout(this).apply{orientation=1;setPadding(dp(14),dp(12),dp(14),dp(12));background=rounded(surface,15,border)}
  val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10);screen.addView(v,lp)
  if(title.isNotEmpty())v.addView(txt(title,16,ink,true).apply{setPadding(0,0,0,dp(9))})
  body(v);return v
 }
 private fun line(parent:LinearLayout,a:String,b:String,color:Int=ink){
  val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
  row.addView(txt(a,13,muted).apply{setPadding(0,dp(6),dp(8),dp(6))},LinearLayout.LayoutParams(0,-2,1f))
  row.addView(txt(b,14,color,true).apply{gravity=android.view.Gravity.END;setPadding(0,dp(6),0,dp(6))},LinearLayout.LayoutParams(0,-2,1f))
  parent.addView(row);parent.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(-1,dp(1)))
 }
 private fun title(s:String){screen.addView(txt(s,23,ink,true).apply{setPadding(0,dp(4),0,dp(10))})}
 private fun note(s:String){screen.addView(txt(s,13,muted))}
 private fun controls(parent:LinearLayout,labels:List<String>,selected:Int,action:(Int)->Unit){
  val row=LinearLayout(this).apply{orientation=0}
  val equal=labels.size<=5&&labels.all{it.length<=13}
  labels.forEachIndexed{i,s->val lp=if(equal)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-2,-2);if(i<labels.lastIndex)lp.rightMargin=dp(5);row.addView(button(s,i==selected){action(i)}.apply{if(equal)setPadding(dp(4),dp(9),dp(4),dp(9))},lp)}
  val lp=LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(10)
  if(equal)parent.addView(row,lp) else{val h=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false};h.addView(row);parent.addView(h,lp)}
 }
 private fun optionButton(label:String,values:List<String>,selected:Int,action:(Int)->Unit)=button(label+"  ·  "+values.getOrElse(selected){"Tümü"}+"  ▾"){dialog().setTitle(label).setSingleChoiceItems(values.toTypedArray(),selected){d,i->d.dismiss();action(i)}.setNegativeButton("Kapat",null).show()}
 private fun dialog()=AlertDialog.Builder(this,if(darkMode)android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert)
 private fun tag(value:String,color:Int,fill:Int)=txt(value,12,color,true).apply{background=rounded(fill,7);setPadding(dp(8),dp(5),dp(8),dp(5));gravity=android.view.Gravity.CENTER}
 private fun stat(label:String,value:String,color:Int=ink):LinearLayout=LinearLayout(this).apply{orientation=1;setPadding(dp(8),dp(8),dp(8),dp(8));addView(txt(label,11,muted));addView(txt(value,19,color,true))}
 private fun metricRow(parent:LinearLayout,vararg tiles:LinearLayout){val r=LinearLayout(this);tiles.forEachIndexed{i,v->if(i>0)r.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(dp(1),-1));r.addView(v,LinearLayout.LayoutParams(0,-2,1f))};parent.addView(r)}
 private fun more(){val items=arrayOf("Ajan portföyü","Piyasa ve makro","Geriye dönük test",if(darkMode)"Açık görünüm" else "Koyu görünüm");dialog().setTitle("Diğer").setItems(items){_,i->when(i){0->go(4);1->go(5);2->go(6);3->{prefs.edit().putBoolean("darkMode",!darkMode).apply();recreate()}}}.setNegativeButton("Kapat",null).show()}
 private fun buildNav(){
  menu.removeAllViews()
  listOf("Ana Sayfa","Radar","Hisse","Portföy","Diğer").forEachIndexed{i,label->
   val active=if(i==4)page>=4 else page==i
   val col=LinearLayout(this).apply{orientation=1;gravity=android.view.Gravity.CENTER;contentDescription=label;isClickable=true;isFocusable=true;setOnClickListener{if(i==4)more() else go(i)}}
   val icon=NavGlyph(this,i,if(active)blue else muted).apply{background=rounded(if(active)accentBg else surface,10)}
   col.addView(icon,LinearLayout.LayoutParams(dp(45),dp(30)))
   col.addView(txt(label,11,if(active)blue else muted,active).apply{gravity=android.view.Gravity.CENTER;setPadding(0,dp(2),0,0);maxLines=1})
   menu.addView(col,LinearLayout.LayoutParams(0,-1,1f))
  }
 }
 private fun rows()=scan.optJSONArray("rows").objects().filter{allowed(it)}
 private fun stockOptions()=rows().map{StockOption(it.optString("t"),it.optString("n"),it.optString("sec"),it.number("p"))}
 private data class StockField(val root:LinearLayout,val input:EditText)
 private fun stockInput(hintText:String,initial:String="",withButton:Boolean=false,chosen:(StockOption)->Unit):StockField{
  val root=LinearLayout(this).apply{orientation=1}
  val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
  val input=EditText(this).apply{
   hint=hintText;setSingleLine(true);setTextColor(ink);setHintTextColor(muted);textSize=15f
   inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
   imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
   background=rounded(surface,12,border);setPadding(dp(12),dp(10),dp(12),dp(10));minHeight=dp(46)
   setText(initial);setSelectAllOnFocus(initial.isNotEmpty())
  }
  val lp=LinearLayout.LayoutParams(0,dp(46),1f);if(withButton)lp.rightMargin=dp(7);row.addView(input,lp)
  root.addView(row)
  val list=LinearLayout(this).apply{orientation=1;setBackgroundColor(surface)}
  val results=ScrollView(this).apply{background=rounded(surface,12,border);isFillViewport=false;isVerticalScrollBarEnabled=true;visibility=View.GONE;addView(list)}
  root.addView(results,LinearLayout.LayoutParams(-1,0).apply{topMargin=dp(4)})
  var selecting=false
  fun dismiss(){results.visibility=View.GONE}
  fun select(o:StockOption){
   selecting=true;input.setText(o.symbol);input.setSelection(o.symbol.length);selecting=false;dismiss()
   (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(input.windowToken,0)
   input.clearFocus();chosen(o)
  }
  fun show(){
   if(selecting||!input.hasFocus()){dismiss();return}
   val values=StockSearch.rank(stockOptions(),input.text.toString(),10);list.removeAllViews()
   if(input.text.toString().isBlank()){dismiss();return}
   if(values.isEmpty()){list.addView(txt("Eşleşen hisse yok",13,muted).apply{setPadding(dp(12),dp(12),dp(12),dp(12))});results.layoutParams.height=dp(46);results.visibility=View.VISIBLE;results.requestLayout();return}
   values.forEach{o->
    val item=LinearLayout(this).apply{orientation=1;setPadding(dp(12),dp(5),dp(12),dp(5));isClickable=true;isFocusable=false;setOnClickListener{select(o)}}
    val top=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
    top.addView(txt(o.symbol,15,ink,true).apply{setPadding(0,0,0,0)},LinearLayout.LayoutParams(0,-2,1f));top.addView(txt(fmt(o.price)+" ₺",13,blue,true).apply{setPadding(0,0,0,0)});item.addView(top)
    item.addView(txt(o.name,12,muted).apply{setPadding(0,dp(2),0,0);maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
    list.addView(item,LinearLayout.LayoutParams(-1,dp(52)));list.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(-1,dp(1)))
   }
   results.layoutParams.height=dp(minOf(values.size,3)*53);results.visibility=View.VISIBLE;results.scrollTo(0,0);results.requestLayout()
  }
  fun submit(){
   val found=StockSearch.resolve(stockOptions(),input.text.toString())
   if(found!=null){select(found);return}
   input.requestFocus();show();toast(if(input.text.toString().isBlank())"Hisse kodu veya şirket adı gir" else "Listeden hisse seç")
  }
  if(withButton)row.addView(button("Ara",true){submit()},LinearLayout.LayoutParams(dp(64),dp(46)))
  input.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){if(!selecting)show()};override fun afterTextChanged(s:Editable?){} })
  input.setOnFocusChangeListener{_,focused->if(focused)show() else dismiss()}
  input.setOnEditorActionListener{_,id,_->if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){submit();true}else false}
  return StockField(root,input)
 }
 private fun stockSearchRow(initial:String="",hintText:String="Hisse ara (THYAO)"):LinearLayout=stockInput(hintText,initial,true){openStock(it.symbol)}.root
 private fun hideKeyboard(){
  val focused=currentFocus
  if(focused!=null){(getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(focused.windowToken,0);focused.clearFocus()}
 }
 private fun appendSpace(parent:LinearLayout,h:Int=8){parent.addView(View(this),LinearLayout.LayoutParams(-1,dp(h)))}

 private var indexedScan:JSONObject?=null
 private var rowIndex:Map<String,JSONObject> = emptyMap()
 private fun find(t:String):JSONObject?{if(indexedScan!==scan){rowIndex=scan.optJSONArray("rows").objects().associateBy{it.optString("t")};indexedScan=scan};return rowIndex[t]}
 private fun price(t:String):Double {
  val quoted=find(t).number("p")
  val b=dailyData[t]?.optJSONArray("b")
  val v=b?.optJSONArray((b.length()-1).coerceAtLeast(0))
  val last=v?.optDouble(4,Double.NaN) ?:Double.NaN
  val scanTime=scan.optLong("last",0)
  return if(last.isFinite()&&((v?.optLong(0) ?:0)>scanTime||!quoted.isFinite()))last else quoted
 }
 private fun tone(v:Double)=if(v>0)green else if(v<0)red else muted
 private fun sigTone(s:String)=if(s.contains("AL")&&!s.contains("?"))green else if(s.contains("SAT")&&!s.contains("?"))red else muted
 private fun setStatus(){
  val stamp=scan.optString("u","veri yok").replace("T"," ").take(16)
  status.text=(if(refreshRunning)"Güncelleniyor" else if(networkFailed)"Arşiv / çevrimdışı" else "GitHub verisi")+" • Son tarama: "+stamp+" UTC"
  status.setTextColor(if(networkFailed&&!refreshRunning)muted else if(refreshRunning)blue else green)
  refreshButton.text=if(refreshRunning)"Yenileniyor…" else "↻ Yenile";refreshButton.isEnabled=!refreshRunning;refreshButton.alpha=if(refreshRunning).7f else 1f
  progress.visibility=if(refreshRunning)View.VISIBLE else View.GONE
 }
 private fun refresh(manual:Boolean=false){
  if(isDestroyed)return
  if(refreshRunning){if(manual){manualRefresh=true;toast("Güncelleme devam ediyor")};return}
  manualRefresh=manual;refreshRunning=true;setStatus()
  worker.execute {
   val fresh=if(Market.online(this))try{Market.fetch(this,"scan.json")}catch(_:Exception){null} else null
   // Separate the primary scan from auxiliary data so the main screen does not wait for them.
   runOnUiThread{if(!isDestroyed){
    networkFailed=fresh==null;lastFetch=System.currentTimeMillis();if(fresh!=null)scan=fresh
    setStatus()
    if(currentFocus !is EditText)render(keep=true)
   }}
   val aux=listOf("agent.json","agent-sim.json","ctx.json","reports.json")
   val values=if(fresh==null)aux.map{Market.cached(this,it)}else{
    val pool=Executors.newFixedThreadPool(4)
    try{pool.invokeAll(aux.map{path->java.util.concurrent.Callable{Market.available(this,path)}}).map{try{it.get()}catch(_:Exception){null}}}finally{pool.shutdownNow()}
   }
   runOnUiThread{if(isDestroyed)return@runOnUiThread
    val notify=manualRefresh;manualRefresh=false;refreshRunning=false
    values[0]?.let{agent=it};values[1]?.let{simulation=it};values[2]?.let{ctx=it};values[3]?.let{reports=it}
    setStatus()
    if(currentFocus !is EditText)render(keep=true)
    if(notify)toast(if(fresh!=null)"Veriler güncellendi" else "Bağlantı yok; son kayıtlı veriler gösteriliyor")
    loadPortfolioRisk();if(page==2&&ticker.isNotEmpty())loadStockDetails(ticker,notify)
    if(page==1&&intradayMode&&fresh!=null)loadIntraday(notify)
   }
  }
 }
 private fun go(p:Int){hideKeyboard();page=p;scroll.scrollTo(0,0);if(p==1&&intradayMode)loadIntraday();if(p==3)loadPortfolioRisk();if(p==2&&ticker.isEmpty()){val r=rows().firstOrNull();if(r!=null){openStock(r.optString("t"));return}};render()}
 private fun render(keep:Boolean=false){
  val y=if(keep)scroll.scrollY else 0
  buildNav()
  screen.removeAllViews()
  when(page){0->home();1->radar();2->stock();3->portfolio();4->agentPage();5->market();6->testPage()}
  scroll.post{scroll.scrollTo(0,y)}
 }
 private fun home(){
  title("Piyasa özeti")
  screen.addView(stockSearchRow());appendSpace(screen,10)
  val m=ctx?.optJSONArray("macro").objects();val main=m.firstOrNull{it.optString("k")=="XU100.IS"}
  if(main!=null)card("BIST 100"){box->
   val r=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
   r.addView(txt(String.format(Locale("tr","TR"),"%,.2f",main.number("p")),32,ink,true),LinearLayout.LayoutParams(0,-2,1f))
   val change=main.number("d1");r.addView(tag(pct(change),tone(change),if(change>=0)positiveBg else negativeBg));box.addView(r)
   box.addView(txt("Son seans • 5g "+pct(main.number("d5"))+"   |   20g "+pct(main.number("d20")),12,muted))
   val usd=m.firstOrNull{it.optString("k")=="USDTRY=X"};val eur=m.firstOrNull{it.optString("k")=="EURTRY=X"};val b30=m.firstOrNull{it.optString("k")=="XU030.IS"}
   metricRow(box,stat("BIST 30",if(b30.number("p").isFinite())String.format(Locale("tr","TR"),"%,.0f",b30.number("p")) else "—",tone(b30.number("d1"))),stat("USD/TRY",fmt(usd.number("p"))),stat("EUR/TRY",fmt(eur.number("p"))))
   box.addView(button("Piyasa ayrıntıları"){go(5)},LinearLayout.LayoutParams(-1,-2))
  }
  if(riskMap.values.any{it.label=="STOP"||it.label=="ZAYIF"})card("Portföy uyarıları"){box->riskMap.forEach{(t,r)->if(r.label=="STOP"||r.label=="ZAYIF"){val v=txt(t+" • "+r.label+" • "+pct(r.pl),16,red,true);box.addView(v);box.addView(txt(r.message,12,muted));v.setOnClickListener{openStock(t)}}}}
  if(rows().isEmpty()){note("Tarama verisi henüz yok. Bağlantı sağlanınca otomatik yüklenir.");screen.addView(button("Tekrar dene",true){refresh(true)});return}
  val r=rows();val br=scan.optJSONObject("br")
  val buy=r.count{x->signal(x).contains("AL")};val sell=r.count{x->signal(x).contains("SAT")};val wait=(r.size-buy-sell).coerceAtLeast(0)
  card("BIST radar"){box->
   metricRow(box,stat("İzlenen hisseler",r.size.toString()),stat("50g ort. üzerinde",fmt(br.number("a50")*100,1)+"%"))
   val segments=LinearLayout(this).apply{clipToOutline=true;background=rounded(field,8)}
   listOf(buy to green,wait to muted,sell to red).forEach{(n,c)->if(n>0)segments.addView(View(this).apply{setBackgroundColor(c)},LinearLayout.LayoutParams(0,dp(9),n.toFloat()))}
   val slp=LinearLayout.LayoutParams(-1,dp(9));slp.topMargin=dp(7);slp.bottomMargin=dp(7);box.addView(segments,slp)
   metricRow(box,stat("AL",buy.toString(),green),stat("İZLE",wait.toString(),muted),stat("SAT",sell.toString(),red))
   line(box,"200g ort. üzerinde",fmt(br.number("a200")*100,1)+"%")
   if(br.number("a50")<.2&&scan.optInt("mkt",1)==0)box.addView(txt("Piyasa çöküş rejimi • AL sinyalleri riskli",13,red,true))
   box.addView(button("Radarın tamamını aç",true){intradayMode=false;radarFilter=0;go(1)})
  }
  controls(screen,listOf("Kırılım","Temettü","Gün içi","Analist"),-1){i->intradayMode=i==2;radarFilter=when(i){0->3;1->5;3->9;else->0};go(1)}
  card("Yüksek model yüzdeliği"){box->r.filter{it.optInt("lq")==1}.sortedByDescending{it.optDouble("pm",-1.0)}.take(6).forEach{stockRow(box,it)}}
  card("Sıçrama devamı"){box->r.filter{it.optJSONObject("sp")!=null}.sortedByDescending{it.number("pm")}.take(5).forEach{stockRow(box,it)}}
  card("Düşük model yüzdeliği"){box->r.filter{it.optInt("lq")==1}.sortedBy{it.optDouble("pm",1.0)}.take(3).forEach{stockRow(box,it)}}
  card("Ajan portföy"){box->val a=agent;if(a==null)box.addView(txt("Veri yok",13,muted))else{line(box,"Son seans",a.optString("last"));line(box,"Portföy değeri",fmt(a.optJSONArray("eq").objects().lastOrNull().number("e"))+" ₺");line(box,"Nakit",fmt(a.number("cash"))+" ₺");val logs=a.optJSONArray("log").objects();line(box,"Kapanan işlem / kazanan",logs.size.toString()+" / "+pct(if(logs.isNotEmpty())logs.count{it.number("pl")>0}.toDouble()/logs.size else Double.NaN))};box.addView(button("Ajanı aç"){go(4)})}
  card("Güncel haberler"){box->news(box,ctx?.optJSONArray("news"),5)}
  legacyReportCard()
  note("Gecikmeli piyasa verisi • Yatırım tavsiyesi değildir.")
 }
 private fun radar(){
  title("Radar")
  controls(screen,listOf("Günlük","Gün içi 15 dk"),if(intradayMode)1 else 0){intradayMode=it==1;if(intradayMode)loadIntraday();render()}
  if(intradayMode){intraday();return}
  val searchField=stockInput("Hisse / şirket / sektör",query){openStock(it.symbol)}
  val search=searchField.input;screen.addView(searchField.root)
  appendSpace(screen,8)
  val filterValues=listOf("Tümü","AL","SAT","Kırılım","Sıçrama","Temettü","Temel","İZLE","Düşüş","Analist","Ziraat")
  val sortValues=listOf("Model","Günlük değişim","Hacim","Hisse A–Z")
  val toolbar=LinearLayout(this);val flp=LinearLayout.LayoutParams(0,-2,1f);flp.rightMargin=dp(6)
  toolbar.addView(optionButton("Filtre",filterValues,radarFilter){radarFilter=it;visibleLimit=100;render(true)},flp)
  toolbar.addView(optionButton("Sırala",sortValues,sort){sort=it;render(true)},LinearLayout.LayoutParams(0,-2,1f));screen.addView(toolbar);appendSpace(screen,8)
  controls(screen,listOf("Tümü","AL","SAT"),if(radarFilter in 0..2)radarFilter else -1){radarFilter=it;visibleLimit=100;render(true)}
  if(radarFilter==3)controls(screen,listOf("Tümü","A Sessiz","B Trend","C Hazırlanan"),selectedBreak){selectedBreak=it;render(true)}
  if(radarFilter==8)screen.addView(button(if(weakOnly)"Yalnız model ≤50 (açık)" else "Yalnız model ≤50 (kapalı)"){weakOnly=!weakOnly;render(true)})
  val list=card("Hisseler"){}
  fun refill(){while(list.childCount>1)list.removeViewAt(1)
   val q=StockSearch.normalize(query)
   val filtered=rows().filter{r->
    (q.isEmpty()||listOf("t","n","sec").any{StockSearch.normalize(r.optString(it)).contains(q)})&&when(radarFilter){
     1->signal(r).contains("AL");2->signal(r).contains("SAT");3->r.optJSONObject("bk")?.optString("g") in (if(selectedBreak==0)listOf("A","B","C") else listOf(listOf("","A","B","C")[selectedBreak]));4->r.optJSONObject("sp")!=null;5->r.optInt("lq")==1&&r.optJSONObject("dv").number("y")>0&&r.optJSONObject("dv").number("n")>=1;6->r.optJSONObject("fd").number("ts").isFinite();7->signal(r)=="İZLE";8->r.optInt("lq")==1&&r.optJSONObject("bk")?.optString("c")?.startsWith("d")==true&&(!weakOnly||r.number("pm")<=.5);9->reports?.optJSONObject(r.optString("t"))!=null;10->oldReport.optJSONObject("rec")?.optJSONObject(r.optString("t"))!=null;else->true
    }
   }.let{when{radarFilter==5->it.sortedByDescending{r->val d=r.optJSONObject("dv");min(d.number("y")*100,12.0)/12*60+d.number("n")/3*25+(if(r.number("lt")>-15)15 else 0)};radarFilter==6->it.sortedByDescending{r->r.optJSONObject("fd").number("ts")};radarFilter==8->it.sortedBy{r->r.number("pm")};radarFilter==9->it.sortedByDescending{r->reports?.optJSONObject(r.optString("t")).number("hedef")/r.number("p")};else->when(sort){1->it.sortedByDescending{r->r.optDouble("d1",-999.0)};2->it.sortedByDescending{r->r.optDouble("tv",0.0)};3->it.sortedBy{r->r.optString("t")};else->it.sortedByDescending{r->r.optDouble("pm",-1.0)}}}}
   list.addView(txt(filtered.size.toString()+" hisse",12,muted))
   filtered.take(visibleLimit).forEach{r->stockRow(list,r);if(radarFilter==3||radarFilter==4||radarFilter==8){val bk=r.optJSONObject("bk");val sp=r.optJSONObject("sp");if(bk!=null)list.addView(txt("Kırılım "+bk.optString("g")+" • Seviye "+fmt(bk.number("lv"))+" • Stop "+fmt(bk.number("st")),12,muted));if(sp!=null)list.addView(txt("Sıçrama "+sp.optString("g")+" • 1g "+pct(sp.number("r1"))+" • 60g "+pct(sp.number("r60")),12,green))};if(radarFilter==5){val d=r.optJSONObject("dv");list.addView(txt("Verim "+pct(d.number("y"))+" • "+fmt(d.number("n"),0)+"/3 yıl • "+(if(r.number("lt")>-15&&d.number("n")>=2&&d.number("y")>=.03)"TOPLA" else if(r.number("lt")<=-15)"BEKLE" else "İZLE"),12,muted))};if(radarFilter==6){val f=r.optJSONObject("fd");list.addView(txt("Temel "+fmt(f.number("ts"),0)+" • Adil değer "+fmt(f.number("fv"))+" • Hedef "+fmt(f.number("pt")),12,muted))}}
   if(filtered.size>visibleLimit)list.addView(button("Daha fazla"){visibleLimit+=100;refill()})
  }
  search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){query=s.toString();visibleLimit=100;refill()};override fun afterTextChanged(s:Editable?){} })
  refill()
 }
 private fun stockRow(box:LinearLayout,r:JSONObject){
  val t=r.optString("t");val p=price(t);val change=r.number("d1");val sg=signal(r)
  val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(0,dp(10),0,dp(10));isClickable=true;isFocusable=true;setOnClickListener{openStock(t)}}
  val left=LinearLayout(this).apply{orientation=1;addView(txt(t,16,ink,true).apply{setPadding(0,0,0,dp(2))});addView(txt(r.optString("n"),12,muted).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END;setPadding(0,0,0,dp(4))})
   val meta=LinearLayout(this@MainActivity).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
   val color=sigTone(sg);meta.addView(tag(sg,color,if(color==green)positiveBg else if(color==red)negativeBg else field))
   meta.addView(txt("  "+fmt(r.number("pm")*100,0)+" / 100",11,muted));addView(meta)
  }
  val right=LinearLayout(this).apply{orientation=1;gravity=android.view.Gravity.END;addView(txt(fmt(p)+" ₺",17,ink,true));addView(tag(pct(change),tone(change),if(change>0)positiveBg else if(change<0)negativeBg else field))}
  row.addView(left,LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=dp(10)});row.addView(right,LinearLayout.LayoutParams(-2,-2));box.addView(row)
  box.addView(View(this).apply{setBackgroundColor(border)},LinearLayout.LayoutParams(-1,dp(1)))
 }
 private fun openStock(t:String){
  if(!symbolOk(t)||find(t)?.let{allowed(it)}!=true){toast("Bu hisse listede yok");return}
  hideKeyboard()
  ticker=t;page=2;stockTab=0;val cached=dailyData[t] ?: Market.cached(this,"d/"+t+".json");if(cached!=null)dailyData[t]=cached;history=bars(cached);stockContext=Market.cached(this,"c/"+t+".json");historicalLoading=history.isEmpty()
  render();scroll.scrollTo(0,0);loadStockDetails(t)
 }
 private var stockRequest=0
 private fun loadStockDetails(t:String,force:Boolean=false){
  val id=++stockRequest
  details.execute{
   val hist=Market.daily(this,t,force);val c=if(Market.online(this))Market.available(this,"c/"+t+".json") else Market.cached(this,"c/"+t+".json")
   runOnUiThread{if(!isDestroyed&&ticker==t&&id==stockRequest){if(hist!=null)dailyData[t]=hist;if(hist!=null)history=bars(hist);if(c!=null)stockContext=c;historicalLoading=false;if(page==2&&currentFocus !is EditText)render(true)}}
  }
 }
 private fun stock(){
  if(ticker.isEmpty()){note("Radar listesinden bir hisse seç.");screen.addView(button("Radar"){go(1)});return}
  val r=find(ticker);val x=r?.optJSONObject("x");val f=r?.optJSONObject("fd");val bs=r?.optJSONObject("bs");val p=price(ticker)
  val sg=signal(r)
  val ix=Legacy.indicators(Legacy.completed(history))
  screen.addView(stockSearchRow(ticker,"Hisse kodu veya şirket"));appendSpace(screen,8)
  title(ticker)
  screen.addView(txt(r?.optString("n") ?: "",13,muted).apply{setPadding(0,0,0,dp(8))})
  card{box->
   val row=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
   row.addView(txt(fmt(p)+" ₺",30,ink,true),LinearLayout.LayoutParams(0,-2,1f));row.addView(tag(pct(r.number("d1")),tone(r.number("d1")),if(r.number("d1")>=0)positiveBg else negativeBg));box.addView(row)
   val sgColor=sigTone(sg);val sigrow=LinearLayout(this).apply{gravity=android.view.Gravity.CENTER_VERTICAL}
   sigrow.addView(tag(sg,sgColor,if(sgColor==green)positiveBg else if(sgColor==red)negativeBg else field));sigrow.addView(txt("  Göreli model",12,muted));box.addView(sigrow)
   metricRow(box,stat("Model",fmt(r.number("pm")*100,0)+"/100"),stat("10g",pct(r.number("p1"))),stat("20g",pct(r.number("p2"))))
   val actions=LinearLayout(this);actions.addView(button("+ Gerçek portföy"){paper=false;addPosition(ticker)},LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=dp(6)});actions.addView(button("+ Sanal portföy",true){paper=true;addPosition(ticker)},LinearLayout.LayoutParams(0,-2,1f));box.addView(actions)
   val source=dailyData[ticker]?.optString("source",dailyData[ticker]?.optString("_native_source","GitHub") ?: "GitHub") ?: "Tarama"
   val historyDate=history.lastOrNull()?.let{java.text.SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(java.util.Date(it.time*1000))} ?: "—"
   box.addView(txt(source+" • Son fiyat: "+historyDate+" • Likidite sıra: "+(r?.optString("lr","—") ?: "—"),11,muted))
  }
  val labels=listOf("Genel","Grafik","Teknik","Araştırma","Bakış / KAP","Rapor")
  for(group in labels.indices.chunked(3)){
   val tabs=LinearLayout(this);group.forEach{i->tabs.addView(button(labels[i],stockTab==i){stockTab=i;render()}.apply{setPadding(dp(6),dp(8),dp(6),dp(8))},LinearLayout.LayoutParams(0,-2,1f).apply{if(i!=group.last())rightMargin=dp(5)})};screen.addView(tabs);appendSpace(screen,6)
  }
  when(stockTab){
   0->{card("Temel analiz"){box->
    fields(box,f,listOf("ts" to "Temel skor","fv" to "Adil değer","pt" to "Analist ort. hedef","pe" to "İleri F/K","pb" to "PD/DD","roe" to "Özkaynak kârlılığı","nm" to "Net marj","nd" to "Net borç/FAVÖK"))
    fields(box,bs,listOf("bv" to "Defter değeri/hisse","cr" to "Cari oran","ni" to "Net kâr (TTM)","rv" to "Ciro (TTM)"))
    fields(box,f,listOf("sv" to "Değerleme","sg" to "Büyüme","sq" to "Kalite","spe" to "Sektör F/K","ev" to "FD/FAVÖK","fy" to "Serbest nakit getirisi","rg" to "Gelir artışı"));if(bs.number("bv").isFinite()&&p<bs.number("bv"))box.addView(txt("Fiyat defter değerinin altında; tek başına alım gerekçesi değildir.",13,muted))
   };card("Performans"){box->line(box,"1 gün",pct(r.number("d1")));for(n in listOf(5,21,63,126,252)){line(box,n.toString()+" seans",pct(if(history.size>n)history.last().c/history[history.size-1-n].c-1 else Double.NaN))};line(box,"Temettü verimi",pct(r?.optJSONObject("dv").number("y")))};stockDecision(r,ix,p);card("Hızlı bilgiler"){box->for(k in listOf("r" to "RSI","z" to "Z-Skor","vr" to "Hacim oranı","at" to "ATR","dh" to "Gün yüksek","dl" to "Gün düşük","hi" to "52H zirve","lo" to "52H dip"))line(box,k.second,fmt(ix[k.first] ?:Double.NaN));line(box,"Beta",fmt(oldReport.optJSONObject("sum")?.optJSONObject(ticker).number("beta").takeIf{it.isFinite()} ?:bs.number("bt")))}}
   1->{controls(screen,listOf("1A","3A","6A","1Y","2Y"),listOf(22,66,132,252,504).indexOf(chartDays)){chartDays=listOf(22,66,132,252,504)[it];render()};if(history.isNotEmpty())card("Günlük mum grafik"){box->box.addView(CandleChart(this,history,chartDays,darkMode),LinearLayout.LayoutParams(-1,dp(390)));box.addView(txt("Turuncu MA20 • Mavi MA50 • Mor MA200 • Hacim • RSI",12,muted))}else note(if(historicalLoading)"Veri yükleniyor…" else "Geçmiş fiyat verisi yok.")}
   2->{card("Tarama göstergeleri"){box->fields(box,x,listOf("r" to "RSI 14","s50" to "SMA50","s200" to "SMA200","at" to "ATR","h20" to "20g direnç","l20" to "20g destek","h55" to "55g direnç","l55" to "55g destek"));line(box,"Kırılım derecesi",r?.optJSONObject("bk")?.optString("g","—") ?: "—")};card("Geçmiş veriden hesaplanan"){box->val v=technical(history);if(v.isEmpty())box.addView(txt(if(historicalLoading)"Yükleniyor…" else "Yetersiz geçmiş veri",13,muted));v.forEach{line(box,it.first,it.second)}};legacyTechnical(ix,p);modelContributions()}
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
   };modelContributions();stockDecision(r,ix,p);card("Sektör karşılaştırması"){box->val sec=r?.optString("sec");if(!sec.isNullOrBlank())rows().filter{it.optString("sec")==sec}.sortedByDescending{it.optDouble("tv",0.0)}.take(6).forEach{stockRow(box,it)}}}
   4->{stockOverview(r,bs,stockContext,p);card("KAP bildirimleri"){box->kap(box,stockContext?.optJSONArray("kap"))};card("Haber akışı"){box->news(box,stockContext?.optJSONArray("news"),30)}}
   5->{card("Analist raporu"){box->val rep=reports?.optJSONObject(ticker) ?: reports?.optJSONObject("rec")?.optJSONObject(ticker);if(rep==null)box.addView(txt("Kayıtlı analist raporu yok",13,muted))else{line(box,"Kurum",rep.optString("kurum","—"));fields(box,rep,listOf("hedef" to "Hedef fiyat","stop" to "Stop","s1" to "Direnç","d1" to "Destek"))};fields(box,f,listOf("pt" to "Ortalama analist hedefi","pn" to "Analist sayısı","fv" to "Adil değer"))};reportDetails(r,p,ix)}
  }
 }
 private fun fields(box:LinearLayout,o:JSONObject?,keys:List<Pair<String,String>>){keys.forEach{(k,n)->line(box,n,fmt(o.number(k)))}}
 private fun news(box:LinearLayout,a:JSONArray?,limit:Int){val v=a.objects().take(limit);if(v.isEmpty())box.addView(txt("Kayıt yok",13,muted));for(r in v){val text=txt(r.optString("t","Haber"),15,ink,true);box.addView(text);box.addView(txt(r.optString("s"),11,muted));text.setOnClickListener{openLink(r.optString("l"))}}}
 private fun kap(box:LinearLayout,a:JSONArray?){val v=a.objects().take(30);if(v.isEmpty())box.addView(txt("Bildirim yok",13,muted));for(r in v){val text=txt(r.optString("g")+" • "+r.optString("s"),15,ink,true);box.addView(text);box.addView(txt(r.optString("m"),12,muted));text.setOnClickListener{val id=r.optString("i");if(id.matches(Regex("[0-9]+")))openLink("https://www.kap.org.tr/tr/Bildirim/"+id)}}}
 private fun openLink(link:String){if(link.startsWith("https://"))try{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(link)))}catch(_:Exception){}}
 private fun share(s:String){startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s),"Paylaş"))}
 private fun positions(p:Boolean):JSONArray=if(p)portfolio.getJSONObject("paper").optJSONArray("pos") ?: JSONArray() else portfolio.getJSONArray("real")
 private fun savePortfolio(){prefs.edit().putString("portfolio",portfolio.toString()).apply();loadPortfolioRisk()}
 private fun portfolio(){
  title("Portföy")
  controls(screen,listOf("Gerçek","Sanal"),if(paper)1 else 0){paper=it==1;render()}
  val cash=if(paper)portfolio.getJSONObject("paper").optDouble("cash",100000.0) else 0.0
  val pos=positions(paper).objects();val known=pos.filter{price(it.optString("t")).isFinite()}
  val value=known.sumOf{it.number("q")*price(it.optString("t"))};val cost=known.sumOf{it.number("q")*it.number("p")}
  card("Değer ve kâr / zarar"){box->
   box.addView(txt(if(known.size==pos.size)"Toplam değer" else "Fiyatı bilinen pozisyonlar",13,muted));box.addView(txt(fmt(value+cash)+" ₺",31,ink,true))
   metricRow(box,stat("Maliyet",fmt(cost)+" ₺"),stat("K/Z",fmt(value-cost)+" ₺",tone(value-cost)),stat("K/Z %",pct(if(cost>0)value/cost-1 else Double.NaN),tone(value-cost)))
   if(paper){line(box,"Sanal nakit",fmt(cash)+" ₺");line(box,"Toplam getiri (100.000₺ başlangıç)",pct((value+cash)/100000-1))};if(known.size!=pos.size)box.addView(txt("Bazı pozisyonlarda güncel fiyat bulunamadı.",13,red))
   box.addView(button("+ Pozisyon ekle",true){addPosition("")})
  }
  if(value+cash>0)card("Portföy dağılımı"){box->for(q in known.sortedByDescending{it.number("q")*price(it.optString("t"))}){val t=q.optString("t");val v=q.number("q")*price(t);line(box,t,pct(v/(value+cash)))};if(paper)line(box,"Nakit",pct(cash/(value+cash)));val sectors=known.groupBy{find(it.optString("t"))?.optString("sec","") ?: ""}.mapValues{(_,qs)->qs.sumOf{it.number("q")*price(it.optString("t"))}};sectors.filter{it.key.isNotBlank()&&value>0&&it.value/value>.4}.forEach{(n,v)->box.addView(txt(n+" • "+pct(v/value)+" sektör yoğunlaşması",13,red))}}
  card("Pozisyonlar"){box->if(pos.isEmpty())box.addView(txt("Henüz pozisyon yok. Eski uygulamanın yedeğini yükleyebilirsin.",13,muted))
   pos.forEachIndexed{i,q->val t=q.optString("t");val p=price(t);val qty=q.number("q");val buy=q.number("p");val sg=signal(find(t))
    val item=txt(t+" • "+fmt(qty,0)+" lot • "+sg,17,sigTone(sg),true);box.addView(item);item.setOnClickListener{openStock(t)}
    line(box,"Alış / son",fmt(buy)+" / "+fmt(p));line(box,"K/Z",fmt(qty*(p-buy))+" ₺  "+pct(p/buy-1),tone(p-buy));val risk=Legacy.risk(bars(dailyData[t] ?: Market.cached(this,"d/"+t+".json")),buy,q.optString("d"),find(t).number("pm"),find(t)?.optInt("lr") ?:0,sg);if(risk!=null){line(box,"Durum",risk.label,if(risk.label=="STOP"||risk.label=="ZAYIF")red else green);line(box,"İz süren stop / çıkış",fmt(risk.stop)+" / "+fmt(risk.exit));line(box,"5g / 20g / 60g",pct(risk.r5)+" / "+pct(risk.r20)+" / "+pct(risk.r60));line(box,"Tutma süresi",risk.days.toString()+" gün");box.addView(txt(risk.message,12,muted))}
    if(value>0&&p.isFinite()&&qty*p/value>.30)box.addView(txt("Yoğunlaşma riski: portföyün %30 üzerinde",12,red))
    box.addView(button(if(paper)"Sanal sat" else "Kaydı kaldır"){removePosition(i,paper)})
   }
   if(paper){val log=portfolio.getJSONObject("paper").optJSONArray("log").objects();box.addView(txt("Kapanan sanal işlemler",15,blue,true));log.takeLast(20).reversed().forEach{line(box,it.optString("t"),pct(it.number("pl").takeIf{v->v.isFinite()} ?: (it.number("x")*.999/(it.number("p")*1.001)-1)))};box.addView(button("Sanal portföyü sıfırla"){dialog().setMessage("100.000 ₺ ile yeniden başlatılsın mı?").setNegativeButton("İptal",null).setPositiveButton("Sıfırla"){_,_->portfolio.put("paper",JSONObject().put("cash",100000).put("pos",JSONArray()).put("log",JSONArray()));savePortfolio();render()}.show()})}
  }
  card("Yedek / aktarım"){box->box.addView(button("Eski BIST Terminal yedeğini yükle"){importDialog()});box.addView(button("Yedeği paylaş"){share(portfolio.toString())});box.addView(txt("Önceki uygulamadaki yedek metni (real / paper) desteklenir. Gerçek lot ve alış maliyeti aracı kurum verisi gerektirir; piyasa fiyatı otomatik.",12,muted))}
 }
 private fun entry(h:String,numeric:Boolean=false)=EditText(this).apply{hint=h;setSingleLine(true);setTextColor(ink);setHintTextColor(muted);background=rounded(surface,10,border);setPadding(dp(12),dp(10),dp(12),dp(10));minHeight=dp(46);if(numeric)inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL}
 private fun addPosition(initial:String){
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),0,dp(20),0)}
  val t=stockInput("Hisse kodu veya şirket",initial){o->toast(o.symbol+" • "+fmt(o.price)+" ₺; alış fiyatını gir")};val q=entry("Lot",true);val c=entry("Gerçek alış fiyatı",true);val date=entry("Alış tarihi YYYY-MM-DD");val today=java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(java.util.Date());date.setText(today)
  box.addView(t.root);appendSpace(box);box.addView(q);if(!paper){appendSpace(box);box.addView(c);appendSpace(box);box.addView(date)}
  val virtual=paper
  if(virtual && networkFailed){toast("Sanal işlem için bağlantı gerekli.");return}
  val dialog=dialog().setTitle(if(virtual)"Sanal pozisyon" else "Gerçek işlem kaydı").setView(box).setNegativeButton("İptal",null).setPositiveButton("Kaydet",null).create()
  dialog.setOnShowListener{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
   val sym=StockSearch.resolve(stockOptions(),t.input.text.toString())?.symbol ?: "";val qty=q.text.toString().replace(',','.').toDoubleOrNull();val purchase=if(virtual)price(sym) else c.text.toString().replace(',','.').toDoubleOrNull() ?: Double.NaN
   if(!symbolOk(sym)||qty==null||!qty.isFinite()||qty<=0||!purchase.isFinite()||purchase<=0){toast("Geçerli işlem bilgisi veya piyasa verisi gerekli.");return@setOnClickListener}
   val d=if(virtual)today else date.text.toString().trim();val parser=java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).apply{isLenient=false}
   if(!d.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))||try{parser.parse(d)==null}catch(_:Exception){true}){toast("Geçerli alış tarihi gerekli");return@setOnClickListener}
   val a=positions(virtual);val amount=qty*purchase*1.001
   if(!amount.isFinite()){toast("Geçersiz tutar");return@setOnClickListener}
   if(virtual){val p=portfolio.getJSONObject("paper");val cash=p.optDouble("cash",0.0);if(amount>cash){toast("Sanal nakit yetersiz");return@setOnClickListener};p.put("cash",cash-amount)}
   a.put(JSONObject().put("t",sym).put("q",qty).put("p",purchase).put("d",d).put("id",System.currentTimeMillis()));savePortfolio();dialog.dismiss();go(3)
  }}
  dialog.show()
 }
 private fun removePosition(i:Int,virtual:Boolean){
  val a=positions(virtual);val q=a.optJSONObject(i) ?: return
  val p=price(q.optString("t"))
  if(virtual&&(networkFailed||!p.isFinite())){toast("Güncel fiyat yok");return}
  dialog().setMessage(if(virtual)"Sanal pozisyon güncel fiyattan satılsın mı?" else "Bu kayıt silinsin mi? Gerçek satış emri gönderilmez.").setNegativeButton("İptal",null).setPositiveButton("Onayla"){_,_->
   if(virtual){val paper=portfolio.getJSONObject("paper");paper.put("cash",paper.optDouble("cash",0.0)+q.number("q")*p*.999);val log=paper.optJSONArray("log") ?: JSONArray().also{paper.put("log",it)};log.put(JSONObject().put("t",q.optString("t")).put("q",q.number("q")).put("p",q.number("p")).put("x",p).put("d",q.optString("d")).put("xd",java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(java.util.Date())).put("pl",p*.999/(q.number("p")*1.001)-1))}
   a.remove(i);savePortfolio();render(true)
  }.show()
 }
 private fun importDialog(){
  val clipboard=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
  val input=EditText(this).apply{hint="Yedek JSON metni";minLines=4;setText(clipboard.primaryClip?.takeIf{it.itemCount>0}?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString() ?: "")}
  dialog().setTitle("Portföy yedeğini içe aktar").setView(input).setMessage("Mevcut yerel portföy yerine aktarılır.").setNegativeButton("İptal",null).setPositiveButton("Yükle"){_,_->
   try{val j=JSONObject(input.text.toString());val real=j.getJSONArray("real");val p=j.getJSONObject("paper");val virtual=p.getJSONArray("pos");require(p.number("cash").isFinite()&&p.number("cash")>=0);for(a in listOf(real,virtual)){require(a.length()==a.objects().size);a.objects().forEach{require(symbolOk(it.optString("t"))&&it.number("q").isFinite()&&it.number("q")>0&&it.number("p").isFinite()&&it.number("p")>0)}};prefs.edit().putString("previousPortfolio",portfolio.toString()).apply();portfolio=j;savePortfolio();render();toast("Yedek yüklendi")}catch(_:Exception){toast("Geçersiz yedek. Veriler değiştirilmedi.")}
  }.show()
 }
 private fun loadIntraday(force:Boolean=false){
  if(intraBusy||isDestroyed||(!force&&System.currentTimeMillis()-intraLast<60000))return
  val syms=rows().filter{it.optInt("lq")==1}.sortedByDescending{it.optDouble("tv",0.0)}.take(40).map{it.optString("t")}.filter{symbolOk(it)}
  if(syms.isEmpty())return
  intraBusy=true
  details.execute{val pool=Executors.newFixedThreadPool(6)
   val data=try{pool.invokeAll(syms.map{t->java.util.concurrent.Callable{val raw=Market.intra(this,t);Triple(t,Legacy.intraday(bars(raw)),raw?.optString("source","Önbellek") ?: "—")}}).mapNotNull{try{it.get()}catch(_:Exception){null}}}finally{pool.shutdownNow()}
   runOnUiThread{if(!isDestroyed){intraRows=Legacy.rankIntraday(data.mapNotNull{(t,v,_)->v?.let{t to it}}.toMap());intraSources.clear();data.forEach{intraSources[it.first]=it.third};intraBusy=false;intraLast=System.currentTimeMillis();if(page==1&&intradayMode)render(true)}}
  }
 }
 private fun intraday(){
  note("15 dakikalık mumlar • En likit 40 hisse • Göreli sıralama ve teknik puan. Piyasa verisi gecikebilir.")
  if(intraBusy)note("Gün içi veriler otomatik alınıyor…")
  if(intraRows.isEmpty()&&!intraBusy)note("Gün içi veri bulunamadı. Otomatik yeniden denenecek.")
  card("Gün içi sıralama"){box->for((t,v,rank) in intraRows){
   val title=txt(t+" • "+fmt(v.p)+" ₺ • "+fmt(rank*100,0)+"/100",17,ink,true);box.addView(title);title.setOnClickListener{openStock(t)}
   line(box,"Seans / son saat",pct(v.dc)+" / "+pct(v.m1),tone(v.dc));line(box,"VWAP farkı / RSI",fmt(v.vd)+"% / "+fmt(v.r));line(box,"Hacim / teknik puan",fmt(v.vr)+"× / "+fmt(v.sc,0));line(box,"Kaynak",intraSources[t] ?: "—")
   val df=java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.ROOT).apply{timeZone=java.util.TimeZone.getTimeZone("Europe/Istanbul")}
   box.addView(txt("Son mum: "+df.format(java.util.Date(v.tm*1000))+" TR"+(if(System.currentTimeMillis()/1000-v.tm>3600)" • eski veri" else ""),11,muted))
  }}
 }
 private fun loadPortfolioRisk(){
  if(portfolioLoading||isDestroyed)return
  val pos=(positions(false).objects()+positions(true).objects()).map{JSONObject(it.toString())}
  if(pos.isEmpty()){riskMap=emptyMap();return}
  val symbols=pos.map{it.optString("t")}.filter{symbolOk(it)}.distinct();val snapshot=scan
  portfolioLoading=true
  details.execute{val pool=Executors.newFixedThreadPool(4)
   val out=try{pool.invokeAll(symbols.map{t->java.util.concurrent.Callable{t to Market.daily(this,t)}}).mapNotNull{try{it.get()}catch(_:Exception){null}}.toMap()}finally{pool.shutdownNow()}
   val rr=pos.mapNotNull{q->val t=q.optString("t");val r=snapshot.optJSONArray("rows").objects().firstOrNull{it.optString("t")==t};Legacy.risk(bars(out[t]),q.number("p"),q.optString("d"),r.number("pm"),r?.optInt("lr") ?:0,signal(r))?.let{t to it}}.toMap()
   runOnUiThread{if(!isDestroyed){out.forEach{(t,v)->if(v!=null)dailyData[t]=v};riskMap=rr;portfolioLoading=false;if(page==0||page==3)render(true)}}
  }
 }
 private fun legacyReportCard(){
  if(oldReport.length()==0)return
  card("Ziraat • Arşiv raporu"){box->box.addView(txt(oldReport.optString("tarih")+" • tarihsel rapor, güncel tavsiye değildir.",12,muted))
   val a=oldReport.optJSONArray("idx");if(a!=null)for(i in 0 until a.length()){val q=a.optJSONArray(i) ?:continue;line(box,q.optString(1),fmt(q.optDouble(2))+" / "+fmt(q.optDouble(3))+"%")}
   val m=oldReport.optJSONObject("bist");for(k in listOf("sup","res")){val arr=m?.optJSONArray(k);if(arr!=null)line(box,if(k=="sup")"Destekler" else "Dirençler",(0 until arr.length()).joinToString(" / "){fmt(arr.optDouble(it),0)})}
   box.addView(txt(m?.optString("y") ?: "",12,muted))
   oldReport.optJSONObject("rec")?.let{rec->rec.keys().forEach{t->val q=rec.optJSONObject(t);if(find(t)?.let{allowed(it)}==true){val v=txt(t+" • Arşiv stop "+fmt(q.number("stop"))+" • hedef "+fmt(q.number("s2")),14,ink,true);box.addView(v);v.setOnClickListener{openStock(t)}}}}
  }
 }
 private fun stockDecision(r:JSONObject?,ix:Map<String,Double>,p:Double){
  card("Karar ve risk"){box->val sg=signal(r);line(box,"Göreli model",sg,sigTone(sg));val bk=r?.optJSONObject("bk");val sp=r?.optJSONObject("sp");line(box,"Kırılım",bk?.optString("g","—") ?: "—");line(box,"Kırılım seviyesi / stop",fmt(bk.number("lv"))+" / "+fmt(bk.number("st")));if(sp!=null)line(box,"Sıçrama",sp.optString("g"))
   val risk=(r?.optInt("lq")==0)||scan.optInt("mkt",1)==0||r.number("pm")<.1
   box.addView(txt(if(risk)"Zayıf piyasa, likidite veya model: yeni pozisyon için ek kontrol." else "Model nispi sıralamadır; mutlak fiyat artışı garantisi yoktur.",13,if(risk)red else muted))
   line(box,"55g destek / direnç",fmt(ix["l55"] ?:Double.NaN)+" / "+fmt(ix["h55"] ?:Double.NaN));line(box,"ATR uzaklığı",pct((ix["at"] ?:Double.NaN)/p))
  }
 }
 private fun legacyTechnical(ix:Map<String,Double>,p:Double){
  card("Özgün teknik göstergeler"){box->if(ix.isEmpty()){box.addView(txt("En az 260 günlük geçmiş gerekli.",13,muted));return@card}
   for((k,n) in listOf("tei" to "TEI • trend verimliliği","vsp" to "VSP • sıkışma yönü","vwe" to "VWE • hacim ağırlıklı uzaklık","z" to "Birleşik Z skoru","pct" to "Bollinger genişlik yüzdeliği","pb" to "Bollinger %B","vr" to "5/50 hacim oranı","vr20" to "20g hacim oranı","bbQ" to "Baz kırılım kalite","bbL" to "Baz seviyesi","bbStop" to "Baz stop","R2" to "Pivot R2","R1" to "Pivot R1","S1" to "Pivot S1","S2" to "Pivot S2"))line(box,n,fmt(ix[k] ?:Double.NaN))
   line(box,"ATR / fiyat",pct((ix["at"] ?:Double.NaN)/p))
  }
 }
 private fun modelContributions(){
  card("Model açıklaması"){box->val c=ModelExplain.contributions(history,scan);if(c.isEmpty()||scan.optJSONObject("fq")==null){box.addView(txt("Hesaplama için özellik dağılımı ve geçmiş veri gerekli.",13,muted));return@card}
   box.addView(txt("En güçlü olumlu katkılar",14,green,true));c.take(5).forEach{line(box,it.first,fmt(it.second,4),tone(it.second))}
   box.addView(txt("En güçlü olumsuz katkılar",14,red,true));c.takeLast(5).reversed().forEach{line(box,it.first,fmt(it.second,4),tone(it.second))}
   box.addView(txt("Ridge katsayıları × özellik yüzdeliği. Sebep-sonuç veya fiyat hedefi değildir.",12,muted))
  }
 }
 private fun stockOverview(r:JSONObject?,bs:JSONObject?,c:JSONObject?,p:Double){
  card("Şirket ve finansallar"){box->line(box,"Sektör",r?.optString("sec","—") ?: "—");line(box,"Endüstri",r?.optString("ind","—") ?: "—")
   fields(box,bs,listOf("rv" to "Ciro","ni" to "Net kâr","bv" to "Hisse başına defter değeri","cr" to "Cari oran","bt" to "Beta"));fields(box,r?.optJSONObject("fd"),listOf("roe" to "ROE","nm" to "Net marj","nd" to "Net borç/FAVÖK","pb" to "PD/DD","pe" to "F/K"))
   line(box,"Fiyat / defter değeri",fmt(p/bs.number("bv")))
   fields(box,bs,listOf("eq" to "Özkaynak","td" to "Toplam borç","cs" to "Nakit ve yatırım","om" to "Faaliyet marjı %","gm" to "Brüt marj %","ff" to "Halka açıklık %","dy" to "Temettü verimi %"))
   val debt=bs.number("td")-bs.number("cs");line(box,"Net borç / özkaynak",fmt(debt/bs.number("eq")));line(box,"Net borç",fmt(debt));if(bs.number("cr")<1)box.addView(txt("Cari oran 1 altında: kısa vadeli yükümlülük riski.",13,red));if(debt<0)box.addView(txt("Net nakit pozisyonu.",13,green))
   val sec=r?.optString("sec");val peers=rows().filter{it.optString("sec")==sec&&it.optInt("lq")==1}.sortedByDescending{it.optDouble("pm",0.0)};if(peers.isNotEmpty()){line(box,"Sektörde likit hisse",peers.size.toString());line(box,"Sektör model sırası",(peers.indexOfFirst{it.optString("t")==ticker}+1).toString()+"/"+peers.size)}
   for((k,n) in listOf("p1" to "1 ay","p3" to "3 ay","p6" to "6 ay","py" to "1 yıl"))line(box,n,fmt(bs.number(k))+"%")
  }
  card("Ortaklık ve geri alım"){box->val own=c?.optJSONArray("own");if(own!=null&&own.length()>0){for(i in 0 until own.length()){val q=own.optJSONArray(i) ?:continue;line(box,q.optString(0),fmt(q.optDouble(1),1)+"%")}}else box.addView(txt("Ortaklık verisi yok",13,muted))
   val bb=c?.optJSONObject("bb");if(bb!=null){box.addView(txt("Şirketin pay geri alımı",15,green,true));line(box,"İşlem günleri",bb.optString("n"));line(box,"Tarih",bb.optString("from")+" – "+bb.optString("to"));line(box,"Nominal / ortalama fiyat",fmt(bb.number("q"),0)+" / "+fmt(bb.number("ap")));line(box,"Program limiti kullanımı",pct(bb.number("q")/bb.number("mx")));line(box,"Fon kullanımı",pct(bb.number("q")*bb.number("ap")/bb.number("fund")));line(box,"Güncel / alım ortalaması",pct(p/bb.number("ap")-1));val a=bb.optJSONArray("last");if(a!=null)for(i in 0 until a.length()){val q=a.optJSONArray(i) ?:continue;line(box,q.optString(0),fmt(q.optDouble(1),0)+" @ "+fmt(q.optDouble(2)))}}
   val kap=c?.optJSONArray("kap").objects();line(box,"Pay alım-satım bildirimi",kap.count{it.optString("g")=="PAY ALIM-SATIM"}.toString());line(box,"Devre kesici",kap.count{it.optString("g")=="DEVRE KESİCİ"}.toString())
   box.addView(txt("Aracı kurum dağılımı ve yabancı takas verisi lisanslıdır; ücretsiz kaynakta yoktur. Bildirimler tek başına alım/satım yönü değildir.",12,muted))
  }
 }
 private fun reportDetails(r:JSONObject?,p:Double,ix:Map<String,Double>){
  val f=r?.optJSONObject("fd");val d=r?.optJSONObject("dv")
  card("Değerleme kontrolü"){box->fields(box,f,listOf("ts" to "Temel skor","fv" to "Adil değer","pt" to "Analist hedefi","pe" to "F/K","pb" to "PD/DD","ev" to "FD/FAVÖK"));line(box,"Adil değere fark",pct(f.number("fv")/p-1));line(box,"Temettü verimi / yıl",pct(d.number("y"))+" / "+fmt(d.number("n"),0));line(box,"SMA50 / SMA200",fmt(ix["s50"] ?:Double.NaN)+" / "+fmt(ix["s200"] ?:Double.NaN))
   val raw=dailyData[ticker] ?: Market.cached(this,"d/"+ticker+".json");val a=raw?.optJSONArray("dv");if(a!=null&&a.length()>0){val y=java.text.SimpleDateFormat("yyyy",Locale.ROOT).apply{timeZone=java.util.TimeZone.getTimeZone("Europe/Istanbul")};val m=mutableMapOf<String,Double>();for(i in 0 until a.length()){val q=a.optJSONArray(i) ?:continue;val year=y.format(java.util.Date(q.optLong(0)*1000));m[year]=(m[year] ?:0.0)+q.optDouble(1,0.0)};m.toSortedMap(reverseOrder()).forEach{(yr,v)->line(box,yr+" temettü",fmt(v)+" ₺")}}
  }
  val report=reports?.optJSONObject(ticker)
  if(report!=null)card("Analist tahminleri ve 5 kriter"){box->
   line(box,"Kurum / tarih",report.optString("kurum")+" / "+report.optString("tarih"));line(box,"Öneri",report.optString("oneri"));line(box,"Rapor fiyatı / hedef",fmt(report.number("fiyat"))+" / "+fmt(report.number("hedef")));line(box,"Hedef potansiyeli",pct(report.number("hedef")/p-1))
   val years=report.optJSONArray("yillar")
   if(years!=null&&years.length()>=2){
    val k=years.length();val fi=(0 until k).firstOrNull{years.optString(it).endsWith("T")} ?: (k-1);val bi=max(0,fi-1)
    fun value(key:String,j:Int)=report.optJSONArray(key)?.optDouble(j,Double.NaN) ?:Double.NaN
    val cagr=(value("netkar",k-1)/value("netkar",bi)).pow(1.0/max(1,k-1-bi))-1;val peg=value("fk",fi)/(cagr*100);val up=report.number("hedef")/p-1;val lev=value("nb_favok",fi);val mb=value("favok_marj",bi);val ml=value("favok_marj",k-1)
    val ok=listOf(up>=.3,cagr>=.25,peg<1,ml>mb,lev<1);val gc=ok.count{it};line(box,"Temel görünüm", (if(gc>=4)"GÜÇLÜ" else if(gc==3)"ORTA" else "ZAYIF")+" ("+gc+"/5)",if(gc>=4)green else if(gc==3)muted else red)
    listOf("Hedef potansiyeli" to pct(up),"Net kâr büyümesi" to pct(cagr),"PEG" to fmt(peg),"FAVÖK marjı" to (fmt(mb)+" → "+fmt(ml)+"%"),"Net borç/FAVÖK" to fmt(lev)).forEachIndexed{i,v->line(box,v.first,v.second,if(ok[i])green else muted)}
    for(j in 0 until k){box.addView(txt(years.optString(j)+" • "+report.optString("para"),15,blue,true));for((key,label) in listOf("ciro" to "Ciro","favok" to "FAVÖK","netkar" to "Net kâr","favok_marj" to "FAVÖK marjı %","fk" to "F/K","fd_favok" to "FD/FAVÖK","nb_favok" to "Net borç/FAVÖK","tv" to "Temettü %"))line(box,label,fmt(value(key,j)))}
   }
   val summary=report.optJSONArray("ozet");if(summary!=null)for(i in 0 until summary.length())box.addView(txt(summary.optString(i),13,muted));box.addView(txt("Analist: "+report.optString("analist")+". Bu kriterler geçmişte test edilmedi, model puanına katılmaz.",12,muted))
  }
  val rec=oldReport.optJSONObject("rec")?.optJSONObject(ticker);if(rec!=null)card("Ziraat • "+oldReport.optString("tarih")){box->box.addView(txt("Arşiv; güncel hedef değildir.",13,muted));fields(box,rec,listOf("c" to "Rapor fiyatı","s1" to "1. hedef","s2" to "2. hedef","stop" to "Stop"));fields(box,oldReport.optJSONObject("sum")?.optJSONObject(ticker),listOf("beta" to "Beta","z" to "Z skor","wk" to "Haftalık ort.","mo" to "Aylık ort.","hi" to "Zirve","lo" to "Dip"))}
 }
 private fun drawdown(a:List<Double>):Double{var peak=0.0;var loss=0.0;for(x in a.filter{it.isFinite()&&it>0}){peak=max(peak,x);loss=min(loss,x/peak-1)};return if(peak>0)loss else Double.NaN}
 private fun copyAgent(a:JSONObject){
  if(networkFailed){toast("Bağlantı gerekli");return}
  val ps=a.optJSONArray("pos").objects().filter{symbolOk(it.optString("t"))&&find(it.optString("t"))?.let{r->allowed(r)}==true&&it.number("q")>0&&price(it.optString("t")).isFinite()}
  val total=ps.sumOf{it.number("q")*price(it.optString("t"))}
  if(total<=0||!total.isFinite()){toast("Kopyalanabilir pozisyon yok");return}
  val input=entry("Sanal yatırım tutarı",true);val paperData=portfolio.getJSONObject("paper");val available=paperData.optDouble("cash",0.0);input.setText(min(50000.0,available).toInt().toString())
  dialog().setTitle("Sanal ajan kopyası").setMessage("Ajanın açık pozisyonlarının ağırlıklarıyla sanal lot hesaplanır. Gerçek emir yok.").setView(input).setNegativeButton("İptal",null).setPositiveButton("Kopyala"){_,_->
   val amount=input.text.toString().replace(',','.').toDoubleOrNull() ?:0.0
   if(amount<=0||amount>available||!amount.isFinite()){toast("Sanal bakiye yetersiz");return@setPositiveButton}
   var spent=0.0;val date=java.text.SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(java.util.Date());val pos=positions(true)
   for(q in ps){val t=q.optString("t");val p=price(t);val lot=floor(amount/1.001*(q.number("q")*p/total)/p);if(lot>0){spent+=lot*p*1.001;pos.put(JSONObject().put("t",t).put("q",lot).put("p",p).put("d",date).put("id",System.nanoTime()))}}
   paperData.put("cash",available-spent);paper=true;savePortfolio();go(3);toast("Sanal pozisyonlar eklendi")
  }.show()
 }
 private fun modelCard(){
  card("Model yöntemi"){box->line(box,"Model","Ridge v1 • 27 özellik");line(box,"Ufuk","10 / 20 seans");line(box,"Evren","BIST likit hisseler");box.addView(txt("Günlük özellikler kesitsel yüzdeliklere çevrilir. Üst %3 güçlü AL, üst %10 AL, alt %10 SAT. Geçmiş veriyle ölçüm yapılabilir; işlem sonucu garanti değil.",13,muted));line(box,"Sinyal kanıtı","? = zayıf geçmiş kanıt")
   box.addView(txt("Orijinal v13 model karnesi (arşiv; yeniden test değil)",14,blue,true));line(box,"Grup","5g / 10g / 20g")
   for((k,v) in listOf("Güçlü AL" to "+2,2 / +3,9 / +7,8%","AL" to "+2,0 / +3,0 / +5,3%","SAT" to "−0,9 / −1,4 / −0,6%","Güçlü SAT" to "−1,8 / −2,4 / −2,0%"))line(box,k,v)
   box.addView(txt("Orijinal rapor, 248 likit hisse, 3 yıl ve ileri dönem sınavı bildirmektedir. Bu arşiv sonuçları ortanca hisseye göre farktır; yeni doğrulama değildir.",12,muted))}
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
   line(box,"En büyük düşüş",pct(drawdown(eq.map{it.number("e")}))+" / Evren "+pct(drawdown(eq.map{it.number("b")})));if(eq.size>1)box.addView(EquityChart(this,eq.map{it.number("e")},eq.map{it.number("b")},darkMode),LinearLayout.LayoutParams(-1,dp(155)))
   val note=a.optString("note");if(note.isNotEmpty())box.addView(txt(note,12,muted))
   if(sim){box.addView(txt("Geçmişe dönük simülasyon; seçim yanlılığı olabilir. Gerçek getiri değildir.",12,muted));return@card}
   box.addView(txt("Açık pozisyonlar",15,blue,true));val pos=a.optJSONArray("pos").objects();if(pos.isEmpty())box.addView(txt("Açık pozisyon yok",13,muted))
   for(q in pos){val t=q.optString("t");val row=txt(t+" • "+q.optString("q")+" lot • "+pct(q.number("c")/q.number("p")-1),15,ink,true);box.addView(row);row.setOnClickListener{openStock(t)};line(box,"Stop",fmt(q.number("st")))}
   box.addView(txt("Sonraki seans için bekleyen sanal emirler",15,blue,true));for(q in a.optJSONArray("pend").objects()){val row=txt(q.optString("s")+" "+q.optString("t")+" • "+q.optString("why"),14,sigTone(q.optString("s")));box.addView(row);row.setOnClickListener{openStock(q.optString("t"))}}
   box.addView(button("Ajanı sanal portföye kopyala"){copyAgent(a)});box.addView(txt("Son kapanan işlemler",15,blue,true));a.optJSONArray("log").objects().takeLast(12).reversed().forEach{line(box,it.optString("t")+" "+it.optString("xd"),pct(it.number("pl")),tone(it.number("pl")))}
  }
 }
 private fun market(){
  title("Piyasa / makro")
  card("Piyasa rejimi"){box->val br=scan.optJSONObject("br");line(box,"100g rejim",if(scan.optInt("mkt",1)==1)"Olumlu" else "Zayıf");line(box,"SMA50 üstü",pct(br.number("a50")));line(box,"SMA200 üstü",pct(br.number("a200")));if(br.number("a50")<.2&&scan.optInt("mkt",1)==0)box.addView(txt("Çöküş rejimi: AL sıralaması mutlak yükseliş garantisi değildir.",14,red))}
  legacyReportCard()
  card("Makro göstergeler"){box->val a=ctx?.optJSONArray("macro").objects();if(a.isEmpty())box.addView(txt("Makro veri yok",13,muted));for(r in a){line(box,r.optString("n"),fmt(r.number("p")));line(box,"1g / 5g / 20g",pct(r.number("d1"))+" / "+pct(r.number("d5"))+" / "+pct(r.number("d20")))}}
  card("Sektörler"){box->rows().filter{it.optString("sec").isNotEmpty()&&it.number("d1").isFinite()}.groupBy{it.optString("sec")}.map{(s,l)->s to l.map{it.number("d1")}.average()}.sortedByDescending{it.second}.forEach{line(box,it.first,pct(it.second),tone(it.second))}}
  card("Piyasa KAP"){box->kap(box,ctx?.optJSONArray("kap"))}
  card("Piyasa haberleri"){box->news(box,ctx?.optJSONArray("news"),70)}
  modelCard()
  card("Bilgi"){box->line(box,"Sürüm","13.4 Native");line(box,"Veri sürümü",scan.optString("ver","—"));box.addView(txt("TradingView / Yahoo Finance / GitHub / KAP. Veriler gecikebilir; geçmiş performans gelecekteki getiriyi garanti etmez. Gerçek emir gönderilmez.",13,muted))}
 }
 private fun testPage(){
  title("Geriye dönük test");modelCard()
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
   val result=try{val pool=Executors.newFixedThreadPool(6);val records=try{pool.invokeAll(symbols.map{t->java.util.concurrent.Callable{bars(Market.daily(this,t))}}).mapNotNull{try{it.get()}catch(_:Exception){null}}}finally{pool.shutdownNow()};Backtest.evaluate(records,months)}catch(e:Exception){"Test verisi alınamadı: "+(e.message ?: "")}
   runOnUiThread{if(!isDestroyed){backtestRunning=false;backtestResult=result;if(page==6)render(true)}}
  }
 }
}

private class NavGlyph(c:android.content.Context,private val kind:Int,private val color:Int):View(c){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=this@NavGlyph.color;style=Paint.Style.STROKE;strokeWidth=1.8f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
 override fun onDraw(canvas:Canvas){
  super.onDraw(canvas);val d=resources.displayMetrics.density;canvas.save();canvas.translate(width/2f-12*d,height/2f-12*d);canvas.scale(d,d)
  fun line(a:Float,b:Float,c:Float,e:Float)=canvas.drawLine(a,b,c,e,p)
  when(kind){
   0->{val path=Path().apply{moveTo(3f,11f);lineTo(12f,4f);lineTo(21f,11f);lineTo(19f,11f);lineTo(19f,21f);lineTo(5f,21f);lineTo(5f,11f)};canvas.drawPath(path,p);line(10f,21f,10f,15f);line(14f,21f,14f,15f);line(10f,15f,14f,15f)}
   1->{canvas.drawCircle(12f,12f,8.5f,p);canvas.drawCircle(12f,12f,4.5f,p);line(12f,12f,18f,6f);p.style=Paint.Style.FILL;canvas.drawCircle(12f,12f,1.8f,p);p.style=Paint.Style.STROKE}
   2->{line(4f,20f,21f,20f);line(4f,20f,4f,4f);val path=Path().apply{moveTo(7f,15f);lineTo(11f,10f);lineTo(15f,13f);lineTo(21f,5f)};canvas.drawPath(path,p)}
   3->{canvas.drawRoundRect(3f,7f,21f,20f,2f,2f,p);line(9f,7f,9f,4f);line(9f,4f,15f,4f);line(15f,4f,15f,7f);line(3f,13f,21f,13f)}
   else->{p.style=Paint.Style.FILL;for(x in listOf(5f,12f,19f))canvas.drawCircle(x,12f,1.9f,p);p.style=Paint.Style.STROKE}
  };canvas.restore()
 }
}
private class EquityChart(c:android.content.Context,private val a:List<Double>,private val b:List<Double>,private val dark:Boolean=false):View(c){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);val all=(a+b).filter{it.isFinite()};if(all.size<2)return;val low=all.minOrNull()!!;val range=(all.maxOrNull()!!-low).coerceAtLeast(1.0)
  fun draw(v:List<Double>,color:Int){p.color=color;p.strokeWidth=3f;p.style=Paint.Style.STROKE;val path=Path();var started=false;v.forEachIndexed{i,x->if(x.isFinite()){val px=10+(width-20)*i.toFloat()/max(1,v.size-1);val py=(height-10)-(height-20)*((x-low)/range).toFloat();if(!started){path.moveTo(px,py);started=true}else path.lineTo(px,py)}};canvas.drawPath(path,p)}
  draw(b,if(dark)Color.LTGRAY else Color.GRAY);draw(a,if(dark)Color.rgb(69,210,165) else Color.rgb(0,116,76))
 }
}
private class CandleChart(c:android.content.Context,private val all:List<Bar>,private val days:Int,private val dark:Boolean=false):View(c){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);val b=all.takeLast(days);if(b.size<2)return;val close=all.map{it.c};val offset=all.size-b.size;val moving=listOf(20,50,200).map{n->b.indices.map{i->val j=offset+i;if(j+1<n)Double.NaN else close.subList(j-n+1,j+1).average()}}
  val levels=(b.flatMap{listOf(it.h,it.l)}+moving.flatten()).filter{it.isFinite()};val low=levels.minOrNull()!!;val hi=levels.maxOrNull()!!;val range=(hi-low).coerceAtLeast(.0001);val left=8f;val right=width-90f;val bottom=height*.64f;val top=16f
  fun y(x:Double)=bottom-(bottom-top)*((x-low)/range).toFloat()
  fun x(i:Int)=left+(right-left)*(i+.5f)/b.size
  p.textSize=22f
  for(i in 0..4){val level=low+(hi-low)*i/4;p.color=if(dark)0xff405067.toInt() else 0xffd5e0e5.toInt();p.strokeWidth=1f;canvas.drawLine(left,y(level),right,y(level),p);p.color=if(dark)Color.LTGRAY else 0xff526a77.toInt();canvas.drawText(fmt(level),right+5,y(level)+6,p)}
  val w=((right-left)/b.size*.7f).coerceAtLeast(1f)
  b.forEachIndexed{i,v->p.color=if(v.c>=v.o)(if(dark)Color.rgb(69,210,165) else Color.rgb(0,116,76)) else (if(dark)Color.rgb(248,112,122) else Color.rgb(181,48,62));p.strokeWidth=1.5f;canvas.drawLine(x(i),y(v.h),x(i),y(v.l),p);canvas.drawRect(x(i)-w/2,min(y(v.o),y(v.c)),x(i)+w/2,max(y(v.o),y(v.c)).coerceAtLeast(min(y(v.o),y(v.c))+1),p)}
  moving.forEachIndexed{k,v->p.color=listOf(0xfff59e0b.toInt(),0xff38bdf8.toInt(),0xffa78bfa.toInt())[k];p.strokeWidth=2f;for(i in 1 until v.size)if(v[i].isFinite()&&v[i-1].isFinite())canvas.drawLine(x(i-1),y(v[i-1]),x(i),y(v[i]),p)}
  val volMax=b.maxOf{it.v}.coerceAtLeast(1.0);val vb=height*.82f;val vt=bottom+16
  b.forEachIndexed{i,v->p.color=if(v.c>=v.o)0xff2b8e73.toInt() else 0xffaa515d.toInt();canvas.drawRect(x(i)-w/2,vb-(vb-vt)*(v.v/volMax).toFloat(),x(i)+w/2,vb,p)}
  val rt=height*.84f;val rb=height-12f;val r=Legacy.rsi(close).takeLast(b.size)
  fun ry(v:Double)=rb-(rb-rt)*(v/100).toFloat()
  p.color=if(dark)0xff405067.toInt() else 0xffd5e0e5.toInt();p.strokeWidth=1f;for(v in listOf(30.0,70.0)){canvas.drawLine(left,ry(v),right,ry(v),p);p.color=if(dark)Color.LTGRAY else 0xff526a77.toInt();canvas.drawText(v.toInt().toString(),right+5,ry(v)+6,p)}
  p.color=0xffc4b5fd.toInt();p.strokeWidth=2f;for(i in 1 until r.size)if(r[i].isFinite()&&r[i-1].isFinite())canvas.drawLine(x(i-1),ry(r[i-1]),x(i),ry(r[i]),p)
  p.color=if(dark)Color.LTGRAY else 0xff526a77.toInt();canvas.drawText("RSI",left,rt+18,p);canvas.drawText("VOL",left,vt+18,p)
 }
}
