package com.bistterminal.nativeapp
import android.app.Activity
import android.os.Bundle
import android.widget.*
import android.graphics.Color
import android.view.ViewGroup
import org.json.JSONArray
import org.json.JSONObject
class MainActivity: Activity() {
 private lateinit var root: LinearLayout
 private val prefs by lazy { getSharedPreferences("portfolio", MODE_PRIVATE) }
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); show() }
 private fun show() {
 val scroll=ScrollView(this); root=LinearLayout(this).apply { orientation=1; setPadding(32,64,32,32); setBackgroundColor(Color.rgb(15,23,42)) }; scroll.addView(root); setContentView(scroll)
 label("BIST TERMINAL",28); label("Native Android • 0.1",14); label("Portföy",22)
 val symbol=field("Hisse kodu"); val lots=field("Lot"); val cost=field("Alış fiyatı (TL)"); val price=field("Güncel fiyat (TL, manuel)")
 val add=Button(this).apply { text="Portföye ekle" }; root.addView(add)
 add.setOnClickListener {
 val s=symbol.text.toString().trim().uppercase(); val n=lots.text.toString().replace(',','.').toDoubleOrNull(); val c=cost.text.toString().replace(',','.').toDoubleOrNull(); val p=price.text.toString().replace(',','.').toDoubleOrNull()
 if(s.isEmpty() || n==null || c==null || p==null || n<=0 || c<=0 || p<0 || !n.isFinite() || !c.isFinite() || !p.isFinite()) { Toast.makeText(this,"Geçerli değerler girin",Toast.LENGTH_SHORT).show(); return@setOnClickListener }
 val a=entries(); a.put(JSONObject().put("s",s).put("n",n).put("c",c).put("p",p)); prefs.edit().putString("entries",a.toString()).apply(); show()
 }
 val a=entries(); var total=0.0; var profit=0.0
 for(i in 0 until a.length()) { val o=a.getJSONObject(i); val n=o.getDouble("n"); val c=o.getDouble("c"); val p=o.getDouble("p"); total+=n*p; profit+=n*(p-c); label("${o.getString("s")}  •  $n lot",20); label("Değer: ${fmt(n*p)} TL  |  K/Z: ${fmt(n*(p-c))} TL",16); val del=Button(this).apply{text="Sil"}; root.addView(del); del.setOnClickListener { val b=JSONArray(); for(j in 0 until a.length()) if(j!=i) b.put(a.get(j)); prefs.edit().putString("entries",b.toString()).apply(); show() } }
 label("Toplam: ${fmt(total)} TL",22); label("Kâr / zarar: ${fmt(profit)} TL",20); label("Fiyatlar manuel girilir. Canlı veri ve teknik analiz henüz eklenmedi.",14)
 }
 private fun entries()=JSONArray(prefs.getString("entries","[]") ?: "[]")
 private fun fmt(v:Double)=String.format(java.util.Locale.US,"%.2f",v)
 private fun label(s:String,size:Int){ root.addView(TextView(this).apply{text=s;textSize=size.toFloat();setTextColor(Color.WHITE);setPadding(0,12,0,12)}) }
 private fun field(h:String):EditText { val e=EditText(this).apply{hint=h;setSingleLine(true);setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY)};root.addView(e,ViewGroup.LayoutParams(-1,-2));return e }
}
