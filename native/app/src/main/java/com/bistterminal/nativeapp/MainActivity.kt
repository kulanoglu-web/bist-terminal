package com.bistterminal.nativeapp
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import android.graphics.Color
import android.text.TextWatcher
import android.text.Editable
import org.json.JSONObject
import org.json.JSONArray
import java.net.URL
class MainActivity: Activity() {
 private val prefs by lazy { getSharedPreferences("market",MODE_PRIVATE) }
 private val handler=Handler(Looper.getMainLooper())
 private lateinit var list: LinearLayout
 private lateinit var status: TextView
 private lateinit var search: EditText
 private var data=JSONObject()
 private var busy=false
 private val tick=object:Runnable { override fun run(){ refresh(); handler.postDelayed(this,1800000) } }
 override fun onCreate(savedInstanceState:Bundle?){ super.onCreate(savedInstanceState)
 val root=LinearLayout(this).apply{orientation=1;setPadding(24,64,24,24);setBackgroundColor(Color.rgb(15,23,42))}
 setContentView(root)
 root.addView(label("BIST TERMINAL",28))
 status=label("Veriler yükleniyor…",14);root.addView(status)
 search=EditText(this).apply{hint="Hisse ara";setSingleLine(true);setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY)};root.addView(search)
 val scroll=ScrollView(this);list=LinearLayout(this).apply{orientation=1};scroll.addView(list);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
 search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render()};override fun afterTextChanged(s:Editable?){} })
 try{data=JSONObject(prefs.getString("scan","{}") ?: "{}");render()}catch(_:Exception){}
 }
 override fun onStart(){super.onStart();handler.post(tick)}
 override fun onStop(){handler.removeCallbacks(tick);super.onStop()}
 private fun refresh(){if(busy)return;busy=true;Thread{
 try{val conn=URL("https://raw.githubusercontent.com/kulanoglu-web/bist-terminal/data/scan.json").openConnection().apply{connectTimeout=15000;readTimeout=30000;useCaches=false}
 val raw=conn.getInputStream().bufferedReader().use{it.readText()};val parsed=JSONObject(raw);require(parsed.getJSONArray("rows").length()>0)
 prefs.edit().putString("scan",raw).apply()
 runOnUiThread{busy=false;data=parsed;render()}
 }catch(e:Exception){runOnUiThread{busy=false;render();status.text="Bağlantı yok • Son veri: "+data.optString("u","yok")}}
 }.start()}
 private fun render(){list.removeAllViews();status.text="Son veri: "+data.optString("u","yok")+" • Gecikmeli"
 val rows=data.optJSONArray("rows") ?: JSONArray();val q=search.text.toString().trim().uppercase()
 for(i in 0 until rows.length()){val r=rows.optJSONObject(i) ?: continue;val t=r.optString("t");val n=r.optString("n");if(t=="TUPRS" || (!t.uppercase().contains(q)&&!n.uppercase().contains(q)))continue
 val signal=r.optJSONArray("sg")?.optString(0) ?: "—";val p=r.optDouble("p");val d=r.optDouble("d1")*100
 val v=label("$t  •  "+fmt(p)+" TL  •  "+fmt(d)+"%  •  $signal",17);v.setPadding(0,20,0,20);list.addView(v)
 v.setOnClickListener{val x=r.optJSONObject("x");val f=r.optJSONObject("fd");android.app.AlertDialog.Builder(this).setTitle("$t — $n").setMessage("Fiyat: "+fmt(p)+" TL\nSinyal: "+signal+"\nRSI: "+fmt(x?.optDouble("r") ?: Double.NaN)+"\nSMA50: "+fmt(x?.optDouble("s50") ?: Double.NaN)+"\nSMA200: "+fmt(x?.optDouble("s200") ?: Double.NaN)+"\nAdil değer: "+fmt(f?.optDouble("fv") ?: Double.NaN)+" TL\nYatırım tavsiyesi değildir.").setPositiveButton("Kapat",null).show()}
 }}
 private fun fmt(v:Double)=if(v.isFinite())String.format(java.util.Locale.US,"%.2f",v) else "—"
 private fun label(s:String,size:Int)=TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(Color.WHITE)}
}
